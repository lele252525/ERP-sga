# SGA ERP — GAP Analysis rispetto al Master Plan ERP v1.0

**Versione 1.0 — 24 novembre 2026.** Codice analizzato: questo repository al 24/11/2026 (migrazioni V1–V11).

Legenda delle fonti:
- **[V]** fatto verificato nel codice (con file, classe o tabella);
- **[P]** proposta progettuale, dettagliata nel [progetto tecnico](progetto-tecnico-erp.md);
- **[I]** ipotesi da confermare (vedi [domande aperte](04-domande-aperte.md)).

Stato: **Presente**, **Parziale**, **Assente**. Priorità: **P1** fondamenta (blocca altri requisiti),
**P2** necessario al primo rilascio dei sette moduli, **P3** successivo. La milestone indica dove si risolve
(progetto tecnico, cap. 18).

Percorsi abbreviati: `be/` = `backend/src/main/java/it/sga/`, `db/` = `database/migrations/`.

---

## 1. Sintesi

| Modulo | Presente | Parziale | Assente | Note principali |
|---|---|---|---|---|
| MAG (8) | 0 | 6 | 2 | Distinta, movimenti e giacenze esistono ma senza versioni immutabili, unità, lotti, impegni registrati né storni |
| PRO (6) | 0 | 2 | 4 | Produzione immediata senza bozza, storno, consuntivo né richieste |
| SIM (6) | 0 | 0 | 6 | Nessuna simulazione; esistono i calcoli di costo e tempi riusabili |
| ACQ (5) | 0 | 1 | 4 | Solo fatture d'acquisto contabili e movimenti manuali d'acquisto |
| VEN (5) | 1 | 2 | 2 | Flusso offerta → ordine → DDT → fattura completo; mancano costo/margine e impegni registrati |
| PIA (4) | 0 | 0 | 4 | Nessuna pianificazione |
| COS (5) | 0 | 1 | 4 | Calcolo del costo della distinta presente; nessuna politica né consuntivo |
| Trasversali (9) | 2 | 5 | 2 | Isolamento aziende e audit solidi; mancano licenze, idempotenza, controllo concorrenza sulle quantità |

---

## 2. MAG — Magazzino e distinta base

### MAG-01 · Anagrafica articoli e natura — Parziale — P1 (M1)

- **Disponibile [V]**: `articolo.tipo` con 5 valori (`MATERIA_PRIMA`, `SEMILAVORATO`, `PRODOTTO_FINITO`, `MERCE`,
  `SERVIZIO`; `db/V2`, `be/anagrafiche/TipoArticolo`); `gestito_a_magazzino` separa la gestione a scorta;
  `scorta_minima`; codice univoco per azienda.
- **Mancante**: natura (bene, servizio, manodopera, lavorazione) distinta dal ruolo produttivo (acquistato,
  prodotto, kit, fantasma); tracciabilità (lotto/matricola); campi per l'MRP (lead time, lotti, scorta di
  sicurezza).
- **Da estendere**: `tipo` mescola natura e ruolo; `SERVIZIO` non può essere componente di distinta
  (`DistintaBaseService.applica`), quindi manodopera a corpo non è rappresentabile [V].
- **Incompatibilità**: `prezzo_acquisto` ha tre usi [V]: ultimo prezzo d'acquisto (scritto da
  `MagazzinoService.registraManuale` per causale `ACQUISTO`), costo delle foglie della distinta
  (`DistintaBaseService.nodo`) e costo di produzione del finito (scritto da `DistintaBaseService.produci`).
- **Coinvolti [V]**: `be/anagrafiche/Articolo`, `ArticoloService`, `ArticoloDto`; tabella `articolo`;
  frontend `Articoli.tsx`.
- **Dipendenze**: base di tutti i moduli.
- **Soluzione [P]**: colonne `natura`, `ruolo`, `gestione_scorta`, `tracciabilita`, campi MRP facoltativi;
  backfill da `tipo` (progetto §6.3, §18.3); `prezzo_acquisto` resta solo "ultimo prezzo d'acquisto".

### MAG-02 · Unità e conversioni — Assente — P1 (M1)

