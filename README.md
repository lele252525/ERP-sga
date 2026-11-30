# SGA – Sistema Gestionale Aziendale

Gestionale multi-azienda con **distinta base**, **controllo magazzino**, **vendite** (offerte, ordini,
DDT), **fatturazione elettronica** (FatturaPA / SDI), **prima nota e contabilità minima**.

Il **manuale d'uso** per chi lavora con il gestionale è in [docs/manuale/](docs/manuale/README.md): un
capitolo per modulo. Ogni modulo nuovo ha il suo capitolo e ogni modifica visibile all'utente si riporta
nel capitolo corrispondente, nello stesso lavoro.

La **presentazione del prodotto** per chi deve valutare il gestionale (moduli, punti di forza,
architettura, limiti, prossimi passi e percorso di demo) è in
[docs/presentazione-sga.html](docs/presentazione-sga.html): si apre con il browser.

```
SGA -nuovo/
├── docs/       manuale d'uso per gli utenti (un capitolo per modulo)
├── database/   PostgreSQL 18: migrazioni Flyway, dati demo, docker-compose
├── backend/    Java 25 + Spring Boot 4.1 (REST API)
└── frontend/   React 19 + Vite + TypeScript
```

## Requisiti

| Strumento | Versione |
|-----------|----------|
| JDK       | **25** (es. Eclipse Temurin 25) |
| Maven     | 3.9+ |
| Node.js   | 22+ |
| Docker    | per PostgreSQL in sviluppo (oppure un PostgreSQL 16+ installato) |

## Avvio in sviluppo

```bash
# 1. Database
cd database && docker compose up -d

# 2. Backend (crea lo schema e carica i dati demo) -> http://localhost:8080
cd backend && mvn spring-boot:run

# 3. Frontend -> http://localhost:5173
cd frontend && npm install && npm run dev
```

Documentazione API (Swagger): http://localhost:8080/swagger-ui.html

In sviluppo vengono create due aziende demo: **demo** (con articoli, distinte, giacenze) e
**seconda-azienda** (vuota) per verificare l'isolamento multi-tenant. Si cambia azienda dal
selettore in alto a destra.

Utenti demo (solo sviluppo), password per tutti `SgaDemo2026`:

| Utente | Ruolo |
|--------|-------|
| `admin` | super-amministratore (tutte le aziende) |
| `amministratore` | Amministratore su demo |
| `amministrazione` | Amministrazione e contabilità su demo, Sola lettura su seconda-azienda |
| `commerciale` | Commerciale su demo |
| `produzione` | Produzione e magazzino su demo |
| `lettura` | Sola lettura su demo |

## Ambienti

| Ambiente | Backend (`SPRING_PROFILES_ACTIVE`) | Frontend | Database |
|----------|-------------------------------------|----------|----------|
| Sviluppo | `dev` (default) — dati demo, tenant di default `demo` | `npm run dev` (`.env.development`) | `sga_dev` |
| Test     | `test` | `npm run build:test` (`.env.test`) | `sga_test` |
| Produzione | `prod` — tutto da variabili d'ambiente | `npm run build` (`.env.production`) | `DB_URL` |

Variabili di produzione del backend: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `CORS_ALLOWED_ORIGINS`,
`SDI_CANALE`, `SDI_CARTELLA_OUTPUT`, `SDI_ID_TRASMITTENTE`, `API_DOCS_ENABLED`, `SGA_ADMIN_USERNAME`,
`SGA_ADMIN_PASSWORD` (super-amministratore creato al primo avvio; senza password ne viene generata una
casuale, scritta una sola volta nel log), `SGA_DURATA_SESSIONE` (default 12h), `SGA_INATTIVITA_MASSIMA` (default 2h).

## Multi-tenant

- **Strategia**: database e schema condivisi, colonna `tenant_id` su ogni tabella.
- **Backend**: il `TenantFilter` legge l'header `X-Tenant-ID`; Hibernate (`@TenantId`) filtra
  automaticamente ogni query e valorizza `tenant_id` in inserimento.
- **Database**: chiavi esterne composte `(tenant_id, id)` → impossibile collegare dati di aziende diverse.
- **Nuova azienda**: `POST /api/admin/tenants` (o Impostazioni → Aziende) crea il tenant e lo
  inizializza (deposito principale + piano dei conti).
- **Accesso**: l'utente deve essere abilitato all'azienda dell'header (altrimenti 403
  `AZIENDA_NON_ABILITATA`); senza header si usa la sua unica azienda.

## Accesso, ruoli e tracciabilità

