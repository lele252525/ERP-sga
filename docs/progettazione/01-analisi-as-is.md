# SGA ERP — Analisi AS-IS

**Versione 1.0 — 24 novembre 2026.** Stato del repository `SGA -nuovo` al 24/11/2026 (migrazioni V1–V11).

Tutto ciò che segue è **verificato nel codice [V]**, con il percorso del file. Le deduzioni non verificate
direttamente sono marcate **[D]**. Le proposte non sono in questo documento: stanno nel
[progetto tecnico](progetto-tecnico-erp.md). Il confronto con il Master Plan è nella
[GAP Analysis](02-gap-analysis.md).

Percorsi abbreviati: `be/` = `backend/src/main/java/it/sga/`, `fe/` = `frontend/src/`, `db/` = `database/`.

---

## 1. Stack tecnologico

| Livello | Tecnologia | Fonte |
|---|---|---|
| Backend | Java 25 (in locale si compila con JDK 21 e `-Djava.version=21`), Spring Boot 4.1.2, Spring Security, Spring Data JPA (Hibernate 7.4), Jackson 3, Flyway 12, springdoc-openapi 3.2, Lombok, Apache PDFBox 3.0.8 | `backend/pom.xml` |
| Database | PostgreSQL (docker-compose: immagine `postgres:18`; in locale PostgreSQL 16) | `db/docker-compose.yml` |
| Frontend | React 19.3, react-router 8.5, TypeScript ~7.0, Vite 8.3, oxlint; nessuna libreria UI, di stato o di data-fetching; un solo CSS (`fe/index.css`, 359 righe) | `frontend/package.json` |
| Test | Backend: JUnit 5 + AssertJ, 11 classi, 65 metodi di test (70 casi eseguiti, contando i parametrici; `backend/src/test`). Frontend: nessun test | |
| Build e distribuzione | Maven (offline con la cache locale), Vite; **nessun Dockerfile** per backend e frontend; `docker-compose` solo per PostgreSQL | |
| Controllo di versione | **Assente**: c'è un `.gitignore` ma nessun repository git | radice del progetto |

## 2. Struttura delle directory

```
SGA -nuovo/
├── backend/          pom.xml, src/main (12 pacchetti Java), src/test (11 classi di test), sdi-out/ (XML generati)
├── database/         migrations/ (V1–V11), seed-dev/ (dati demo), init/, docker-compose.yml
├── frontend/         src/ (api, components, context, pages, utils), .env.*, FRONTEND.md
├── docs/             manuale/ (13 capitoli + indice), progettazione/, masterplan_erp_v1.0.html
├── README.md         descrizione tecnica, moduli, API
└── ROADMAP.md        attività per area
```

Le migrazioni stanno in `db/migrations` e Maven le copia in `db/migration` (fonte unica dello schema).
Le prove dal vivo delle API sono script Node **fuori dal repository** (cartella temporanea della sessione).

## 3. Architettura

### 3.1 Backend

Un'unica applicazione Spring Boot, organizzata **per pacchetto di dominio** (non per livello). Ogni pacchetto
contiene entità, repository, servizio, DTO e controller.

| Pacchetto | Contenuto | Classi |
|---|---|---|
| `common` | Entità base (`AuditedEntity`, `TenantOwnedEntity`, `RigaDocumento`), errori (`BusinessException`, `CodiceErrore`, `GlobalExceptionHandler`), numerazione (`NumeratoreService`), `Importi`, `Pagina`, `Repositories.trova` | 15 |
| `config` | OpenAPI, proprietà `sga.*`, CORS | 3 |
| `tenant` | Aziende, contesto e filtro `X-Tenant-ID`, risolutore del tenant di Hibernate, logo | 9 |
| `sicurezza` | Login, sessioni, utenti, ruoli, permessi, filtri, registro attività | 26 |
| `anagrafiche` | Articoli, soggetti (clienti/fornitori), processi, controllo partita IVA | 18 |
| `distintabase` | Distinte, righe, fasi; esplosione, costi, tempi, fabbisogni, produzione, dove usato | 7 |
| `magazzino` | Depositi, movimenti, giacenze, inventario | 9 |
| `vendite` | Offerte, ordini clienti, DDT, fatture da documenti | 30 |
| `fatturazione` | Fatture attive, calcolo, XML FatturaPA, gateway SDI | 11 + `sdi`, `xml` |
| `contabilita` | Piano dei conti, registrazioni, IVA, prima nota, fatture d'acquisto | 12 |
| `stampe` | PDF di offerta, ordine, DDT, fattura | 5 |
| `dashboard` | Indicatori (logica nel controller) | 1 |