- **Disponibile [V]**: `articolo.unita_misura VARCHAR(10)` testo libero (default `PZ`); le righe dei documenti
  copiano il testo (`RigaDocumento.unitaMisura`).
- **Mancante**: tabella delle unità con dimensione e decimali, conversioni per articolo con validità, fattore
  applicato salvato nelle righe.
- **Incompatibilità**: nessun controllo sui decimali (si possono movimentare 2,5 pezzi) [V].
- **Coinvolti [V]**: `articolo`, tutte le tabelle `*_riga`, `movimento_magazzino`.
- **Dipendenze**: ACQ (confezioni), VEN, MAG-05, RB-01.
- **Soluzione [P]**: `unita_misura`, `unita_conversione`, `articolo_conversione`; righe con `unita_id`,
  `fattore_applicato`, `quantita_base` (§6.3, §9.1).

### MAG-03 · Distinta versionata — Parziale — P1 (M2)

- **Disponibile [V]**: `distinta_base` con `versione` e `attiva` (una sola attiva per articolo, indice
  `uq_distinta_attiva`), `lotto_standard`, righe con quantità e scarto, fasi (`db/V3`, `db/V8`); attivazione
  (`POST /api/distinte-base/{id}/attiva`).
- **Mancante**: stati bozza/rilasciata/obsoleta, validità per data, quantità base diversa da 1, tipo
  produzione/kit, distinta per deposito.
- **Incompatibilità [V]**: la versione attiva si modifica liberamente (`aggiorna` cancella e riscrive le righe)
  e si elimina anche se usata (`elimina`), perché le produzioni la citano solo nel testo del movimento
  ("DB vN"). Viola T03 e T12.
- **Coinvolti [V]**: `be/distintabase/*`, tabelle `distinta_base`, `distinta_base_riga`, `distinta_base_fase`;
  frontend `DistinteBase.tsx`, `DistintaDettaglio.tsx`.
- **Dipendenze**: MAG-04, PRO-01, SIM-01, COS-02.
- **Soluzione [P]**: stato + validità con vincolo di esclusione; immutabilità con trigger; nuova versione per
  copia (§6.4).

### MAG-04 · Esplosione e implosione — Parziale — P1 (M2)

- **Disponibile [V]**: esplosione multilivello ricorsiva (`DistintaBaseService.nodo`) con profondità massima;
  controllo dei cicli al salvataggio e all'attivazione (`verificaCiclo`/`contiene`); "dove usato" a un livello
  (`GET /api/distinte-base/dove-usato/{articoloId}`); fabbisogni di primo livello e foglie.
- **Mancante**: alternative, fantasmi, righe a consumo per lotto, righe nota/costo, esplosione operativa che
  usa la scorta dei semilavorati, implosione multilivello.
- **Da estendere [V]**: il controllo dei cicli segue solo le versioni attive dei componenti; il messaggio non
  riporta il percorso completo.
- **Coinvolti [V]**: `DistintaBaseService` (esplodi, costi, tempi, fabbisogni, doveUsato),
  `DistintaBaseRepository.findFirstByArticoloIdAndAttivaTrue`.
- **Dipendenze**: MAG-03, MAG-05.
- **Soluzione [P]**: motore puro `Esplosione` con tre modalità e contesto di allocazione (§9.3).

### MAG-05 · Disponibilità e impegni — Parziale — P1 (M3)

- **Disponibile [V]**: giacenza = somma dei movimenti per articolo/deposito (`MovimentoMagazzinoRepository.giacenza`,
  vista `v_giacenza`); impegnato e disponibile nell'elenco giacenze, calcolati dal residuo degli ordini clienti
  aperti o parziali (`impegnatoPerArticolo`).
- **Mancante**: impegni registrati con fonte, scadenza, consumo e rilascio; impegni per deposito e lotto;
  quantità bloccate; arrivi previsti.
- **Incompatibilità [V]**: l'impegnato è per articolo su tutti i depositi (la query raggruppa solo per
  articolo), e la produzione non ne tiene conto nel controllo di disponibilità.
