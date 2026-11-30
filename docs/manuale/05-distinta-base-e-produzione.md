# 5. Distinta base e produzione

> **Dove si trova:** **Produzione › Distinta base** e **Produzione › Ordini di produzione** · **Chi può usarlo:** Modifica: Amministratore, Produzione e magazzino · Consultazione: Amministrazione e contabilità, Commerciale, Sola lettura

## A cosa serve

La distinta base è la "ricetta" di un prodotto: dice quali componenti servono per farne una unità
e con quali lavorazioni. Partendo dalla distinta il programma calcola quanto costa produrre
l'articolo, quanto tempo di lavoro richiede e quali materiali servono. Dalla stessa pagina
registri la produzione: il programma crea un **ordine di produzione** numerato, scarica i componenti
dal magazzino e carica il prodotto.

## Concetti da conoscere

- **Articolo prodotto**: l'articolo di cui descrivi la ricetta. Può essere un **prodotto
  finito**, un **semilavorato** o un **codice fittizio** (distinta di pianificazione, vedi più avanti).
- **Coefficiente d'uso**: la quantità di un componente che serve per una unità del padre. È la
  quantità che scrivi sulla riga.
- **Componenti**: gli articoli che servono per fare **una unità** del prodotto, con la quantità.
- **Unità della riga**: di solito la quantità di un componente è nella sua unità di misura (vedi il
  capitolo 2). Puoi indicarla anche in un'altra unità se esiste la conversione: per esempio 2 **CF**
  di viti, con 1 CF = 100 PZ, valgono 200 pezzi; 500 **G** di un articolo gestito in **KG** valgono
  0,5 kg. Il programma fissa la conversione quando salvi la distinta.
- **Scarto %**: la parte di materiale che si perde in lavorazione. Con 0,2 litri e scarto 10% il
  programma considera 0,22 litri.
- **Multilivello**: un componente può essere un semilavorato con la sua distinta. Il programma
  scende in automatico in tutti i livelli. Il prodotto è il **livello 0**, i suoi componenti il
  livello 1, i loro componenti il livello 2 e così via.
- **Livello del codice (low-level code)**: un codice usato a più livelli (per esempio una vite che
  serve sia al prodotto sia a un suo semilavorato) prende il livello **più basso** a cui compare. È
  l'ordine in cui il programma calcola i fabbisogni: un codice si calcola dopo tutti i suoi padri.
- **Distinta a pettine o complessa**: a pettine se ha un solo livello (la "ricetta" delle industrie
  di processo), complessa se ha più livelli.
- **Versioni**: un articolo può avere più distinte (v1, v2, ...), ma **una sola è attiva**
  (*rilasciata*). Calcoli e produzione usano sempre quella attiva. Una versione nasce **in bozza**,
  si può modificare finché non la attivi e da quel momento **non cambia più**: per correggerla crei
  una nuova versione. Così ogni produzione registrata resta legata alla ricetta usata davvero.
- **Ciclo di lavorazione**: l'elenco ordinato delle **fasi**. Ogni fase usa un processo (vedi il
  capitolo 4) e ha due tempi in minuti:
  - **attrezzaggio**: il tempo per preparare la macchina, una volta per lotto, qualunque sia la
    quantità;
  - **ciclo**: il tempo di lavoro per ogni pezzo.
- **Lotto standard**: la quantità che produci di solito in una volta. Il tempo di attrezzaggio si
  divide su questa quantità per calcolare il costo standard.
- **Costo standard**: quanto costa produrre una unità, con materiali e lavorazioni, calcolato sul
  lotto standard.
- **Attrezzature**: su ogni fase puoi annotare i materiali accessori che servono in produzione
  (utensili, maschere, stampi). Non entrano nei costi.
- **Fantasma**: un semilavorato che esiste fisicamente ma non passa dal magazzino (per esempio un
  pezzo verniciato che va subito in montaggio). Lo riconosci perché ha una distinta attiva e **non è
  gestito a magazzino**. In produzione il programma non preleva il fantasma ma i suoi componenti, e
  aggiunge al costo le sue lavorazioni.
- **Distinta combinata**: ogni riga può valere per la **distinta tecnica** (come l'ufficio tecnico ha
  progettato il prodotto), per la **distinta di produzione** (come si monta davvero) o per entrambe.
  Produzione, costi, fabbisogni e impegni usano sempre la distinta di produzione.
- **Distinta per opzioni (configurabile)**: descrive un prodotto con varianti. Le righe si
  raggruppano in **gruppi di varianti** (per esempio COLORE: rosso, blu, bianco) da cui si sceglie
  una sola alternativa; ci sono **accessori facoltativi** da accettare o rifiutare e **parametri**
  numerici (per esempio la lunghezza in metri) che moltiplicano la quantità di alcune righe. I
  **vincoli** dicono quali scelte non possono stare insieme (*esclude*) e quali portano con sé un
  accessorio (*richiede*). Ogni gruppo ha un'alternativa **predefinita**, usata quando nessuno sceglie.
- **Distinta di pianificazione**: la distinta di un **codice fittizio** (famiglia di prodotti,
  prodotto medio, modulo). Le quantità sono i **coefficienti d'uso del mix**: per esempio 0,45 vuol
  dire che il 45% della famiglia è di quel tipo. Serve a passare da una previsione di vendita sulla
  famiglia ai fabbisogni dei singoli prodotti e componenti. Non si produce.
- **Lead time**: i giorni che servono per comprare (materie prime) o produrre (semilavorati e
  prodotti) un codice; si indica nella scheda dell'articolo. Il **lead time cumulativo** è il
  percorso più lungo dal primo ordine alla consegna del prodotto.

## Come fare...

### Come consultare l'elenco delle distinte

