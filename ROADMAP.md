# SGA – Roadmap verso un ERP completo

Elenco delle funzioni da realizzare, raggruppate per area e in ordine di priorità.
Si aggiorna a ogni modulo completato: spuntare la casella e annotare la data.

**Legenda:** `[x]` fatto · `[~]` in corso · `[ ]` da fare.
Per ogni attività: **B** = backend, **DB** = database, **F** = frontend.

**Regole di lavoro**
- Il backend espone solo API REST (contratto OpenAPI su `/v3/api-docs`). Il frontend si può sostituire o personalizzare senza modificare il backend.
- Ogni nuovo modulo dichiara il suo prefisso API in `Modulo` e i livelli dei ruoli in `Permessi`.
- Ogni modulo nuovo comprende le migrazioni Flyway, i dati demo, i test e il paragrafo nel README.
- Ogni modifica alle API va comunicata alla sessione frontend prima che sviluppi le schermate.

> **24/11/2026 — Progetto tecnico ERP (da approvare).** Il [Master Plan ERP v1.0](docs/masterplan_erp_v1.0.html) è
> stato analizzato e tradotto nella [documentazione di progettazione](docs/progettazione/README.md) (analisi AS-IS, GAP Analysis,
> progetto tecnico, domande aperte), che propone le milestone M0–M9
> (cap. 18). Dopo l'approvazione delle decisioni D01–D16 l'ordine di lavoro qui sotto sarà riallineato a quelle
> milestone.
>
> **25/11/2026 — Fondamenta realizzate** (migrazione V12): registro di magazzino immutabile con storni, saldi
> con lock e costo medio ponderato, impegni per deposito, distinta con stati bozza/rilasciata/obsoleta, ordini
> di produzione bozza/conferma/storno, unità di misura e conversioni, politica di costo, licenze per modulo.
> Frontend allineato lo stesso giorno: pagine Ordini di produzione e Unità di misura, politica di costo e moduli attivi nelle Impostazioni.
>
> **26/11/2026 — Distinta base allineata alla dispensa** (migrazione V13): distinta combinata tecnica/produzione,
> distinta per opzioni con configuratore, vincoli e parametri, fantasmi, codici fittizi e distinte di
> pianificazione, low-level code, esplosione riepilogativa, implosione multilivello, analisi di eliminazione,
> distinte uguali, piano dei fabbisogni lordo e netto, lead time. Schermate fatte lo stesso giorno (pagina Piano fabbisogni).
>
> **27/11/2026 — Categorie degli articoli ad albero** (migrazione V14): macro categorie e categorie fino a 5 livelli,
> categoria sull'articolo, filtri per ramo su articoli e distinte, categoria su righe, esplosione, riepilogo e piano,
> costo dei materiali per categoria. Schermate fatte lo stesso giorno (pagina Categorie articoli).

---

## Ordine di lavoro

1. **Fondamenta:** accesso, SDI, installazione, backup e stampe.
2. **Vendite:** ordini clienti e DDT con fattura differita.
3. **Acquisti:** ordini ai fornitori e importazione delle fatture XML.
4. **Produzione:** ordini di produzione e MRP.
5. Il resto, dopo che l'azienda usa il gestionale ogni giorno dall'offerta alla fattura.

---

## 1. Fondamenta

### Utenti, ruoli e tracciabilità — `[x]` 2026-11-23
- [x] Login interno: token Bearer, scadenza per inattività (2 h) e durata massima (12 h).
- [x] Blocco dopo 5 tentativi errati, cambio password obbligatorio al primo accesso.
- [x] Ruoli fissi per azienda (Amministratore, Amministrazione, Commerciale, Produzione, Sola lettura), con permessi per modulo restituiti dall'API.
- [x] Super-amministratore per tutte le aziende.
- [x] Chi ha creato e chi ha modificato ogni record (`created_by`, `updated_by`).
- [x] Registro attività: accessi, accessi falliti e operazioni.
- [x] F: login, menu filtrato per permessi, pagine Utenti e Registro attività.
- [ ] F: pagine del super-amministratore per gestire utenti e registro di tutte le aziende (le API `/api/admin/...` sono già pronte).