- **Coinvolti [V]**: `be/magazzino/MovimentoMagazzinoRepository`, `MagazzinoService.giacenze`, `MagazzinoDto.Giacenza`.
- **Dipendenze**: VEN-03, PRO-02, RB-04.
- **Soluzione [P]**: `saldo_magazzino` con lock, `impegno` con fonte (§6.5, §9.4, §9.5).

### MAG-06 · Movimenti e valorizzazione — Parziale — P1 (M3)

- **Disponibile [V]**: movimento a riga singola con tipo, causale (10 valori), quantità, costo unitario,
  riferimento, collegamento a fattura o DDT; controllo sottozero configurabile
  (`sga.magazzino.consenti-giacenza-negativa`); inventario con rettifiche (`POST /api/magazzino/inventario`).
- **Mancante**: documento di movimento con più righe, storni collegati, lotti, matricole, costo medio
  ponderato, idempotenza.
- **Incompatibilità [V]**: i movimenti manuali si cancellano (`DELETE /api/magazzino/movimenti/{id}`); la
  riapertura di DDT e fatture cancella i loro movimenti (`annullaMovimentiDdt`, `annullaMovimentiFattura`);
  il controllo di giacenza legge e poi scrive senza lock (`MagazzinoService.movimenta`); il costo di default
  è `articolo.prezzo_acquisto` e il valore delle giacenze è giacenza × prezzo d'acquisto.
- **Coinvolti [V]**: `be/magazzino/*`, `DdtService`, `FatturaService`, tabella `movimento_magazzino`.
- **Dipendenze**: tutti i moduli che movimentano.
- **Soluzione [P]**: registro immutabile con documenti, storni, saldi bloccabili e valorizzazione (§6.5, §9.7).

### MAG-07 · Kit — Assente — P2 (M2/M6)

- **Disponibile [V]**: nessun concetto di kit.
- **Soluzione [P]**: `ruolo = KIT`, distinta `tipo = KIT`, esplosione in consegna (§9.3.4).
- **Dipendenze**: MAG-03, VEN-04.

### MAG-08 · Import e stampa — Parziale — P2 (M1 import, M2 stampa)

- **Disponibile [V]**: stampe PDF di offerta, conferma d'ordine, DDT e fattura (`be/stampe/*`, PDFBox 3.0.8);
  nessun import; nessuna stampa della distinta.
- **Soluzione [P]**: servizio `Importazione` con anteprima e transazione unica (§7.9); stampa della distinta
  con il motore PDF esistente.

---

## 3. PRO — Produzione

### PRO-01 · Produci da distinta (bozza) — Assente — P1 (M3)

- **Disponibile [V]**: `POST /api/distinte-base/{id}/produzione` registra subito scarichi e carico
  (`DistintaBaseService.produci`); nessuna bozza.
- **Soluzione [P]**: `ordine_produzione` in bozza con snapshot delle righe; l'endpoint attuale diventa
  "produzione rapida" (crea + conferma) per compatibilità (§6.6, §9.8).

### PRO-02 · Verifica e modifica — Parziale — P1 (M3)

- **Disponibile [V]**: analisi dei fabbisogni per deposito o per tutti i depositi
  (`GET /api/distinte-base/{id}/fabbisogni`), con mancanti di primo livello e foglie.
- **Mancante**: righe effettive diverse dalle previste, alternative autorizzate, lotti, scarti effettivi,
  motivazioni.

### PRO-03 · Conferma atomica — Parziale — P1 (M3)

- **Disponibile [V]**: scarichi e carico nella stessa transazione (`@Transactional` sul servizio); un errore
  di giacenza annulla tutto.
- **Mancante**: idempotenza, lock sulle quantità, costo definito da una politica, collegamento strutturato
  alla fonte (oggi solo testo `riferimento`).
- **Incompatibilità [V]**: la conferma scrive `articolo.prezzo_acquisto` del finito.

### PRO-04 · Storno — Assente — P1 (M3)

- **Disponibile [V]**: nessuno; i movimenti di produzione non si possono eliminare singolarmente
  (`eliminaMovimento`) e l'unica correzione è una rettifica manuale.