Convenzioni: DTO come `record`; servizi `@Transactional`; errori `ProblemDetail` con `codice` stabile;
validazione Bean Validation con messaggi in italiano; date con fuso Europe/Rome.

### 3.2 Frontend

| Area | Fatti [V] |
|---|---|
| Struttura | `fe/api` (`client.ts`, `types.ts`), `fe/context` (`AuthContext`, `TenantContext`), `fe/components` (`Layout`, `ui`, `Vendite`, `Logo`), `fe/pages` (20 pagine), `fe/utils` |
| Routing | `fe/App.tsx`: ogni rotta in `<Protetta modulo=…>`; menu in `fe/utils/moduli.ts` con il modulo di ogni voce; voci con permesso `NESSUNO` nascoste (`Layout.tsx`) |
| Client API | `fe/api/client.ts`: fetch con Bearer (token in `localStorage`), `X-Tenant-ID` su tutto tranne `/admin` e `/auth`; `ApiError{status, codice, errori}`; 401 → login; 403 `PERMESSO_NEGATO` → rilettura di `/auth/me` al massimo ogni 5 s; download e apertura PDF con blob |
| Stato | `AuthContext` (profilo), `TenantContext` (azienda scelta in `localStorage`, permessi dal profilo); al cambio d'azienda le pagine si rimontano |
| Tipi | `fe/api/types.ts` (900 righe) scritti a mano, non generati dall'OpenAPI; importi come `number` |
| Componenti | `ui.tsx`: `Icona`, `CampoNumero`, `Field` con evidenziazione errori, `Modal`, `Tabs`, `PulsanteStampa`…; `utils/campi.ts`: etichette dei campi dei DTO |
| Elenchi | Tutti non paginati, tranne il registro attività (50 per pagina) |
| Dimensione | `fe/` 8.438 righe incluso il foglio di stile (circa 8.090 di TS/TSX); pagine più grandi `DistintaDettaglio.tsx` 806, `FatturaEditor.tsx` 514 |

### 3.3 Separazione backend/frontend

Il frontend usa solo le API REST; i permessi arrivano come dati dal profilo (`/api/auth/me`), il backend
ricontrolla ogni richiesta. È la scelta architetturale richiesta dall'utente ("backend completamente
separato dal frontend") ed è rispettata.

## 4. Database

### 4.1 Oggetti

29 tabelle, 1 vista (`v_giacenza`), 1 funzione (`inizializza_tenant`) [V, `db/migrations`]:

| Migrazione | Tabelle |
|---|---|
| V1 | `tenant`, `numeratore` |
| V2 | `articolo`, `soggetto` |
| V3 | `distinta_base`, `distinta_base_riga` |
| V4 | `deposito`, `movimento_magazzino`, vista `v_giacenza` |
| V5 | `fattura`, `fattura_riga` |
| V6 | `conto`, `registrazione`, `registrazione_riga`, `registrazione_iva` |
| V7 | funzione `inizializza_tenant` (deposito principale e piano dei conti) |
| V8 | `processo`, `distinta_base_fase`; `distinta_base.lotto_standard` |
| V9 | `utente`, `utente_azienda`, `sessione`, `registro_attivita` |
| V10 | `offerta`, `offerta_riga`, `ordine_cliente`, `ordine_cliente_riga`, `ddt`, `ddt_riga`; collegamenti su `fattura_riga` e `movimento_magazzino` |
| V11 | `azienda_logo`; fattura collegata su `fattura` |

### 4.2 Diagramma ER (stato attuale)