Apri **Produzione › Distinta base**. Per ogni distinta vedi **Articolo**, **Descrizione**, **Tipo**,
**Categoria** dell'articolo, **Versione**, il numero di **Componenti** e di **Fasi** e lo **Stato**: **bozza**, **attiva** o **obsoleta**.
Accanto allo stato le etichette **configurabile** (distinta con varianti, accessori o parametri) e
**pianificazione** (distinta di un codice fittizio) indicano le distinte speciali. Fai clic su una riga
per aprirla. La pagina della distinta ha queste schede: **Struttura e ciclo**, **Esplosione**,
**Riepilogo e lead time**, **Configuratore** (solo per le distinte configurabili), **Costi**, **Tempi**,
**Fabbisogni e produzione**. Con il pulsante **Elenco** torni all'elenco.

Sopra l'elenco, le schede **Livelli dei codici** e **Distinte uguali** servono all'analisi delle
strutture (vedi più avanti).

Con il campo **Categoria** sopra l'elenco filtri le distinte per categoria dell'articolo (vedi il
capitolo 2): scegliendo una macro categoria vedi le distinte di tutti gli articoli del ramo, per
esempio tutti i *Prodotti finiti*. **Senza categoria** mostra le distinte degli articoli non ancora
classificati. Anche dentro la distinta compare la categoria dei componenti: nella scheda **Struttura e
ciclo** sotto il componente, nell'**Esplosione** passando con il mouse sull'articolo, nel **Riepilogo
e lead time** nella colonna **Categoria**, nella scheda **Costi** sotto ogni materiale.

Se il tuo ruolo è di sola consultazione vedi tutte le schede, ma i campi sono bloccati e i pulsanti
per salvare, creare versioni, eliminare e registrare la produzione non compaiono.

### Come creare una distinta

1. Premi **+ Nuova distinta**. Si apre la pagina **Nuova distinta base**.
2. In **Articolo prodotto \*** scegli il prodotto finito, il semilavorato o il codice fittizio.
3. Se vuoi, scrivi una **Descrizione** (per esempio *Versione con gambe in faggio*).
4. Indica il **Lotto standard**. Se lo lasci vuoto vale 1.
5. Nella sezione **Componenti (per 1 unità)** premi **+ Aggiungi componente** per ogni componente.
   Su ogni riga scegli il **Componente**, indica la **Quantità** e, se serve, l'**Unità** (vedi sotto),
   lo **Scarto %** e le **Note**. Per togliere una riga premi il pulsante **Elimina** in fondo alla riga.
6. Nella sezione **Ciclo di lavorazione** premi **+ Aggiungi fase** per ogni fase (vedi sotto).
7. Premi **Salva distinta**. Compare il messaggio *"Distinta salvata"* e si aprono le altre schede.

La nuova distinta nasce **in bozza** (accanto al lotto standard compare l'etichetta **bozza**) con il
numero di versione successivo: puoi correggerla e salvarla quante volte vuoi. Quando è pronta premi
**Attiva questa versione**: il programma ricontrolla la struttura, la mette in uso e la blocca. Compare
il messaggio *"Versione attivata: è quella usata da costi e produzione"* e l'etichetta diventa
**attiva**. Se l'articolo aveva già una versione attiva, quella diventa obsoleta.

Aprendo una versione attiva o obsoleta leggi in alto un avviso, per esempio *"Versione attiva dal
24/11/26, 15:37 (amministratore): è quella usata da costi e produzione e non si modifica"*. I campi
sono bloccati e **Salva distinta**, **Elimina**, **+ Aggiungi componente** e **+ Aggiungi fase** non
compaiono: per cambiarla premi **Salva come nuova versione**.

### Come scrivere la quantità di un componente in un'altra unità

1. Nella riga del componente, la colonna **Unità** mostra l'unità base dell'articolo (per esempio
   **KG**).
2. Apri l'elenco: trovi solo le unità per cui esiste una conversione, generale (per esempio **G** e
   **T** per un articolo in KG) o propria dell'articolo (per esempio **CF** se nell'articolo hai
   indicato 1 CF = 100 PZ). Le conversioni si gestiscono in **Anagrafiche › Unità di misura** e
   nella scheda dell'articolo (vedi il capitolo 2).
3. Scegli l'unità e scrivi la **Quantità** in quell'unità. Sotto la quantità compare il valore
   nell'unità base, per esempio *= 0,3 KG* per 300 G.
4. Premi **Salva distinta**.

Il **Costo unitario** della riga resta per unità base: sotto compare per esempio *per KG*. Se cambi
il componente, l'unità torna quella base.

### Come impostare il ciclo di lavorazione

1. Nella scheda **Struttura e ciclo** premi **+ Aggiungi fase**.
2. Nella colonna **Processo** scegli la lavorazione. Sotto compare il reparto oppure la scritta
   *lavorazione esterna*.
3. In **Descrizione fase** puoi precisare cosa si fa. Se la lasci vuota vale la descrizione del
   processo.
4. Indica **Attrezzaggio (min/lotto)** e **Ciclo (min/pz)**, in minuti. Per le lavorazioni esterne
   puoi lasciarli a zero: il costo è quello per pezzo del terzista.
5. Se servono, scrivi in **Attrezzature** gli utensili, le maschere o gli stampi della fase (per
   esempio *stampo S12*). Sono una nota per la produzione: non entrano nei costi.
6. Usa i pulsanti **Sposta su** e **Sposta giù** per mettere le fasi in ordine. La colonna **Pos.**
   si numera da sola (10, 20, 30...).
7. Premi **Salva distinta**.

Se non ci sono fasi leggi *"Nessuna fase: il costo standard comprende solo i materiali"*. Un codice
fittizio non si lavora: nella sua distinta **+ Aggiungi fase** non c'è e leggi *"Un codice fittizio
non si lavora: la sua distinta non ha ciclo di lavorazione"*.

### Come leggere costi e margine nella scheda Struttura e ciclo

In alto, dopo il salvataggio, vedi per **una unità**: **Materiali**, **Lavorazioni**, **Costo
standard (1 unità)** e **Tempo per pezzo**. Se l'articolo ha un prezzo di vendita vedi anche
**Prezzo di vendita** e **Margine**, in euro e in percentuale.