Il backend è **solo API REST, indipendente dal frontend**: qualunque interfaccia (quella attuale, una
personalizzata, un'app, un altro programma) usa lo stesso contratto, documentato in Swagger.

- **Login**: `POST /api/auth/login` → token opaco da inviare in ogni richiesta con
  `Authorization: Bearer <token>`. Nessun cookie. La sessione scade dopo 2 ore di inattività e comunque
  12 ore dopo il login; `POST /api/auth/logout` la chiude subito. Nel database si salva solo l'hash del token.
- **Password**: BCrypt; almeno 10 caratteri con lettere e cifre. Le password provvisoriamente assegnate
  vanno cambiate al primo accesso (fino ad allora le API rispondono 403 `CAMBIO_PASSWORD_RICHIESTO`).
  Dopo 5 tentativi errati l'account si blocca per 15 minuti.
- **Ruoli fissi per azienda**: Amministratore, Amministrazione e contabilità, Commerciale, Produzione e
  magazzino, Sola lettura. La matrice dei permessi per modulo è in `Permessi.java` e arriva ai client in
  `GET /api/auth/me`, così l'interfaccia mostra solo ciò che è consentito. Il super-amministratore gestisce
  aziende e utenti di tutte le aziende (`/api/admin/**`).
- **Gestione utenti**: `/api/utenti` (amministratore dell'azienda), `/api/admin/utenti` (super-amministratore).
- **Tracciabilità**: ogni record ha `created_by` / `updated_by`; il **registro attività**
  (`/api/registro-attivita`) conserva accessi, accessi falliti e ogni operazione di modifica con esito.
- **Errori**: ogni risposta d'errore ha un campo `codice` stabile (es. `SESSIONE_SCADUTA`,
  `PERMESSO_NEGATO`, `DATI_NON_VALIDI`, `GIACENZA_INSUFFICIENTE`, `DOCUMENTO_NON_MODIFICABILE`,
  `CONVERSIONE_MANCANTE`, `MODULO_NON_ATTIVO`), elencati in `CodiceErrore.java`.
- **Moduli attivi per azienda (licenze)**: i moduli licenziabili (`Modulo.isLicenziabile()`: processi,
  distinta, produzione, magazzino, vendite, DDT, fatturazione, contabilità) si usano solo se attivi e non
  scaduti per l'azienda (tabella `azienda_modulo`). Il controllo è sul server a ogni richiesta (403
  `MODULO_NON_ATTIVO`); in `GET /api/auth/me` i moduli non attivi hanno livello `NESSUNO`. Gestione:
  `GET/PUT /api/admin/tenants/{id}/moduli` (super-amministratore), consultazione `GET /api/azienda/moduli`.

## Moduli

### Anagrafiche
Articoli, clienti/fornitori e **anagrafica dei processi** (lavorazioni): codice, descrizione, reparto,
processo interno a **costo orario** oppure **esterno** (terzista) a **costo per pezzo**. Un processo usato
in un ciclo non si elimina: si disattiva.

**Categorie degli articoli** (`/api/categorie-articoli`, V14): albero per azienda di **macro
categorie** (livello 1) e categorie, fino a 5 livelli. `GET` restituisce l'albero con il numero di
articoli diretti e di tutto il ramo, `GET /elenco` l'elenco piatto con il percorso (per le tendine).
Una categoria non va sotto se stessa né sotto una sua sottocategoria (controllo anche con trigger nel
database); spostandola si sposta il ramo; sotto un ramo disattivato non si aggiungono categorie né si
assegnano articoli; si elimina solo se vuota. L'articolo ha `categoriaId` (con `categoriaPercorso`,
`macroCategoriaId`, `macroCategoria` in lettura); `GET /api/articoli?categoriaId=` filtra tutto il ramo,
`senzaCategoria=true` gli articoli da classificare.

**Unità di misura** (`/api/unita-misura`): elenco per azienda (15 unità preparate alla creazione) con
dimensione e decimali; conversioni generali tra unità della stessa dimensione
(`/api/unita-misura/conversioni`, es. 1 KG = 1000 G) e conversioni proprie dell'articolo
(`/api/articoli/{id}/conversioni`, es. 1 CF = 100 PZ). L'unità dell'articolo è la sua **unità base**
(FK su `unita_misura`): deve esistere e non si cambia quando l'articolo ha movimenti o è in una distinta.