### Collegamento con lo SDI
L'intermediario non è ancora scelto: si prepara un connettore generico con un simulatore.
- [ ] B: un connettore SDI generico, a cui si aggiunge poi l'implementazione del singolo intermediario (Aruba, InfoCert, …).
- [ ] B: un simulatore SDI per sviluppo e collaudo che produce consegna, mancata consegna e scarto.
- [ ] B: ricezione automatica degli esiti, con aggiornamento dello stato della fattura.
- [ ] B: ricezione delle fatture passive, collegata a 3.2.
- [ ] DB/B: conservazione a norma.
  - Archivio di XML e ricevute con impronta SHA-256, non modificabile.
  - Invio al conservatore accreditato.
- [ ] F: stato SDI in tempo reale sulla fattura, elenco degli scarti da correggere.
- [ ] Scelta dell'intermediario: decisione dell'azienda.

### Installazione, backup e stampe
- [ ] Docker:
  - backend, frontend e PostgreSQL in container separati;
  - `docker-compose` di produzione e variabili d'ambiente documentate.
- [ ] Backup:
  - `pg_dump` giornaliero con rotazione;
  - copia fuori dal server;
  - procedura di ripristino provata e documentata.
- [x] Stampe PDF generate dal backend con il logo e i dati dell'azienda — fatto il 2026-11-24:
  - [x] B: fattura di cortesia (anche differita e note di credito/debito);
  - [x] B: DDT;
  - [x] B: conferma d'ordine cliente;
  - [x] B: offerte;
  - [x] B: logo dell'azienda (PNG o JPEG, max 1 MB);
  - [x] F: pulsante Stampa in offerte, ordini, DDT e fatture; riquadro Logo in Impostazioni azienda;
  - ordini ai fornitori: si stampano con 3.1.

---

## 2. Vendite

### 2.1 Preventivi, offerte e ordini clienti — `[~]` backend pronto il 2026-11-23
- [x] DB/B: offerta con righe, validità, stato (bozza, inviata, accettata, rifiutata) e numerazione annuale.
- [x] B: un'offerta accettata diventa un ordine cliente senza ridigitare le righe.
- [x] DB/B: ordine cliente con data di consegna richiesta, impegnato a magazzino e evaso per quantità.
- [x] B: un ordine si chiude quando tutte le righe sono evase da DDT o fattura, oppure chiuse a saldo.
- [ ] F: elenchi, dettaglio, conversione da offerta a ordine, residuo da evadere.

### 2.2 DDT e fattura differita — `[~]` backend pronto il 2026-11-23
- [x] DB/B: DDT con causale del trasporto, vettore, aspetto dei beni, colli, peso e numerazione propria.
- [x] B: creazione del DDT da uno o più ordini, con evasione parziale.
- [x] B: scarico di magazzino all'emissione del DDT invece che in fattura.
- [x] B: fattura differita TD24 generata da più DDT dello stesso cliente e dello stesso mese, con il riferimento ai DDT nell'XML.
- [x] B: fattura immediata TD01 dal residuo degli ordini.
- [ ] F: emissione dei DDT, selezione dei DDT da fatturare, stampa.

### 2.3 Listini e sconti
- [ ] DB/B: più listini (anche con validità per data), prezzo per articolo, listino assegnato al cliente.
- [ ] B: sconti per cliente, per articolo e per gruppo merceologico, a cascata (es. 10+5).
- [ ] B: prezzo proposto in automatico su offerte, ordini e fatture.

### 2.4 Incassi
- [ ] DB/B: scadenzario clienti generato dalle condizioni di pagamento della fattura.
- [ ] B: incasso parziale e totale, collegato alla prima nota.
- [ ] B: generazione delle distinte RiBa (formato CBI) e SDD SEPA (XML pain.008).
- [ ] B: solleciti: elenco degli scaduti per cliente, lettera di sollecito in PDF.
- [ ] F: scadenzario con filtri, incasso, invio delle distinte.

---

## 3. Acquisti