Nella colonna **Costo unitario** dei componenti:

- per un materiale vedi il suo costo, scelto secondo la **politica di costo** dell'azienda (vedi il
  capitolo 12): il prezzo d'acquisto dell'anagrafica (impostazione iniziale), l'ultimo costo
  d'acquisto o il costo medio di magazzino. Sotto la tabella una nota dice quale vale. Con la
  politica **Anagrafica**, in una bozza e se puoi modificare anche gli articoli, fai clic sul
  costo: si apre la finestra **Costo d'acquisto**, cambi il **Prezzo d'acquisto** e premi **Salva
  costo**. Il nuovo valore va nell'anagrafica dell'articolo e vale per tutte le distinte. Con le
  altre politiche il costo non si modifica da qui: viene dai carichi di magazzino;
- per un semilavorato con distinta attiva vedi il costo calcolato e il collegamento **dalla sua
  distinta**.

### Esempio: come il programma calcola costi e tempi

Prodotto finito **PF-SEDIA**, prezzo di vendita 45,00 €, **Lotto standard** 10.

| Componente | Quantità | Scarto % | Costo d'acquisto | Costo per 1 sedia |
|---|---|---|---|---|
| MP-GAMBA | 4 PZ | 0 | 2,00 € | 8,00 € |
| MP-SEDILE | 1 PZ | 0 | 10,00 € | 10,00 € |
| MP-VERNICE | 0,2 LT | 10 | 15,00 € al litro | 0,22 × 15,00 = 3,30 € |
| **Materiali** | | | | **21,30 €** |

| Fase | Processo | Attrezzaggio | Ciclo | Costo del processo |
|---|---|---|---|---|
| 10 | MONTAGGIO, interno, reparto Assemblaggio | 20 min | 6 min/pz | 30,00 € / h |
| 20 | VERNICIATURA esterna (terzista) | 0 | 0 | 4,00 € / pz |

Calcolo sul lotto standard di 10 sedie:

- Montaggio: 20 + 6 × 10 = 80 minuti. 80 ÷ 60 × 30,00 = **40,00 €**.
- Verniciatura: 10 × 4,00 = **40,00 €**.
- Lavorazioni: 80,00 € ÷ 10 = **8,00 €** a sedia.
- **Costo standard** = 21,30 + 8,00 = **29,30 €**. **Margine** = 45,00 − 29,30 = **15,70 €** (34,9%).
- **Tempo per pezzo** = 80 minuti ÷ 10 = **8 min**.

Se produci **una sola** sedia l'attrezzaggio pesa tutto su quel pezzo: il montaggio dura 20 + 6 = 26
minuti e costa 13,00 €, la verniciatura 4,00 €, e il costo unitario sale a **38,30 €**. Per questo
il lotto standard deve essere realistico.

Se MP-SEDILE fosse un semilavorato con la sua distinta, il programma calcolerebbe il suo costo con
la sua ricetta e il suo ciclo, per il numero di sedili che servono (10 per 10 sedie), e lo
sommerebbe al costo della sedia.

### Come vedere l'esplosione

1. Apri la scheda **Esplosione**.
2. In **Quantità da produrre** indica quanti pezzi vuoi fare.
3. In **Distinta** scegli **di produzione** (impostazione iniziale: è quella usata da produzione, costi
   e fabbisogni) o **tecnica (progettazione)**.
4. In una distinta configurabile valgono le scelte predefinite, scritte in alto in **Scelte
   (predefinite)**. Spunta **Con tutte le opzioni** per vedere tutte le alternative e tutti gli
   accessori: serve solo a consultare la struttura, quantità e costi non sono quelli di un prodotto
   reale e lo ricorda un avviso.
5. Leggi l'albero: ogni livello è rientrato e numerato (1., 2., ...). Per ogni articolo vedi **Q.tà
   per padre**, **Q.tà totale**, **Costo unitario**, **Costo totale**, solo per le sue fasi
   **Lavorazioni** e **Tempo**, poi **Lead time** e **Avvio** (quanti giorni prima della consegna va
   ordinato o messo in produzione). In alto leggi il **Lead time cumulativo**.

Accanto al codice possono comparire le etichette **fantasma**, il nome del gruppo di varianti (per
esempio **FINITURA**) o **accessorio**, e **solo tecnica** o **solo produzione** per le righe di una
sola vista. Le quantità comprendono lo scarto. Il costo unitario di un semilavorato comprende i suoi
materiali e le sue lavorazioni.

### Come usare le schede Costi e Tempi

1. Apri la scheda **Costi** o **Tempi**.
2. Lascia vuoto il campo **Quantità** per fare il calcolo sul lotto standard, oppure scrivi un'altra
   quantità.

La scheda **Costi** mostra **Materiali**, **Lavorazioni interne**, **Lavorazioni esterne**, **Costo
totale** e **Costo unitario**, poi la tabella **Materiali d'acquisto** (tutti i materiali di tutti i
livelli, sommati) e la tabella **Lavorazioni** con **Tempo**, **Tariffa** e **Costo** di ogni fase.

La scheda **Tempi** mostra **Attrezzaggio**, **Lavorazione**, **Totale** e **Per pezzo**, poi le
tabelle **Per reparto** e **Fasi**. È il *contenuto di lavoro*: la somma dei minuti di tutte le
fasi. Non è il tempo che passa dall'inizio alla fine della produzione. Nell'esempio, per 10 sedie:
attrezzaggio 20 min, lavorazione 1 h, totale 1 h 20 min, per pezzo 8 min.

In entrambe le schede le fasi dei semilavorati compaiono con la dicitura *liv. N* e il loro codice.