### Distinta base
Distinte multilivello con **versioni a stati** (`BOZZA` → `RILASCIATA` → `OBSOLETA`, una sola rilasciata
per articolo): solo la bozza si modifica o si elimina; il rilascio (`POST /{id}/rilascia`, alias storico
`/attiva`) controlla la struttura e rende la versione immutabile (anche con trigger nel database);
`POST /{id}/nuova-versione` crea la copia in bozza. Righe con **unità propria** convertita nell'unità base
del componente (fattore fissato al salvataggio), scarto %, controllo dei riferimenti circolari, **ciclo di
lavorazione** (fasi con processo, attrezzaggio in minuti per lotto e ciclo in minuti per pezzo), **lotto
standard**, analisi **Costi** (materiali + lavorazioni interne/esterne) e **Tempi** (per fase e per reparto)
su tutti i livelli, esplosione con **costo standard**, analisi **fabbisogni** vs giacenze e impegnato,
**dove usato**. Il costo dei materiali segue la **politica di costo** dell'azienda (`tenant.politica_costo`:
`ANAGRAFICA`, `ULTIMO_ACQUISTO`, `MEDIO_PONDERATO`; se manca il dato vale il prezzo d'acquisto).

Allineata alla dispensa *La distinta base* (V13, dettaglio in
[docs/progettazione/05-allineamento-dispensa-distinta.md](docs/progettazione/05-allineamento-dispensa-distinta.md)):
- **distinta combinata**: ogni riga vale per la vista `TECNICA`, `PRODUZIONE` o `TUTTE`;
  `GET /{id}/esplosione?vista=TECNICA`;
- **distinta per opzioni**: gruppi di varianti, accessori facoltativi, parametri numerici con
  intervallo, vincoli `ESCLUDE`/`RICHIEDE`; `GET /{id}/opzioni` (questionario), `GET /{id}/configura`
  (calcolo), `?completa=true` sull'esplosione; l'ordine di produzione accetta la `configurazione`;
- **fantasmi**: semilavorati non gestiti a magazzino con distinta, attraversati da produzione,
  fabbisogni e costi;
- **codici fittizi** (`tipo = FITTIZIO`): distinte di pianificazione per famiglia, super bill e
  modulari con coefficienti d'uso;
- analisi di struttura: `GET /{id}/riepilogo` (esplosione per codice, profondità, a pettine o complessa,
  profilo di numerosità, lead time cumulativo), `/livelli` (low-level code), `/implosione/{articoloId}`,
  `/eliminazione/{articoloId}` (componenti esclusivi), `/duplicati`, `/piano-fabbisogni` (lordo e netto di
  più prodotti, arrotondato al lotto di riordino);
- articolo: `famiglia`, `leadTimeGiorni`, `lottoRiordino`, `fornitoreId`; fasi con `attrezzature`.

Categorie degli articoli nella distinta (V14): `GET /api/distinte-base?categoriaId=&senzaCategoria=`
filtra l'elenco per ramo; righe, nodi dell'esplosione, riepilogo e piano dei fabbisogni riportano la
categoria; `GET /{id}/costi` ha `categorie`, il costo dei materiali per macro categoria (con
percentuale e dettaglio per categoria, i materiali senza categoria in una voce finale).

### Ordini di produzione
`/api/produzione`: **bozza** dalla versione rilasciata della distinta (copia dei componenti, numerazione
annuale, componenti **impegnati** nel deposito, quantità effettive modificabili), **conferma** atomica
(`POST /{id}/conferma`: lock dei saldi, scarico dei componenti al costo medio, carico del prodotto al costo
consuntivo = materiali prelevati + fasi del ciclo) e **storno** con motivo (`POST /{id}/storno`: movimenti
opposti collegati). La "produzione rapida" `POST /api/distinte-base/{id}/produzione` crea e conferma un
ordine in un'unica operazione. Confermati e stornati non si modificano né si eliminano (trigger).

### Controllo magazzino
Più depositi; **registro dei movimenti immutabile**: nessun `UPDATE`/`DELETE` (trigger), gli errori si
correggono con lo **storno** collegato all'originale (`POST /movimenti/{id}/storno`; il vecchio `DELETE`
registra lo storno). Riaprire DDT e fatture o stornare un ordine di produzione registra gli storni.
**Saldi per articolo e deposito** (`saldo_magazzino`) e **costo medio ponderato per articolo**
(`valore_articolo`) aggiornati dal database nella stessa transazione di ogni movimento: ogni scarico blocca
il saldo (`SELECT … FOR UPDATE`, in ordine di id nei documenti con più righe), quindi scarichi
contemporanei non superano mai la giacenza. **Impegni espliciti per deposito** (`impegno`, `GET
/impegni`) registrati da ordini clienti e ordini di produzione in bozza, giacenza **disponibile**,
**sottoscorta**, valorizzazione al costo medio, **inventario** con rettifiche, `GET /riconciliazione`
(differenze tra saldi e movimenti: attesa lista vuota), blocco delle giacenze negative (configurabile
con `sga.magazzino.consenti-giacenza-negativa`).

### Vendite: offerte, ordini clienti, DDT
Flusso **offerta → ordine cliente → DDT → fattura differita**, oppure **ordine → fattura immediata**.