### 3.1 Ordini ai fornitori e ricevimento merce
- [ ] DB/B: ordine fornitore con data di consegna prevista e stato di evasione.
- [ ] B: ricevimento merce (DDT del fornitore) che carica il magazzino in automatico ed evade l'ordine.
- [ ] B: proposte d'ordine da sottoscorta, collegate all'MRP del punto 4.2.
- [ ] B: stampa PDF dell'ordine al fornitore (con il motore delle stampe già pronto).
- [ ] F: elenchi, ricevimento con controllo delle quantità, ordini in ritardo.

### 3.2 Importazione delle fatture d'acquisto XML
- [ ] B: lettura dell'XML FatturaPA (anche `.p7m` firmato), con fornitore riconosciuto dalla partita IVA o proposto se nuovo.
- [ ] B: abbinamento delle righe ad articoli, ordini e ricevimenti.
- [ ] B: registrazione contabile e IVA automatica, scadenze di pagamento comprese.
- [ ] B: controllo dei duplicati (stesso fornitore, numero e anno).
- [ ] F: caricamento dei file e revisione prima della registrazione.

### 3.3 Pagamenti
- [ ] DB/B: scadenzario fornitori.
- [ ] B: distinta di bonifici SEPA (XML pain.001) da caricare in banca.
- [ ] B: pagamento registrato in prima nota con chiusura della scadenza.

---

## 4. Produzione

### 4.1 Ordini di produzione
Dal 25/11/2026 l'ordine di produzione esiste con gli stati bozza, confermato e stornato (`/api/produzione`).
- [x] DB/B: ordine di produzione con versione della distinta, copia dei componenti, bozza / conferma / storno — fatto il 25/11.
- [x] B: impegno dei componenti nella bozza; costo consuntivo alla conferma confrontabile con il costo standard — fatto il 25/11.
- [ ] F: elenco, bozza, conferma e storno degli ordini di produzione.
- [ ] DB/B: ordine di produzione (articolo, quantità, versione della distinta, data prevista) con gli stati pianificato, rilasciato, in lavorazione e chiuso.
- [ ] B: impegno dei componenti al rilascio, prelievi anche parziali, versamento del prodotto finito anche parziale.
- [ ] B: collegamento opzionale all'ordine cliente (produzione su commessa).
- [ ] B: costo consuntivo dell'ordine confrontato con il costo standard.

### 4.2 MRP
- [ ] B: calcolo dei fabbisogni per data, multilivello sulla distinta, considerando:
  - ordini clienti e di produzione aperti;
  - giacenze;
  - scorte minime;
  - lead time di acquisto e di produzione.
- [ ] B: proposte di ordini ai fornitori e di ordini di produzione, da confermare.
- [ ] F: risultato del calcolo e conferma delle proposte.

### 4.3 Consuntivo dei tempi
- [ ] DB/B: dichiarazione dei tempi reali per fase dell'ordine (operatore, attrezzaggio, lavorazione, pezzi buoni e scarti).
- [ ] B: confronto con i tempi standard del ciclo per fase e per reparto.
- [ ] F: dichiarazione veloce dal reparto, report degli scostamenti.

### 4.4 Conto lavoro
- [ ] B: DDT di uscita al terzista (causale conto lavoro) e DDT di rientro.
- [ ] DB/B: giacenza del materiale presso ogni terzista (deposito virtuale).
- [ ] B: costo della lavorazione esterna dal processo (costo per pezzo) sull'ordine di produzione.

### 4.5 Capacità e calendario
- [ ] DB/B: calendario aziendale (festività, turni) e capacità oraria dei reparti.
- [ ] B: carico dei reparti dagli ordini di produzione, con il sovraccarico evidenziato.

---

## 5. Magazzino

- [ ] Lotti e numeri di serie: sugli articoli che li richiedono, obbligatori nei movimenti, con la tracciabilità da fornitore a cliente.
- [ ] Ubicazioni (scaffale, ripiano) all'interno del deposito.
- [x] Saldi con lock, registro immutabile con storni, impegni per deposito, costo medio ponderato per articolo — fatto il 25/11 (B/DB).
- [ ] Valorizzazione fiscale FIFO o LIFO in alternativa al costo medio, scelta per azienda, con la stampa del valore delle rimanenze a fine anno.
- [ ] Trasferimenti tra depositi come documento numerato, con DDT se l'indirizzo è diverso.

