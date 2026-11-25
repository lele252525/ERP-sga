# SGA ERP — Domande aperte

**Versione 1.0 — 24 novembre 2026.**

Domande a cui il codice e il Master Plan non rispondono. Sono diverse dalle **decisioni** del
[progetto tecnico](progetto-tecnico-erp.md#19-rischi-e-decisioni-progettuali) (D01–D16), che hanno già una
proposta da approvare: qui serve un'informazione che oggi manca. Ogni domanda indica chi può rispondere, da
quale milestone dipende e cosa cambia nella progettazione a seconda della risposta.

## Prodotto e mercato

| # | Domanda | Chi risponde | Serve per | Cosa cambia |
|---|---|---|---|---|
| Q01 | Il Master Plan parla di un **gestionale esistente** da integrare ("due percorsi di implementazione"). Esiste un secondo progetto, diverso da SGA, da migrare o affiancare? Dove sono codice e database? | Product owner | M0 | Se esiste: adattatori, migrazione dei dati e motori condivisi in un modulo Maven separato. Se no: si semplifica, un solo percorso |
| Q02 | Quali **settori** per i primi clienti (meccanica, arredamento, elettronica, alimentare…)? | Product owner | M1 | Lotti e scadenze obbligatori nell'alimentare; matricole nell'elettronica; varianti nell'arredamento |
| Q03 | C'è un **cliente pilota** con dati reali da importare? | Product owner | M0 | Dataset di prova, priorità dell'import (MAG-08) |
| Q04 | Come si vendono i moduli: pacchetti fissi, moduli singoli, canone per utente? | Commerciale | M1 | Struttura di `azienda_modulo` (piano, numero di utenti, scadenze) |
| Q05 | "Da questo momento ci concentriamo sul nuovo ERP": le attività del binario Amministrazione già pianificate (connettore SDI, incassi e RiBa/SDD, liquidazione IVA) sono **sospese** o vanno avanti in parallelo? | Product owner | subito | Ordine della roadmap (cap. 18) |
| Q06 | Il gestionale sarà installato presso ogni cliente (un'azienda o un gruppo per installazione) oppure in cloud con molte aziende di clienti diversi? | Product owner | M1/M9 | Isolamento (oggi multi-azienda nello stesso database), backup per cliente, aggiornamenti |

## Magazzino e produzione

| # | Domanda | Chi risponde | Serve per | Cosa cambia |
|---|---|---|---|---|
| Q07 | Serve il **conto lavoro** (materiale inviato a un terzista che lavora e restituisce)? Non è nel Master Plan ma è frequente nelle aziende manifatturiere italiane | Produzione | M3/M5 | Deposito "presso terzi", DDT di conto lavorazione, ricevimento del lavorato con consumo dei materiali inviati |
| Q08 | Le aziende hanno **più stabilimenti** con distinte o cicli diversi? | Produzione | M2 | Distinta per deposito/sito (prevista come facoltativa) |
| Q09 | Quanto è diffusa la **giacenza negativa** nei processi reali (scarichi prima dei carichi)? | Magazzino | M3 | Politica di sottozero e ricalcolo del costo medio |
| Q10 | Si producono **sottoprodotti o co-prodotti** (un ordine che carica più articoli)? | Produzione | M3 | Ordine di produzione con più righe di carico |
| Q11 | Le **varianti configurabili** (colore, misura) sono necessarie nel primo rilascio o dopo? | Product owner | M2 | Righe di distinta con condizioni; il Master Plan le esclude dal primo rilascio |
| Q12 | Gli **avanzamenti per fase** (quantità prodotte fase per fase) servono, o basta il consuntivo a fine ordine? | Produzione | M3 | Il Master Plan esclude il MES; un avanzamento minimo cambierebbe `ordine_produzione_fase` |
| Q13 | L'inventario fisico si fa una volta l'anno, a rotazione o in continuo? | Magazzino | M3 | Blocco dei movimenti durante la conta, inventari parziali |

## Costi

| # | Domanda | Chi risponde | Serve per | Cosa cambia |
|---|---|---|---|---|
| Q14 | Come valuta oggi l'azienda il magazzino a fine anno (costo medio, FIFO, LIFO, costo standard)? | Amministrazione / commercialista | M3 | Metodo di valorizzazione (proposto: costo medio ponderato) |
| Q15 | Esistono **costi standard** annuali ufficiali, o il costo di riferimento è sempre l'ultimo/medio? | Controller | M2 | Ordine delle fonti nella politica di costo |
| Q16 | Le tariffe orarie sono per **reparto**, per **macchina** o per **persona**? | Controller | M2 | Struttura di `tariffa` |
| Q17 | Si gestiscono **valute estere** negli acquisti o nelle vendite? | Amministrazione | M5/M6 | Cambio datato e conversione nei costi |

## Acquisti, vendite, pianificazione

| # | Domanda | Chi risponde | Serve per | Cosa cambia |
|---|---|---|---|---|
| Q18 | Gli ordini fornitore richiedono **approvazione** (sopra una soglia, da un'altra persona)? | Acquisti | M5 | Separazione dei compiti e permesso `ACQUISTI_APPROVA` |
| Q19 | Le consegne ai clienti scaricano sempre con il DDT, o ci sono vendite al banco con sola fattura o scontrino? | Vendite | M6 | Documento operativo che scarica (oggi: DDT o fattura immediata) |
| Q20 | Chi pianifica e con quale granularità (giorni, ore, turni)? Servono calendari per reparto? | Produzione | M7 | Calendari, risorse, ambito del Gantt |
| Q21 | Quali **settori/clienti** richiedono tracciabilità a ritroso (richiami di lotto)? | Qualità | M3 | Genealogia dei lotti obbligatoria o facoltativa |

## Tecnica e infrastruttura

| # | Domanda | Chi risponde | Serve per | Cosa cambia |
|---|---|---|---|---|
| Q22 | Possiamo inizializzare un **repository git** e dove pubblicarlo (server aziendale, GitHub, GitLab)? Oggi il progetto non ha controllo di versione | Responsabile tecnico | subito | Baseline, rollback, revisione del codice, CI |
| Q23 | Su quale server girerà l'ERP, con quale sistema operativo, e chi gestisce i backup? | Responsabile tecnico | M9 | Docker e backup (Docker Desktop sul PC di sviluppo oggi non funziona) |
| Q24 | Si può scaricare da internet sul PC di sviluppo (librerie come ArchUnit, JDK 25)? Oggi la build lavora offline con la cache Maven | Responsabile tecnico | M0 | Strumenti di test e versione di Java |
| Q25 | Quanti utenti contemporanei e quanti articoli/movimenti l'anno per il cliente più grande previsto? | Product owner | M3/M9 | Soglie di prestazione (progetto §2.4) |
| Q26 | Ci sono obblighi di conservazione o privacy (GDPR) particolari per i dati dei dipendenti nei consuntivi? | Amministrazione | M3/M8 | Tempi di conservazione, minimizzazione dei dati nei tempi effettivi per persona |