**Costi per categoria.** La scheda **Costi** raggruppa anche il costo dei materiali per **macro
categoria**, dalla più costosa, con la percentuale sul costo totale dei materiali. Dentro ogni macro
categoria c'è il dettaglio per categoria. Per esempio, per un tavolo: *Materie prime* 87,5% (di cui
*Legno › Tavole* 37,5% e *Ferramenta* 50%), *Senza categoria* 12,5%. I materiali senza categoria sono
sempre nell'ultima voce.

Nella schermata è la tabella **Materiali per categoria**, tra i totali e la tabella **Materiali
d'acquisto**: per ogni macro categoria (in grassetto) leggi i **Materiali** diversi, il **Costo** e la
**Quota** con una barra; sotto, rientrate, le sue categorie con il percorso senza la macro categoria
(per esempio *Legno › Tavole*). Se una parte dei materiali è assegnata direttamente alla macro
categoria, compare la riga *direttamente in ...*.

### Come controllare i fabbisogni prima di produrre

1. Apri la scheda **Fabbisogni e produzione**.
2. Indica la **Quantità da produrre**.
3. In **Deposito** è già scelto il deposito predefinito, indicato con *(predefinito)*: è quello da cui la
   produzione scarica i componenti. Se produci da un altro deposito, sceglilo. Con **Tutti i depositi
   (solo verifica)** il controllo somma le giacenze di tutti i depositi, ma **Registra produzione** resta
   disattivato: per produrre serve il deposito da cui scaricare.
4. Leggi le due tabelle:
   - **Componenti diretti (scaricati dalla produzione)**: i componenti di primo livello, cioè quelli
     che la produzione toglie davvero dal magazzino;
   - **Materie prime (esplosione completa)**: i materiali di base di tutti i livelli, utile per
     sapere cosa ordinare ai fornitori.
5. Per ogni articolo vedi **Fabbisogno**, **Giacenza**, **Impegnato** (quanto è già promesso a ordini
   clienti aperti e ordini di produzione in bozza) e **Mancante**. Se non manca nulla leggi **OK**.

In una distinta configurabile il controllo e la produzione usano le scelte predefinite: lo ricorda
l'avviso *"Distinta configurabile: qui si usano le scelte predefinite. Per produrre altre varianti usa
la scheda Configuratore"*. In una distinta di pianificazione (codice fittizio) **Registra produzione**
non c'è.

### Come registrare una produzione

1. Nella scheda **Fabbisogni e produzione** indica **Quantità da produrre**, **Deposito**, **Data
   produzione** e, se vuoi, le **Note**.
2. Controlla che nei componenti diretti non manchi nulla.
3. Premi **Registra produzione** e conferma.
4. Leggi il messaggio, per esempio *"Prodotte 5 unità di PF-SEDIA al costo unitario di 30,30 €
   (4 movimenti di magazzino). Ordine di produzione n. 3/2026."*. Il numero dell'ordine è un
   collegamento: lo apre in **Ordini di produzione**.

Si produce solo dalla versione **attiva** della distinta: in una bozza o in una versione obsoleta il
pulsante **Registra produzione** non c'è e compare l'avviso *"Si produce solo dalla versione attiva
della distinta"*. Cosa fa il programma, tutto in un'unica operazione (se un componente non basta non
registra nulla):

- crea un **ordine di produzione** numerato (per esempio *3/2026*) collegato alla versione della
  distinta, con la copia dei componenti;