---

## 6. Contabilità completa

- [ ] Cespiti: registro, piano di ammortamento con coefficienti ministeriali, dismissioni.
- [ ] Ratei e risconti, scritture di assestamento.
- [ ] Chiusura e riapertura dell'esercizio, bilancio CEE (stato patrimoniale e conto economico).
- [ ] Ritenute d'acconto sulle fatture dei professionisti, F24, Certificazione Unica.
- [ ] LIPE: file XML della liquidazione IVA periodica.
- [ ] Intrastat (cessioni e acquisti intracomunitari).
- [ ] Riconciliazione bancaria: importazione dell'estratto conto (CBI o CSV) e abbinamento ai movimenti.
- [ ] Contabilità analitica per centri di costo.

---

## Correzioni aperte emerse scrivendo il manuale (23/11/2026)

Già corrette il 23/11: registro attività dell'azienda senza gli accessi, partita IVA dell'azienda
controllata solo in fattura, prefisso IT nella partita IVA dei soggetti, messaggi con "tenant" o con un
percorso di menu sbagliato, nomi dei moduli diversi dal menu, offerta rifiutata che non tornava in
bozza, ricerca per numero in offerte, ordini e DDT, cambio d'anno di DDT e fatture già numerati,
messaggio d'invio SDI fuorviante, conti di incasso non visibili al Commerciale.

Backend:
- [ ] Liquidazione IVA: riporto del credito dall'anno precedente; registrazione contabile della liquidazione.
- [ ] Esito SDI registrato per errore: permettere la correzione (con traccia nel registro).
- [ ] Fatture d'acquisto: avviso se la stessa fattura del fornitore viene registrata due volte (da fare con 3.2).
- [x] Nota di credito: riferimento alla fattura stornata nell'XML (DatiFattureCollegate), obbligatorio
  all'emissione, con il campo "Fattura rettificata" nella schermata — fatto il 24/11.
- [ ] Inventario: giacenza contabile alla data dell'inventario, non a oggi.
- [ ] Distinta base: controllo dei fabbisogni sullo stesso deposito da cui la produzione scarica; nuova distinta
  creabile non attiva; avviso quando si disattiva la versione attiva; messaggio chiaro per lotto standard 0.
- [x] Annullamento di una registrazione di produzione: storno dell'ordine di produzione — fatto il 25/11 (B).
- [x] Distinta base: nuova distinta creata sempre in bozza (non attiva) — fatto il 25/11 (B).

Frontend (corrette il 24/11, provate dal vivo e riportate nel manuale):
- [x] Errori di validazione con etichette leggibili (anche per riga) e campi evidenziati.
- [x] Registro attività: colonne Operazione ed Esito in forma leggibile.
- [x] Offerte: "Riapri in bozza" da Rifiutata; etichetta "scaduta" solo per le offerte scadute.
- [x] Ordini: "Riattiva" solo per ordini annullati o con righe chiuse a saldo.
- [x] Utenti: avviso quando si abilita un utente già esistente (nome e password restano quelli attuali).
- [x] Menu aggiornato quando cambia il ruolo dell'utente collegato.
- [x] Incasso: elenco dei conti di incasso della fatturazione.
- [x] Fabbisogni: deposito predefinito proposto; "Tutti i depositi" solo per verifica, senza registrare la produzione.
- [ ] Pagine del super-amministratore per utenti e registro di tutte le aziende (API già pronte; da avviare su richiesta).

---

## 7. Funzioni trasversali

- [ ] Esportazione in Excel di tutti gli elenchi, report configurabili.
- [ ] Importazione dei dati iniziali da un altro gestionale (CSV o Excel):
  - articoli, clienti e fornitori, giacenze;
  - partite aperte.
- [ ] Allegati ai documenti (PDF, immagini), salvati fuori dal database.
- [ ] Notifiche: scadenze, sottoscorta, scarti SDI, ordini in ritardo.
- Fuori perimetro: paghe e personale restano al programma esterno o al consulente del lavoro.