- **Offerte** (`/api/offerte`): numerate alla creazione, validità, stati bozza / inviata / accettata /
  rifiutata (con motivo). `POST /api/offerte/{id}/ordine` accetta l'offerta e genera l'ordine con le
  stesse righe e gli stessi prezzi.
- **Ordini clienti** (`/api/ordini-clienti`): riferimento all'ordine d'acquisto del cliente, data di
  consegna per ordine e per riga, **quantità evasa e residua** per riga, stato calcolato (aperto, parziale,
  evaso) oppure annullato. Le righe si modificano per id: una riga già consegnata non si toglie e non
  scende sotto l'evaso, si **chiude a saldo**. `GET /api/ordini-clienti/righe-da-evadere` è il portafoglio
  ordini, con la giacenza di ogni articolo.
- **DDT** (`/api/ddt`): bozza (anche dagli ordini con `POST /api/ddt/da-ordini`), causale del trasporto,
  luogo di destinazione, vettore, porto, aspetto dei beni, colli e pesi. L'**emissione** assegna il numero
  (controllo cronologico, nessun buco), **scarica il magazzino** ed evade gli ordini; non si consegna più
  del residuo. Un DDT emesso e non fatturato si riapre mantenendo il numero (lo scarico viene stornato).
- **Impegni**: a ogni modifica, consegna, fattura, chiusura o annullamento l'ordine allinea l'impegno del
  residuo nel suo deposito (o nel predefinito) con un comando del magazzino; il magazzino non legge più
  le tabelle delle vendite.
- **Fatture dai documenti**: `POST /api/fatture/da-ddt` raccoglie i DDT di vendita dello stesso cliente e
  dello stesso mese in una **fattura differita TD24** (con `DatiDDT` nell'XML e senza un secondo scarico di
  magazzino); `POST /api/fatture/da-ordini` crea la fattura immediata del residuo degli ordini.
  L'evasione degli ordini si ricalcola a ogni emissione e riapertura di DDT e fatture.

Permessi: modulo **Vendite** (offerte e ordini) in scrittura per amministrazione e commerciale, in lettura
per produzione; modulo **DDT** in scrittura anche per produzione e magazzino.

### Fatturazione elettronica
Bozze → **emissione** (numerazione senza buchi, controllo cronologico, XML **FatturaPA FPR12**,
bollo virtuale, scarico magazzino, scrittura contabile) → **invio SDI** → esiti (consegnata /
mancata consegna / scarto) → **riapertura** delle scartate. Note di credito (TD04) con reso a magazzino;
note di credito e di debito indicano la fattura rettificata (`fatturaCollegataId`, oppure numero e data
per le fatture precedenti al gestionale), riportata nell'XML in `DatiFattureCollegate`.

### Stampe PDF
Il backend genera i PDF dei documenti con **Apache PDFBox** (font standard, nessun file esterno), con
logo e dati dell'azienda, più pagine con testata ripetuta, "Pagina x di y" e filigrana per le bozze:

| API | Documento |
|---|---|
| `GET /api/offerte/{id}/pdf` | Offerta, con spazio per l'accettazione del cliente |
| `GET /api/ordini-clienti/{id}/pdf` | Conferma d'ordine |
| `GET /api/ddt/{id}/pdf` | Documento di trasporto (senza prezzi), dati del trasporto e firme |
| `GET /api/fatture/{id}/pdf` | Copia di cortesia di fatture, fatture differite e note di credito/debito |

Il PDF si apre nel browser (`inline`); con `?scarica=true` si scarica. Il permesso è quello di
consultazione del documento. Il logo si gestisce con `GET/PUT/DELETE /api/azienda/logo`: il `PUT`
riceve il file come corpo della richiesta (`Content-Type: image/png` o `image/jpeg`, massimo 1 MB);
il `GET` restituisce 204 se il logo non c'è.

Il canale SDI è un'interfaccia (`SdiGateway`): oggi salva l'XML su disco (`sdi-out/`) per il
caricamento manuale sul portale *Fatture e Corrispettivi*; per l'invio automatico va aggiunta
un'implementazione verso un intermediario accreditato (Aruba, InfoCert, ...).

### Prima nota e contabilità minima
Piano dei conti semplificato, partita doppia con controllo di quadratura e protocollo annuale,
registrazioni automatiche (fatture vendita, incassi, fatture fornitori, pagamenti), prima nota di
cassa/banca con saldo progressivo, bilancio di verifica con risultato d'esercizio, registri IVA
vendite/acquisti e **liquidazione IVA** mensile/trimestrale (riporto credito, soglia 25,82 €,
interessi 1%).

## Test

```bash
cd backend && mvn test
```