- **scarica** dal deposito i componenti di primo livello gestiti a magazzino, scarto compreso
  (nell'esempio: 20 gambe, 5 sedili, 1,1 litri di vernice), al loro **costo medio** di magazzino;
- **carica** il prodotto finito nello stesso deposito al **costo di produzione**: costo dei
  componenti prelevati più le lavorazioni del ciclo per la quantità prodotta (per 5 sedie
  l'attrezzaggio si divide su 5 pezzi). Questo costo entra nel costo medio del prodotto in magazzino.

Il prezzo d'acquisto del prodotto nell'anagrafica articoli **non** cambia: il costo di produzione
resta nel magazzino e nell'ordine di produzione.

I movimenti hanno come riferimento l'ordine, il codice dell'articolo e la versione della distinta,
per esempio *Produzione 3/2026 PF-SEDIA (DB v1)*, e sono collegati all'ordine.

**Registra produzione** è la via rapida: crea l'ordine e lo conferma subito. Se vuoi preparare la
produzione prima di farla, o correggere le quantità effettive dei componenti, usa la pagina **Ordini
di produzione** (vedi sotto).

### Come consultare gli ordini di produzione

Apri **Produzione › Ordini di produzione**. Per ogni ordine vedi **Numero**, **Data**, **Articolo**,
versione della **Distinta**, **Quantità**, **Deposito**, **Costo standard**, **Costo effettivo** (dopo
la conferma) e **Stato**. Per gli ordini di una distinta configurabile, sotto l'articolo leggi le
scelte, per esempio *FINITURA: MP-COLLA; L = 2 M*. Con i filtri **Anno** (vuoto = tutti) e **Stato**
restringi l'elenco. Fai clic su una riga per aprire l'ordine.

### Come preparare un ordine di produzione in bozza

1. Premi **+ Nuovo ordine**.
2. In **Distinta base *** scegli il prodotto: l'elenco mostra solo le distinte attive, con la
   versione (i codici fittizi non ci sono, perché non si producono).
3. Indica **Quantità da produrre ***, il **Deposito** (vuoto = predefinito), la **Data** (vuota =
   oggi) e, se vuoi, le **Note**.
4. Se accanto alla distinta compare *— configurabile*, sotto si apre la sezione **Configurazione** con
   le domande del configuratore, già impostate sulle scelte predefinite: cambia quelle che servono.
5. Premi **Crea bozza**: l'ordine riceve il numero e si apre.

L'ordine di una distinta configurabile copia solo i materiali delle scelte fatte (è la distinta
"temporanea" di quell'ordine) e le conserva anche se cambi la quantità. Nel dettaglio le leggi alla
voce **Configurazione**. Un ordine configurato si crea anche dalla scheda **Configuratore** della
distinta, con **Crea ordine di produzione**.

La bozza **impegna** i componenti nel deposito (li vedi in **Impegnato** nel controllo magazzino) ma
non muove il magazzino. Nella tabella **Componenti** vedi per ogni materiale la quantità
**Prevista** (dalla distinta, scarto compreso), l'**Effettiva** e la **Giacenza** del deposito: una
giacenza più bassa dell'effettiva è in rosso e la conferma verrà rifiutata. Le quantità sono
nell'unità base di ogni componente.

Finché l'ordine è in bozza puoi cambiare quantità, deposito, data e note, e correggere l'**Effettiva**
di un componente (per esempio per uno sfrido), poi premere **Salva**. Se cambi la quantità da
produrre, le quantità previste si ricalcolano dalla distinta; restano le effettive che hai corretto
a mano.

### Come confermare un ordine di produzione

1. Apri l'ordine in bozza e premi **Conferma produzione**.
2. Conferma alla domanda: il programma scarica i componenti per le quantità effettive e carica il
   prodotto (se hai modifiche non salvate le salva prima).
3. Leggi *"Ordine confermato: movimenti di magazzino registrati"*. In alto compare chi l'ha
   confermato e quando, in basso la tabella **Movimenti di magazzino**, nei totali il **Costo
   effettivo (1 unità)**.

Un ordine confermato non si modifica né si elimina.

### Come stornare un ordine di produzione

1. Apri l'ordine confermato e premi **Storna**.
2. Scrivi il **Motivo *** (per esempio *quantità registrata per errore*) e premi **Storna ordine**.
3. Il programma registra i movimenti opposti: il prodotto esce dal magazzino e i componenti
   rientrano. L'ordine resta nell'elenco con lo stato **stornato**, il motivo e chi l'ha stornato.

Serve che il prodotto sia ancora in giacenza nel deposito.

### Come eliminare un ordine in bozza

Apri la bozza, premi **Elimina** e conferma: i componenti impegnati tornano disponibili. Il numero
dell'ordine non si recupera.

### Come rendere una distinta combinata o configurabile

1. Apri la distinta in bozza (o crea una nuova versione).
2. Sopra la tabella dei componenti spunta **Viste, varianti e parametri**: compaiono le colonne
   **Vista**, **Variante**, **Accessorio**, **Predefinita** e **Parametro** e le sezioni **Parametri** e
   **Vincoli tra le scelte**. Se la distinta usa già queste funzioni le colonne restano sempre visibili
   e la spunta è bloccata. La tabella diventa più larga: scorrila in orizzontale.
3. In **Vista** scegli per ogni riga **Entrambe** (impostazione iniziale), **Tecnica** (solo distinta
   tecnica, di progettazione) o **Produzione** (solo distinta di produzione).
4. Per un gruppo di alternative scrivi lo stesso nome in **Variante** su ogni riga del gruppo, per
   esempio *COLORE* sulle righe della vernice rossa, blu e bianca. Il nome si scrive in maiuscolo e
   quelli già usati compaiono nell'elenco. Su una riga del gruppo spunta **Predefinita**: se ne spunti
   un'altra, la precedente si toglie da sola.
5. Per un optional spunta **Accessorio** (sulle righe con una variante la casella è bloccata). Spunta
   anche **Predefinita** se l'accessorio è incluso quando nessuno sceglie.
6. Se la quantità di una riga dipende da una misura, scegli in **Parametro** il codice del parametro
   (vedi sotto).
7. Premi **Salva distinta**. Accanto allo stato compare l'etichetta **configurabile** e si aggiunge la
   scheda **Configuratore**.

Lo stesso componente può comparire su più righe se le viste non si sovrappongono (una riga **Tecnica**
e una **Produzione**) o se è un'alternativa o un accessorio.

### Come definire parametri e vincoli

**Parametri.** Nella sezione **Parametri** premi **+ Aggiungi parametro** e compila **Codice \***
(lettere, cifre e _, per esempio **L**), **Descrizione** (*Lunghezza*), **Unità** (*M*), **Minimo**,
**Massimo** e **Predefinito**, il valore usato quando nessuno lo indica. Poi, sulle righe che dipendono
dalla misura, scegli **L** in **Parametro**: la quantità della riga viene moltiplicata per il valore.
Esempio: 0,2 LT di vernice con parametro L e L = 1,2 M danno 0,24 LT.

**Vincoli.** Nella sezione **Vincoli tra le scelte** premi **+ Aggiungi vincolo** (servono almeno due
alternative o accessori). In **Se si sceglie \*** scegli un componente; in **allora \*** scegli
**esclude** (le due scelte non possono stare insieme) o **richiede** (la prima porta con sé la seconda,
che il programma aggiunge da solo); in **Componente \*** scegli l'altro componente. Gli elenchi
propongono solo le alternative e gli accessori di questa distinta, con il nome del gruppo o la scritta
*accessorio*, per esempio *MP-COLLA (FINITURA)*.

Premi **Salva distinta**. Quando attivi la versione, il programma controlla che anche le scelte
predefinite rispettino i vincoli.

### Come usare il configuratore

1. Apri una distinta configurabile e la scheda **Configuratore**.
2. Nella sezione **Scelte** trovi:
   - un elenco per ogni gruppo di varianti, con le alternative (la predefinita è indicata con
     *(predefinita)*);
   - un campo per ogni parametro, con l'intervallo ammesso sotto (per esempio *da 1 a 3 M*);
   - una spunta per ogni accessorio in **Accessori facoltativi**.

   Le domande dei semilavorati configurabili hanno accanto il loro codice, per esempio
   *(in SL-TELAIO)*. Sotto sono elencati i vincoli, per esempio *MP-COLLA non si può avere insieme a
   MP-LEGNO*.
3. Indica la **Quantità**.
4. Il programma calcola da solo. Sotto leggi la descrizione delle scelte (per esempio *FINITURA:
   MP-VERNICE; L = 1,2 M*), **Materiali**, **Lavorazioni**, **Costo unitario**, **Costo totale**,
   **Lead time cumulativo** e l'albero del prodotto configurato.
5. Se una scelta non è ammessa compare l'avviso, per esempio *"Configurazione non ammessa: PF-TAVOLO:
   combinazione non ammessa, MP-COLLA esclude MP-LEGNO"*. Cambia le scelte.
6. Con **Torna alle predefinite** riparti dalle scelte proposte dalla distinta.
7. Sulla versione attiva, se puoi creare ordini di produzione, premi **Crea ordine di produzione**: il
   programma crea l'ordine in bozza con queste scelte e lo apre. Su una bozza o su una versione obsoleta
   il pulsante non c'è e leggi *"Il configuratore usa questa versione, ma l'ordine di produzione si crea
   solo dalla versione attiva"*.

Il configuratore non salva nulla: si può usare anche con un ruolo di sola consultazione.

### Come leggere il riepilogo e il profilo temporale

1. Apri la scheda **Riepilogo e lead time**.
2. Indica la **Quantità da produrre** e in **Distinta** scegli **di produzione** o **tecnica
   (progettazione)**.
3. In alto leggi la **Struttura** (*A pettine* se ha un solo livello, *Complessa* se ne ha di più), la
   **Profondità**, i **Codici diversi** e il **Lead time cumulativo**, cioè il percorso più lungo dal
   primo ordine alla consegna.
4. La tabella **Profilo di numerosità** mostra con una barra quanti codici diversi ci sono a ogni
   livello.
5. La tabella **Codici (esplosione riepilogativa)** elenca ogni codice una volta con:
   - il livello più basso a cui compare (**Liv.**), la **Categoria** e la **Quantità** totale di tutti
     i livelli;
   - l'**Azione**: **produrre**, **acquistare**, **fantasma** o **pianificazione**;
   - il **Lead time**;
   - l'**Avvio**: quanti giorni prima della consegna va ordinato o messo in produzione (per esempio
     *-12 gg*).

Esempio della pala da neve: per 8 pale servono 80 rivetti, 4 per pala nel montaggio e 6 nel gruppo
pala. Il lead time di ogni codice si indica nella scheda dell'articolo (capitolo 2): finché è zero,
avvio e lead time cumulativo valgono 0.

### Come preparare il piano dei fabbisogni

1. Apri **Produzione › Piano fabbisogni**.
2. Nella sezione **Cosa produrre o vendere** scegli l'**Articolo** e indica la **Quantità**. Con
   **+ Aggiungi articolo** aggiungi altri prodotti (per esempio tutta la produzione del giorno, o la
   previsione di una famiglia).
3. Scegli il **Deposito**: **Tutti i depositi** somma le giacenze.
4. Scegli le opzioni, tutte spuntate all'inizio:
   - **Fabbisogno netto**: toglie quello che è già a magazzino; senza spunta ottieni il piano lordo;
   - **Togli gli impegni**: la merce promessa a ordini clienti e di produzione non è disponibile;
   - **Togli la scorta minima**: la scorta minima non si usa.
5. Premi **Calcola piano**.

Per ogni codice il piano mostra:

- **Liv.**, **Codice** (con descrizione, categoria e famiglia), **Tipo** e **Azione**;
- **Lordo**: quanto serve, sommando tutti i prodotti e tutti i livelli;
- solo nel piano netto, la disponibilità: **Giacenza**, **Impegnato**, **Scorta** e **Disponibile**
  (giacenza meno impegnato e scorta);
- solo nel piano netto, il risultato: **Netto** (lordo meno disponibile, in rosso se maggiore di zero),
  **Lotto** e **Ordine suggerito** (il netto arrotondato al lotto di riordino);
- **Lead time** e **Fornitore abituale**.

Sopra la tabella leggi quanti codici sono da ordinare o produrre. Con **Azione**, **Categoria** e
**Cerca** filtri l'elenco, per esempio solo **Da acquistare**, o solo le *Materie prime* (una
categoria comprende le sue sottocategorie).