```mermaid
erDiagram
  TENANT ||--o{ UTENTE_AZIENDA : ""
  UTENTE ||--o{ UTENTE_AZIENDA : "un ruolo per azienda"
  UTENTE ||--o{ SESSIONE : ""
  TENANT ||--o| AZIENDA_LOGO : ""
  ARTICOLO ||--o{ DISTINTA_BASE : "versioni, una attiva"
  DISTINTA_BASE ||--|{ DISTINTA_BASE_RIGA : ""
  DISTINTA_BASE ||--o{ DISTINTA_BASE_FASE : ""
  DISTINTA_BASE_RIGA }o--|| ARTICOLO : "componente"
  DISTINTA_BASE_FASE }o--|| PROCESSO : ""
  MOVIMENTO_MAGAZZINO }o--|| ARTICOLO : ""
  MOVIMENTO_MAGAZZINO }o--|| DEPOSITO : ""
  MOVIMENTO_MAGAZZINO }o--o| FATTURA : "fattura_id"
  MOVIMENTO_MAGAZZINO }o--o| DDT : "ddt_id"
  SOGGETTO ||--o{ OFFERTA : "cliente"
  OFFERTA ||--|{ OFFERTA_RIGA : ""
  OFFERTA ||--o| ORDINE_CLIENTE : "accettata"
  SOGGETTO ||--o{ ORDINE_CLIENTE : "cliente"
  ORDINE_CLIENTE ||--|{ ORDINE_CLIENTE_RIGA : ""
  SOGGETTO ||--o{ DDT : "destinatario"
  DDT ||--|{ DDT_RIGA : ""
  DDT_RIGA }o--o| ORDINE_CLIENTE_RIGA : "evade"
  DDT }o--o| FATTURA : "fatturato in"
  SOGGETTO ||--o{ FATTURA : "cliente"
  FATTURA ||--|{ FATTURA_RIGA : ""
  FATTURA_RIGA }o--o| DDT_RIGA : "fattura differita"
  FATTURA_RIGA }o--o| ORDINE_CLIENTE_RIGA : "fattura immediata"
  FATTURA }o--o| FATTURA : "fattura collegata (note)"
  REGISTRAZIONE ||--|{ REGISTRAZIONE_RIGA : ""
  REGISTRAZIONE ||--o{ REGISTRAZIONE_IVA : ""
  REGISTRAZIONE_RIGA }o--|| CONTO : ""
  REGISTRAZIONE }o--o| FATTURA : "fattura_id"
  REGISTRAZIONE }o--o| SOGGETTO : ""
```

### 4.3 Vincoli e convenzioni

- Ogni tabella ha `tenant_id` e `UNIQUE (tenant_id, id)`; le FK sono composite `(tenant_id, x_id)`, quindi
  il database impedisce collegamenti tra aziende diverse.
- Stati e causali con `CHECK`; quantità `NUMERIC(15,4)`, importi `NUMERIC(15,2)`.
- `created_at/updated_at`, `created_by/updated_by` (V9 e successive) e `version` (lock ottimistico,
  `@Version` in `AuditedEntity`).
- Numerazione: tabella `numeratore` con lock (`NumeratoreService`), contatori per fatture, offerte, ordini,
  DDT, progressivo SDI.
- La giacenza non è memorizzata: è la somma dei movimenti.
- Dati demo (`db/seed-dev/afterMigrate__dati_demo.sql`): aziende `demo` e `seconda-azienda`, 6 utenti
  (password `SgaDemo2026`), articoli, 3 soggetti, distinte con fasi, un'offerta e un ordine. Si ricaricano a
  ogni avvio in profilo `dev`.

## 5. API e servizi

135 endpoint in 18 controller [V]. Riepilogo per area:

| Area | Prefisso | Endpoint | Operazioni principali |
|---|---|---|---|
| Autenticazione | `/api/auth` | 4 | login, logout, profilo, cambio password |
| Utenti e registro | `/api/utenti`, `/api/registro-attivita` | 9 | CRUD, ruoli, reset password, sblocco, registro |
| Super-amministratore | `/api/admin` | 11 | utenti di tutte le aziende, registro, aziende |
| Azienda | `/api/azienda` | 5 | dati, logo |
| Articoli, soggetti, processi | `/api/articoli`, `/api/soggetti`, `/api/processi` | 16 | CRUD, reparti |
| Distinta base | `/api/distinte-base` | 12 | CRUD, attiva, esplosione, costi, tempi, fabbisogni, produzione, dove usato |
| Magazzino | `/api/magazzino` | 8 | depositi, movimenti (anche `DELETE`), giacenze, inventario |
| Offerte | `/api/offerte` | 8 | CRUD, stato, genera ordine, PDF |
| Ordini clienti | `/api/ordini-clienti` | 10 | CRUD, righe da evadere, annulla, chiudi a saldo, riattiva, PDF |
| DDT | `/api/ddt` | 10 | CRUD, causali, da ordini, emetti, riapri, PDF |
| Fatture | `/api/fatture` | 16 | CRUD, emetti, riapri, invia SDI, esito, XML, incassi, registrazioni, conti incasso, da DDT, da ordini, PDF |
| Contabilità | `/api/contabilita`, `/api/prima-nota` | 16 | conti, registrazioni, bilancio, registri e liquidazione IVA, prima nota, fatture d'acquisto e pagamenti |
| Dashboard | `/api/dashboard` | 1 | indicatori |