- **Soluzione [P]**: storno delle righe originali con controlli (§9.8.3).

### PRO-05 · Consuntivo — Assente — P2 (M3/M8)

- **Disponibile [V]**: nessuno. Il costo calcolato al momento della produzione finisce solo nel
  `costo_unitario` del movimento di carico.

### PRO-06 · Richieste produttive — Assente — P2 (M3/M6)

- **Disponibile [V]**: nessuno.
- **Dipendenze**: VEN-02, PIA-02.

---

## 4. SIM — Simulazione

### SIM-01…06 — Assente — P2 (M4)

- **Disponibile [V]**: nessuna simulazione. Riutilizzabili: calcolo di costi e tempi della distinta per
  quantità arbitraria (`GET /api/distinte-base/{id}/costi?quantita=`, `/tempi`) senza scritture.
- **Limite [V]**: i calcoli leggono direttamente entità e repository, non accettano dati virtuali
  (prezzi, tempi, componenti diversi).
- **Soluzione [P]**: motori puri con sorgente dati intercambiabile; schema `simulazione` con revisioni
  congelate; conversione controllata (§10).
- **Dipendenze**: MAG-03/04 (versioni e motori), COS-01/02.

| ID | Requisito | Note specifiche |
|---|---|---|
| SIM-01 | Scenari salvati | Revisioni immutabili con input congelato in JSON |
| SIM-02 | Variazioni virtuali | `scenario_variazione`, mai scritte nelle tabelle operative |
| SIM-03 | Calcolo economico | Motore `Costi` con flag "incompleto" |
| SIM-04 | Simulazione di processo | Motore `Grafi` (percorso critico); oggi le fasi sono solo sequenziali [V] |
| SIM-05 | Confronto scenari | Confronto di due risultati con le ipotesi dichiarate |
| SIM-06 | Conversione controllata | Comandi dei moduli di destinazione con idempotenza |

---

## 5. ACQ — Acquisti

### ACQ-01 · Proposta da fabbisogno — Assente — P2 (M5)

- **Disponibile [V]**: l'analisi dei fabbisogni mostra i mancanti, l'elenco giacenze filtra i sottoscorta
  (`GET /api/magazzino/giacenze?soloSottoScorta=true`); nessuna proposta d'acquisto.

### ACQ-02 · Fornitori e listini — Parziale — P2 (M5)

- **Disponibile [V]**: anagrafica soggetti con tipo `FORNITORE`/`CLIENTE_FORNITORE`; `articolo.prezzo_acquisto`
  unico; nessun listino per fornitore, valuta, confezione, minimo, tempo di consegna.

### ACQ-03 · Ordine fornitore — Assente — P2 (M5)

### ACQ-04 · Ricevimento — Assente — P2 (M5)

- **Disponibile [V]**: carico manuale con causale `ACQUISTO` (`POST /api/magazzino/movimenti`).
- **Incompatibilità [V]**: le fatture d'acquisto (`POST /api/prima-nota/fatture-acquisto`) sono solo
  registrazioni contabili senza righe articolo: non c'è un documento che colleghi carico, ordine e fattura.

### ACQ-05 · Storico e resi — Assente — P3 (M5)

- **Disponibile [V]**: causale di magazzino `RESO_FORNITORE` e causale di trasporto `RESO_A_FORNITORE`
  (DDT in uscita), senza collegamento al carico originale.

**Soluzione comune [P]**: modulo `acquisti` con listini, richieste, ordini, ricevimenti e resi (§5.5, §6.7);
import XML delle fatture passive collegato ai ricevimenti (ROADMAP 3.2).

---

## 6. VEN — Vendite

### VEN-01 · Preventivo — Parziale — P2 (M6)

- **Disponibile [V]**: offerte numerate alla creazione, validità, stati bozza/inviata/accettata/rifiutata,
  conversione in ordine (`be/vendite/OffertaService`); stampa PDF; nessun impegno.
- **Mancante**: costo di riferimento, margine teorico, versione di scenario congelati; prezzo da listino.

### VEN-02 · Ordine cliente — Presente — P2 per le estensioni (M6)