I semilavorati già a magazzino si usano prima di esplodere: se servono 10 semilavorati e ne hai 4, il
programma ne fa produrre 6 e calcola i materiali solo per quei 6. Fantasmi e codici fittizi non hanno
giacenza: si esplodono nei componenti. Le distinte configurabili usano le scelte predefinite. Il piano
non salva nulla.

Esempio degli hamburger: con 40 regular, 90 super e 70 super-duper servono 45 kg di carne; con 25
panini e 20 panini al sesamo in magazzino ne vanno ordinati 15 e 140.

### Come fare una previsione per famiglia

1. In **Anagrafiche › Articoli** crea un articolo di tipo **Fittizio** per la famiglia (per esempio
   *AUTO — Automobili*).
2. Crea la sua distinta: in **Articolo prodotto \*** scegli il codice fittizio. I componenti sono le
   sottofamiglie (altri codici fittizi) o i prodotti, con il coefficiente del mix come quantità (0,25 =
   25%). La sezione si chiama **Componenti e coefficienti del mix (per 1 unità)** e il ciclo di
   lavorazione non c'è.
3. Attivala: accanto allo stato compare l'etichetta **pianificazione**.
4. Nel **Piano fabbisogni** indica il codice fittizio con la previsione: ottieni quella dei prodotti e
   dei componenti.

Esempio: 200.000 auto × 0,25 coupé × 0,45 benzina × 0,45 1400 cc = 10.125 coupé benzina 1400.

Con lo stesso sistema si costruiscono la **super bill** (un prodotto medio con i moduli di opzione e la
loro percentuale) e le distinte **modulari** (un modulo per le parti comuni e uno per ogni opzione). Un
codice fittizio non si produce: nella sua scheda **Fabbisogni e produzione** non c'è **Registra
produzione** e un avviso rimanda al piano.

### Come vedere i livelli dei codici e le distinte uguali

