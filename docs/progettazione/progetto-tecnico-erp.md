# SGA ERP — Progetto tecnico

**Versione 0.3 — 24 novembre 2026 — documento da validare**

Revisioni: 0.1 prima stesura; 0.2 osservazioni della sessione frontend su API, profilo, permessi sui costi,
idempotenza, anteprime, concorrenza, prove e Gantt; 0.3 analisi AS-IS e GAP spostate in documenti propri,
matrice delle dipendenze, confronto motivato con il Master Plan, domande aperte.

Documenti collegati (indice in [README](README.md)):
[01 Analisi AS-IS](01-analisi-as-is.md) · [02 GAP Analysis](02-gap-analysis.md) ·
[04 Domande aperte](04-domande-aperte.md).

**Fatti e proposte.** Questo documento descrive l'architettura **TO-BE**: salvo dove è indicato **[V]**
(fatto verificato nel codice), tutto è **proposta [P]**. Le ipotesi da confermare sono **[I]** e rimandano
alle domande aperte. I fatti sul codice attuale stanno nell'analisi AS-IS e nella GAP Analysis, non qui.

Riferimento funzionale: [Master Plan ERP v1.0](../masterplan_erp_v1.0.html) (24/11/2026).
Codice analizzato: questo repository (`backend/`, `database/`, `frontend/`) allo stato del 24/11/2026,
migrazioni fino a `V11`.

> In questa fase non si implementa nulla. Il documento descrive come estendere SGA fino ai sette moduli del
> Master Plan senza duplicare regole e con un'unica fonte di verità per ogni dato. Le scelte marcate
> **[DA DECIDERE]** vanno approvate prima della milestone indicata (capitolo 19).

## Indice