Servizi trasversali [V]: `MagazzinoService.movimenta` è il punto unico di scrittura dei movimenti (usato da
distinta, DDT e fatture); `NumeratoreService`; `CalcoloFattura` (righe, totali, riepilogo IVA, usato anche da
offerte, ordini e DDT tramite `RigaDocumento`); `ContabilitaService`/`PrimaNotaService` (registrazioni
automatiche di fatture, incassi, fatture d'acquisto, pagamenti).

## 6. Logiche di business

| Area | Regole implementate [V] |
|---|---|
| Distinta | Una versione attiva per articolo; distinta solo per prodotti finiti e semilavorati; servizi non ammessi come componenti; componente non ripetuto; controllo dei cicli sulle versioni attive dei componenti (`verificaCiclo`); profondità massima di esplosione |
| Costi distinta | Materiali = prezzo d'acquisto delle foglie × quantità × (1 + scarto); fase interna = (attrezzaggio + ciclo × pezzi) / 60 × costo orario; esterna = pezzi × costo per pezzo; semilavorati esplosi alla quantità del padre |
| Produzione | Scarica i componenti di 1° livello gestiti a magazzino, carica il padre al costo calcolato e scrive quel costo in `articolo.prezzo_acquisto` |
| Magazzino | Coerenza causale/verso; sottozero vietato se configurato (lettura e poi scrittura, senza lock); movimenti manuali cancellabili; quelli di DDT e fatture no (si annullano riaprendo il documento, che li cancella) |
| Vendite | Offerta → ordine una sola volta; evasione degli ordini ricalcolata dai DDT e dalle fatture emesse (note di credito escluse); impossibile consegnare oltre il residuo; DDT da più ordini dello stesso cliente; fattura differita TD24 da DDT dello stesso cliente e mese; nessun doppio scarico DDT/fattura |
| Fatturazione | Numerazione all'emissione senza buchi e in ordine cronologico; XML FatturaPA 1.2 con DatiDDT e DatiFattureCollegate; bollo virtuale; riapertura solo se emessa non inviata o scartata; note di credito con fattura rettificata obbligatoria |
| Contabilità | Partita doppia quadrata; registrazioni automatiche alla emissione e agli incassi; liquidazione IVA |
| Sicurezza | Token casuale, in database solo l'hash SHA-256 (`Sessione`); scadenza per inattività e durata massima; blocco dopo tentativi falliti; password provvisoria con cambio obbligatorio |

## 7. Modularità e dipendenze

### 7.1 Matrice delle dipendenze tra pacchetti (dagli `import` e dalle query JPQL)

Numero di classi o tipi distinti di un pacchetto (colonna) usati da un altro (riga).

| da \ a | anag | comm | conf | cont | dash | dist | fatt | maga | sicu | stam | tena | vend |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| anagrafiche | — | 3 | · | · | · | · | · | · | · | · | · | · |
| common | 1 | — | · | · | · | · | · | · | 1 | · | 1 | · |
| config | · | · | — | · | · | · | · | · | · | · | 1 | · |
| contabilita | 2 | 6 | · | — | · | · | · | · | · | · | · | · |
| dashboard | · | · | · | 3 | — | · | 3 | 2 | 3 | · | · | · |
| distintabase | 5 | 4 | · | · | · | — | · | 3 | · | · | · | · |
| fatturazione | 4 | 6 | 1 | 8 | · | · | — | 4 | · | · | 3 | · |
| magazzino | 4 | 3 | 1 | · | · | · | · | — | · | · | · | 2 |
| sicurezza | · | 7 | 1 | · | · | · | · | · | — | · | 4 | · |
| stampe | 2 | · | · | · | · | · | 4 | · | · | — | 3 | 8 |
| tenant | 1 | 4 | 1 | · | · | · | · | · | 4 | · | — | · |
| vendite | 4 | 6 | · | · | · | · | 11 | 4 | · | · | · | — |

### 7.2 Cicli

- `magazzino` → `vendite`: la query `impegnatoPerArticolo` in `MovimentoMagazzinoRepository` usa le entità degli
  ordini clienti, mentre `vendite` usa `MagazzinoService`.
- `common` ↔ `anagrafiche` (`RigaDocumento` referenzia `Articolo`), `common` ↔ `sicurezza` e `tenant`
  (entità base e utente corrente), `sicurezza` ↔ `tenant`.
- Collegamento all'indietro **senza ciclo**: `fatturazione` dichiara `CollegamentiFattura`, `vendite` la
  implementa (`CollegamentiVendite`); `fatturazione` non importa nulla di `vendite`.

### 7.3 Moduli e permessi

`Modulo` (12 valori) associa prefissi di percorso a moduli; `Permessi` assegna a ciascuno dei 5 ruoli fissi
(`AMMINISTRATORE`, `AMMINISTRAZIONE`, `COMMERCIALE`, `PRODUZIONE`, `LETTURA`) un livello `NESSUNO`, `LETTURA`
o `SCRITTURA` per modulo; `AutorizzazioneRichieste` applica la matrice a ogni richiesta (GET = lettura, altri
metodi = scrittura). Un utente ha **un ruolo per azienda** (`utente_azienda`). Il super-amministratore gestisce
tutte le aziende. Non esistono licenze per modulo né permessi per singola azione.

## 8. Gestione di aziende e utenti

- Azienda = `tenant`; contiene anche i dati del cedente per la fattura elettronica e il logo.
- La richiesta indica l'azienda con `X-Tenant-ID` (`TenantFilter`); `AutorizzazioneRichieste` concede l'accesso
  solo se l'utente ha un ruolo in quell'azienda (o è super-amministratore); Hibernate filtra le query JPQL con
  `@TenantId`. Le query SQL native filtrano `tenant_id` a mano.
- La creazione di un'azienda chiama `inizializza_tenant` (deposito principale e piano dei conti).
- Il registro attività registra accessi, accessi falliti, uscite, cambi password e operazioni di scrittura.

## 9. Funzionalità

### 9.1 Implementate (complete per il perimetro attuale)

Login e sessioni; utenti e ruoli per azienda; registro attività; anagrafiche articoli, clienti/fornitori,
processi; distinta multilivello con cicli, costi, tempi, fabbisogni e dove usato; depositi, movimenti,
giacenze, inventario; offerte, ordini clienti, DDT, fattura differita e immediata; fatturazione elettronica
con XML e SDI su file; incassi; prima nota, fatture d'acquisto contabili, piano dei conti, bilancio di
verifica, registri e liquidazione IVA; stampe PDF con logo; dashboard.

### 9.2 Parziali

| Funzione | Cosa manca [V] |
|---|---|
| Produzione | Bozza, storno, consuntivo, collegamento strutturato |
| Impegnato | Registrazione, deposito, lotto |
| Valorizzazione | Costo medio; oggi prezzo d'acquisto |
| Collegamento SDI | Solo salvataggio su file, invio manuale sul portale |
| Pagine del super-amministratore | Le API esistono; mancano le schermate per utenti e registro di tutte le aziende (ROADMAP) |
| Acquisti | Solo fatture d'acquisto contabili e carichi manuali |

## 10. Duplicazioni, criticità e debiti tecnici

### 10.1 Criticità (rischio sui dati)

| # | Fatto [V] | Effetto |
|---|---|---|
| C1 | Il progetto non è sotto controllo di versione | Nessuna cronologia, nessun rollback, nessuna revisione |
| C2 | `MagazzinoService.movimenta` controlla la giacenza senza lock | Due scarichi contemporanei possono superare il controllo [D] |
| C3 | Movimenti cancellati (DELETE manuale, riapertura di DDT e fatture) | Storico di magazzino incompleto |
| C4 | `articolo.prezzo_acquisto` scritto dalla produzione e dai carichi manuali d'acquisto e usato come costo ovunque (materiali della distinta, valore delle giacenze, costo di default dei movimenti) | Costi e valori di magazzino non ricostruibili |
| C5 | Distinta attiva modificabile ed eliminabile anche se usata | Produzioni passate senza riferimento affidabile |
| C6 | Nessun DTO espone `version`; il frontend non la rimanda | Negli aggiornamenti vince l'ultimo che salva |
| C7 | Nessun test d'integrazione con database; nessun test nel frontend; prove dal vivo fuori dal repository | Regressioni scoperte tardi; script perdibili |
| C8 | Database di sviluppo nella cartella temporanea di Windows (risolto il 24/11 spostandolo in `C:\Users\utente\sga-dev`) | Perdita di dati di prova |

### 10.2 Duplicazioni

| # | Duplicazione [V] | Dove |
|---|---|---|
| D1 | Codici di pagamento MP/TP con descrizioni | `be/stampe/Pagamenti`, `fe/utils/documenti.ts`; validazione con regex in `VenditeDto` e `FatturaDto` |
| D2 | Nature IVA, aliquota predefinita 22, regimi fiscali, tipi documento, tipi di articolo, causali di magazzino e contabili, stati dei documenti con etichette e colori | `be/fatturazione/NaturaIva` e enum; `fe/utils/costanti.ts`, `fe/pages/Impostazioni.tsx`, `FatturaEditor.tsx`, `Magazzino.tsx`, `Contabilita.tsx`, `fe/components/ui.tsx` (`StatoBadge`), `fe/components/Vendite.tsx` |
| D3 | Macchine a stati dei documenti replicate nelle condizioni dei pulsanti | `fe/pages/Offerte.tsx`, `OrdiniClienti.tsx`, `Ddt.tsx`, `FatturaEditor.tsx` |
| D4 | Calcoli di anteprima nel client: totali e IVA dei documenti (float JS), totali dell'elenco fatture con segno delle note di credito, imposta delle fatture d'acquisto, quadratura dare/avere, margine della distinta, valore delle giacenze, differenze d'inventario | `fe/utils/documenti.ts`, `fe/pages/Fatture.tsx`, `FattureAcquisto.tsx`, `Contabilita.tsx`, `DistintaDettaglio.tsx`, `Magazzino.tsx` |
| D5 | Regole di validazione ripetute: policy della password, natura IVA azzerata con aliquota > 0 | `fe/pages/CambioPassword.tsx`, `Articoli.tsx` e il backend |
| D6 | Default TP02/MP05 in tre punti del frontend e nelle entità del backend | `fe/pages/FatturaEditor.tsx`, `Offerte.tsx`, `OrdiniClienti.tsx`; `TestataVendita`, `Fattura` |
| D7 | Helper di arrotondamento locali accanto a `Importi.euro` | `be/distintabase/DistintaBaseService` (`euro`, `quattro`, `minuti`) |
| D8 | Editor delle righe della fattura simile a quello dei documenti di vendita; helper `azione` copiato in 4 pagine | `fe/pages/FatturaEditor.tsx`, `fe/components/Vendite.tsx` |
| D9 | DTO TypeScript scritti a mano | `fe/api/types.ts` |

### 10.3 Debiti tecnici

| # | Fatto [V] |
|---|---|
| T1 | Cicli tra pacchetti (§7.2) |
| T2 | Logica nel controller della dashboard (`DashboardController`) |
| T3 | `LocalDate.now()` senza `Clock` in 14 punti (contabilità, magazzino, distinta, dashboard, ordini): date difficili da testare |
| T4 | `DistintaBaseService.costoStandard()` definito e mai usato |
| T5 | Ogni richiesta autenticata aggiorna la riga di `sessione` (scrittura per ogni lettura) |
| T6 | Token in `localStorage` nel frontend. Rischio mitigato [V]: nessun `dangerouslySetInnerHTML`, `innerHTML` né `eval` nel frontend; token opaco, revocabile dal server (logout, scadenza, tabella `sessione`). La soluzione piena è un cookie HttpOnly, che richiede protezione CSRF |
| T7 | Nessun Dockerfile; docker-compose con PostgreSQL 18, sviluppo locale su 16 |
| T8 | Frontend senza ErrorBoundary né caricamento differito delle pagine; `strict` di TypeScript non dichiarato (attivo per default in TS 7 [D]) |
| T9 | Unità di misura come testo libero, senza controllo dei decimali |
| T10 | Pagine molto grandi (`DistintaDettaglio.tsx` 806 righe, `FatturaEditor.tsx` 514) |

### 10.4 Punti di forza da conservare

- Isolamento delle aziende garantito anche dal database (FK composite).
- Codici d'errore stabili e messaggi leggibili; dizionario dei campi nel frontend.
- Numerazione robusta e controllo cronologico.
- Modello di collegamento senza cicli `CollegamentiFattura`/`CollegamentiVendite`.
- `RigaDocumento` e `CalcoloFattura` già condivisi da offerte, ordini, DDT e fatture: un solo calcolo delle
  righe nel backend.
- Manuale d'uso per modulo aggiornato con il codice.