Nell'elenco **Produzione › Distinta base** ci sono due schede di analisi:

- **Livelli dei codici**: ogni codice delle distinte attive con il **Livello** più basso a cui compare
  (il *low-level code*), il **Tipo**, le etichette **ha distinta** e **fantasma** e il numero di
  **Padri**. Con **Cerca** trovi un codice.
- **Distinte uguali**: le distinte attive con gli stessi componenti e le stesse quantità, raggruppate.
  Sono candidate alla standardizzazione: se ne tiene una sola. Se non ce ne sono leggi *"Nessuna
  distinta uguale a un'altra"*.

Per un singolo articolo, l'implosione su tutti i livelli e l'analisi prima di eliminarlo sono nel
**dove usato** dell'anagrafica articoli (capitolo 2).

### Come creare una nuova versione

1. Apri la distinta da cui partire.
2. Premi **Salva come nuova versione**. Il programma crea una copia in bozza della versione salvata,
   con componenti e ciclo, e la apre. Leggi *"Creata una nuova versione in bozza: modificala e poi
   premi Attiva questa versione"*. Se avevi modifiche non salvate, il programma ti avvisa che non
   vengono riportate nella copia.
3. Modifica la nuova versione e premi **Salva distinta**.
4. Quando è pronta premi **Attiva questa versione**. La versione attiva precedente diventa
   obsoleta.

Puoi anche rimettere in uso una versione obsoleta: aprila e premi **Attiva questa versione**. Resta
identica a com'era.

### Come togliere dall'uso una versione senza sostituirla

1. Apri la versione attiva e premi **Togli dall'uso**.
2. Conferma: la versione diventa **obsoleta** e l'articolo resta senza distinta attiva. Non si può
   produrre finché non attivi una versione.

### Come eliminare una distinta

1. Apri la distinta in bozza e premi **Elimina**.
2. Conferma alla domanda *"Eliminare questa bozza della distinta base?"*.

Si eliminano solo le **bozze**. Le versioni attive e obsolete restano nello storico, perché le
produzioni registrate puntano a loro.

## Stati

Lo stato compare come etichetta nell'elenco, nella scheda della distinta e nel **dove usato** degli
articoli.