1. [Sintesi](#1-sintesi)
2. [Analisi dei requisiti](#2-analisi-dei-requisiti)
3. [Stato attuale del progetto (AS-IS)](#3-stato-attuale-del-progetto-as-is)
4. [Architettura generale](#4-architettura-generale)
5. [Moduli: confini e responsabilità](#5-moduli-confini-e-responsabilità)
6. [Modello dati](#6-modello-dati)
7. [Servizi condivisi](#7-servizi-condivisi)
8. [Contratti di integrazione e API](#8-contratti-di-integrazione-e-api)
9. [Regole di business e algoritmi](#9-regole-di-business-e-algoritmi)
10. [Simulazione separata dai dati operativi](#10-simulazione-separata-dai-dati-operativi)
11. [Ruoli, permessi e attivazione commerciale](#11-ruoli-permessi-e-attivazione-commerciale)
12. [Storico e tracciabilità](#12-storico-e-tracciabilità)
13. [Flussi operativi](#13-flussi-operativi)
14. [Interfacce utente](#14-interfacce-utente)
15. [Struttura del progetto](#15-struttura-del-progetto)
16. [Piano di test](#16-piano-di-test)
17. [Predisposizione MRP ed estensioni future](#17-predisposizione-mrp-ed-estensioni-future)
18. [Roadmap implementativa](#18-roadmap-implementativa)
19. [Rischi e decisioni progettuali](#19-rischi-e-decisioni-progettuali)

---

## 1. Sintesi

SGA è già un **monolite modulare** in Spring Boot con database PostgreSQL condiviso e multi-azienda
(colonna `tenant_id` e `@TenantId` di Hibernate). Copre anagrafiche, distinta base con cicli,
magazzino, vendite dall'offerta alla fattura, fatturazione elettronica, contabilità di base, utenti e
stampe. Il Master Plan chiede sette moduli (Magazzino, Produzione, Simulazione, Acquisti, Vendite,
Pianificazione, Costi) commercializzabili separatamente e con l'MRP predisposto.

La proposta è **estendere SGA, non riscriverlo**, con sei interventi strutturali:

| # | Intervento | Perché |
|---|---|---|
| 1 | **Motori di calcolo puri** (`it.sga.motori`): unità, esplosione, fabbisogni, costi, tempi e grafi, senza database né Spring | Una sola implementazione delle regole RB-01…RB-07, usata da Magazzino, Produzione, Simulazione, Vendite, Acquisti e Costi |
| 2 | **Registro di magazzino immutabile**: documenti di movimento, storni compensativi, saldi bloccabili, impegni espliciti, lotti e matricole | Oggi i movimenti si cancellano, il controllo della giacenza non regge le operazioni in parallelo e l'impegnato è solo calcolato |
| 3 | **Distinta versionata con stati** (bozza, rilasciata, obsoleta), validità, quantità base, tipi di riga, alternative e kit | Oggi una versione si modifica anche dopo l'uso e non c'è storico affidabile |
| 4 | **Produzione a documento** (bozza → confermata → stornata) con snapshot e idempotenza | Oggi la produzione si registra in un colpo solo, senza bozza né storno, e sovrascrive il costo dell'articolo |
| 5 | **Licenze per modulo** sommate ai permessi dei ruoli, con verifica sul server | Requisito commerciale; oggi esistono solo i permessi |
| 6 | **Contratti tra moduli** (interfacce `api` + eventi dopo il commit + chiavi di idempotenza) e verifica automatica dei confini | Evita scritture incrociate e regole duplicate |

La Simulazione vive in uno **schema PostgreSQL separato** e legge i dati reali solo attraverso
interfacce di consultazione; scrive nei moduli operativi esclusivamente con il comando esplicito di
conversione in bozza.

---

## 2. Analisi dei requisiti

### 2.1 Requisiti trasversali (dal Master Plan, cap. 01, 03, 07, 13)

| Codice | Requisito | Conseguenza progettuale |
|---|---|---|
| TR-01 | Un solo proprietario per dato | Ogni tabella ha un modulo proprietario (§6.1); gli altri moduli leggono tramite `api` e scrivono solo con comandi |
| TR-02 | Solo la conferma autorizzata modifica i dati reali | Stati espliciti su tutti i documenti; bozze senza effetti; comandi `conferma`/`storna` |
| TR-03 | Integrazioni opzionali verificate sul server | Licenze per azienda controllate su HTTP e nei servizi (§11) |
| TR-04 | Storicizzazione dei documenti confermati | Snapshot di righe, versione distinta, conversioni e costi (§12) |
| TR-05 | Atomicità, concorrenza, idempotenza, storni | Transazione unica per documento, lock sui saldi, `Idempotency-Key`, movimenti compensativi (§7.4–7.6) |
| TR-06 | Isolamento delle aziende | Già presente (`@TenantId`, FK composite `(tenant_id, id)`); da estendere a SQL nativo e nuovi schemi |
| TR-07 | Il Magazzino funziona da solo | Distinta, costo base e produzione semplice restano nel pacchetto base (§11.3) |
| TR-08 | Costo mancante ≠ zero | I motori restituiscono avvisi e un flag "incompleto" (§9.6) |
| TR-09 | Una funzionalità è completa solo con test, moduli mancanti verificati e documentazione | Definizione di completamento in §16.6, manuale per modulo già in uso |

### 2.2 Requisiti per modulo e copertura

La copertura di ciascun requisito MAG, PRO, SIM, ACQ, VEN, PIA, COS (stato, file e tabelle coinvolti,
dipendenze, priorità, soluzione) è nella [GAP Analysis](02-gap-analysis.md). In sintesi [V]: nessun
requisito dei sette moduli è completo tranne VEN-02 (ordine cliente); SIM, PIA e quasi tutto ACQ sono
assenti; MAG, PRO-02/03, VEN e COS-02 sono parziali.

### 2.3 Requisiti fuori dai sette moduli già presenti

SGA contiene anche **Fatturazione elettronica**, **Contabilità e prima nota**, **Stampe** e
**Amministrazione utenti**. Restano moduli a sé (pacchetto "Amministrazione") e si integrano con
Vendite e Acquisti con gli stessi contratti. La loro roadmap (SDI, incassi, liquidazione IVA)
prosegue in parallelo (§18).

### 2.4 Requisiti non funzionali

| Area | Requisito | Valore proposto **[DA DECIDERE con D12]** |
|---|---|---|
| Prestazioni | Esplosione di una distinta di 5 livelli e 2.000 righe totali | < 500 ms lato server |
| Prestazioni | Conferma di una produzione con 100 componenti | < 1 s |
| Prestazioni | Elenco giacenze di 20.000 articoli | < 1 s (con `saldo_magazzino`) |
| Concorrenza | Due conferme sullo stesso materiale | Nessuna giacenza negativa non ammessa, nessun deadlock |
| Disponibilità | RPO / RTO | 24 h / 4 h (backup giornaliero, ripristino provato) |
| Sicurezza | Isolamento aziende | Nessun accesso cross-tenant, verificato da test (T26) |
| Manutenibilità | Confini dei moduli | Verificati da test di architettura a ogni build |
| Personalizzazione | Frontend sostituibile | Solo API REST, permessi e licenze come dati (già in uso) |

---

## 3. Stato attuale del progetto (AS-IS)

L'analisi completa è in [01 Analisi AS-IS](01-analisi-as-is.md). I fatti [V] che condizionano di più il
progetto:

1. SGA è già un monolite Spring Boot multi-azienda con API REST, frontend separato e ruoli fissi.
2. Controllo della giacenza senza lock, movimenti cancellati invece che stornati, distinta attiva
   modificabile, costo del prodotto scritto in `articolo.prezzo_acquisto`, impegnato solo calcolato,
   collegamento produzione → distinta solo testuale.
3. Cicli di dipendenza tra pacchetti (`magazzino` ↔ `vendite`, `common` ↔ `anagrafiche`/`sicurezza`/`tenant`).
4. Nessun test d'integrazione con database; 65 metodi di test unitari nel backend, nessuno nel frontend.
5. Il progetto non è sotto controllo di versione.

Il punto 2 corrisponde alle incompatibilità della [GAP Analysis §10](02-gap-analysis.md#10-incompatibilità-da-risolvere-prima-di-estendere)
e si risolve nella milestone M3, prima di Acquisti e Simulazione. Il punto 5 si risolve in M0, prima di
qualsiasi modifica.

---

## 4. Architettura generale

### 4.1 Scelta: monolite modulare

Resta un'unica applicazione Spring Boot con un unico database, divisa in moduli con confini verificati.
Motivi: il progetto è già così, il team è piccolo, le operazioni di magazzino richiedono transazioni
atomiche tra più domini (produzione + magazzino + costi), e i microservizi non aggiungerebbero confini più
chiari di quelli ottenibili con pacchetti e test di architettura. Un modulo potrà essere estratto in futuro
perché comunica solo tramite contratti (§8).

```mermaid
flowchart TB
  subgraph Client["Client (frontend React o altri)"]
    UI[Schermate]
  end
  subgraph API["Livello HTTP"]
    SEC[Autenticazione · azienda · permessi · licenze · idempotenza · correlazione]
  end
  subgraph Moduli["Moduli funzionali"]
    MAG[Magazzino e distinta]
    PRO[Produzione]
    SIM[Simulazione]
    ACQ[Acquisti]
    VEN[Vendite]
    PIA[Pianificazione]
    COS[Costi]
    AMM[Fatturazione · Contabilità · Stampe]
  end
  subgraph Motori["Motori di calcolo puri (it.sga.motori)"]
    M1[Unità] --- M2[Esplosione] --- M3[Fabbisogni] --- M4[Costi] --- M5[Tempi e grafi]
  end
  subgraph Core["Nucleo (it.sga.core)"]
    C1[Aziende · utenti · ruoli · licenze]
    C2[Numerazione · idempotenza · eventi/outbox]
    C3[Audit · storico · configurazione]
    C4[Anagrafiche comuni: articoli, unità, soggetti, depositi]
  end
  DB[(PostgreSQL<br/>schema public + schema simulazione)]
  UI --> SEC --> Moduli
  Moduli --> Motori
  Moduli --> Core
  Core --> DB
  Moduli --> DB
```

### 4.2 Livelli dentro ogni modulo

| Livello | Contenuto | Può dipendere da |
|---|---|---|
| `web` | Controller REST, DTO di richiesta e risposta | `app` del proprio modulo |
| `app` | Servizi applicativi: comandi e query, transazioni, controllo di licenza e permessi per azione | `dominio` del proprio modulo, `api` degli altri moduli, `motori`, `core` |
| `dominio` | Entità JPA, repository, regole che dipendono dallo stato persistente | `core`, entità di sola lettura delle anagrafiche comuni |
| `api` | Interfacce pubbliche (comandi, query), DTO di scambio, eventi | Solo tipi Java e `core.api` |

Regole verificate da test (§16.5):

1. Un modulo importa da un altro modulo **solo** il pacchetto `api`.
2. Le entità di un modulo non compaiono negli `api` né nei DTO di un altro modulo.
3. Solo il modulo proprietario scrive le proprie tabelle (nessun `save` su repository altrui).
4. `motori` non dipende da Spring, JPA né da altri pacchetti SGA.
5. La Simulazione non dipende da nessun comando di altri moduli, salvo quelli di conversione (§10.5).

Eccezione dichiarata (**shared kernel**): `Articolo`, `Soggetto`, `Deposito`, `UnitaMisura` possono essere
referenziati con `@ManyToOne` in sola lettura dalle entità di altri moduli, come oggi. Le modifiche
passano solo dai servizi delle anagrafiche.

### 4.3 Comunicazione

| Tipo | Uso | Garanzia |
|---|---|---|
| **Query sincrona** (`api.*Query`) | Leggere dati di un altro modulo (disponibilità, distinta applicabile, costo) | Nessun effetto; sola lettura; DTO versionati |
| **Comando sincrono** (`api.*Comandi`) | Effetti nel modulo proprietario (es. registra movimenti) dentro la stessa transazione | Atomico con il chiamante; idempotente con la chiave del documento sorgente |
| **Evento dopo il commit** | Aggiornare viste, Pianificazione, analisi di Costi, notifiche | Pubblicato solo se il commit riesce; registrato in `outbox` quando il consumatore non può perderlo |

Un evento non produce mai effetti fisici sul magazzino: scarichi e carichi avvengono solo con comandi
sincroni dentro la transazione del documento che li causa.

### 4.4 Database

- Schema `public`: dati operativi, come oggi.
- Schema `simulazione`: scenari e revisioni (§10), separati fisicamente.
- Tutte le nuove tabelle: `tenant_id`, `UNIQUE (tenant_id, id)`, FK composite, `created_at/by`,
  `updated_at/by`, `version` per il lock ottimistico.
- Quantità `NUMERIC(18,6)`, importi `NUMERIC(15,2)`, prezzi e costi unitari `NUMERIC(18,6)`. Mai floating
  point.
- Nessun riferimento polimorfico non verificabile: quando un record si collega a documenti di tipo diverso
  si usano colonne FK distinte con `CHECK` "esattamente una valorizzata" (§6.2).
- Le query SQL native devono filtrare esplicitamente `tenant_id` (il filtro di Hibernate vale solo per
  JPQL); un test controlla le query native (§16.5).

---

## 5. Moduli: confini e responsabilità

### 5.1 Mappa dei moduli

| Modulo | Codice | Proprietario di | Non fa |
|---|---|---|---|
| Nucleo | CORE | Aziende, utenti, ruoli, licenze, numeratori, idempotenza, outbox, audit, configurazioni | Logica di dominio |
| Anagrafiche comuni | ANA | Articoli, unità, conversioni, soggetti, depositi | Giacenze, costi |
| Magazzino e distinta | MAG | Distinte e cicli, movimenti, saldi, impegni, lotti, matricole, valorizzazione di magazzino, inventari | Decidere quando produrre o acquistare |
| Produzione | PRO | Ordini di produzione, consumi effettivi, consuntivi, richieste di produzione | Movimentare direttamente (chiede a MAG) |
| Simulazione | SIM | Scenari, revisioni, operazioni simulate, confronti, conversioni | Scrivere dati operativi (salvo conversione in bozza) |
| Acquisti | ACQ | Listini fornitore, richieste d'acquisto, ordini fornitore, ricevimenti, resi a fornitore | Carico fisico (chiede a MAG), contabilizzazione |
| Vendite | VEN | Listini di vendita, offerte, ordini clienti, DDT, consegne e resi da cliente | Scarico fisico (chiede a MAG), fattura elettronica |
| Pianificazione | PIA | Attività, dipendenze, calendari | Cambiare date dei documenti altrui senza comando |
| Costi | COS | Politiche di costo, tariffe, costi standard, snapshot di costo, calcolo del costo di distinte e documenti, scostamenti | Valorizzazione del magazzino (è di MAG) |
| Fatturazione | FAT | Fatture attive, XML, SDI | Scarico se la riga viene da un DDT |
| Contabilità | CON | Piano dei conti, registrazioni, IVA, prima nota, fatture d'acquisto contabili | Quantità |
| Stampe | STA | Impaginazione PDF | Dati: li riceve dai moduli |

### 5.2 Magazzino e distinta (MAG)

- **Distinta**: CRUD in bozza, rilascio (validazione completa, congelamento), obsolescenza, nuova revisione
  da copia, alternative, kit, "dove usato", stampa.
- **Registro**: unico punto di scrittura delle quantità. Riceve comandi `RegistraMovimenti` e
  `StornaMovimenti`, aggiorna `saldo_magazzino` nella stessa transazione, valorizza con il metodo
  configurato per l'azienda (costo medio ponderato di default, §9.7) e pubblica `MovimentiConfermati`.
  I carichi di produzione arrivano già valorizzati da PRO; MAG non chiama Costi.
- **Impegni**: `Impegna`, `Rilascia`, `Consuma` (alla consegna o alla conferma della produzione).
- **Disponibilità**: query `Disponibilita(articolo, deposito, lotto?, data?)` → fisico, impegnato,
  bloccato, disponibile, in arrivo (da ACQ e PRO, separato).
- **Produzione base** (senza licenza PRO): "produzione rapida" = ordine di produzione creato e confermato in
  un solo comando, come oggi.
- **Inventario**: rettifiche come movimenti, mai modifiche dei saldi.

### 5.3 Produzione (PRO)

- `CreaBozza(distintaVersione, quantità, deposito, fonte)` → snapshot delle righe previste dal motore.
- Modifica righe effettive (alternative autorizzate, lotti, scarti, quantità) con motivo obbligatorio per
  le variazioni.
- `Impegna` (facoltativo), `Conferma` (atomica: scarichi + carico + consuntivo), `Storna`.
- **Richiesta di produzione**: creata da Vendite, Simulazione, Pianificazione o a mano; si chiude quando gli
  ordini collegati coprono la quantità.
- Senza licenza PRO restano la produzione rapida di MAG e la consultazione.

### 5.4 Simulazione (SIM)

Scenari e revisioni immutabili in schema separato; calcoli con gli stessi motori; dati reali solo in
lettura; conversione esplicita in bozza di produzione, richiesta d'acquisto od offerta. Dettaglio in §10.

### 5.5 Acquisti (ACQ)

- **Listino fornitore**: articolo, fornitore, prezzo, valuta, unità d'acquisto con conversione, confezione,
  minimo d'ordine, tempo di consegna, validità.
- **Richiesta d'acquisto**: da fabbisogno (produzione, scenario, sottoscorta) o manuale; aggrega per
  articolo e unità; approvazione.
- **Ordine fornitore**: stati, righe con quantità ordinata/ricevuta, data prevista, collegamento alla
  richiesta (una richiesta non genera due ordini per la stessa quantità).
- **Ricevimento** (DDT del fornitore): parziale/totale, lotti, conversioni; alla conferma chiede a MAG il
  carico **una sola volta** per riga di ricevimento (chiave = id riga).
- **Reso a fornitore**: scarico collegato al carico originale.
- **Collegamento contabile**: la fattura d'acquisto (CON, e in futuro l'import XML) si abbina ai
  ricevimenti per confrontare prezzi e quantità, ma non movimenta.

### 5.6 Vendite (VEN)

Quanto esiste oggi (offerta, ordine, DDT, fattura differita/immediata) più:

- **Listini di vendita e sconti** (ROADMAP 2.3) come fonte del prezzo proposto.
- **Costo e margine** sulle righe di offerta e ordine: snapshot di Costi, visibile solo con il permesso
  `COSTI_VEDI`.
- **Impegni espliciti** alla conferma dell'ordine (politica dell'azienda), rilasciati a consegna,
  annullamento o chiusura a saldo.
- **Kit**: la riga di un articolo kit scarica i componenti alla consegna (§9.3.4).
- **Richiesta di produzione** dall'ordine per il fabbisogno non coperto.
- **Reso da cliente**: DDT di reso con causale dedicata, che carica a magazzino collegandosi alla consegna
  originale.

### 5.7 Pianificazione (PIA)

Attività (manuali o collegate a richieste di produzione, ordini di produzione, consegne e arrivi), date,
priorità, responsabile, stato, dipendenze; Gantt e calendario; controllo di cicli, ritardi e
sovrapposizioni. Una modifica di data che tocca un documento altrui diventa una **proposta** che il
proprietario applica con un proprio comando autorizzato.

### 5.8 Costi (COS)

Politica di costo dell'azienda, tariffe datate (manodopera, lavorazioni, indiretti), costi standard
congelati per periodo, snapshot di costo per i documenti, consuntivi e scostamenti. Espone a tutti la query
`CostoRiferimento(articolo, data, politica)` e il servizio di calcolo (motore puro + sorgente dati). Il
**calcolo base** (COS-02) resta disponibile senza licenza COS, come richiesto dal Master Plan.

### 5.9 Dipendenze ammesse

```mermaid
flowchart LR
  CORE((CORE)) 
  ANA[ANA] --> CORE
  MAG[MAG] --> ANA
  COS[COS] --> MAG
  PRO[PRO] --> MAG
  PRO --> COS
  ACQ[ACQ] --> MAG
  ACQ --> COS
  VEN[VEN] --> MAG
  VEN --> COS
  VEN -. richiesta .-> PRO
  SIM[SIM] -. sola lettura .-> MAG
  SIM -. sola lettura .-> COS
  SIM -. conversione .-> PRO
  SIM -. conversione .-> ACQ
  SIM -. conversione .-> VEN
  PIA[PIA] -. query/eventi .-> PRO
  PIA -. query/eventi .-> ACQ
  PIA -. query/eventi .-> VEN
  VEN --> FAT[FAT]
  FAT --> MAG
  CON[CON] -. eventi .-> FAT
  CON -. eventi .-> ACQ
```

### 5.10 Matrice delle dipendenze (TO-BE)

Righe: modulo che dipende; colonne: modulo usato. **Q** query (sola lettura), **C** comando sincrono nella
stessa transazione, **E** consuma eventi, **I** implementa un'interfaccia dichiarata dal modulo usato
(collegamento all'indietro), **·** nessuna dipendenza. CORE e motori sono usati da tutti e non compaiono.

| da \ a | ANA | MAG | PRO | SIM | ACQ | VEN | PIA | COS | FAT | CON |
|---|---|---|---|---|---|---|---|---|---|---|
| **ANA** | — | · | · | · | · | · | · | · | · | · |
| **MAG** | Q | — | · | · | · | · | · | · | · | · |
| **PRO** | Q | Q C | — | · | Q | · | · | Q C | · | · |
| **SIM** | Q | Q | C | — | C | C | · | Q | · | · |
| **ACQ** | Q | Q C | · | · | — | · | · | Q | · | · |
| **VEN** | Q | Q C | C | · | · | — | · | Q C | C I | · |
| **PIA** | Q | Q E | Q E | · | Q E | Q E | — | · | · | · |
| **COS** | Q | Q E | Q E | · | Q E | Q E | · | — | · | · |
| **FAT** | Q | C | · | · | · | · | · | · | — | C |
| **CON** | Q | · | · | · | E | · | · | · | E | — |

Note:

- MAG non dipende da nessun modulo operativo: è il fondo della catena e funziona da solo (TR-07).
- PRO → ACQ (Q) serve solo a mostrare gli arrivi previsti; la richiesta d'acquisto la crea l'utente o la
  Simulazione con un comando di ACQ.
- VEN → FAT (C, I) riproduce il modello attuale [V]: Vendite crea le fatture da DDT e ordini, Fatturazione
  avvisa Vendite tramite `CollegamentiFattura`, implementata in Vendite.
- La matrice attuale [V], ricavata dagli `import`, è nell'[analisi AS-IS](01-analisi-as-is.md#7-modularità-e-dipendenze).

Nessun ciclo tra moduli. Costi legge da Magazzino (costo medio, consumi), Magazzino non dipende da Costi:
le schermate della distinta mostrano i costi chiamando le API di Costi (oggi `/api/distinte-base/{id}/costi`,
che manterrà il percorso ma passerà a un controller del modulo COS). Vendite usa Fatturazione per generare le
fatture da DDT e ordini; Fatturazione notifica Vendite tramite `CollegamentiFattura`. Quando un modulo "a monte" deve reagire a uno "a valle" si usa il modello già
presente in SGA: il modulo a monte dichiara un'interfaccia (`CollegamentiFattura`), il modulo a valle la
implementa (`CollegamentiVendite`). Se il modulo a valle non è attivo, l'implementazione predefinita non fa
nulla.

---

## 6. Modello dati

### 6.1 Proprietà dei dati

Ogni tabella ha un solo modulo che la scrive. Le altre la leggono tramite `api` (o con `@ManyToOne` in
sola lettura per lo shared kernel).

| Modulo | Tabelle (esistenti in *corsivo*) |
|---|---|
| CORE | *tenant*, *utente*, *utente_azienda*, *sessione*, *registro_attivita*, *numeratore*, `azienda_modulo`, `idempotenza`, `outbox_evento`, `evento_elaborato`, `storico_modifica`, `impostazione` |
| ANA | *articolo*, *soggetto*, *processo* (diventa centro di lavoro), `unita_misura`, `unita_conversione`, `articolo_conversione`, `articolo_fornitore` |
| MAG | *deposito*, *distinta_base*, *distinta_base_riga*, *distinta_base_fase*, `distinta_base_alternativa`, `documento_magazzino`, `movimento_magazzino` (ristrutturata), `saldo_magazzino`, `impegno`, `lotto`, `matricola`, `valore_articolo`, `inventario` |
| PRO | `ordine_produzione`, `ordine_produzione_riga`, `ordine_produzione_fase`, `richiesta_produzione`, `produzione_consuntivo` |
| SIM | schema `simulazione`: `scenario`, `scenario_revisione`, `scenario_variazione`, `scenario_operazione`, `scenario_dipendenza`, `scenario_risultato`, `scenario_conversione` |
| ACQ | `listino_fornitore`, `richiesta_acquisto`, `richiesta_acquisto_riga`, `ordine_fornitore`, `ordine_fornitore_riga`, `ricevimento`, `ricevimento_riga` |
| VEN | *offerta*, *offerta_riga*, *ordine_cliente*, *ordine_cliente_riga*, *ddt*, *ddt_riga*, `listino_vendita`, `listino_vendita_prezzo`, `condizione_sconto` |
| PIA | `attivita`, `attivita_dipendenza`, `calendario`, `calendario_eccezione`, `proposta_data` |
| COS | `politica_costo`, `tariffa`, `costo_standard`, `snapshot_costo`, `snapshot_costo_voce`, `scostamento` |
| FAT | *fattura*, *fattura_riga* |
| CON | *conto*, *registrazione*, *registrazione_riga*, *registrazione_iva* |

### 6.2 Convenzioni

- **Chiavi**: `id BIGINT IDENTITY`, `UNIQUE (tenant_id, id)`, FK composite `(tenant_id, x_id)` → nessun
  riferimento tra aziende diverse, garantito dal database (convenzione già in uso).
- **Codici**: univoci per azienda (`UNIQUE (tenant_id, codice)`); i collegamenti usano sempre l'id, mai il
  codice.
- **Stati**: `VARCHAR` con `CHECK` sull'elenco; le transizioni sono controllate dal servizio (§9.10).
- **Documenti confermati**: non si cancellano. Un trigger `BEFORE DELETE` rifiuta la cancellazione se lo
  stato non è bozza (ultima difesa oltre al servizio).
- **Riferimento alla fonte** (`fonte_tipo`, `fonte_id`, `fonte_riga_id`): usato dal registro di magazzino,
  da impegni, richieste e attività per puntare a documenti di moduli diversi senza che lo schema di MAG
  dipenda da tutte le tabelle degli altri moduli. Integrità verificabile in tre modi:
  1. `fonte_tipo` ha un `CHECK` sull'elenco dei tipi; `UNIQUE (tenant_id, fonte_tipo, fonte_riga_id, operazione)`
     dove serve unicità;
  2. il record si crea solo con un comando chiamato dal proprietario della fonte nella stessa transazione;
  3. i documenti fonte confermati non si cancellano (trigger), e una query di riconciliazione per ogni
     `fonte_tipo` trova i riferimenti orfani (eseguita nei test di integrazione e come controllo notturno).
  Le colonne esistenti `movimento_magazzino.fattura_id` e `ddt_id` confluiscono in questo schema.
- **Snapshot**: le righe dei documenti conservano unità, fattore di conversione, quantità in unità base,
  versione di distinta e costo applicati al momento della conferma.
- **Validità temporale**: listini, tariffe, conversioni con storico e distinte hanno `valido_dal`,
  `valido_al` (estremi inclusi) e un vincolo di esclusione PostgreSQL (`EXCLUDE USING gist`) che impedisce
  periodi sovrapposti per la stessa chiave.

### 6.3 Nucleo e anagrafiche

```mermaid
erDiagram
  TENANT ||--o{ AZIENDA_MODULO : "licenze"
  TENANT ||--o{ UTENTE_AZIENDA : ""
  UTENTE ||--o{ UTENTE_AZIENDA : "ruoli"
  TENANT ||--o{ ARTICOLO : ""
  UNITA_MISURA ||--o{ ARTICOLO : "unita_base"
  ARTICOLO ||--o{ ARTICOLO_CONVERSIONE : ""
  UNITA_MISURA ||--o{ ARTICOLO_CONVERSIONE : ""
  UNITA_MISURA ||--o{ UNITA_CONVERSIONE : "da/a"
  ARTICOLO ||--o{ ARTICOLO_FORNITORE : ""
  SOGGETTO ||--o{ ARTICOLO_FORNITORE : "fornitore"
  AZIENDA_MODULO {
    varchar tenant_id PK
    varchar modulo PK
    boolean attivo
    date attivo_dal
    date scadenza
    varchar piano
  }
  UTENTE_AZIENDA {
    bigint utente_id PK
    varchar tenant_id PK
    varchar ruolo PK "più ruoli per utente [DA DECIDERE D13]"
  }
  ARTICOLO {
    bigint id PK
    varchar codice UK
    varchar natura "BENE | SERVIZIO | MANODOPERA | LAVORAZIONE"
    varchar ruolo "ACQUISTATO | PRODOTTO | KIT | FANTASMA"
    boolean gestione_scorta
    varchar tracciabilita "NESSUNA | LOTTO | MATRICOLA"
    bigint unita_base_id FK
    varchar approvvigionamento "ACQUISTO | PRODUZIONE | ENTRAMBI"
    numeric scorta_minima
    numeric scorta_sicurezza "MRP"
    int lead_time_giorni "MRP"
    numeric lotto_minimo "MRP"
    numeric lotto_multiplo "MRP"
  }
  UNITA_MISURA {
    bigint id PK
    varchar codice UK
    varchar dimensione "PEZZI | MASSA | LUNGHEZZA | AREA | VOLUME | TEMPO"
    int decimali
  }
  UNITA_CONVERSIONE {
    bigint da_id FK
    bigint a_id FK
    numeric fattore "stessa dimensione, es. kg->g = 1000"
  }
  ARTICOLO_CONVERSIONE {
    bigint articolo_id FK
    bigint unita_id FK
    numeric fattore "unita base per 1 unita"
    varchar uso "ACQUISTO | VENDITA | PRELIEVO | ALTRO"
    date valido_dal
    date valido_al
  }
  ARTICOLO_FORNITORE {
    bigint articolo_id FK
    bigint fornitore_id FK
    varchar codice_fornitore
    boolean preferito
  }
```

Vincoli principali:

- `articolo`: `CHECK (natura = 'BENE' OR NOT gestione_scorta)` (servizi, manodopera e lavorazioni non
  vanno a scorta); `CHECK (ruolo <> 'KIT' OR NOT gestione_scorta)` (il kit è virtuale, MAG-07);
  `CHECK (tracciabilita = 'NESSUNA' OR gestione_scorta)`.
- `articolo_conversione`: `fattore > 0`; `UNIQUE (tenant_id, articolo_id, unita_id, valido_dal)`;
  nessuna sovrapposizione di validità; unità diversa dall'unità base.
- `unita_misura.decimali` tra 0 e 6; per `PEZZI` normalmente 0.
- Migrazione dei dati esistenti: `tipo` → (`natura`, `ruolo`, `gestione_scorta`) secondo la tabella del
  §18.3; `unita_misura` (testo) → `unita_base_id` creando le unità mancanti; il campo testo resta in sola
  lettura fino alla fase di pulizia.

### 6.4 Distinta base

```mermaid
erDiagram
  ARTICOLO ||--o{ DISTINTA_BASE : "versioni"
  DISTINTA_BASE ||--|{ DISTINTA_BASE_RIGA : ""
  DISTINTA_BASE ||--o{ DISTINTA_BASE_FASE : "ciclo"
  DISTINTA_BASE_RIGA }o--|| ARTICOLO : "componente"
  DISTINTA_BASE_RIGA ||--o{ DISTINTA_BASE_ALTERNATIVA : ""
  DISTINTA_BASE_ALTERNATIVA }o--|| ARTICOLO : "sostituto"
  DISTINTA_BASE_FASE }o--|| PROCESSO : "centro di lavoro"
  DISTINTA_BASE {
    bigint id PK
    bigint articolo_id FK
    int versione
    varchar tipo "PRODUZIONE | KIT"
    varchar stato "BOZZA | RILASCIATA | OBSOLETA"
    date valido_dal
    date valido_al
    numeric quantita_base "B: le righe valgono per B unita"
    bigint unita_id FK
    numeric lotto_standard "lotto di riferimento per il costo"
    bigint deposito_id FK "facoltativo: distinta per sito"
    timestamptz rilasciata_il
    varchar rilasciata_da
  }
  DISTINTA_BASE_RIGA {
    bigint id PK
    int posizione
    varchar tipo "MATERIALE | NOTA | COSTO"
    bigint componente_id FK
    numeric quantita
    bigint unita_id FK
    varchar base_consumo "PROPORZIONALE | PER_LOTTO"
    numeric scarto_percentuale "maggiorazione"
    varchar arrotondamento "NESSUNO | ECCESSO_UNITA | MULTIPLO"
    bigint fase_id FK "fase che consuma, facoltativo"
    varchar note
  }
  DISTINTA_BASE_ALTERNATIVA {
    bigint id PK
    bigint riga_id FK
    bigint sostituto_id FK
    numeric rapporto "quantita sostituto per 1 originale"
    int priorita
    date valido_dal
    date valido_al
  }
  DISTINTA_BASE_FASE {
    bigint id PK
    int posizione
    bigint processo_id FK
    numeric tempo_attrezzaggio "minuti per lotto"
    numeric tempo_ciclo "minuti per pezzo"
    int precede_fase "per percorsi paralleli, facoltativo"
  }
```

Vincoli e regole:

- **Una sola versione applicabile** per (articolo, tipo, deposito, data): vincolo di esclusione su
  `daterange(valido_dal, valido_al, '[]')` per le versioni `RILASCIATA`. Sostituisce l'indice
  `uq_distinta_attiva`.
- **Immutabilità**: righe, fasi e alternative di una versione `RILASCIATA` o `OBSOLETA` non si modificano
  (servizio + trigger). Si crea una nuova versione per copia.
- **Rilascio**: valida cicli diretti e indiretti, esistenza di una distinta rilasciata per ogni
  semilavorato `PRODOTTO` senza scorta, unità convertibili, quantità positive per le righe `MATERIALE`.
- **Riga `NOTA`**: senza componente né quantità; **riga `COSTO`**: componente di natura non `BENE`
  (manodopera, lavorazione esterna a corpo) senza consumo di magazzino.
- **Kit**: `tipo = KIT` solo per articoli con `ruolo = KIT`; nessuna fase; le righe sono `MATERIALE`.
- **Fantasma**: un componente con `ruolo = FANTASMA` ha una distinta ma non va a scorta; il motore lo
  esplode sempre (§9.3).
- Migrazione: versioni `attiva` → `RILASCIATA` con `valido_dal` = data di creazione; le altre → `BOZZA`
  se mai usate in produzione, altrimenti `OBSOLETA` **[DA DECIDERE D04]**; `quantita_base = 1`.

### 6.5 Magazzino

```mermaid
erDiagram
  DOCUMENTO_MAGAZZINO ||--|{ MOVIMENTO_MAGAZZINO : "righe"
  MOVIMENTO_MAGAZZINO }o--|| ARTICOLO : ""
  MOVIMENTO_MAGAZZINO }o--|| DEPOSITO : ""
  MOVIMENTO_MAGAZZINO }o--o| LOTTO : ""
  MOVIMENTO_MAGAZZINO }o--o| MATRICOLA : ""
  MOVIMENTO_MAGAZZINO |o--o{ MOVIMENTO_MAGAZZINO : "storno_di"
  SALDO_MAGAZZINO }o--|| ARTICOLO : ""
  SALDO_MAGAZZINO }o--|| DEPOSITO : ""
  IMPEGNO }o--|| ARTICOLO : ""
  IMPEGNO }o--|| DEPOSITO : ""
  LOTTO }o--|| ARTICOLO : ""
  MATRICOLA }o--|| ARTICOLO : ""
  VALORE_ARTICOLO }o--|| ARTICOLO : ""
  DOCUMENTO_MAGAZZINO {
    bigint id PK
    varchar tipo "CARICO | SCARICO | TRASFERIMENTO | PRODUZIONE | RETTIFICA | STORNO"
    date data
    varchar stato "CONFERMATO"
    varchar fonte_tipo "DDT | FATTURA | ORDINE_PRODUZIONE | RICEVIMENTO | INVENTARIO | MANUALE"
    bigint fonte_id
    varchar chiave_idempotenza UK
    bigint stornato_da_id FK
    varchar motivo
  }
  MOVIMENTO_MAGAZZINO {
    bigint id PK
    bigint documento_id FK
    bigint articolo_id FK
    bigint deposito_id FK
    varchar verso "CARICO | SCARICO"
    varchar causale
    numeric quantita_base
    bigint unita_id FK "unita del documento"
    numeric quantita_documento
    numeric fattore_applicato
    bigint lotto_id FK
    bigint matricola_id FK
    numeric costo_unitario "valore applicato"
    numeric costo_medio_dopo
    bigint fonte_riga_id
    bigint storno_di_id FK
    numeric quantita_stornata
  }
  SALDO_MAGAZZINO {
    bigint articolo_id PK
    bigint deposito_id PK
    bigint lotto_id PK "0 = senza lotto"
    numeric fisico
    numeric impegnato
    numeric bloccato
    int version
  }
  IMPEGNO {
    bigint id PK
    bigint articolo_id FK
    bigint deposito_id FK
    bigint lotto_id FK
    numeric quantita
    numeric consumata
    varchar stato "ATTIVO | CONSUMATO | RILASCIATO"
    varchar fonte_tipo "ORDINE_CLIENTE | ORDINE_PRODUZIONE"
    bigint fonte_riga_id
    date scadenza
  }
  LOTTO {
    bigint id PK
    bigint articolo_id FK
    varchar numero UK
    date data_produzione
    date scadenza
    varchar stato "DISPONIBILE | QUARANTENA | BLOCCATO"
  }
  MATRICOLA {
    bigint id PK
    bigint articolo_id FK
    varchar numero UK
    bigint deposito_id FK "posizione attuale"
    varchar stato "IN_GIACENZA | USCITA | SCARTATA"
  }
  VALORE_ARTICOLO {
    bigint articolo_id PK
    numeric quantita
    numeric costo_medio
    int version
  }
```

Regole e vincoli:

- **Fonte di verità**: i movimenti. `saldo_magazzino` e `valore_articolo` sono derivati, aggiornati **nella
  stessa transazione** e verificabili in ogni momento ricalcolandoli dai movimenti (test T27 e
  controllo notturno). Servono per due motivi: bloccare la riga con `SELECT … FOR UPDATE` (concorrenza,
  T11) e leggere le disponibilità senza sommare milioni di righe.
- **Immutabilità**: `movimento_magazzino` e `documento_magazzino` non hanno `UPDATE` né `DELETE`
  applicativi (trigger). Gli errori si correggono con un documento `STORNO` che punta alle righe originali
  (`storno_di_id`) e con `quantita_stornata` che non supera la quantità originale.
- **Idempotenza**: `UNIQUE (tenant_id, chiave_idempotenza)` sul documento; la chiave di un documento
  generato da un altro modulo è deterministica, es. `DDT:123:EMISSIONE:2` (id, operazione, numero di
  emissione).
- **Saldo**: `CHECK (impegnato >= 0 AND bloccato >= 0)`; `fisico >= 0` imposto dal servizio salvo
  impostazione `consenti_giacenza_negativa` (esistente).
- **Impegno**: `consumata <= quantita`; somma degli impegni attivi per saldo = `saldo.impegnato`.
- **Lotti**: obbligatori sui movimenti degli articoli `tracciabilita = LOTTO`; `UNIQUE (tenant_id, articolo_id, numero)`.
- **Matricole**: quantità 1 per riga; `UNIQUE (tenant_id, articolo_id, numero)`; una matricola
  `IN_GIACENZA` non può ricaricarsi senza uscita precedente.
- Migrazione: ogni movimento esistente diventa un documento con una riga; `ddt_id`/`fattura_id` →
  `fonte_tipo/fonte_id`; `saldo_magazzino` e `valore_articolo` costruiti dai movimenti storici (costo medio
  ricostruito in ordine di data, §9.7) **[DA DECIDERE D08: ricostruzione o costo di partenza = prezzo d'acquisto]**.

### 6.6 Produzione

```mermaid
erDiagram
  RICHIESTA_PRODUZIONE ||--o{ ORDINE_PRODUZIONE : "coperta da"
  ORDINE_PRODUZIONE ||--|{ ORDINE_PRODUZIONE_RIGA : "materiali"
  ORDINE_PRODUZIONE ||--o{ ORDINE_PRODUZIONE_FASE : "lavorazioni"
  ORDINE_PRODUZIONE ||--o| PRODUZIONE_CONSUNTIVO : ""
  ORDINE_PRODUZIONE }o--|| DISTINTA_BASE : "versione usata"
  ORDINE_PRODUZIONE |o--o| ORDINE_PRODUZIONE : "storno_di"
  RICHIESTA_PRODUZIONE {
    bigint id PK
    bigint articolo_id FK
    numeric quantita
    date data_richiesta
    varchar stato "APERTA | IN_CORSO | COPERTA | ANNULLATA"
    varchar fonte_tipo "ORDINE_CLIENTE | SCENARIO | PIANIFICAZIONE | MANUALE"
    bigint fonte_riga_id
  }
  ORDINE_PRODUZIONE {
    bigint id PK
    int anno
    int numero
    bigint articolo_id FK
    bigint distinta_id FK
    numeric quantita_prevista
    numeric quantita_prodotta
    numeric numero_lotti
    bigint deposito_id FK
    varchar stato "BOZZA | CONFERMATO | STORNATO | ANNULLATO"
    bigint richiesta_id FK
    bigint documento_magazzino_id
    bigint snapshot_costo_id
    varchar chiave_idempotenza UK
    date data
  }
  ORDINE_PRODUZIONE_RIGA {
    bigint id PK
    bigint distinta_riga_id "riga di origine"
    bigint articolo_id FK
    numeric quantita_prevista
    numeric quantita_effettiva
    bigint alternativa_di_id "riga sostituita"
    bigint lotto_id
    numeric scarto_effettivo
    varchar motivo_variazione
  }
  ORDINE_PRODUZIONE_FASE {
    bigint id PK
    bigint processo_id FK
    numeric minuti_previsti
    numeric minuti_effettivi
    numeric costo_effettivo "lavorazioni esterne"
  }
  PRODUZIONE_CONSUNTIVO {
    bigint ordine_id PK
    numeric costo_materiali
    numeric costo_lavorazioni
    numeric costo_setup
    numeric costo_indiretti
    numeric costo_totale
    numeric costo_unitario
    boolean incompleto
  }
```

- `UNIQUE (tenant_id, anno, numero)`; numerazione con `NumeratoreService` (`ORDINE_PRODUZIONE`).
- Le righe sono lo **snapshot** della distinta al momento della bozza: lo storno usa queste righe e i
  movimenti originali, mai la distinta corrente (T12).
- `motivo_variazione` obbligatorio se `quantita_effettiva ≠ quantita_prevista` oltre la tolleranza o se
  c'è un'alternativa.
- Uno storno è un nuovo ordine `STORNATO` collegato (`storno_di`) con il documento di magazzino di storno.

### 6.7 Acquisti

```mermaid
erDiagram
  SOGGETTO ||--o{ LISTINO_FORNITORE : "fornitore"
  ARTICOLO ||--o{ LISTINO_FORNITORE : ""
  RICHIESTA_ACQUISTO ||--|{ RICHIESTA_ACQUISTO_RIGA : ""
  RICHIESTA_ACQUISTO_RIGA }o--o| ORDINE_FORNITORE_RIGA : "evasa da"
  ORDINE_FORNITORE ||--|{ ORDINE_FORNITORE_RIGA : ""
  ORDINE_FORNITORE_RIGA ||--o{ RICEVIMENTO_RIGA : "ricevuta con"
  RICEVIMENTO ||--|{ RICEVIMENTO_RIGA : ""
  RICEVIMENTO_RIGA |o--o{ RICEVIMENTO_RIGA : "reso_di"
  LISTINO_FORNITORE {
    bigint id PK
    bigint fornitore_id FK
    bigint articolo_id FK
    bigint unita_id FK
    numeric prezzo
    varchar valuta
    numeric confezione
    numeric minimo_ordine
    int lead_time_giorni
    date valido_dal
    date valido_al
  }
  RICHIESTA_ACQUISTO_RIGA {
    bigint id PK
    bigint articolo_id FK
    numeric quantita_base
    date data_necessaria
    varchar stato "APERTA | APPROVATA | ORDINATA | ANNULLATA"
    varchar fonte_tipo "ORDINE_PRODUZIONE | RICHIESTA_PRODUZIONE | SCENARIO | SOTTOSCORTA | MANUALE"
    bigint fonte_riga_id
  }
  ORDINE_FORNITORE {
    bigint id PK
    int anno
    int numero
    bigint fornitore_id FK
    varchar stato "BOZZA | CONFERMATO | PARZIALE | EVASO | ANNULLATO"
    date data_consegna_prevista
  }
  ORDINE_FORNITORE_RIGA {
    bigint id PK
    bigint articolo_id FK
    bigint unita_id FK
    numeric quantita
    numeric fattore_applicato
    numeric quantita_ricevuta_base "derivata dai ricevimenti"
    numeric prezzo_unitario
    date data_prevista
    boolean chiusa
  }
  RICEVIMENTO {
    bigint id PK
    bigint fornitore_id FK
    varchar numero_ddt_fornitore
    date data
    varchar stato "BOZZA | CONFERMATO | STORNATO"
    bigint documento_magazzino_id
  }
  RICEVIMENTO_RIGA {
    bigint id PK
    bigint ordine_riga_id FK
    bigint articolo_id FK
    numeric quantita
    numeric fattore_applicato
    numeric quantita_base
    varchar lotto
    numeric prezzo_effettivo
  }
```

- `quantita_ricevuta_base` è ricalcolata dalle righe di ricevimento confermate (stesso schema di
  `quantita_evasa` delle vendite): non si aggiorna a mano.
- Un ricevimento di un fornitore diverso da quello dell'ordine è rifiutato.
- `UNIQUE (tenant_id, fornitore_id, numero_ddt_fornitore, data)` evita la doppia registrazione dello stesso
  DDT del fornitore.

### 6.8 Vendite (estensioni)

Tabelle esistenti invariate nella struttura, con queste aggiunte:

| Tabella | Nuove colonne | Scopo |
|---|---|---|
| `offerta_riga`, `ordine_cliente_riga` | `unita_id`, `fattore_applicato`, `quantita_base`, `snapshot_costo_id`, `costo_unitario_rif`, `listino_id` | Conversioni, costo e margine congelati, origine del prezzo |
| `ordine_cliente_riga` | `deposito_id`, `impegno_id` (derivabile), `richiesta_produzione_id` | Impegno e richiesta di produzione |
| `ddt_riga` | `unita_id`, `fattore_applicato`, `quantita_base`, `lotto`, `distinta_kit_id`, `reso_di_riga_id` | Lotti, kit congelato, resi da cliente |
| `ddt` | causale `RESO_DA_CLIENTE` | Carico a magazzino del reso |
| nuova `listino_vendita`, `listino_vendita_prezzo`, `condizione_sconto` | Validità, scaglioni di quantità, sconti a cascata per cliente/articolo/gruppo | ROADMAP 2.3 |

### 6.9 Pianificazione

```mermaid
erDiagram
  ATTIVITA ||--o{ ATTIVITA_DIPENDENZA : "predecessore"
  ATTIVITA ||--o{ ATTIVITA_DIPENDENZA : "successore"
  ATTIVITA ||--o{ PROPOSTA_DATA : ""
  CALENDARIO ||--o{ CALENDARIO_ECCEZIONE : ""
  ATTIVITA {
    bigint id PK
    varchar tipo "PRODUZIONE | CONSEGNA | ARRIVO | MANUALE"
    varchar titolo
    timestamptz inizio
    timestamptz fine
    int priorita
    bigint responsabile_id FK
    varchar risorsa "testo o processo_id"
    varchar stato "DA_FARE | IN_CORSO | COMPLETATA | ANNULLATA"
    varchar fonte_tipo
    bigint fonte_id
  }
  ATTIVITA_DIPENDENZA {
    bigint predecessore_id PK
    bigint successore_id PK
    varchar tipo "FINE_INIZIO"
    int ritardo_minuti
  }
  PROPOSTA_DATA {
    bigint id PK
    bigint attivita_id FK
    varchar campo "es. data_consegna"
    date valore_proposto
    varchar stato "PROPOSTA | APPLICATA | RIFIUTATA"
  }
```

- `CHECK (inizio <= fine)`; `CHECK (predecessore_id <> successore_id)`; cicli rifiutati dal servizio (T24).
- Le attività collegate a documenti leggono date e stato dal documento tramite query e li aggiornano con gli
  eventi; non duplicano il documento.

### 6.10 Costi

```mermaid
erDiagram
  POLITICA_COSTO ||--o{ TARIFFA : ""
  SNAPSHOT_COSTO ||--|{ SNAPSHOT_COSTO_VOCE : ""
  ARTICOLO ||--o{ COSTO_STANDARD : ""
  POLITICA_COSTO {
    bigint id PK
    varchar fonte_materiali "MEDIO | STANDARD | ULTIMO_ACQUISTO | LISTINO"
    varchar ordine_fallback "es. STANDARD,MEDIO,ULTIMO_ACQUISTO,LISTINO"
    boolean capitalizza_manodopera
    boolean capitalizza_setup
    boolean capitalizza_indiretti
    numeric percentuale_indiretti
    date valido_dal
  }
  TARIFFA {
    bigint id PK
    varchar categoria "MANODOPERA | LAVORAZIONE | MACCHINA | INDIRETTO"
    bigint processo_id FK
    numeric valore
    varchar unita "ORA | PEZZO | LOTTO"
    date valido_dal
    date valido_al
  }
  COSTO_STANDARD {
    bigint articolo_id PK
    date valido_dal PK
    numeric costo
    bigint snapshot_id FK
  }
  SNAPSHOT_COSTO {
    bigint id PK
    varchar oggetto_tipo "DISTINTA | OFFERTA_RIGA | ORDINE_RIGA | PRODUZIONE | SCENARIO"
    bigint oggetto_id
    date data_riferimento
    bigint politica_id FK
    numeric quantita
    numeric totale
    numeric unitario
    boolean incompleto
    varchar hash_input
  }
  SNAPSHOT_COSTO_VOCE {
    bigint id PK
    varchar categoria "MATERIALE | MANODOPERA | LAVORAZIONE | SETUP | INDIRETTO"
    bigint articolo_id
    bigint processo_id
    numeric quantita
    numeric costo_unitario
    numeric importo
    varchar fonte "MEDIO | STANDARD | ULTIMO_ACQUISTO | LISTINO | TARIFFA | MANUALE | MANCANTE"
    date data_fonte
  }
```

- Gli snapshot sono immutabili e possono essere referenziati da più documenti.
- `processo.costo_orario` e `costo_pezzo` diventano la prima `tariffa` con `valido_dal` = data di
  migrazione; i campi restano in sola lettura finché il frontend non usa le tariffe.
- `articolo.prezzo_acquisto` resta come "ultimo prezzo d'acquisto" informativo, aggiornato dai ricevimenti;
  la produzione non lo scrive più.

### 6.11 Simulazione

Vedi §10.2 (schema `simulazione`).

---

## 7. Servizi condivisi

### 7.1 Motori di calcolo puri (`it.sga.motori`)

Classi Java senza Spring, JPA né I/O. Ricevono dati già caricati (record immutabili) e restituiscono
risultati con avvisi. Sono l'unica implementazione delle regole RB-01…RB-07 e si usano identici per i dati
reali e per gli scenari di simulazione.

| Motore | Responsabilità | Input → output |
|---|---|---|
| `Unita` | Conversioni, arrotondamenti, precisione | quantità, unità, articolo, fattori → quantità base + fattore applicato |
| `Esplosione` | Esplosione strutturale, operativa e kit; cicli; alternative; fantasmi | versione distinta, Q, lotti, contesto disponibilità → albero, aggregati, allocazioni, richieste, avvisi |
| `Fabbisogni` | Netting puntuale e producibilità | fabbisogni, disponibilità → mancanti, quantità producibile |
| `Costi` | Costo teorico, effettivo, unitario, margine, scostamenti | albero/consumi, fonti di costo, tariffe, politica → totale, dettaglio per voce e fonte, flag incompleto |
| `Valorizzazione` | Costo medio ponderato, valore dello scarico, storni | stato valore articolo, movimento → nuovo stato, costo applicato |
| `Grafi` | Cicli, ordinamento topologico, percorso critico | nodi, archi, durate → ordine, durata minima, percorso critico, cicli |
| `Tempi` | Durata delle fasi e dei processi simulati | fasi, Q, lotti → minuti per fase, totale, sequenza |

Le **sorgenti di dati** (interfacce `SorgenteDistinte`, `SorgenteDisponibilita`, `SorgenteCosti`) sono
implementate due volte: una legge i dati reali tramite le `api` dei moduli, l'altra legge lo snapshot di
uno scenario (§10). Così la Simulazione non ha bisogno di una seconda versione delle regole.

### 7.2 Anagrafiche comuni

`ArticoliQuery` (dati, unità base, conversioni valide a una data, natura/ruolo), `SoggettiQuery`,
`DepositiQuery`, `UnitaQuery`. Scritture solo dai servizi di ANA.

### 7.3 Numerazione

`NumeratoreService` esistente, esteso con i contatori `ORDINE_PRODUZIONE`, `ORDINE_FORNITORE`,
`RICEVIMENTO`, `RICHIESTA_ACQUISTO`, `DOCUMENTO_MAGAZZINO`. Blocco sulla riga del contatore (già così),
numerazione solo alla conferma per i documenti fiscali e di trasporto, alla creazione per quelli interni.

### 7.4 Idempotenza

- Header `Idempotency-Key` (UUID generato dal client) obbligatorio sui comandi che producono effetti
  fisici o fiscali: conferme, emissioni, storni, ricevimenti, conversioni. Facoltativo sugli altri.
- Tabella `idempotenza (tenant_id, operazione, chiave, hash_richiesta, stato, codice_risposta, risposta, creato_il)`
  con `UNIQUE (tenant_id, operazione, chiave)`.
- Stessa chiave e stesso contenuto → si restituisce la risposta registrata, senza rieseguire. Stessa
  chiave e contenuto diverso → `409 IDEMPOTENZA_CONFLITTO`. Richiesta ancora in corso → `409 OPERAZIONE_IN_CORSO`.
- Seconda difesa: chiavi deterministiche sui documenti di magazzino (§6.5), quindi anche una chiamata
  interna ripetuta non crea movimenti doppi (T10).
- Pulizia delle chiavi dopo 30 giorni.
- **Passaggio graduale**: sugli endpoint nuovi l'header è obbligatorio da subito; su quelli esistenti
  (`emetti`, `riapri`, `invia`, conversioni da ordini e DDT) è facoltativo finché il frontend non lo invia,
  poi diventa obbligatorio con un rilascio coordinato. Senza chiave l'operazione funziona come oggi.
- **Lato client**: una chiave per azione dell'utente, riusata solo se la stessa richiesta riparte.
  `crypto.randomUUID` esiste solo in contesto sicuro (https o localhost); se il gestionale si apre con
  `http://indirizzo-del-server` serve un ripiego con `crypto.getRandomValues`. Motivo in più per
  pubblicare il frontend in https (M9).

### 7.5 Concorrenza

- **Documenti**: lock ottimistico con `version`. Oggi la colonna `version` c'è sulle tabelle principali [V], ma nessun DTO la
  espone (il campo `versione` della distinta è il numero di versione, non il controllo di concorrenza): negli
  aggiornamenti vince l'ultimo che salva [V]. In M1 tutti i DTO
  modificabili espongono `version` e le `PUT` la richiedono (o l'header `If-Match`); se non corrisponde →
  `409 MODIFICA_CONCORRENTE` (codice già esistente), che il frontend mostra come "Il documento è stato
  modificato da un altro utente: ricarica". Durante il passaggio una `PUT` senza `version` è accettata e
  registrata nel log come avviso.
- **Quantità**: il registro blocca le righe di `saldo_magazzino` coinvolte con `SELECT … FOR UPDATE`
  **ordinate per (articolo_id, deposito_id, lotto_id)**, così due transazioni non si bloccano a vicenda
  (niente deadlock). Controllo di disponibilità e scrittura avvengono sotto lo stesso lock.
- **Righe d'ordine**: lock pessimistico già usato per l'evasione degli ordini clienti, esteso agli ordini
  fornitore.

### 7.6 Eventi e outbox

- Pubblicazione: `ApplicationEventPublisher` dentro la transazione; i consumatori in-process usano
  `@TransactionalEventListener(phase = AFTER_COMMIT)`.
- Per i consumatori che non devono perdere eventi (Pianificazione, Costi, notifiche) l'evento è scritto in
  `outbox_evento` nella stessa transazione; un processo pianificato li consegna e marca come elaborati.
  Ogni consumatore registra `evento_elaborato (consumatore, evento_id)` per scartare i duplicati (T28).
- Formato: `{ id, tipo, versione, tenantId, aggregato, aggregatoId, avvenutoIl, correlazione, dati }`.

Eventi previsti:

| Evento | Prodotto da | Consumato da |
|---|---|---|
| `MovimentiConfermati`, `MovimentiStornati` | MAG | COS (consuntivi), PIA (avanzamento), viste |
| `DistintaRilasciata`, `DistintaObsoleta` | MAG | COS (ricalcolo standard), SIM (avviso scenari) |
| `ProduzioneConfermata`, `ProduzioneStornata` | PRO | PIA, COS, VEN (richieste coperte) |
| `RichiestaProduzioneCreata` | PRO | PIA |
| `OrdineFornitoreConfermato`, `RicevimentoConfermato` | ACQ | PIA (arrivi), COS (prezzi effettivi), CON (abbinamento fatture) |
| `OrdineClienteConfermato`, `ConsegnaConfermata` | VEN | PIA, COS (margini) |
| `FatturaEmessa` | FAT | CON (già sincrono oggi, resta tale) |
| `ScenarioConvertito` | SIM | registro attività |

### 7.7 Audit e storico

`RegistroAttivita` esistente (accessi e operazioni HTTP) + `storico_modifica` per i dati anagrafici e le
politiche (§12). Identificativo di correlazione `X-Correlation-ID` (generato se assente), registrato nel
registro attività, negli eventi e nei log.

### 7.8 Licenze e permessi

`Licenze.attivo(modulo)` e `Permessi.consente(ruolo, permesso)` chiamati dal filtro HTTP e dai servizi
applicativi (§11).

### 7.9 Import centralizzato (MAG-08)

Servizio unico `Importazione` per CSV/Excel: caricamento → anteprima con validazione per riga (stesse regole
dei servizi) → conferma in un'unica transazione → esito con errori per riga. Tipi iniziali: articoli,
conversioni, distinte (con controllo cicli indiretti su tutto il file), giacenze iniziali, listini.
Nessuna scrittura se una riga è invalida (T29).

### 7.10 Cataloghi

`GET /api/cataloghi` restituisce in una sola risposta, con codice ed etichetta in italiano, le liste di valori
che oggi il frontend ricopia dal backend (AS-IS D1, D2, D6): modalità e condizioni di pagamento, nature IVA con
riferimento normativo, regimi fiscali, tipi documento, tipi/nature/ruoli di articolo, unità di misura, causali
di magazzino, di trasporto e contabili, stati di ogni documento con le transizioni ammesse, valori predefiniti
dell'azienda (pagamento, aliquota). Le fonti restano gli enum e le tabelle del backend; la risposta ha
`ETag` e si rilegge al cambio d'azienda. Il frontend smette di definire costanti di dominio e decide i pulsanti
dalle transizioni ammesse (AS-IS D3). Colori e icone degli stati restano scelte del frontend.

### 7.11 Stampe

Motore PDF esistente (`it.sga.stampe`), riusato per distinta con versione, ordine di produzione, ordine
fornitore, ricevimento, scenario e confronto.

---

## 8. Contratti di integrazione e API

### 8.1 Contratti tra moduli (Java)

Ogni modulo pubblica nel pacchetto `api` interfacce di query e di comando. Esempi principali:

```java
// MAG
interface DistinteQuery {
    VersioneDistinta applicabile(long articoloId, TipoDistinta tipo, LocalDate data, Long depositoId);   // DISTINTA_NON_TROVATA, VERSIONE_AMBIGUA
    VersioneDistinta versione(long distintaId);
}
interface DisponibilitaQuery {
    Disponibilita di(long articoloId, long depositoId, Long lottoId);          // fisico, impegnato, bloccato, disponibile
    Map<Long, Disponibilita> perArticoli(Set<Long> articoli, Long depositoId);
}
interface RegistroComandi {
    EsitoRegistrazione registra(DocumentoMovimenti doc);                       // GIACENZA_INSUFFICIENTE, LOTTO_NON_VALIDO
    EsitoRegistrazione storna(long documentoId, List<RigaStorno> righe, String motivo, String chiave); // STORNO_NON_CONSENTITO
}
interface ImpegniComandi {
    Impegno impegna(RichiestaImpegno r);                                       // GIACENZA_INSUFFICIENTE (se la politica lo vieta)
    void rilascia(FonteRiga fonte);
    void consuma(FonteRiga fonte, BigDecimal quantitaBase);
}

// COS
interface CostiQuery {
    CostoRiferimento costoArticolo(long articoloId, LocalDate data);           // con fonte e data, o MANCANTE
    CalcoloCosto calcolaDistinta(long distintaId, BigDecimal q, BigDecimal lotti, LocalDate data, Variazioni v);
}
interface SnapshotCostiComandi {
    long congela(CalcoloCosto calcolo, OggettoCosto oggetto);
}

// PRO
interface ProduzioneComandi {
    long creaBozza(NuovaProduzione r, String chiave);                          // MODULO_NON_ATTIVO, STATO_NON_VALIDO
    long creaRichiesta(NuovaRichiestaProduzione r, String chiave);
}

// ACQ
interface AcquistiComandi {
    long creaRichiesta(NuovaRichiestaAcquisto r, String chiave);
}
interface ArriviQuery {
    List<ArrivoPrevisto> previsti(Set<Long> articoli, LocalDate dal, LocalDate al);   // anche per MRP futuro
}

// VEN
interface VenditeComandi {
    long creaOffertaBozza(NuovaOfferta r, String chiave);
}
interface DomandaQuery {
    List<DomandaAperta> aperte(Set<Long> articoli, LocalDate al);              // anche per MRP futuro
}
```

Regole comuni:

- Azienda e utente **non sono parametri**: li legge il nucleo dal contesto autenticato.
- I DTO di `api` sono `record` immutabili con identificativi, mai entità.
- Gli errori sono `BusinessException` con `CodiceErrore` specifico (§8.4).
- Un comando chiamato da un altro modulo partecipa alla transazione del chiamante (atomicità tra documento
  e movimenti).
- Ogni contratto ha una versione (`@Contratto(versione = 1)`); una modifica incompatibile crea un nuovo
  metodo o un nuovo DTO, il vecchio resta finché ha chiamanti.

### 8.2 API REST

Convenzioni (in continuità con quelle esistenti):

- Percorsi per risorsa: `/api/<risorsa>`; azioni di stato come `POST /api/<risorsa>/{id}/<azione>`
  (`conferma`, `storna`, `rilascia`, `impegna`, `converti`…), come già `emetti` e `riapri`.
- Il percorso determina il modulo per permessi e licenze (`Modulo.daPercorso`, esistente).
- Risposte d'errore `ProblemDetail` con `codice` stabile; validazioni con `errori` per campo.
- Headers: `Authorization`, `X-Tenant-ID`, `Idempotency-Key`, `X-Correlation-ID`, `If-Match` facoltativo.
- Quantità, prezzi e importi come **numeri JSON**, come oggi: Jackson serializza i `BigDecimal` senza perdita
  alle scale usate (fino a 6 decimali). Se un campo dovrà essere una stringa, sarà dichiarato nel DTO e
  nell'OpenAPI, così il client ha un solo livello di conversione.
- Gli elenchi che oggi restituiscono un array (articoli, soggetti, offerte, ordini, DDT, fatture…) **restano
  array**. La paginazione (`pagina`, `dimensione`, `Pagina<T>` esistente) vale solo per i registri nuovi
  (documenti di magazzino, storico, scenari) o per nuovi endpoint/parametri, mai cambiando la forma di quelli
  esistenti.
- Le righe e gli articoli espongono `unitaDecimali` (decimali ammessi dall'unità), così il client imposta i
  campi (2 pezzi, 2,5 kg) e previene `QUANTITA_NON_AMMESSA` invece di riceverlo.
- **Anteprima dei comandi con effetti**: `GET /api/<risorsa>/{id}/anteprima-<azione>` (es.
  `/api/produzioni/{id}/anteprima-conferma`, `/api/ddt/{id}/anteprima-emissione`) restituisce gli effetti che il
  comando produrrebbe: movimenti per articolo, deposito, quantità in unità base e lotto, impegni consumati,
  costo del carico, avvisi. È calcolata dallo stesso motore del comando, senza scritture. La conferma del
  frontend (§14.1) si basa su questa risposta, perché unità, conversioni e scarti li conosce solo il motore.

Nuove risorse:

| Modulo | Endpoint principali |
|---|---|
| ANA | `GET/POST/PUT /api/unita-misura`, `GET/PUT /api/articoli/{id}/conversioni` |
| MAG distinta | `POST /api/distinte-base/{id}/rilascia`, `/obsoleta`, `/nuova-versione`; `GET /api/distinte-base/applicabile?articoloId&data`; `GET /api/distinte-base/{id}/esplosione?q&lotti&modalita=STRUTTURALE|OPERATIVA|KIT&depositoId`; `PUT /api/distinte-base/{id}/righe/{rigaId}/alternative` |
| MAG registro | `GET /api/magazzino/documenti`, `GET /api/magazzino/documenti/{id}`, `POST /api/magazzino/documenti` (manuali), `POST /api/magazzino/documenti/{id}/storna`; `GET /api/magazzino/disponibilita`; `GET/POST /api/magazzino/impegni`; `GET/POST /api/magazzino/lotti` |
| PRO | `GET/POST /api/produzioni`, `PUT /api/produzioni/{id}`, `POST /api/produzioni/{id}/impegna|conferma|storna|annulla`, `GET /api/produzioni/{id}/fabbisogni`; `GET/POST /api/richieste-produzione` |
| SIM | `GET/POST /api/scenari`, `POST /api/scenari/{id}/revisioni`, `POST /api/scenari/{id}/revisioni/{n}/calcola`, `GET /api/scenari/confronto?revisioni=`, `POST /api/scenari/{id}/revisioni/{n}/converti` |
| ACQ | `/api/listini-fornitore`, `/api/richieste-acquisto` (+ `/da-fabbisogno`), `/api/ordini-fornitori` (+ `/conferma`), `/api/ricevimenti` (+ `/da-ordini`, `/conferma`, `/storna`) |
| VEN | `/api/listini-vendita`, `POST /api/ordini-clienti/{id}/impegna`, `POST /api/ordini-clienti/{id}/richiesta-produzione`, `GET /api/offerte/{id}/margine` |
| PIA | `/api/attivita`, `/api/attivita/{id}/dipendenze`, `GET /api/pianificazione/gantt?dal&al`, `/api/proposte-data/{id}/applica` |
| COS | `/api/costi/politica`, `/api/costi/tariffe`, `GET /api/costi/distinte/{id}?q&lotti&data`, `POST /api/costi/standard/ricalcola`, `GET /api/costi/scostamenti` |
| CORE | `GET /api/azienda/moduli`, `PUT /api/admin/tenants/{id}/moduli` (super-amministratore), `GET /api/cataloghi` (§7.10) |

Compatibilità: gli endpoint esistenti restano. `POST /api/distinte-base/{id}/produzione` diventa una
facciata della produzione rapida (crea + conferma), con la stessa risposta.

**Profilo `GET /api/auth/me`.** Licenze e ruoli sono per azienda, quindi stanno dentro `aziende[]` (che oggi
contiene già `permessi` per modulo):

```json
{ "id": 7, "username": "mrossi", "aziende": [ {
    "id": "demo", "ragioneSociale": "Mobilificio Demo S.r.l.",
    "ruoli": ["RESP_MAGAZZINO", "RESP_PRODUZIONE"],
    "permessi": { "MAGAZZINO": "SCRITTURA", "PRODUZIONE": "SCRITTURA", "VENDITE": "LETTURA" },
    "azioni": ["DISTINTA_RILASCIA", "PRODUZIONE_CONFERMA", "COSTI_VEDI"],
    "moduli": [ { "modulo": "PRODUZIONE", "stato": "ATTIVO", "scadenza": "2027-12-31" },
                { "modulo": "SIMULAZIONE", "stato": "SOLA_LETTURA", "scadenza": "2026-11-10", "solaLetturaFino": "2026-12-10" } ]
} ] }
```

- `permessi` è **già ridotto dalla licenza e già unito** tra i ruoli dal server: il menu usa una sola mappa e
  il client non calcola nulla. Un modulo in `SOLA_LETTURA` compare con livello `LETTURA`.
- `moduli` serve per gli avvisi ("licenza scaduta il …, sola lettura fino al …").
- Il campo `ruolo` (singolo) resta durante il passaggio, valorizzato con il primo ruolo.
- La verifica vera resta sul server.

### 8.3 Esempio di contratto

`POST /api/produzioni/57/conferma`

```http
Idempotency-Key: 6f1c2f7e-9a35-4a4e-8d0b-2c2b6b4f1a10
```

```json
{ "version": 4,
  "righe": [ { "id": 901, "quantitaEffettiva": 210, "lottoId": null },
             { "id": 902, "quantitaEffettiva": 10, "lottoId": 3301 } ],
  "fasi":  [ { "id": 77, "minutiEffettivi": 1380 } ],
  "quantitaProdotta": 10, "note": null }
```

Risposta `200`:

```json
{ "id": 57, "numero": "12/2026", "stato": "CONFERMATO", "version": 5,
  "documentoMagazzinoId": 4410, "consuntivo": { "costoTotale": 5591.00, "costoUnitario": 559.10,
  "incompleto": false }, "correlazione": "c-7f3a…" }
```

Errore `422`:

```json
{ "codice": "GIACENZA_INSUFFICIENTE", "title": "Operazione non consentita",
  "detail": "Giacenza insufficiente per VITE-M6 nel deposito DEP-01: disponibile 150, richiesto 210",
  "mancanti": [ { "articoloId": 12, "codice": "VITE-M6", "unita": "PZ", "richiesto": 210, "disponibile": 150 } ] }
```

### 8.4 Nuovi codici d'errore

Oltre a `codice`, `title`, `detail` ed `errori` (esistenti), alcuni codici portano **proprietà aggiuntive
con nomi stabili**, che fanno parte del contratto come il codice:

| Codice | HTTP | Quando | Proprietà aggiuntive |
|---|---|---|---|
| `GIACENZA_INSUFFICIENTE` | 422 | Scarico o impegno oltre il disponibile | `mancanti[]`: `articoloId`, `codice`, `descrizione`, `depositoId`, `lottoId`, `unita`, `richiesto`, `disponibile` |
| `DISTINTA_CICLICA` | 422 | Ciclo diretto o indiretto | `percorso[]`: `articoloId`, `codice` (dal primo al ripetuto) |
| `DIPENDENZA_CICLICA` | 422 | Ciclo tra attività | `percorso[]`: `attivitaId`, `titolo` |
| `COSTO_MANCANTE` | 200 con avviso, 422 se la politica lo rende bloccante | Costo non disponibile | `voci[]`: `articoloId`, `codice` (nelle risposte 200 dentro `avvisi[]`) |
| `MODULO_NON_ATTIVO` | 403 | Licenza assente o scaduta | `modulo`; il client lo tratta come `PERMESSO_NEGATO`: rilegge il profilo e aggiorna il menu |
| `MODIFICA_CONCORRENTE` | 409 | `version` superata | `versionAttuale` |

Gli altri codici nuovi non hanno proprietà aggiuntive:

| Codice | HTTP | Quando |
|---|---|---|
| `DISTINTA_NON_TROVATA`, `VERSIONE_AMBIGUA` | 422 | Nessuna o più versioni applicabili |
| `UNITA_NON_CONVERTIBILE` | 422 | Manca il fattore o le dimensioni non coincidono |
| `QUANTITA_NON_AMMESSA` | 422 | Quantità con più decimali di quelli dell'unità (es. 2,5 pezzi) |
| `LOTTO_NON_VALIDO`, `MATRICOLA_NON_VALIDA` | 422 | Lotto assente, scaduto, bloccato o matricola incoerente |
| `STORNO_NON_CONSENTITO` | 422 | Merce già usata, quantità oltre l'originale |
| `STATO_NON_VALIDO` | 422 | Transizione non ammessa |
| `IDEMPOTENZA_CONFLITTO`, `OPERAZIONE_IN_CORSO` | 409 | §7.4 |

### 8.5 Funzionamento con moduli assenti

| Configurazione | Comportamento |
|---|---|
| Solo MAG | Distinte, costo base (servizio COS non soggetto a licenza), produzione rapida, kit, giacenze, inventari |
| MAG + SIM | Scenari con dati reali in lettura; conversione solo in produzione rapida di MAG se PRO assente **[DA DECIDERE D09]** |
| SIM senza MAG | Scenari con dati inseriti a mano; nessuna disponibilità reale |
| VEN senza MAG | Documenti commerciali con il catalogo articoli; nessun impegno né scarico; il DDT segnala "magazzino non attivo" |
| ACQ senza MAG | Ordini e ricevimenti commerciali senza carico fisico |
| PIA o COS senza altri | Dati manuali e moduli attivi disponibili; automatismi dei moduli assenti disattivati |

Tecnicamente: per ogni integrazione opzionale il chiamante usa un selettore che, a ogni chiamata, controlla
la licenza dell'azienda corrente e passa all'implementazione reale oppure a quella "assente". Quella assente
restituisce uno stato esplicito (`integrazione: "ASSENTE"`) e non fallisce in silenzio. Il controllo è per
azienda e per richiesta, non all'avvio, perché le licenze cambiano senza riavviare l'applicazione e aziende
diverse hanno moduli diversi.

---

## 9. Regole di business e algoritmi

Tutti gli algoritmi di questo capitolo stanno nei motori puri (§7.1). Aritmetica `BigDecimal` con
`MathContext` a 34 cifre durante il calcolo; arrotondamento solo nei punti indicati (unità di prelievo,
importi al centesimo nei totali dei documenti).

### 9.1 Unità di misura (RB-01, MAG-02)

```
quantitaBase(articolo, q, unita, data):
  se unita == articolo.unitaBase: fattore = 1
  altrimenti se esiste conversione articolo-specifica valida a data: fattore = conv.fattore
  altrimenti se unita e unitaBase hanno la stessa dimensione: fattore = unitaConversione(unita, unitaBase)
  altrimenti errore UNITA_NON_CONVERTIBILE
  qb = q × fattore
  se unitaBase.decimali < scala(qb): errore QUANTITA_NON_AMMESSA     # es. 2,5 pezzi
  restituisci (qb, fattore)                                           # entrambi salvati nella riga
```

Esempio T01: 3 `SCATOLA` di viti con fattore 100 → 300 `PZ`, fattore 100 conservato nella riga. Se in
seguito la scatola passa a 50 pezzi (nuova conversione con nuova validità), i documenti esistenti non
cambiano.

### 9.2 Quantità di una riga di distinta (RB-02)

Per una versione con quantità base `B`, quantità da produrre `Q`, numero di lotti `N`:

| Base consumo | Fabbisogno teorico |
|---|---|
| `PROPORZIONALE` | `r × Q / B × (1 + s/100)` |
| `PER_LOTTO` | `r × N × (1 + s/100)` |

- `s` è lo scarto come **maggiorazione** (come oggi in `DistintaBaseRiga.getQuantitaEffettiva`).
- `N` è dichiarato dall'operatore oppure derivato: `N = ceil(Q / lotto_standard)`; mai assunto uguale a 1
  in silenzio **[DA DECIDERE D06]**.
- Arrotondamento nell'unità di prelievo, sul totale della riga (non per pezzo): `ECCESSO_UNITA` arrotonda
  per eccesso ai decimali dell'unità; `MULTIPLO` arrotonda al multiplo della confezione di prelievo.
- La riga è prima convertita nell'unità base del componente (§9.1).

### 9.3 Esplosione (RB-03, MAG-04)

#### 9.3.1 Modalità

| Modalità | Uso | Semilavorati con scorta | Fantasmi | Kit |
|---|---|---|---|---|
| `STRUTTURALE` | Costo teorico, "dove usato", materie prime totali | Esplosi sempre | Esplosi | Esplosi |
| `OPERATIVA` | Fabbisogno di una produzione reale | Prima si usa la scorta, si esplode solo il residuo da produrre (che genera una richiesta di produzione) | Esplosi | — |
| `KIT` | Consegna di un kit | — | Esplosi | Componenti scaricati, kit mai caricato |

#### 9.3.2 Algoritmo

```
esplodi(versione, Q, N, modalita, ctx, percorso = []):
  se versione.articoloId in percorso: errore DISTINTA_CICLICA(percorso + articoloId)
  percorso' = percorso + versione.articoloId
  nodo = Nodo(versione, Q)
  per riga in versione.righe ordinate per posizione:
    se riga.tipo == NOTA: nodo.istruzioni += riga.note; continua
    q = quantitaRiga(riga, Q, N, versione.quantitaBase)                 # §9.2, già in unità base
    comp = ctx.alternativaScelta(riga) ?: riga.componente               # solo alternative esplicite
    se comp != riga.componente: q = q × alternativa.rapporto
    se riga.tipo == COSTO o comp.natura != BENE:
      nodo.vociCosto += (comp, q); continua                             # manodopera, lavorazione a corpo
    sotto = ctx.distinte.applicabile(comp, PRODUZIONE, ctx.data)        # null se acquistato
    se comp.ruolo == FANTASMA o (modalita == STRUTTURALE e sotto != null):
      richiedi(sotto != null, DISTINTA_NON_TROVATA)
      nodo.figli += esplodi(sotto, q, lotti(sotto, q), modalita, ctx, percorso')
    altrimenti se modalita == OPERATIVA e comp.ruolo == PRODOTTO:
      a = ctx.alloca(comp, q)                                           # decrementa la disponibilità del contesto
      nodo.allocazioni += (comp, a)
      residuo = q − a
      se residuo > 0:
        nodo.richiesteProduzione += (comp, residuo)
        se sotto != null: nodo.figli += esplodi(sotto, residuo, lotti(sotto, residuo), modalita, ctx, percorso')
        altrimenti: nodo.avvisi += DISTINTA_NON_TROVATA(comp)
    altrimenti:
      a = (modalita == OPERATIVA) ? ctx.alloca(comp, q) : 0
      nodo.materiali += (comp, q, a, q − a)
  per fase in versione.fasi: nodo.fasi += tempi(fase, Q, N)            # §9.9
  restituisci nodo
```

- `ctx.alloca` lavora su una **copia** delle disponibilità: due rami che usano lo stesso componente non
  contano due volte la stessa scorta (T06). La copia parte da `disponibile` = fisico − impegni di altri
  − bloccato; se la produzione ha già impegni propri, questi si aggiungono alla sua disponibilità invece di
  sottrarli (RB-04).
- Profondità massima (oggi 20) come protezione aggiuntiva, non come controllo dei cicli.
- Il risultato aggrega per articolo e unità base e conserva per ogni voce il percorso nell'albero.

#### 9.3.3 Controllo dei cicli al rilascio e all'import

Grafo `articolo → componente` costruito con tutte le versioni `RILASCIATA` valide in almeno un giorno comune
più la versione da rilasciare, comprese le alternative. Visita in profondità con tre colori; al primo arco
verso un nodo "in visita" si restituisce il percorso del ciclo (T02, T29). Complessità `O(V + E)`.

#### 9.3.4 Kit (MAG-07)

- Un articolo `ruolo = KIT` non va a scorta e ha una distinta `tipo = KIT`.
- In consegna (DDT emesso, o fattura immediata senza DDT) il registro riceve gli **scarichi dei componenti**
  ottenuti con `esplodi(…, modalita = KIT)` per la quantità consegnata; nessun carico o scarico del kit.
- La riga del DDT memorizza `distinta_kit_id` (versione usata); il reso del kit ricarica gli stessi
  componenti e le stesse quantità per pezzo (T20).
- Costo del kit = somma dei costi dei componenti (nessun costo di lavorazione).

### 9.4 Disponibilità, fabbisogno puntuale e producibilità (RB-04)

```
disponibile(a, d) = fisico(a, d) − impegnato(a, d) − bloccato(a, d)       # bloccato = lotti in quarantena/bloccati
allocabile(a, d, produzione) = disponibile(a, d) + impegnatoDa(produzione, a, d)
mancante = max(0, fabbisogno − allocabile)
inArrivo(a, d, finoA) = ordini fornitore aperti + produzioni confermabili, separato dal disponibile
```

Esempio T07: fisico 100, impegnato da altri 30 → allocabile 70; un ordine fornitore di 50 in arrivo è
mostrato a parte e non entra nei 70.

**Producibilità**:

- Distinta semplice (un livello, nessuna riga `PER_LOTTO`, nessun arrotondamento a multipli):
  `Qmax = min_i floor(allocabile_i × B / (r_i × (1 + s_i/100)))`, arrotondato ai decimali dell'unità del
  prodotto.
- Distinte complesse: ricerca della massima `Q` con il motore di esplosione `OPERATIVA` e alternative e
  politica dei lotti fissate. Si usa la ricerca binaria su `[0, Qsup]` solo se la fattibilità è monotona,
  cioè se non ci sono righe `PER_LOTTO` con `N` derivato da `Q`; altrimenti si prova per passi di un lotto.
  Il risultato riporta il componente che limita la quantità. Non è MRP: nessun orizzonte temporale.

### 9.5 Impegni (VEN-03, RB-06)

- Alla **conferma dell'ordine cliente** (politica `impegno_automatico_ordini`, default sì per mantenere il
  comportamento attuale dell'impegnato) ogni riga di articolo a scorta crea un impegno sul deposito
  dell'ordine. Se il disponibile non basta, la politica decide: impegno parziale + segnalazione (default),
  oppure rifiuto.
- L'impegno si **consuma** alla consegna (DDT emesso) per la quantità consegnata, si **rilascia** per il
  residuo alla chiusura a saldo o all'annullamento, si **ripristina** alla riapertura del DDT.
- La produzione può impegnare i componenti in bozza (`/impegna`); alla conferma consuma i propri impegni.
- Il preventivo non impegna mai (VEN-01).
- L'attuale "impegnato" calcolato (`MovimentoMagazzinoRepository.impegnatoPerArticolo`) resta come controllo
  di riconciliazione durante la transizione.

### 9.6 Costi (RB-05, COS-01…05)

#### 9.6.1 Costo di riferimento di un articolo

```
costoRiferimento(articolo, data, politica):
  per fonte in politica.ordine (es. STANDARD, MEDIO, ULTIMO_ACQUISTO, LISTINO):
    v = valore(fonte, articolo, data)
    se v presente: restituisci (v, fonte, dataFonte)
  restituisci MANCANTE                                                  # mai 0 in silenzio (T23)
```

Per i semilavorati e i prodotti a scorta il costo **di prelievo** è il loro costo medio (o standard),
non la somma dei loro materiali: così i materiali non sono contati due volte (COS-04). In modalità
`STRUTTURALE` per il calcolo teorico, invece, il semilavorato si esplode e il suo costo è calcolato.

#### 9.6.2 Costo teorico di una distinta

```
costoTeorico(versione, Q, N, data, politica, variazioni):
  albero = esplodi(versione, Q, N, STRUTTURALE, ctxCosti)
  materiali  = Σ foglie: q × costoRiferimento(foglia)                   # con fonte per voce
  lavorazioni= Σ fasi interne: (attrezzaggio × N + ciclo × Q) / 60 × tariffa(processo, data)
             + Σ fasi esterne: Q × tariffaPezzo(processo, data)
  setup      = parte di attrezzaggio delle lavorazioni (esposta a parte per l'analisi)
  manodopera = Σ righe COSTO di natura MANODOPERA: q × tariffa
  indiretti  = politica.percentuale_indiretti × (base dichiarata nella politica)
  totale     = materiali + lavorazioni + manodopera + indiretti
  unitario   = totale / Q
  incompleto = esiste una voce MANCANTE
```

Le `variazioni` (prezzi, scarti, tempi virtuali) arrivano solo dalla Simulazione e non toccano i dati reali.

**Esempio rack (T04, T05).** Distinta del rack `R42U`, quantità base 1:

| Riga / fase | Dato | Q = 10, N = 1 | Costo |
|---|---|---|---|
| Armadio | 1 PZ a 450 € | 10 PZ | 4.500,00 |
| Viti | 20 PZ + 5% a 0,10 € | 20 × 10 × 1,05 = 210 PZ | 21,00 |
| Kit cablaggio | 1 PZ a 38 € (voce singola, acquistata) | 10 PZ | 380,00 |
| Montaggio | ciclo 120 min/pz, tariffa 30 €/h | 1.200 min | 600,00 |
| Setup | attrezzaggio 60 min/lotto, 30 €/h | 60 min | 30,00 |
| **Totale** | | | **5.531,00** (553,10 €/pz) |

Con `N = 2` il setup vale 60,00 € e il totale 5.561,00 € (T05). Ricavo a 750 €/pz = 7.500 €, margine
teorico 1.969 € (26,25% del ricavo).

#### 9.6.3 Costo effettivo (consuntivo)

```
costoEffettivo(produzione):
  materiali   = Σ righe scaricate: quantità × costo applicato dal registro (costo di prelievo)
  lavorazioni = Σ fasi: minutiEffettivi / 60 × tariffa(data) + costi esterni documentati
  stime       = voci senza consuntivo, valorizzate con il teorico ed etichettate STIMA
  totale, unitario = totale / quantitàProdotta
```

Esempio T22: 2 ore di montaggio in più a 30 € → effettivo 5.591 €, scostamento +60 €, margine 1.909 €.

#### 9.6.4 Scostamenti (COS-05)

Calcolati a **output omogeneo**: `teoricoRicalcolato = costoTeorico(versione usata, Qeffettiva, Neffettivo, data)`;
`scostamento = effettivo − teoricoRicalcolato`, scomposto in:

- prezzo materiali: `Σ (costoApplicato − costoTeorico) × qEffettiva`;
- quantità materiali: `Σ (qEffettiva − qTeorica) × costoTeorico`;
- tempi: `Σ (minutiEffettivi − minutiTeorici) / 60 × tariffa`;
- setup: differenza dovuta al numero di lotti.

#### 9.6.5 Margine (VEN-05)

`margine = ricavoNetto − costo` e `margine% = margine / ricavoNetto × 100`, **non definito** se il ricavo è
zero. Il ricarico (`margine / costo`) è un indice distinto e porta un'etichetta diversa. Ogni margine
mostrato indica il costo usato (teorico, standard, effettivo) e la sua data.

#### 9.6.6 Costo inventariale del prodotto

Valore del carico di produzione = materiali consumati al costo di prelievo + le voci che la politica
dichiara capitalizzabili (`capitalizza_manodopera`, `capitalizza_setup`, `capitalizza_indiretti`). Il costo
gestionale completo resta nel consuntivo. **[DA DECIDERE D07]** Proposta iniziale: materiali + lavorazioni
interne ed esterne, senza indiretti, che è il comportamento attuale della produzione.

### 9.7 Valorizzazione del magazzino: costo medio ponderato

Stato per articolo e azienda: `(quantità Qm, costo medio Cm)` in `valore_articolo` **[DA DECIDERE D08: per
azienda (proposta) o per deposito]**.

```
carico(q, c):                       # acquisto, produzione, giacenza iniziale
  se Qm <= 0:  Cm' = c              # nessuna giacenza valida: riparte dal costo d'ingresso
  altrimenti:  Cm' = (Qm × Cm + q × c) / (Qm + q)
  Qm' = Qm + q
scarico(q):                         # vendita, consumo di produzione
  costo applicato = Cm; Qm' = Qm − q; Cm invariato
reso da cliente(q):   carico al costo applicato allo scarico originale
reso a fornitore(q):  scarico al costo del carico originale; ricalcolo Cm sulla quantità residua
storno(riga):         movimento inverso al costo della riga originale; ricalcolo come sopra
trasferimento:        nessuna variazione (stato per azienda)
```

- Ogni movimento registra `costo_unitario` applicato e `costo_medio_dopo`: la valorizzazione a una data
  passata si ricava dal registro senza ricalcoli.
- I movimenti con data anteriore all'ultimo movimento dell'articolo (registrazioni retrodatate) ricalcolano
  la catena da quella data in avanti, nella stessa transazione, con lock su `valore_articolo` **[DA DECIDERE
  D08: consentire le retrodatazioni o limitarle al mese aperto]**.

### 9.8 Produzione: bozza, conferma, storno (PRO-01…05, RB-06)

#### 9.8.1 Bozza

`creaBozza(versione, Q, N, deposito)` → righe previste dal motore in modalità `OPERATIVA` (snapshot), fasi
previste, nessun movimento né cambio di costo (T08). Il fabbisogno mostra allocazioni, mancanti e richieste
per i semilavorati.

#### 9.8.2 Conferma

```
conferma(ordine, righeEffettive, chiave):
  in una transazione:
    idempotenza(chiave)                                     # T10
    verifica stato BOZZA e version                          # T11 lato documento
    valida righe: unità, lotti/matricole, alternative autorizzate, motivi
    doc = DocumentoMovimenti(fonte = ORDINE_PRODUZIONE:id:CONFERMA)
    per riga di materiale gestito a scorta: doc.scarico(articolo, qBase, lotto)
    costo = costoEffettivo(materiali al costo di prelievo + fasi) secondo §9.6.6
    doc.carico(prodotto, Qprodotta, costo unitario, lottoProdotto)
    esito = registro.registra(doc)                          # lock dei saldi, controllo, valorizzazione
    impegni.consuma(ordine)
    consuntivo = congela costi; stato = CONFERMATO
  dopo il commit: evento ProduzioneConfermata
```

Se una riga fallisce (giacenza, lotto, conversione) la transazione si annulla: nessun movimento parziale (T09,
T14).

#### 9.8.3 Storno

- Si stornano le **righe originali** con i loro costi, mai ricalcolando dalla distinta (T12).
- Precondizione: il prodotto caricato è ancora disponibile (fisico − impegnato ≥ quantità da stornare) e,
  se a lotti, il lotto prodotto non è stato movimentato. Altrimenti `STORNO_NON_CONSENTITO`, salvo rettifica
  autorizzata con il permesso `PRODUZIONE_RETTIFICA` e motivo obbligatorio (T13).
- Storno parziale consentito solo per quantità del prodotto; i componenti si ricaricano in proporzione alle
  righe originali.

#### 9.8.4 Riapertura di DDT e fatture

Oggi la riapertura cancella i movimenti. Con il registro immutabile la riapertura genera un documento
`STORNO` dei movimenti dell'emissione; la nuova emissione genera un nuovo documento con chiave
`…:EMISSIONE:n+1`. Per l'utente non cambia nulla, ma lo storico resta completo.

### 9.9 Tempi e processi (RB-07, SIM-04)

- Durata di una fase: `attrezzaggio × N + ciclo × Q` (minuti), come oggi ma con `N` esplicito.
- Sequenza semplice: somma delle durate.
- Con dipendenze: grafo aciclico; `inizioPiùPresto(v) = max(fine(predecessori))`; durata = massimo
  delle fini; percorso critico = cammino che realizza il massimo. Risorse illimitate: il risultato è una
  **stima**, non una data di consegna promessa.
- Esempio T16: A = 2 h, B = 3 h, C = 1 h dopo A e B → 4 h con A e B in parallelo; 6 h in serie.
- Pianificazione (PIA-03): stessa visita per i cicli (`DIPENDENZA_CICLICA`); ritardo = fine prevista oltre la
  scadenza del documento collegato; sovrapposizione = due attività dello stesso responsabile o risorsa con
  intervalli che si intersecano (segnalazione, non blocco).

### 9.10 Stati dei documenti (RB-08)

| Oggetto | Transizioni | Effetti |
|---|---|---|
| Distinta | `BOZZA → RILASCIATA → OBSOLETA` | Rilascio: validazione e congelamento. Nessun ritorno a bozza |
| Ordine di produzione | `BOZZA → CONFERMATO → STORNATO`; `BOZZA → ANNULLATO` | Solo conferma e storno toccano il magazzino |
| Richiesta di produzione | `APERTA → IN_CORSO → COPERTA`; `→ ANNULLATA` | Calcolato dagli ordini di produzione collegati |
| Scenario | `BOZZA → SALVATO → APPROVATO → ARCHIVIATO` | Approvazione senza effetti; conversioni registrate a parte |
| Ordine fornitore | `BOZZA → CONFERMATO → PARZIALE → EVASO`; `→ ANNULLATO` (solo se nulla ricevuto) | Ricevuto derivato dai ricevimenti confermati |
| Ricevimento | `BOZZA → CONFERMATO → STORNATO` | Carico alla conferma |
| Ordine cliente | come oggi (`APERTO → PARZIALE → EVASO`, `ANNULLATO`) + impegni | Evaso derivato da DDT e fatture |
| Attività | `DA_FARE → IN_CORSO → COMPLETATA`; `→ ANNULLATA` | Non conferma documenti |

Le transizioni sono metodi del dominio (`ordine.conferma()`), non assegnazioni libere dello stato: un test
per ogni oggetto verifica che le transizioni non ammesse falliscano.

---

## 10. Simulazione separata dai dati operativi

### 10.1 Principi

1. **Nessuna scrittura operativa** salvo la conversione esplicita in bozza (SIM-06).
2. **Riproducibilità**: una revisione salvata contiene tutti gli input congelati; ricalcolarla domani dà lo
   stesso risultato anche se articoli, distinte o prezzi reali sono cambiati.
3. **Stesse regole**: il calcolo usa i motori puri del §7.1 con una sorgente dati "scenario".
4. **Trasparenza**: ogni valore mostra se viene dai dati reali (con data), da una variazione virtuale o da un
   inserimento manuale.

### 10.2 Schema `simulazione`

```mermaid
erDiagram
  SCENARIO ||--|{ SCENARIO_REVISIONE : ""
  SCENARIO_REVISIONE ||--o{ SCENARIO_VARIAZIONE : ""
  SCENARIO_REVISIONE ||--o{ SCENARIO_OPERAZIONE : ""
  SCENARIO_OPERAZIONE ||--o{ SCENARIO_DIPENDENZA : ""
  SCENARIO_REVISIONE ||--o| SCENARIO_RISULTATO : ""
  SCENARIO_REVISIONE ||--o{ SCENARIO_CONVERSIONE : ""
  SCENARIO {
    bigint id PK
    varchar tenant_id
    varchar nome
    varchar stato "BOZZA | SALVATO | APPROVATO | ARCHIVIATO"
    varchar origine "DISTINTA | OFFERTA | MANUALE"
    bigint origine_id
  }
  SCENARIO_REVISIONE {
    bigint id PK
    int numero
    date data_riferimento
    numeric quantita
    numeric numero_lotti
    numeric prezzo_vendita
    jsonb input_congelato "articoli, distinte, costi, disponibilita, tariffe con fonte e data"
    varchar hash_input
    varchar ipotesi
    boolean immutabile
  }
  SCENARIO_VARIAZIONE {
    bigint id PK
    varchar oggetto "PREZZO | COMPONENTE | SCARTO | TEMPO | QUANTITA | COSTO_FISSO | LOTTI | TARIFFA"
    varchar chiave "es. articolo:12"
    varchar valore_reale
    varchar valore_virtuale
  }
  SCENARIO_OPERAZIONE {
    bigint id PK
    varchar nome
    numeric setup_minuti
    numeric minuti_pezzo
    varchar risorsa
    numeric costo_orario
  }
  SCENARIO_RISULTATO {
    bigint revisione_id PK
    jsonb risultato "albero, fabbisogni, costi, tempi, margini, avvisi"
    numeric costo_totale
    numeric costo_unitario
    numeric margine
    numeric durata_minuti
    numeric quantita_producibile
    boolean incompleto
  }
  SCENARIO_CONVERSIONE {
    bigint id PK
    varchar destinazione "PRODUZIONE | RICHIESTA_ACQUISTO | OFFERTA"
    bigint documento_id
    jsonb differenze
    varchar chiave_idempotenza UK
  }
```

- `tenant_id` e FK composite anche qui; nessuna FK verso lo schema `public` (lo scenario sopravvive alla
  modifica o alla disattivazione dei dati reali, perché ha la sua copia congelata).
- `input_congelato` è JSON versionato (`{"formato": 1, …}`) e validato da uno schema; il JSON non contiene
  dati personali.
- Una revisione `immutabile` non si modifica: si crea la revisione successiva.

### 10.3 Ciclo di vita

```mermaid
sequenceDiagram
  actor U as Utente
  participant SIM
  participant Q as Query reali (MAG, COS, ANA)
  participant M as Motori
  U->>SIM: nuovo scenario da distinta X, Q=10, data
  SIM->>Q: legge distinta applicabile, costi, disponibilità, tariffe (sola lettura)
  SIM->>SIM: congela input (revisione 1)
  U->>SIM: variazioni (prezzo viti +10%, 2 lotti, tempo montaggio 130 min)
  SIM->>M: calcola(input congelato + variazioni)
  M-->>SIM: costi, fabbisogni, tempi, margini, avvisi
  U->>SIM: salva revisione 2, confronta con 1
  U->>SIM: converti revisione 2 in bozza di produzione
  SIM->>Q: rilegge i dati reali attuali
  SIM->>U: mostra differenze tra scenario e oggi
  U->>SIM: conferma conversione
  SIM->>PRO: creaBozza(..., chiave)
```

### 10.4 Separazione garantita in quattro livelli

| Livello | Meccanismo | Verifica |
|---|---|---|
| Codice | SIM dipende solo da `*Query` e dai comandi di conversione; nessun repository di altri moduli | Test di architettura (§16.5) |
| Transazione | Calcolo e salvataggio degli scenari in transazioni che toccano solo lo schema `simulazione` | Test T15: confronto dei checksum delle tabelle operative prima e dopo |
| Database | Fase 2 **[DA DECIDERE D09]**: utente PostgreSQL dedicato per SIM con `SELECT` sullo schema `public` e scrittura solo su `simulazione` | Test di integrazione: un `INSERT` su `public` fallisce |
| Interfaccia | Fascia "Simulazione: nessun effetto sui dati reali" in ogni schermata; valori virtuali evidenziati | Test e2e del frontend |

### 10.5 Conversione controllata (SIM-06)

1. L'utente sceglie la destinazione (bozza di produzione, richiesta d'acquisto, offerta); il modulo di
   destinazione deve essere attivo (`MODULO_NON_ATTIVO` altrimenti).
2. SIM rilegge i dati reali e calcola le **differenze** rispetto allo scenario (prezzi, versione della
   distinta, disponibilità). Le variazioni virtuali non applicabili alla realtà (es. un prezzo di fantasia)
   sono elencate e non trasferite.
3. Alla conferma chiama il comando del modulo con chiave `SCENARIO:rev:destinazione`. Il modulo crea una
   **bozza** con i dati attuali: nessuna conferma automatica (T17).
4. La conversione è registrata in `scenario_conversione` e nel registro attività.

### 10.6 Scenari senza Magazzino

Con licenza SIM senza MAG l'input congelato si compila a mano (articoli, struttura, costi, tempi).
Disponibilità reali e conversioni non sono disponibili.

---

## 11. Ruoli, permessi e attivazione commerciale

### 11.1 Tre livelli

```
consentito(utente, azienda, azione) =
      licenza(azienda, modulo(azione))      # attivazione commerciale
  AND permesso(ruoli(utente, azienda), azione)
  AND regole del documento (stato, proprietario, separazione dei compiti)
```

Verificato in due punti: filtro HTTP (per percorso, come oggi) e servizio applicativo (per azione: un
comando chiamato da un altro modulo controlla la licenza anche senza passare dall'HTTP, T25).

### 11.2 Permessi per azione

Il livello attuale (nessuno / lettura / scrittura per modulo) resta come base. Si aggiungono permessi
puntuali per le azioni sensibili:

| Permesso | Azione |
|---|---|
| `DISTINTA_RILASCIA` | Rilasciare o rendere obsoleta una distinta |
| `PRODUZIONE_CONFERMA`, `PRODUZIONE_STORNA`, `PRODUZIONE_RETTIFICA` | Confermare, stornare, rettificare con merce già usata |
| `MAGAZZINO_RETTIFICA` | Movimenti manuali e inventari |
| `ACQUISTI_APPROVA` | Approvare richieste e confermare ordini oltre una soglia |
| `SIMULAZIONE_APPROVA`, `SIMULAZIONE_CONVERTI` | Approvare e convertire scenari |
| `COSTI_VEDI` | Vedere costi e margini (altrimenti omessi dalle risposte, non solo nascosti) |
| `COSTI_CONFIGURA` | Politica di costo, tariffe, costi standard |
| `PIANIFICAZIONE_APPLICA` | Applicare proposte di data ai documenti |

`COSTI_VEDI` è applicato in serializzazione: i DTO hanno i campi di costo e margine annotati e il backend li
toglie se l'utente non ha il permesso. Il frontend non riceve il dato. Regole:

- **Omesso ≠ null.** Campo assente = l'utente non ha il permesso. `null` = costo non disponibile, sempre
  accompagnato da `COSTO_MANCANTE` negli avvisi con la voce mancante. Il frontend decide quali colonne
  mostrare dal profilo (`azioni`), non dall'assenza del campo.
- **I salvataggi conservano i campi protetti.** Un client senza permesso rimanda l'oggetto senza quei campi
  (per esempio la `PUT` dell'articolo senza `prezzoAcquisto`): il backend mantiene il valore esistente e non lo
  azzera. Chi non ha `COSTI_VEDI` non può nemmeno modificarli (un valore inviato è ignorato e registrato nel
  log come avviso). Test S08.
- **Schermate già oggi interessate**: tab Costi della distinta, costo e prezzo d'acquisto nella scheda articolo,
  valorizzazione del magazzino, valore delle scorte nella Dashboard, margine dell'offerta (quando ci sarà).

### 11.3 Ruoli

Si mantengono i **ruoli fissi** (decisione già presa) estendendo l'elenco con quelli del Master Plan. Proposta
**[DA DECIDERE D13]**: più ruoli per utente nella stessa azienda (unione dei permessi), per coprire le
piccole aziende in cui la stessa persona prepara e approva.

| Ruolo | Moduli in scrittura | Permessi speciali |
|---|---|---|
| Amministratore | Tutti | Tutti |
| Amministrazione e contabilità | Clienti e fornitori, Vendite, DDT, Fatturazione, Contabilità | `COSTI_VEDI` |
| Commerciale | Clienti, Vendite, DDT, Fatturazione | `COSTI_VEDI` (margini) **[DA DECIDERE]** |
| Responsabile magazzino | Articoli, Distinta, Magazzino, DDT | `DISTINTA_RILASCIA`, `MAGAZZINO_RETTIFICA` |
| Operatore di produzione | Produzione (bozze, consumi) | — |
| Responsabile di produzione | Produzione, Distinta | `PRODUZIONE_CONFERMA`, `PRODUZIONE_STORNA`, `PRODUZIONE_RETTIFICA` |
| Buyer | Acquisti | `ACQUISTI_APPROVA` (sotto soglia) |
| Pianificatore | Pianificazione, Simulazione | `PIANIFICAZIONE_APPLICA`, `SIMULAZIONE_CONVERTI` |
| Controller | Costi, Simulazione | `COSTI_VEDI`, `COSTI_CONFIGURA`, `SIMULAZIONE_APPROVA` |
| Sola lettura | — | — |

Con più ruoli il profilo restituisce `ruoli[]` e i permessi già uniti dal server (§8.2); nella schermata
Utenti la scelta del ruolo diventa a scelta multipla e sotto il nome compaiono i ruoli.

L'attuale ruolo `PRODUZIONE` ("Produzione e magazzino") si migra a Responsabile magazzino + Responsabile di
produzione, così gli utenti esistenti non perdono permessi.

**Separazione dei compiti** (configurabile per azienda): chi crea una bozza di produzione o un ordine
fornitore oltre soglia non può confermarlo. Disattivata di default.

### 11.4 Attivazione commerciale dei moduli

| Pacchetto | Moduli | Note |
|---|---|---|
| **Base** (sempre attivo) | Anagrafiche, Magazzino e distinta, produzione rapida, calcolo base dei costi, utenti, stampe | Il Magazzino funziona da solo (TR-07) |
| Produzione | Ordini di produzione, consuntivi, richieste | Richiede Base |
| Simulazione | Scenari, confronti, conversioni | Indipendente; con Base legge i dati reali |
| Acquisti | Listini fornitore, richieste, ordini, ricevimenti | |
| Vendite | Offerte, ordini, DDT, listini | |
| Pianificazione | Attività, Gantt, calendari | |
| Costi | Politiche, tariffe, standard, consuntivi, scostamenti | Il calcolo base resta nel pacchetto Base |
| Amministrazione | Fatturazione elettronica, contabilità, prima nota | Pacchetto esistente |

Corrispondenza tra pacchetti commerciali e valori dell'enum `Modulo` (usati da permessi, menu e percorsi):

| Pacchetto | Valori di `Modulo` (esistenti in *corsivo*) |
|---|---|
| Base | *DASHBOARD*, *ARTICOLI*, *CLIENTI_FORNITORI*, *PROCESSI*, *DISTINTA_BASE*, *MAGAZZINO*, *AZIENDA*, *UTENTI* |
| Produzione | `PRODUZIONE` |
| Simulazione | `SIMULAZIONE` |
| Acquisti | `ACQUISTI` |
| Vendite | *VENDITE*, *DDT* |
| Pianificazione | `PIANIFICAZIONE` |
| Costi | `COSTI` (il calcolo base resta sotto *DISTINTA_BASE*) |
| Amministrazione | *FATTURAZIONE*, *CONTABILITA* |

La licenza si memorizza per pacchetto; il server la traduce nei valori di `Modulo` e restituisce nel profilo
sia i permessi ridotti sia l'elenco `moduli`.

- Tabella `azienda_modulo` (attivo, dal, scadenza, piano); gestita dal super-amministratore
  (`PUT /api/admin/tenants/{id}/moduli`); ogni cambio è registrato.
- Licenza scaduta: il modulo passa in **sola lettura** per 30 giorni, poi non è più accessibile; i dati non
  si cancellano mai.
- Cache delle licenze per azienda (1 minuto) invalidata a ogni modifica.
- `GET /api/auth/me` restituisce `moduliAttivi`; il menu del frontend si basa su permessi e licenze.

---

## 12. Storico e tracciabilità

| Esigenza | Soluzione |
|---|---|
| Chi ha fatto cosa | `registro_attivita` (esistente) + `created_by/updated_by` su ogni tabella (esistente) |
| Cosa è cambiato nelle anagrafiche e nelle politiche | `storico_modifica (tenant, entita, entita_id, versione, utente, quando, correlazione, differenze jsonb)` scritto da un listener Hibernate per articoli, conversioni, distinte (bozza), listini, tariffe, politiche, soggetti e permessi |
| Documenti confermati | Immutabili; correzioni con storni o documenti di rettifica collegati |
| Dati validi a una data | Versioni di distinta, conversioni, listini, tariffe e costi standard con validità; i documenti puntano alla versione usata |
| Valori usati in un documento | Snapshot di unità, fattori, distinta (righe dell'ordine di produzione, `distinta_kit_id`), costi (`snapshot_costo`) |
| Genealogia dei lotti | Lotti consumati → ordine di produzione → lotto prodotto → DDT; query "da dove viene" e "dove è andato" |
| Collegamento tra documenti | Fonte e id di origine su movimenti, impegni, richieste, attività; correlazione della richiesta HTTP |
| Valore di magazzino a una data | Dal registro (`costo_unitario`, `costo_medio_dopo`) senza ricalcoli |

**Conservazione** **[DA DECIDERE con D12]**: registro attività 24 mesi; storico modifiche e documenti 10 anni
(obblighi civilistici e fiscali); chiavi di idempotenza 30 giorni; outbox elaborato 90 giorni. Il registro
attività non contiene password, token né dati personali oltre lo username.

---

## 13. Flussi operativi

### 13.1 Dal preventivo alla consegna (caso rack del Master Plan)

```mermaid
sequenceDiagram
  participant VEN
  participant SIM
  participant COS
  participant MAG
  participant ACQ
  participant PIA
  participant PRO
  VEN->>SIM: preventivo 10 rack a 750 €: scenario
  SIM->>COS: costo teorico (5.531 €)
  SIM-->>VEN: offerta in bozza con costo e margine congelati (1.969 €)
  VEN->>VEN: offerta accettata → ordine cliente
  VEN->>MAG: impegna 10 rack (disponibili 0) → richiesta di produzione
  VEN->>PRO: richiesta di produzione 10 rack
  PRO->>MAG: fabbisogno operativo (6 armadi, 150 viti, 4 kit disponibili)
  MAG-->>PRO: mancano 4 armadi, 60 viti, 6 kit
  PRO->>ACQ: richiesta d'acquisto dei mancanti
  ACQ->>ACQ: ordine fornitore (viti in scatole da 100 → 1 scatola)
  ACQ->>MAG: ricevimento: carico 4 armadi, 100 viti, 6 kit
  PIA->>PIA: attività: arrivi, montaggio, consegna
  PRO->>MAG: conferma produzione: scarica componenti, carica 10 rack
  PRO->>COS: consuntivo 5.591 € (+60 €)
  VEN->>MAG: DDT: consuma impegno, scarica 10 rack una sola volta
  VEN->>VEN: fattura differita dal DDT (nessun movimento)
```

Ogni freccia verso MAG è un comando sincrono nella transazione del documento che la causa; le frecce verso
PIA e COS dopo le conferme sono eventi.

### 13.2 Produzione

1. Da distinta o da richiesta: **Crea bozza** (quantità, lotti, deposito; versione applicabile proposta).
2. Controllo del fabbisogno: disponibile, mancanti, semilavorati da produrre (richieste figlie).
3. Facoltativo: **Impegna** i componenti.
4. Inserimento delle quantità effettive, lotti, alternative (con motivo), tempi effettivi.
5. **Conferma**: scarichi + carico + consuntivo in una transazione.
6. Eventuale **Storna**, con le regole del §9.8.3.

### 13.3 Acquisti

1. Richiesta da fabbisogno (produzione, scenario, sottoscorta) o manuale.
2. Approvazione → **ordine fornitore** con prezzo da listino e confezioni (le quantità si arrotondano alla
   confezione; l'eccedenza è mostrata).
3. **Ricevimento** dal DDT del fornitore, anche parziale e con lotti; conferma → carico.
4. La fattura d'acquisto (contabilità o import XML) si abbina ai ricevimenti: differenze di prezzo
   segnalate, nessun movimento.
5. Reso a fornitore collegato alla riga di ricevimento.

### 13.4 Distinta

Bozza → validazione (cicli, unità, sottodistinte, costi mancanti come avviso) → **rilascio** (immutabile) →
nuova versione per copia quando serve una modifica → obsolescenza della precedente (con validità che non si
sovrappone).

### 13.5 Simulazione

§10.3. Uso tipico: risposta a una richiesta d'offerta senza toccare la realtà; confronto di due cicli di
lavorazione; verifica dell'effetto di un aumento di prezzo di un componente su tutti i prodotti che lo usano
(implosione).

### 13.6 Pianificazione

Le attività di produzione, consegna e arrivo si creano dagli eventi (o a mano); l'operatore sposta le date
nel Gantt; se l'attività è collegata a un documento, lo spostamento crea una **proposta di data** che il
responsabile del documento applica con un comando autorizzato.

---

## 14. Interfacce utente

### 14.1 Principi

- Il frontend usa solo le API (§8.2); permessi e licenze arrivano dal profilo, la verifica resta sul server.
- Stile da gestionale industriale già adottato: niente emoji né simboli come icone, componente `Icona`,
  etichette chiare, stessi nomi nel menu, nel manuale e nei messaggi del backend.
- Ogni valore calcolato mostra **da dove viene** (fonte e data del costo, versione della distinta, unità e
  fattore usati) e se è **incompleto**.
- Le azioni con effetti reali (Conferma, Storna, Rilascia, Converti) hanno una conferma che riassume gli
  effetti ("Scarica 3 componenti, carica 10 RACK-42U nel deposito Centrale"), costruita con l'endpoint di
  anteprima del §8.2, non calcolata dal client.
- Conflitto di versione (`MODIFICA_CONCORRENTE`): "Il documento è stato modificato da un altro utente: ricarica".
- Ogni schermata nuova ha il suo capitolo in `docs/manuale/` (regola già in vigore).

### 14.2 Schermate

| Schermata | Modulo | Contenuto | Azioni | Oggi |
|---|---|---|---|---|
| Scheda articolo | ANA/MAG | Natura, ruolo, unità base e conversioni, tracciabilità, giacenze per deposito, costi con fonte (se `COSTI_VEDI`), tab Distinta, Dove usato, Fornitori | Nuova versione, duplica, esplodi, stampa | `Articoli.tsx` (da estendere) |
| Editor distinta | MAG | Testata (tipo, stato, validità, quantità base, lotto), righe con tipo, unità, base di consumo, scarto, alternative; ciclo; anteprima costi e tempi | Salva bozza, valida, rilascia, nuova versione, obsoleta | `DistintaDettaglio.tsx` (da estendere) |
| Registro di magazzino | MAG | Documenti e righe, fonte cliccabile, storni collegati, lotti | Nuovo movimento manuale, storna | `Magazzino.tsx` (da ristrutturare) |
| Disponibilità | MAG | Fisico, impegnato, bloccato, disponibile, in arrivo, per deposito e lotto | Vedi impegni, vedi arrivi | parte di `Magazzino.tsx` |
| Ordini di produzione | PRO | Elenco con stati; dettaglio con righe previste/effettive, fabbisogno, fasi, consuntivo | Crea bozza, impegna, conferma, storna, stampa | nuova (oggi "Registra produzione" nella distinta) |
| Laboratorio di simulazione | SIM | Scenario, revisioni, dati d'origine, variazioni evidenziate, processi e dipendenze, risultato, confronto affiancato | Calcola, salva revisione, confronta, approva, converti | nuova |
| Fabbisogni e acquisti | ACQ | Mancanti da produzioni e scenari, sottoscorta, fornitori e confezioni, arrivi previsti | Genera richiesta, ordina, ricevi | nuova |
| Ordini fornitore e ricevimenti | ACQ | Righe, ricevuto/residuo, ritardi | Conferma, ricevi, reso, stampa | nuova |
| Offerta / ordine cliente | VEN | Prezzi da listino, costo e margine (se permesso), disponibilità, date, kit | Conferma, impegna, richiedi produzione, consegna | `Offerte.tsx`, `OrdiniClienti.tsx` (da estendere) |
| Pianificazione | PIA | Calendario, Gantt, collegamenti, criticità (ritardi, sovrapposizioni, cicli) | Programma, proponi data (da finestra); trascinamento in un secondo tempo | nuova |
| Costi | COS | Teorico/effettivo, scostamenti scomposti, fonte, politica | Filtra, analizza, esporta, configura | nuova (oggi tab Costi della distinta) |
| Moduli dell'azienda | CORE | Pacchetti attivi e scadenze | Attiva/disattiva (super-amministratore) | nuova in Impostazioni |

### 14.3 Gantt

Il frontend oggi non usa librerie d'interfaccia e un Gantt con trascinamento fatto a mano è la parte più
costosa del capitolo. In M7 si parte con una vista in **sola lettura** (calendario e barre in SVG) e le azioni
da finestra (Programma, Proponi data); il trascinamento arriva dopo, eventualmente con una libreria da
valutare (licenza, peso, accessibilità).

### 14.4 Assenza di un modulo

Le voci di menu dei moduli non attivi non compaiono; le funzioni d'integrazione (es. "Impegna" senza
Magazzino) non compaiono e il dato mostra "integrazione non attiva" invece di un valore vuoto.

---

## 15. Struttura del progetto

### 15.1 Repository

```
SGA -nuovo/
├── backend/                         Spring Boot (unico deployable)
│   └── src/main/java/it/sga/
│       ├── core/                    tenant, sicurezza, licenze, numerazione, idempotenza, eventi, audit, common
│       ├── motori/                  calcoli puri: unita, esplosione, fabbisogni, costi, valorizzazione, grafi, tempi
│       ├── anagrafiche/             articoli, unità, conversioni, soggetti, depositi, processi
│       ├── magazzino/               registro, saldi, impegni, lotti, valorizzazione, inventario
│       ├── distintabase/            distinte, cicli, alternative, kit
│       ├── produzione/
│       ├── simulazione/
│       ├── acquisti/
│       ├── vendite/
│       ├── pianificazione/
│       ├── costi/
│       ├── fatturazione/  contabilita/  stampe/  dashboard/
│       └── config/
│   Dentro ogni modulo:  api/  app/  dominio/  web/
├── database/
│   ├── migrations/                  V12… (schema public), Vxx__simulazione_*.sql (schema simulazione)
│   └── seed-dev/
├── frontend/                        React + TypeScript
├── docs/
│   ├── progettazione/               questo documento, decision log, specifiche RB
│   ├── manuale/                     manuale d'uso per modulo
│   └── masterplan_erp_v1.0.html
├── test-fixture/                    dati condivisi dei casi di test (rack, casi limite) in JSON
├── tests/api/                       prove dal vivo delle API (oggi script non versionati)
└── ROADMAP.md
```

### 15.2 Migrazione della struttura dei pacchetti

Lo spostamento nei sottopacchetti `api/app/dominio/web` si fa **modulo per modulo** quando lo si tocca per
una milestone, non in un'unica volta. Il test di architettura parte in modalità "avviso" con l'elenco delle
violazioni attuali e diventa bloccante modulo per modulo.

### 15.3 Migrazioni del database

- Strategia **expand / migrate / contract**: prima colonne e tabelle nuove compatibili, poi backfill
  controllato (nessun costo inventato, nessun movimento storico modificato), poi rimozione dei campi
  obsoleti solo dopo l'accettazione.
- Ogni migrazione di backfill ha una query di riconciliazione che confronta prima e dopo (quantità per
  articolo/deposito, valore, numero di documenti).
- Le migrazioni restano in `database/migrations` (fonte unica, già così).

---

## 16. Piano di test

### 16.1 Livelli

| Livello | Cosa | Strumenti | Dove gira |
|---|---|---|---|
| Unitari dei motori | Regole RB-01…RB-07, con fixture condivise | JUnit 5, AssertJ, test parametrici | Ogni build |
| Unitari di dominio | Transizioni di stato, validazioni | JUnit 5 | Ogni build |
| Integrazione | Transazioni, vincoli, trigger, idempotenza, concorrenza, tenant, licenze | Spring Boot Test + **PostgreSQL embedded** (`io.zonky.test:embedded-postgres` 2.0.7, già nella cache locale) in sviluppo; **Testcontainers** 2.0.5 in CI | Ogni build (CI) |
| Contratto API | Codici d'errore, permessi, forma delle risposte | MockMvc / RestTestClient, OpenAPI | Ogni build |
| Architettura | Confini dei moduli, query native con `tenant_id`, motori puri | Test che analizza le dipendenze tra pacchetti (ArchUnit appena disponibile in cache, oggi assente) | Ogni build |
| Prove dal vivo | Flussi completi su backend avviato | Script in `tests/api/` (oggi `prova-vendite`, `prova-stampe`, `prova-correzioni`) | Prima di ogni rilascio |
| End-to-end UI | Schermate, ruoli, moduli assenti | Playwright (sessione frontend) | Prima di ogni rilascio |
| Prestazioni | Esplosioni, conferme concorrenti, import | Dataset di carico + misure | Milestone M3 e M9 |

### 16.2 Azienda di collaudo e fixture condivise

Le prove che emettono, confermano e stornano non si fanno sull'azienda demo: consumerebbero numeri e
altererebbero i dati dimostrativi. Si usa un'azienda **`collaudo`** caricata con la fixture rack e
ripristinabile:

- `POST /api/admin/collaudo/ripristina`, solo per il super-amministratore e **solo con i profili `dev` e
  `test`** (il bean non esiste in produzione): cancella e ricarica i dati dell'azienda `collaudo`, compresi i
  numeratori;
- in alternativa lo stesso ripristino come script SQL in `database/seed-dev`.

Le prove dal vivo del backend e gli e2e del frontend usano questa azienda. Oggi esiste `collaudo-vendite`,
creata dagli script di prova, che confluirà in `collaudo`.

Fixture:

`test-fixture/rack.json` (distinta, costi, disponibilità del Master Plan) e casi limite (cicli indiretti,
conversioni, lotti, kit, distinte a 5 livelli). Le usano i test unitari dei motori, i test d'integrazione
(caricate nel database) e le prove dal vivo: stessi dati, stessi risultati attesi.

### 16.3 Catalogo dei casi (Master Plan T01–T30 + SGA)

| Test | Requisito | Livello | Caso | Atteso |
|---|---|---|---|---|
| T01 | MAG-02 | U | 3 scatole da 100 | 300 PZ, fattore salvato |
| T02 | MAG-03/04 | U+I | A contiene B, B contiene A | Rilascio bloccato, `DISTINTA_CICLICA` con percorso |
| T03 | MAG-03 | I | Modifica di una distinta rilasciata | Rifiutata; nuova versione; produzioni passate invariate |
| T04 | RB-02 | U | Rack 10 pz, 1 lotto | 210 viti, 5.531,00 € |
| T05 | RB-02 | U | Rack 10 pz, 2 lotti | 5.561,00 € |
| T06 | MAG-04 | U | 10 semilavorati, 4 disponibili, due rami | Richiesta per 6; scorta usata una volta |
| T07 | MAG-05 | U+I | 100 fisici, 30 impegnati da altri, 50 in arrivo | 70 allocabili, arrivo separato |
| T08 | PRO-01 | I | Crea bozza | Saldi e costo medio invariati |
| T09 | PRO-03 | I | Conferma con un componente mancante | Nessun movimento, `GIACENZA_INSUFFICIENTE` |
| T10 | PRO-03 | I | Conferma ripetuta con stessa chiave | Un solo documento, stessa risposta |
| T11 | MAG-06 | I | Due conferme concorrenti, scorta per una | Una confermata, l'altra rifiutata, nessun deadlock |
| T12 | PRO-04 | I | Storno dopo cambio di distinta e prezzi | Movimenti inversi agli originali |
| T13 | PRO-04 | I | Storno con prodotto già consegnato | `STORNO_NON_CONSENTITO`; rettifica solo con permesso |
| T14 | MAG-06 | I | Lotto incoerente | Rifiuto, nessun effetto parziale |
| T15 | SIM-01/02 | I | Variazioni virtuali e salvataggi | Checksum delle tabelle operative invariato |
| T16 | SIM-04 | U | A=2h, B=3h, C=1h dopo A e B | 4 h in parallelo, 6 h in serie |
| T17 | SIM-06 | I | Conversione con prezzi cambiati | Bozza nuova, differenze mostrate, nessuna conferma |
| T18 | ACQ-04 | I | Ordine 100, ricevimenti 40 + 60 | Due carichi, residuo 0, nessun doppio carico |
| T19 | VEN-04 | I | DDT + fattura differita | Una sola uscita (già verificato nelle prove vendite) |
| T20 | MAG-07 | I | Vendita di 3 kit | Scarico componenti × 3, kit mai a scorta |
| T21 | COS-02/03 | U | 2 h a 30 €/h | 60 €, nessun movimento di ore |
| T22 | COS-05 | U | Rack + 2 h extra | 5.591 €, scostamento +60 € |
| T23 | COS-01 | U | Costo componente assente | Avviso, `incompleto = true`, mai zero |
| T24 | PIA-03 | U | Dipendenza circolare | `DIPENDENZA_CICLICA` |
| T25 | Core | I | Modulo disattivato, chiamata diretta e interna | `MODULO_NON_ATTIVO`; funzioni base disponibili |
| T26 | Core | I | Id di un'altra azienda in lettura, scrittura, FK, SQL nativo | Mai visibile né collegabile (già verificato su fatture e PDF) |
| T27 | Migrazione | I | Dati prima/dopo backfill | Quantità e valori riconciliati per articolo/deposito |
| T28 | Integrazioni | I | Evento duplicato o fuori ordine | Nessun doppio effetto |
| T29 | Import | I | CSV con riga invalida e ciclo indiretto | Errori per riga, nessuna scrittura |
| T30 | E2E | Live | Preventivo → scenario → ordine → acquisto → produzione → consegna | Documenti collegati, quantità e costi coerenti |
| S01 | §9.8.4 | I | Riapertura e riemissione di un DDT | Documento di storno + nuovo documento; saldo come prima |
| S02 | §9.7 | U | Costo medio con carichi, scarichi, resi, giacenza a zero | Valori attesi della tabella di prova |
| S03 | §9.5 | I | Ordine confermato, consegna parziale, chiusura a saldo | Impegno consumato e rilasciato, `saldo.impegnato` coerente |
| S04 | §11.2 | API | Utente senza `COSTI_VEDI` | Nessun campo di costo o margine nella risposta |
| S05 | §6.2 | I | `DELETE` diretto su un documento confermato | Rifiutato dal trigger |
| S06 | §4.4 | Arch | Query nativa senza `tenant_id` | Test fallisce |
| S07 | §8.1 | Arch | Import di `dominio` di un altro modulo | Test fallisce |
| S08 | §11.2 | I | `PUT` dell'articolo senza `prezzoAcquisto` da utente senza `COSTI_VEDI` | Valore esistente conservato |
| S09 | §7.5 | API | `PUT` con `version` superata | `409 MODIFICA_CONCORRENTE` con `versionAttuale` |
| S10 | §8.2 | API | Anteprima e conferma della stessa produzione | Effetti dell'anteprima = movimenti registrati |

### 16.4 Test di concorrenza

Due thread con transazioni reali sul database embedded, sincronizzati con una barriera: confermano due
produzioni che consumano lo stesso componente con scorta per una sola; atteso un successo e un
`GIACENZA_INSUFFICIENTE`, nessun deadlock entro il timeout, saldo finale coerente con il registro.

### 16.5 Test di architettura

Finché ArchUnit non è disponibile offline, un test JUnit legge i sorgenti e controlla gli `import`:

- `it.sga.<modulo>.(app|dominio|web)` non è importato da altri moduli;
- `it.sga.motori` non importa `org.springframework`, `jakarta.persistence` né altri pacchetti `it.sga`;
- `it.sga.simulazione` importa da altri moduli solo `api` di tipo query e i comandi di conversione;
- le stringhe SQL native (`jdbc.query`, `@Query(nativeQuery = true)`) contengono `tenant_id`.

### 16.6 Definizione di completamento

Una funzionalità è completa quando: requisito implementato; test unitari, di integrazione e API pertinenti
verdi; funzionamento con i moduli assenti verificato; storico e permessi rispettati; manuale d'uso e API
(README/OpenAPI) aggiornati; prova dal vivo eseguita. La sola schermata non basta.

---

## 17. Predisposizione MRP ed estensioni future

### 17.1 Cosa si prepara ora

| Dato o contratto | Dove | Uso nell'MRP |
|---|---|---|
| Distinte versionate con validità, quantità base, scarti, alternative, fantasmi | MAG | Esplosione temporale coerente |
| Unità e conversioni | ANA | Netting nella stessa unità |
| Saldi, impegni, lotti bloccati | MAG | Disponibilità di partenza senza doppi conteggi |
| `DomandaQuery.aperte` (ordini clienti, richieste di produzione con date e residui) | VEN, PRO | Domanda per periodo |
| `ArriviQuery.previsti` (ordini fornitore, produzioni confermate non completate) | ACQ, PRO | Forniture aperte |
| `lead_time_giorni`, `lotto_minimo`, `lotto_multiplo`, `scorta_sicurezza`, `approvvigionamento` | ANA | Date e quantità proposte |
| Richieste di produzione e d'acquisto con fonte | PRO, ACQ | Destinazione delle proposte, da approvare |
| Calendari | PIA | Giorni lavorativi |

### 17.2 Cosa non si costruisce ora

Netting temporale globale, ordini pianificati automatici, riprogrammazione automatica, capacità finita,
MES. Il futuro MRP sarà un modulo nuovo (`it.sga.mrp`) che usa i motori (esplosione `OPERATIVA` per
periodo), legge domanda e forniture dalle query esistenti e produce **proposte** (richieste di produzione e
d'acquisto) con lo stesso flusso di approvazione.

### 17.3 Altri punti di estensione

- **Varianti configurabili**: righe di distinta con condizione su attributi (nuova colonna, motore esteso).
- **Commesse**: `fonte_tipo = COMMESSA` su impegni, produzioni e acquisti; costi per commessa in COS.
- **Personale**: le tariffe di manodopera possono puntare a una risorsa/persona.
- **Valute**: listini fornitore già con valuta; cambio datato in COS.
- **Estrazione di un modulo**: i contratti `api` sono il confine; un modulo può passare a servizio separato
  sostituendo l'implementazione in-process con un client remoto e l'outbox come trasporto.

---

## 18. Roadmap implementativa

Ordine per dipendenze. Le stime si fanno dopo l'approvazione delle decisioni di M0. Le voci della
[ROADMAP](../../ROADMAP.md) esistente sono collocate nelle milestone.

| Milestone | Contenuto | Dipende da | Criterio di uscita |
|---|---|---|---|
| **M0 · Basi del lavoro** | Repository git con primo commit come baseline (oggi assente, Q22); approvazione di questo documento, delle decisioni D01–D16 e delle risposte alle domande aperte bloccanti; test d'integrazione con PostgreSQL embedded; test di architettura in modalità avviso; script delle prove dal vivo versionati in `tests/api/`; fixture rack; azienda `collaudo` ripristinabile | — | Decision log approvato, pipeline di test pronta |
| **M1 · Fondamenta** | Cataloghi (`GET /api/cataloghi`); unità e conversioni; natura/ruolo/tracciabilità degli articoli (backfill); licenze per azienda; ruoli estesi e permessi per azione (profilo per azienda, §8.2); `COSTI_VEDI`; `version` in tutti i DTO modificabili; idempotenza (facoltativa sugli endpoint esistenti); outbox; storico modifiche; correlazione | M0 | Articoli esistenti classificati senza perdite; T01, T25, T26, S04, S08, S09 verdi |
| **M2 · Distinta e motori** | Motori puri (unità, esplosione, fabbisogni, costi, grafi, tempi) che sostituiscono i calcoli di `DistintaBaseService` senza cambiare i risultati attuali; stati e validità delle distinte; quantità base; righe NOTA/COSTO/PER_LOTTO; alternative; kit e fantasmi; tariffe datate; politica di costo base | M1 | Stessi risultati delle API attuali sui dati demo; T02–T06, T16, T21, T23 verdi |
| **M3 · Registro di magazzino e produzione** | Documenti e righe immutabili; saldi con lock; impegni espliciti; lotti e matricole; costo medio ponderato; storni al posto delle cancellazioni (DDT, fatture, movimenti manuali); ordini di produzione bozza/conferma/storno; produzione rapida come facciata; richieste di produzione | M2 | T07–T14, T19, T20, T27, S01–S03, S05 verdi; riconciliazione dei saldi |
| **M4 · Simulazione** | Schema `simulazione`, scenari e revisioni, variazioni, processi e dipendenze, confronto, conversione | M2 (M3 per le conversioni in produzione) | T15–T17 verdi, revisioni riproducibili |
| **M5 · Acquisti** | Listini fornitore; richieste da fabbisogno e sottoscorta; ordini fornitore con stampa; ricevimenti e resi; abbinamento con le fatture d'acquisto; import XML delle fatture passive (ROADMAP 3.2) | M3 | T18 verde; nessun doppio carico |
| **M6 · Vendite complete** | Listini e sconti (ROADMAP 2.3); costo e margine congelati; impegni; kit in consegna; richiesta di produzione; resi da cliente | M3, COS base | T30 parziale (senza PIA), S04 verde |
| **M7 · Pianificazione** | Attività, dipendenze, Gantt in sola lettura con azioni da finestra, calendari, proposte di data, criticità; trascinamento dopo | M3, M5, M6 | T24 verde; date coerenti con i documenti |
| **M8 · Costi avanzati** | Costi standard per periodo, consuntivi, scostamenti scomposti, valorizzazione inventariale vs gestionale, analisi e report | M3–M6 | T22 verde, riconciliazione valore di magazzino |
| **M9 · Rilascio** | Docker e docker-compose, backup con ripristino provato, collegamento SDI con intermediario, prestazioni, pilota, manuale completo | M1–M8 (Docker e backup anche prima, appena pronti) | T30 completo, gate di qualità del Master Plan |
| **Futuro · MRP** | §17 | M3, M5, M6, M7 | Nuovo perimetro approvato |

**Binario parallelo "Amministrazione"** (indipendente dai sette moduli): scadenzario, incassi, RiBa/SDD e
solleciti (ROADMAP 2.4); liquidazione IVA completa; correzione degli esiti SDI. Si può svolgere tra una
milestone e l'altra.

**Prima vertical slice** (Master Plan cap. 14): articolo con unità → distinta rilasciata → fabbisogno e costo
dai motori → bozza di produzione → conferma → storno. Copre M1 (parte), M2 e M3 (parte) e si mostra
funzionante prima di aprire Simulazione e Acquisti.

### 18.1 Effetto sulla ROADMAP attuale

Il prossimo lavoro previsto era il punto 2.3 (listini e sconti). Seguendo il Master Plan conviene invece
partire da **M0 e M1**, perché listini e ordini fornitore hanno bisogno di unità e conversioni (prezzo per
confezione) e i nuovi moduli hanno bisogno del registro di magazzino affidabile. I listini restano in M6, ma
si possono anticipare dopo M1 se serve commercialmente: il loro modello non dipende da M2–M3.

### 18.2 Strategia di migrazione dei dati

1. Backup e query di riconciliazione "prima" (quantità e valore per articolo/deposito, documenti per stato).
2. Migrazioni additive; backfill con regole esplicite (§18.3); nessun movimento storico modificato.
3. Nuovo codice dietro impostazione per azienda dove il comportamento cambia (es. impegni espliciti);
   attivazione prima sull'azienda di collaudo, poi sulla demo, poi sulle aziende reali.
4. Riconciliazione "dopo"; differenze spiegate o corrette prima di procedere.
5. Rimozione dei campi obsoleti (`articolo.tipo`, `unita_misura` testo, `distinta_base.attiva`,
   `movimento_magazzino.fattura_id/ddt_id`) solo dopo l'accettazione.

### 18.3 Mappatura dei tipi di articolo esistenti

| `tipo` attuale | `natura` | `ruolo` | `gestione_scorta` |
|---|---|---|---|
| MATERIA_PRIMA | BENE | ACQUISTATO | come `gestito_a_magazzino` |
| MERCE | BENE | ACQUISTATO | come `gestito_a_magazzino` |
| SEMILAVORATO | BENE | PRODOTTO | come `gestito_a_magazzino` (se falso → FANTASMA) **[DA DECIDERE D05]** |
| PRODOTTO_FINITO | BENE | PRODOTTO | come `gestito_a_magazzino` |
| SERVIZIO | SERVIZIO | ACQUISTATO | falso |

---

## 19. Rischi e decisioni progettuali

### 19.1 Decisioni da approvare

Le D01–D12 sono quelle del Master Plan, con la proposta per SGA; D13–D16 sono specifiche di SGA.

| ID | Quando | Decisione | Proposta | Da coinvolgere |
|---|---|---|---|---|
| D01 | M0 | Pacchetti commerciali | §11.4: Base (magazzino, distinta, produzione rapida, costo base) + 6 moduli + Amministrazione | Product owner |
| D02 | M0 | Proprietà dei dati dell'articolo; costo del finito oggi scritto nel prezzo d'acquisto | ANA proprietario; la produzione non scrive più l'anagrafica; il costo va nel registro e in COS | Magazzino + sviluppo |
| D03 | M1 | Natura e ruolo separati; classificazione dei dati esistenti | §6.3 e §18.3 | Magazzino |
| D04 | M2 | Validità delle versioni, distinte per deposito, rilascio, versioni non attive esistenti | Validità senza sovrapposizioni; distinta per deposito facoltativa; versioni non attive → OBSOLETA se usate, altrimenti BOZZA | Magazzino + Produzione |
| D05 | M2 | Semilavorati fisici o virtuali; scorta prima dell'esplosione | Ruolo PRODOTTO = fisico (scorta prima, residuo prodotto); FANTASMA = virtuale | Produzione |
| D06 | M2 | Scarto, arrotondamenti, lotti | Scarto come maggiorazione (come oggi); arrotondamento sul totale riga nell'unità di prelievo; N dichiarato o `ceil(Q/lotto_standard)` | Produzione + Magazzino |
| D07 | M2/M3 | Costi capitalizzati nel valore del finito | Materiali + lavorazioni (comportamento attuale), indiretti solo gestionali | Amministrazione + controller |
| D08 | M3 | Impegni, sottozero, costo medio per azienda o deposito, retrodatazioni, valore iniziale | Impegno automatico alla conferma d'ordine; sottozero vietato (impostazione esistente); costo medio per azienda; retrodatazioni solo nel mese aperto; valore iniziale ricostruito dai movimenti | Magazzino + amministrazione |
| D09 | M4 | Fedeltà e autonomia della simulazione; utente DB dedicato | Dati reali in lettura o manuali; conversioni in bozza; utente DB dedicato in fase 2 | Product owner + Produzione |
| D10 | M5/M6 | Documento che movimenta, kit, resi, parziali | Carico al ricevimento, scarico al DDT (o fattura immediata senza DDT, come oggi); kit esploso in consegna; resi come documenti collegati | Acquisti + Vendite + Magazzino |
| D11 | M7 | Calendari, precedenze, sincronizzazione date | Calendario aziendale + eccezioni; dipendenze fine-inizio; date dei documenti cambiate solo con proposta applicata | Pianificazione |
| D12 | M0/M9 | Stack, ambienti, prestazioni, RPO/RTO, rollout | Stack attuale; soglie §2.4; RPO 24 h / RTO 4 h; rollout collaudo → demo → pilota | Responsabile tecnico |
| D13 | M1 | Più ruoli per utente nella stessa azienda | Sì (unione dei permessi); oggi un ruolo per azienda | Product owner |
| D14 | M3 | Saldo materializzato con lock oppure lock consultivo senza tabella saldi | Tabella `saldo_magazzino` (anche per le prestazioni), riconciliata dal registro | Sviluppo |
| D15 | M1 | Riferimenti polimorfici (`fonte_tipo/fonte_id`) contro una FK per ogni tipo di documento | `fonte_tipo/fonte_id` con le tre garanzie del §6.2 | Sviluppo |
| D16 | M0 | Librerie di verifica dei confini (ArchUnit, Spring Modulith) da scaricare | ArchUnit quando la rete è disponibile; fino ad allora test sugli `import` | Sviluppo |

### 19.2 Rischi

| Rischio | Probabilità | Impatto | Mitigazione |
|---|---|---|---|
| Regressioni nel passaggio ai motori puri | Media | Alto | M2 deve riprodurre i risultati attuali sui dati demo prima di cambiare regole; confronto automatico vecchio/nuovo |
| Doppio carico/scarico o corse concorrenti | Media | Alto | Proprietario unico del registro, lock ordinati, idempotenza a due livelli, T10/T11/S01 |
| Costi incoerenti o storico alterato | Media | Alto | Snapshot, fonti esplicite, costo mancante ≠ zero, riconciliazione del valore di magazzino |
| La simulazione modifica dati reali | Bassa | Alto | Schema separato, dipendenze verificate, T15, utente DB dedicato |
| Dipendenze commerciali non volute (modulo che richiede un altro) | Media | Medio | Selettori con implementazione "assente", test con moduli spenti (T25) |
| Migrazione dei dati esistenti (classificazione articoli, costo medio iniziale) | Alta | Medio | Regole di backfill approvate (D03, D08), riconciliazione prima/dopo, azienda di collaudo |
| Crescita della complessità per un team piccolo | Alta | Medio | Vertical slice, milestone con criterio d'uscita, nessun modulo aperto prima che il precedente sia stabile |
| Ambiente locale fragile (Docker non funzionante, file temporanei cancellati) | Alta | Medio | Test d'integrazione con PostgreSQL embedded indipendente da Docker; CI su server con Docker (M9) |
| Prestazioni del ricalcolo del costo medio con retrodatazioni | Media | Medio | Retrodatazioni limitate (D08), ricalcolo per articolo sotto lock, test di carico in M3 |
| Gantt con trascinamento costoso senza librerie d'interfaccia | Alta | Medio | Vista in sola lettura e azioni da finestra in M7, trascinamento dopo (§14.3) |
| Rottura dei client esistenti per cambi di forma delle API (stringhe al posto di numeri, array diventati pagine, header obbligatori) | Media | Alto | Numeri JSON, array invariati, `Idempotency-Key` e `version` facoltativi durante il passaggio, rilasci coordinati (§7.4, §7.5, §8.2) |
| Frontend e backend disallineati sulle etichette e sul manuale | Media | Basso | Codici d'errore stabili, dizionario dei campi, regola del manuale per modulo già in uso |

### 19.3 Dove il progetto si discosta dal Master Plan

Il Master Plan è il riferimento funzionale, non un vincolo tecnico. Nei punti seguenti il progetto propone
una soluzione diversa o più precisa.

| # | Master Plan | Proposta | Vantaggi | Svantaggi |
|---|---|---|---|---|
| A1 | Articolo di proprietà del Magazzino (cap. 05) | Anagrafiche comuni (ANA) come modulo a sé, nel pacchetto Base | Vendite e Acquisti senza Magazzino hanno comunque il catalogo, come chiede lo stesso Master Plan (cap. 07); nessuna dipendenza commerciale da MAG | Un modulo in più da gestire; MAG non è più "proprietario" dell'articolo |
| A2 | Disponibilità come query sui movimenti | Saldo materializzato (`saldo_magazzino`) aggiornato nella stessa transazione e riconciliato dal registro | Lock di riga per la concorrenza (T11), letture veloci | Dato derivato da tenere coerente: serve un controllo di riconciliazione |
| A3 | Eventi asincroni con outbox "se necessario" | Comandi sincroni per tutto ciò che tocca quantità e documenti; eventi solo per viste e analisi, con outbox solo per chi non può perderli | Atomicità semplice in un monolite; nessuna infrastruttura di messaggistica | Accoppiamento a tempo di esecuzione tra moduli; un'estrazione futura richiederà di rivedere i comandi |
| A4 | Contratti con nomi inglesi (`GetBom`, `CalculateRequirements`) | Interfacce Java in italiano (`DistinteQuery`, `RegistroComandi`) coerenti con il codice esistente | Un solo vocabolario per codice, API, messaggi e manuale | Traduzione rispetto al Master Plan, da mantenere nella tabella del §8.1 |
| A5 | Riferimenti polimorfici da evitare senza strategia | `fonte_tipo/fonte_id` con tre garanzie (CHECK, comando del proprietario, documenti non cancellabili + riconciliazione) | Lo schema di MAG non dipende dalle tabelle di tutti gli altri moduli; nuovi tipi di fonte senza migrazioni sulle tabelle esistenti | Integrità non garantita da una FK; serve il controllo di riconciliazione (alternativa: una colonna FK per tipo, più sicura ma più rigida) |
| A6 | Simulazione separata (modalità non definita) | Schema PostgreSQL separato con input e risultati congelati in JSON | Riproducibilità totale, nessuna FK verso i dati reali, separazione verificabile anche con i permessi del database | Il JSON è meno interrogabile con SQL; formato da versionare |
| A7 | "Libreria di calcolo condivisa tra i due progetti, se possibile" | Motori puri come pacchetto senza dipendenze; estrazione in un modulo Maven separato solo se esiste davvero un secondo progetto (Q01) | Nessuna complessità di build finché non serve | Se il secondo progetto esiste, l'estrazione va fatta subito in M2 |
| A8 | Gantt e calendario (PIA-01) | Gantt prima in sola lettura con azioni da finestra, trascinamento dopo | Riduce il pezzo più costoso dell'interfaccia | Esperienza d'uso meno immediata nel primo rilascio |
| A9 | Otto ruoli (cap. 09) | Ruoli fissi estesi a dieci, più ruoli per utente, permessi per azione | Conserva la scelta già presa (ruoli fissi) e copre le piccole aziende | Più combinazioni da testare |
| A10 | Costo medio senza indicazione del livello | Costo medio per azienda (non per deposito) | Più semplice e coerente con la valutazione civilistica tipica | Non rappresenta costi diversi tra stabilimenti (dipende da Q08, Q14) |
| A11 | Calcolo base del costo "nel Magazzino" | Calcolo base nel modulo Costi, senza licenza; MAG non dipende da COS | Un solo motore di costo; nessun ciclo MAG ↔ COS | Le API dei costi della distinta passano a un controller del modulo COS (stesso percorso) |

### 19.4 Decisioni già prese (non da rivalutare)

- Monolite modulare in Spring Boot e PostgreSQL; frontend separato che usa solo API REST con token Bearer.
- Ruoli fissi per azienda; permessi restituiti come dati.
- Multi-azienda con `tenant_id` e FK composite.
- Numerazione senza buchi con controllo cronologico; documenti fiscali numerati all'emissione.
- Fattura differita dai DDT senza secondo scarico di magazzino.
- Intermediario SDI da scegliere (connettore generico + simulatore); installazione con Docker sul server
  dell'azienda.
- Manuale d'uso in `docs/manuale/` aggiornato a ogni modifica visibile.