- **Disponibile [V]**: data di consegna per ordine e riga, quantità evasa/residua ricalcolata da DDT e fatture,
  chiusura a saldo, annullamento, portafoglio righe da evadere con giacenza
  (`GET /api/ordini-clienti/righe-da-evadere`), lock pessimistico sulle righe.
- **Da estendere**: richiesta di produzione, impegni registrati, unità e conversioni.

### VEN-03 · Impegno — Parziale — P1 (M3)

- **Disponibile [V]**: impegnato calcolato (vedi MAG-05).
- **Soluzione [P]**: impegni registrati alla conferma dell'ordine, consumati dal DDT (§9.5).

### VEN-04 · Consegna e kit — Parziale — P2 (M6)

- **Disponibile [V]**: il DDT scarica all'emissione; la fattura differita non scarica le righe da DDT
  (`FatturaService.movimentaMagazzino` salta le righe con `ddtRigaId`); la fattura immediata senza DDT scarica;
  consegne parziali; la nota di credito può ricaricare come reso del cliente (`RESO_CLIENTE`).
- **Mancante**: kit; DDT di reso da cliente; lotti in consegna.

### VEN-05 · Marginalità — Assente — P2 (M6/M8)

---

## 7. PIA — Pianificazione

### PIA-01…04 — Assente — P3 (M7)

- **Disponibile [V]**: date di consegna sugli ordini clienti; nessuna attività, dipendenza o calendario.
- **Soluzione [P]**: modulo `pianificazione` con attività collegate per fonte, dipendenze, criticità e proposte
  di data (§5.7, §6.9, §9.9). Gantt inizialmente in sola lettura (§14.3).

---

## 8. COS — Costi

### COS-01 · Politica di costo — Assente — P1 (M2)

- **Disponibile [V]**: un'unica fonte, `articolo.prezzo_acquisto`, sovrascritta da produzione e carichi manuali
  d'acquisto.

### COS-02 · Calcolo base — Parziale — P1 (M2)