| Stato | Significato | Pulsanti |
|---|---|---|
| **bozza** | Versione in preparazione. | **Salva distinta**, **Attiva questa versione**, **Salva come nuova versione**, **Elimina** |
| **attiva** (rilasciata) | È la ricetta in uso: vale per costi, esplosioni dei prodotti che la contengono, fabbisogni e produzione. Una sola per articolo. Non si modifica né si elimina. | **Togli dall'uso**, **Salva come nuova versione**, **Registra produzione** |
| **obsoleta** | Versione usata in passato e sostituita (o tolta dall'uso). Si consulta e si può rimettere in uso, ma non si modifica né si elimina. | **Attiva questa versione**, **Salva come nuova versione** |

Gli ordini di produzione hanno tre stati:

| Stato | Significato | Pulsanti |
|---|---|---|
| **bozza** | Impegna i componenti, non muove il magazzino. | **Salva**, **Conferma produzione**, **Elimina** |
| **confermato** | Movimenti registrati. | **Storna** |
| **stornato** | Movimenti annullati da movimenti opposti. | nessuno |

## Regole e controlli del programma

| Controllo | Messaggio che appare |
|---|---|
| La distinta si fa solo per prodotti finiti, semilavorati e codici fittizi. | *La distinta base si può definire solo per prodotti finiti, semilavorati o codici fittizi* |
| L'articolo di una distinta salvata non si cambia. | *Non è possibile cambiare l'articolo di una distinta: crearne una nuova* |
| Ogni componente compare una sola volta nella stessa vista (può ripetersi tra distinta tecnica e di produzione, o come alternativa di una variante). | *Il componente ... è presente più volte nella stessa vista* |
| I servizi non sono componenti. | *Un servizio non può essere componente di una distinta* |
| Un articolo non può contenere sé stesso. | *Un articolo non può essere componente di sé stesso* |
| Niente giri chiusi tra distinte (A contiene B che contiene A). Il controllo si ripete quando attivi una versione. | *Riferimento circolare: ... contiene già ...* |
| Al massimo 25 livelli. | *Struttura della distinta troppo profonda o circolare* |
| Un processo disattivato non entra in un ciclo nuovo. | *Il processo ... è disattivato: riattivalo nell'anagrafica dei processi* |
| Quantità di analisi maggiore di zero. | *La quantità deve essere maggiore di zero* |
| Si produce solo un articolo gestito a magazzino. | *L'articolo prodotto non è gestito a magazzino* |
| Una versione attiva o obsoleta non si modifica. | *La versione ... è rilasciata e non si modifica: crea una nuova versione* |
| Si eliminano solo le bozze. | *La versione ... è rilasciata: non si elimina, resta nello storico* |
| Si produce solo dalla versione attiva. | *Si produce solo dalla versione rilasciata della distinta (la v... è ...)* |
| L'unità della riga deve essere convertibile nell'unità del componente. | *Manca la conversione da ... a ... (unità base) per l'articolo ...* |
| Una distinta si attiva solo con almeno un componente. | *Una distinta senza componenti non si rilascia* |
| La giacenza dei componenti deve bastare. | *Giacenza insufficiente per ... nel deposito ...: disponibile ..., richiesto ...* |
| Un codice fittizio non si lavora. | *Un codice fittizio non si lavora: la sua distinta non ha ciclo di lavorazione* |
| Un codice fittizio usato come componente deve avere una distinta attiva. | *Il codice fittizio ... non ha una distinta in uso: rilasciala prima di usarlo come componente* |
| Una riga è un'alternativa di un gruppo oppure un accessorio, non entrambe. | *...: una riga è o un'alternativa di un gruppo o un accessorio facoltativo, non entrambe* |
| In un gruppo una sola alternativa è predefinita. | *Nel gruppo ... una sola alternativa può essere predefinita* |
| Il parametro di una riga deve essere definito nella distinta. | *...: il parametro ... non è definito nella distinta* |
| Il valore di un parametro deve stare nell'intervallo. | *...: L vale al massimo 5* |
| In un gruppo si sceglie una sola alternativa. | *...: per COLORE si sceglie una sola alternativa* |
| I vincoli collegano solo alternative e accessori. | *Vincolo ...: i vincoli collegano solo alternative di varianti o accessori facoltativi* |
| Le scelte devono rispettare i vincoli (anche quelle predefinite, al rilascio). | *...: combinazione non ammessa, ... esclude ...* oppure *... richiede ..., che è stato escluso* |

Altri comportamenti da conoscere:

- Serve almeno un componente con quantità maggiore di zero. Lo scarto va da 0 a 99,99%.
- Negli elenchi di scelta compaiono solo articoli e processi **attivi**.
- Se la giacenza non basta, nella scheda compare il messaggio *"Giacenza insufficiente di alcuni componenti
  diretti: non è possibile produrre la quantità richiesta"* e **Registra produzione** resta
  disattivato.
- I componenti non gestiti a magazzino entrano nei costi ma non vengono scaricati. Se hanno una
  distinta attiva sono **fantasmi**: la produzione preleva i loro componenti e ne aggiunge le
  lavorazioni.
- La produzione scarica i semilavorati gestiti a magazzino, non i loro materiali: produci prima i
  semilavorati con la loro distinta.
- Le righe della sola distinta tecnica non entrano in produzione, costi, fabbisogni e impegni.
- Senza scelte, una distinta configurabile usa le alternative e gli accessori predefiniti.
- I movimenti di produzione non si eliminano. Una produzione sbagliata si annulla con lo storno
  dell'ordine di produzione: serve che il prodotto sia ancora in giacenza.
- I costi si ricalcolano ogni volta con i costi dei materiali e dei processi del momento; il costo
  di una produzione già registrata invece resta quello del giorno in cui l'hai registrata.

## Domande frequenti

**Le quantità dei componenti sono per un pezzo o per il lotto?**
Sempre per **una unità** del prodotto. Il lotto standard serve solo a dividere l'attrezzaggio.

**Ho cambiato il costo di una materia prima: devo risalvare la distinta?**
No, i costi si ricalcolano da soli. Se modifichi il costo dalla distinta mentre hai altre modifiche
non salvate, il programma ti ricorda di premere **Salva distinta** per vedere il nuovo costo
standard.

**Il pulsante Registra produzione è grigio o non c'è. Perché?**
Se non c'è, la versione aperta non è quella attiva: apri la versione **attiva** dall'elenco. Se è
grigio, manca qualche componente diretto (guarda la colonna **Mancante**), oppure in **Deposito** è scelto
**Tutti i depositi (solo verifica)**: scegli il deposito da cui produci. Può anche darsi che il programma
stia ancora ricalcolando dopo che hai cambiato la quantità: aspetta un istante.

**Posso controllare le giacenze di tutti i depositi insieme?**
Sì: in **Deposito** scegli **Tutti i depositi (solo verifica)**. Serve a capire se il materiale c'è in
azienda, magari in un altro deposito da cui trasferirlo. Per registrare la produzione torna al deposito
da cui scaricare i componenti: il controllo si ripete su quel deposito.

**Perché il costo della produzione è diverso dal costo standard?**
Il costo standard è calcolato sul lotto standard con i costi di riferimento dei materiali; la
produzione usa la quantità che produci davvero e il costo medio dei componenti che preleva dal
magazzino. Con meno pezzi l'attrezzaggio pesa di più su ciascuno.

**Ho attivato una versione e ora non riesco più a salvarla. Perché?**
Una versione attiva non cambia più, così le produzioni già registrate restano legate alla ricetta
usata. Premi **Salva come nuova versione**, correggi la copia e attivala.

**Voglio provare una ricetta diversa senza toccare quella in uso.**
Premi **Salva come nuova versione**: la copia nasce in **bozza**. Confronta i costi e, se ti convince,
premi **Attiva questa versione**.

**Il prodotto si fa con materiale diverso a seconda del cliente. Come faccio?**
Rendi configurabile la distinta: metti le alternative in un gruppo di varianti, gli optional come
accessori facoltativi e le misure come parametri. All'ordine di produzione indichi le scelte del
cliente. Se invece le varianti sono poche e stabili, puoi anche creare articoli diversi, ognuno con la
sua distinta: così hanno giacenze separate.

**Nel configuratore non vedo il pulsante Crea ordine di produzione. Perché?**
Compare solo sulla versione **attiva** della distinta e se il tuo ruolo può creare ordini di
produzione. Su una bozza puoi provare le scelte, ma l'ordine si crea dopo averla attivata.

**Ho indicato il lead time ma l'avvio è sempre 0. Perché?**
Il lead time si indica su ogni articolo, componenti compresi: l'avvio di un codice somma il suo lead
time e quelli dei suoi padri, fino al prodotto. Controlla nella scheda degli articoli il campo **Lead time (giorni)**.

**Che differenza c'è tra un fantasma e un codice fittizio?**
Il fantasma esiste davvero (è un sottoassieme del prodotto) ma non passa dal magazzino. Il codice
fittizio non esiste fisicamente: è una famiglia, un prodotto medio o un modulo che serve solo a
pianificare.

## Collegamenti con altri capitoli

- [2. Articoli](02-articoli.md): tipi, famiglia, lead time, lotto di riordino, fornitore abituale, costi d'acquisto, prezzi di vendita, **dove usato**, implosione e analisi prima di eliminare.
- [4. Processi](04-processi.md): costo orario, costo per pezzo e reparti delle fasi.
- [6. Controllo magazzino](06-magazzino.md): depositi, giacenze e movimenti di produzione.

---
*Ultimo aggiornamento: 27 novembre 2026*
