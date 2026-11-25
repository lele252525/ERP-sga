# 5. Distinta base e produzione

> **Dove si trova:** **Produzione › Distinta base** e **Produzione › Ordini di produzione** · **Chi può usarlo:** Modifica: Amministratore, Produzione e magazzino · Consultazione: Amministrazione e contabilità, Commerciale, Sola lettura

## A cosa serve

La distinta base è la "ricetta" di un prodotto: dice quali componenti servono per farne una unità
e con quali lavorazioni. Partendo dalla distinta il programma calcola quanto costa produrre
l'articolo, quanto tempo di lavoro richiede e quali materiali servono. Dalla stessa pagina
registri la produzione: il programma crea un **ordine di produzione** numerato, scarica i componenti
dal magazzino e carica il prodotto.

## Concetti da conoscere

- **Articolo prodotto**: l'articolo di cui descrivi la ricetta. Può essere solo un **prodotto
  finito** o un **semilavorato**.
- **Componenti**: gli articoli che servono per fare **una unità** del prodotto, con la quantità.
- **Unità della riga**: di solito la quantità di un componente è nella sua unità di misura (vedi il
  capitolo 2). Puoi indicarla anche in un'altra unità se esiste la conversione: per esempio 2 **CF**
  di viti, con 1 CF = 100 PZ, valgono 200 pezzi; 500 **G** di un articolo gestito in **KG** valgono
  0,5 kg. Il programma fissa la conversione quando salvi la distinta.
- **Scarto %**: la parte di materiale che si perde in lavorazione. Con 0,2 litri e scarto 10% il
  programma considera 0,22 litri.
- **Multilivello**: un componente può essere un semilavorato con la sua distinta. Il programma
  scende in automatico in tutti i livelli.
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

## Come fare...

### Come consultare l'elenco delle distinte

Apri **Produzione › Distinta base**. Per ogni distinta vedi **Articolo**, **Descrizione**, **Tipo**,
**Versione**, il numero di **Componenti** e di **Fasi** e lo **Stato**: **bozza**, **attiva** o **obsoleta**.
Fai clic su una riga per aprirla. La pagina della distinta ha cinque schede: **Struttura e ciclo**,
**Esplosione**, **Costi**, **Tempi**, **Fabbisogni e produzione**. Con il pulsante **Elenco** torni
all'elenco.

Se il tuo ruolo è di sola consultazione vedi tutte le schede, ma i campi sono bloccati e i pulsanti
per salvare, creare versioni, eliminare e registrare la produzione non compaiono.

### Come creare una distinta

1. Premi **+ Nuova distinta**. Si apre la pagina **Nuova distinta base**.
2. In **Articolo prodotto \*** scegli il prodotto finito o il semilavorato.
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
5. Usa i pulsanti **Sposta su** e **Sposta giù** per mettere le fasi in ordine. La colonna **Pos.**
   si numera da sola (10, 20, 30...).
6. Premi **Salva distinta**.

Se non ci sono fasi leggi *"Nessuna fase: il costo standard comprende solo i materiali"*.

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
3. Leggi l'albero: ogni livello è rientrato e numerato (1., 2., ...). Per ogni articolo vedi **Q.tà
   per padre**, **Q.tà totale**, **Costo unitario**, **Costo totale** e, solo per le sue fasi,
   **Lavorazioni** e **Tempo**.

Le quantità comprendono lo scarto. Il costo unitario di un semilavorato comprende i suoi materiali e
le sue lavorazioni.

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
la conferma) e **Stato**. Con i filtri **Anno** (vuoto = tutti) e **Stato** restringi l'elenco. Fai
clic su una riga per aprire l'ordine.

### Come preparare un ordine di produzione in bozza

1. Premi **+ Nuovo ordine**.
2. In **Distinta base *** scegli il prodotto: l'elenco mostra solo le distinte attive, con la
   versione.
3. Indica **Quantità da produrre ***, il **Deposito** (vuoto = predefinito), la **Data** (vuota =
   oggi) e, se vuoi, le **Note**.
4. Premi **Crea bozza**: l'ordine riceve il numero e si apre.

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

| Stato | Significato |
|---|---|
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
| La distinta si fa solo per prodotti finiti e semilavorati. | *La distinta base si può definire solo per prodotti finiti o semilavorati* |
| L'articolo di una distinta salvata non si cambia. | *Non è possibile cambiare l'articolo di una distinta: crearne una nuova* |
| Ogni componente compare una sola volta. | *Il componente ... è presente più volte* |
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

Altri comportamenti da conoscere:

- Serve almeno un componente con quantità maggiore di zero. Lo scarto va da 0 a 99,99%.
- Negli elenchi di scelta compaiono solo articoli e processi **attivi**.
- Se la giacenza non basta, nella scheda compare il messaggio *"Giacenza insufficiente di alcuni componenti
  diretti: non è possibile produrre la quantità richiesta"* e **Registra produzione** resta
  disattivato.
- I componenti non gestiti a magazzino entrano nei costi ma non vengono scaricati.
- La produzione scarica i semilavorati dal magazzino, non i loro materiali: produci prima i
  semilavorati con la loro distinta.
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
Una sola versione per articolo può essere attiva. Se le varianti sono stabili, crea articoli diversi,
ognuno con la sua distinta.

## Collegamenti con altri capitoli

- [2. Articoli](02-articoli.md): tipi, costi d'acquisto, prezzi di vendita, **dove usato**.
- [4. Processi](04-processi.md): costo orario, costo per pezzo e reparti delle fasi.
- [6. Controllo magazzino](06-magazzino.md): depositi, giacenze e movimenti di produzione.

---
*Ultimo aggiornamento: 25 novembre 2026*
