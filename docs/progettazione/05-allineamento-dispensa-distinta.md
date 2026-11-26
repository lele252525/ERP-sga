# Allineamento alla dispensa "La distinta base"

Confronto tra la dispensa `01_la-distinta-base.pdf` (non inclusa nel repository; Università di Parma,
*Pianificazione, programmazione e monitoraggio del processo produttivo*) e il gestionale dopo la
migrazione V13 (26/11/2026). Per ogni argomento: come è realizzato e con quale API. Le schermate sono
della sessione frontend.

## Argomenti della dispensa

| Argomento | Come è realizzato | API |
|---|---|---|
| Codici: materie prime, componenti, sottoassemblati, assemblati, prodotto finito | Tipo articolo (materia prima, semilavorato, prodotto finito, merce, servizio) e nuovo tipo **Fittizio** | `/api/articoli` |
| Famiglia (codici con caratteristiche comuni) | Campo `famiglia` dell'articolo | `/api/articoli` |
| Struttura ad albero, coefficienti d'uso | Righe di distinta multilivello con quantità per unità del padre | `/api/distinte-base` |
| Informazioni della distinta: codice, livello, coefficienti, livello inferiore, cicli, materiali accessori, scarto | Righe, fasi del ciclo con campo **attrezzature** (utensili), scarto %, livello nell'esplosione e low-level code | `/api/distinte-base/{id}`, `/livelli` |
| Esplosione | Albero multilivello e **esplosione riepilogativa** per codice (quantità totale su tutti i livelli) | `/{id}/esplosione`, `/{id}/riepilogo` |
| Implosione | **Implosione multilivello** con la quantità contenuta in ogni padre (somma dei percorsi) | `/implosione/{articoloId}` |
| Low-level coding | Livello di ogni codice = il più basso a cui compare; ordine di calcolo del piano | `/livelli` |
| Esercizi pala da neve e MacRonald's | Riprodotti nei test (`DistintaAvanzataTest`) e nelle prove dal vivo (`prova-distinta-avanzata.mjs`) | — |
| Gestione: nuovi codici, eliminazione dei componenti esclusivi, standardizzazione | **Analisi di eliminazione** (componenti usati solo dal codice, con giacenza) e **distinte uguali** | `/eliminazione/{articoloId}`, `/duplicati` |
| Distinta a pettine e complessa | Profondità e tipo di struttura nel riepilogo | `/{id}/riepilogo` |
| Distinta complessa con UM, quantità, lotto, scorta, fornitore | Unità della riga (V12), `lotto_riordino`, `scorta_minima`, fornitore abituale | `/api/articoli` |
| Distinta combinata (progettazione / produzione) | `vista` della riga: TUTTE, TECNICA, PRODUZIONE; la produzione usa sempre la vista di produzione | `/{id}/esplosione?vista=` |
| Distinta per opzioni | Gruppi di varianti (una alternativa), accessori facoltativi, predefinite, esplosione "con tutte le opzioni" | `/{id}/esplosione?completa=true` |
| Tabella dei vincoli, matrice di fattibilità | Vincoli **ESCLUDE** e **RICHIEDE** tra componenti condizionati, controllati in configurazione e al rilascio | `/api/distinte-base` (campo `vincoli`) |
| Configuratori: scelta tra valori, sì/no, valore numerico in un intervallo | Questionario (gruppi, accessori, parametri con minimo/massimo) e calcolo della configurazione | `/{id}/opzioni`, `/{id}/configura` |
| Componenti inseriti automaticamente da certe risposte | Vincolo RICHIEDE | — |
| Distinta temporanea creata con l'ordine | L'ordine di produzione copia i materiali della configurazione e la conserva | `POST /api/produzione` (campo `configurazione`) |
| Distinta di pianificazione per famiglia | Distinta di un codice **fittizio** con coefficienti del mix (0,45 = 45%) | `/piano-fabbisogni` |
| Super bill, distinte modulari, parti comuni | Prodotto medio fittizio con moduli fittizi o fantasma e coefficienti di utilizzo | `/piano-fabbisogni` |
| Fantasma | Semilavorato non gestito a magazzino con distinta attiva: in produzione si prelevano i suoi componenti e si aggiungono le sue lavorazioni | `/api/produzione`, `/{id}/fabbisogni` |
| Profilo di numerosità (clessidra) | Numero di codici per livello nel riepilogo | `/{id}/riepilogo` |
| Profilo temporale | `lead_time_giorni` dell'articolo; ogni nodo riporta lead time e giorno di avvio; lead time cumulativo | `/{id}/esplosione`, `/{id}/riepilogo` |
| Pianificazione dei fabbisogni | **Piano** per più prodotti: lordo, disponibile (giacenza − impegnato − scorta), netto, ordine arrotondato al lotto, per livello | `/piano-fabbisogni` |

## Scelte fatte

- I calcoli che non salvano nulla (configuratore e piano) sono in **GET**: li possono usare anche i
  ruoli di sola consultazione. Le scelte viaggiano in forma compatta (`scelte=12,15`,
  `parametri=L:1.2`, `righe=7:100,9:50`).
- I vincoli indicano i componenti (articoli), non le righe: le righe di una bozza si ricreano a ogni
  salvataggio.
- I parametri valgono per codice su tutti i livelli: la stessa larghezza vale per il telaio e per il vetro.
- Un **codice fittizio** non è mai gestito a magazzino (vincolo nel database), non ha ciclo di
  lavorazione e non si produce. Usato come componente, deve avere una distinta attiva.
- Il fantasma non ha un flag proprio: è un semilavorato **non gestito a magazzino** con distinta
  attiva (come proposto in D05).
- Il piano usa le scelte predefinite delle distinte configurabili.

## Fuori da questo intervento

| Argomento | Motivo |
|---|---|
| Distinta di vendita e di manutenzione | Non richieste dai moduli attuali |
| Distinta per famiglia **inversa** (materia prima come padre dei prodotti) | Rovescia il grafo: è uno strumento di previsione, da valutare con la Pianificazione (M4) |
| Distinta per aggiunte e cancellazioni | Si ottiene con le distinte modulari e configurabili; non c'è una "distinta derivata" con righe negative |
| Scorta di sicurezza sui moduli della super bill | I codici fittizi non hanno giacenza: la scorta si mette sui componenti reali |
| Codice nuovo per ogni prodotto configurato | L'ordine configurato produce l'articolo generico: le giacenze delle varianti non sono separate |
| Tipo (insieme di famiglie) | Basta la famiglia; un secondo livello di raggruppamento si aggiunge se servirà nei report |
| Piano dei fabbisogni nel tempo (MRP a periodi) | Il piano è a quantità, senza date: le date arrivano con la Pianificazione (M4) |

---
*Ultimo aggiornamento: 26 novembre 2026*