- **Disponibile [V]**: materiali (prezzo d'acquisto delle foglie × quantità con scarto), lavorazioni interne
  (minuti / 60 × costo orario del processo), esterne (pezzi × costo per pezzo), attrezzaggio per lotto, per una
  quantità arbitraria (`DistintaBaseService.calcola`); test `CostiTempiDistintaTest`.
- **Mancante**: manodopera e indiretti come voci, numero di lotti esplicito, fonte e data di ogni voce, costo
  mancante distinto da zero.
- **Debito [V]**: `costoStandard()` è definito ma non usato da nessuna parte.

### COS-03 · Consuntivo — Assente — P2 (M3/M8)

### COS-04 · Valorizzazione — Assente — P1 (M3)

- **Incompatibilità [V]**: nessuna distinzione tra costo gestionale e inventariale; il valore delle giacenze è
  giacenza × prezzo d'acquisto (`MagazzinoService.giacenze`).

### COS-05 · Scostamenti e margini — Assente — P3 (M8)

---

## 9. Requisiti trasversali e regole di business

| Requisito | Stato | Verificato [V] | Proposta [P] | Priorità |
|---|---|---|---|---|
| Un solo proprietario per dato | Parziale | Gli altri moduli movimentano tramite `MagazzinoService.movimenta`; ma `distintabase` e `magazzino` scrivono `articolo.prezzo_acquisto` | Proprietà per tabella e test di architettura (§4.2, §6.1) | P1 |
| Comandi espliciti, consultazioni non mutanti | Parziale | I GET non scrivono, ma ogni richiesta autenticata aggiorna `sessione.ultimo_uso` | Comandi `conferma/storna`; rinnovo della sessione a intervalli (§19) | P2 |
| Integrazioni opzionali, licenze lato server | Assente | Solo permessi per ruolo (`Permessi`, `Modulo`) | Licenze per azienda (§11.4) | P1 |
| Storicizzazione e snapshot | Parziale | Le righe dei documenti di vendita copiano descrizione, prezzo e IVA; DDT e fatture copiano il riferimento | Snapshot di unità, distinta e costi (§12) | P1 |
| Atomicità, concorrenza, idempotenza, storni | Parziale | Transazioni e lock pessimistico sulle righe d'ordine; nessuna idempotenza; nessun lock sulle quantità; storni assenti | §7.4–7.6 | P1 |
| Isolamento aziende | Presente | `@TenantId`, FK composite `(tenant_id, id)`, filtro esplicito nelle query SQL native (`RegistroAttivita`, `LogoAzienda`, chiamata a `inizializza_tenant`); il super-amministratore legge il registro di tutte le aziende per scelta | Test automatico sulle query native (§16.5) | — |
| Audit | Presente | `registro_attivita`, `created_by/updated_by`; manca lo storico dei valori modificati | `storico_modifica` (§12) | P2 |
| RB-01 Unità | Assente | — | §9.1 | P1 |
| RB-02 Quantità | Parziale | Scarto come maggiorazione `q × (1 + s/100)` (`DistintaBaseRiga.getQuantitaEffettiva`), come il Master Plan; nessuna quantità base né consumo per lotto | §9.2 | P1 |
| RB-03 Esplosione | Parziale | Solo strutturale | §9.3 | P1 |
| RB-04 Fabbisogno puntuale | Parziale | Mancante = richiesto − giacenza; non sottrae impegni né usa la scorta di semilavorati | §9.4 | P1 |
| RB-05 Costi | Parziale | Vedi COS-02 | §9.6, §9.7 | P1 |
| RB-06 Conferma e storno | Parziale | Conferma atomica; nessuno storno | §9.8 | P1 |
| RB-07 Processi | Parziale | Durata fase = attrezzaggio + ciclo × pezzi, fasi in sequenza | §9.9 | P2 |
| RB-08 Stati | Parziale | Stati per offerte, ordini, DDT, fatture; nessuno per distinte e produzione | §9.10 | P1 |

---

## 10. Incompatibilità da risolvere prima di estendere

Fatti [V] che contraddicono un principio del Master Plan e che vanno corretti prima dei nuovi moduli:

| # | Fatto | Principio violato | Rimedio [P] |
|---|---|---|---|
| 1 | `MagazzinoService.movimenta` controlla la giacenza senza lock | Concorrenza (T11) | Lock ordinati sui saldi |
| 2 | Movimenti cancellati da `DELETE` manuale e dalla riapertura di DDT e fatture | Movimenti immutabili | Storni |
| 3 | `articolo.prezzo_acquisto` scritto da produzione e carichi | Un solo proprietario, costo con fonte | Politica di costo e costo medio |
| 4 | Distinta attiva modificabile ed eliminabile | Versioni rilasciate immutabili (T03) | Stati e trigger |
| 5 | Impegnato calcolato, per articolo e non per deposito | Impegni espliciti (VEN-03) | Tabella `impegno` |
| 6 | Collegamento produzione → distinta solo testuale | Tracciabilità | `ordine_produzione` con snapshot |
| 7 | `magazzino` interroga entità di `vendite` (JPQL in `MovimentoMagazzinoRepository`) mentre `vendite` usa `magazzino` | Confini senza cicli | Impegni registrati da VEN tramite comando di MAG |
| 8 | Il progetto non è sotto controllo di versione (nessun repository git) | Rollback, baseline (M0) | `git init` e primo commit prima di ogni sviluppo |

**Stato al 25/11/2026** (migrazione V12): tutti gli otto punti sono risolti. 1: `saldo_magazzino` con
`SELECT … FOR UPDATE` in ordine di id (prova: 9 scarichi contemporanei, mai sotto zero). 2: movimenti
immutabili (trigger) e storni collegati (`storno_di_id`) per movimenti manuali, DDT, fatture e produzione.
3: la produzione e i carichi non scrivono più `articolo.prezzo_acquisto`; costo medio in `valore_articolo`,
politica di costo per azienda. 4: stati `BOZZA/RILASCIATA/OBSOLETA` con trigger. 5: tabella `impegno` per
deposito. 6: `ordine_produzione` con FK alla versione e copia delle righe. 7: il magazzino non interroga più
le vendite (impegni registrati da VEN con un comando di MAG). 8: repository su git.networkgtc.it.

