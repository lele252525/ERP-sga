# 4. Processi

> **Dove si trova:** **Produzione › Processi** · **Chi può usarlo:** Modifica: Amministratore, Produzione e magazzino · Consultazione: Amministrazione e contabilità, Commerciale, Sola lettura

## A cosa serve

L'anagrafica dei processi è l'elenco delle lavorazioni che servono a produrre i tuoi articoli:
taglio, saldatura, montaggio, verniciatura e così via. Ogni processo ha un costo. Quando inserisci
un processo nel ciclo di lavorazione di una distinta base, il programma usa quel costo per
calcolare quanto costa produrre l'articolo.

## Concetti da conoscere

- **Processo interno**: lavorazione fatta in azienda, con le tue persone e le tue macchine. Si
  valorizza con un **Costo orario** (euro all'ora). Il costo della fase dipende dai minuti di
  lavoro indicati nel ciclo.
- **Processo esterno (terzista)**: lavorazione affidata a un'altra azienda, che ti fa pagare un
  tanto al pezzo. Si valorizza con un **Costo per pezzo**. Il costo della fase è il costo per pezzo
  moltiplicato per la quantità.
- **Reparto**: il gruppo di lavoro o la zona dello stabilimento (per esempio *Falegnameria*,
  *Verniciatura*). Serve a filtrare i processi e a vedere, nella scheda **Tempi** della distinta,
  quanto lavoro c'è in ogni reparto.

## Come fare...

### Come cercare un processo

1. Apri **Produzione › Processi**.
2. Scrivi nel campo **Cerca** una parte del codice o della descrizione.
3. Se vuoi, scegli un **Reparto** oppure, nel campo **Tipo**, **Interni** o **Esterni (terzisti)**.
4. Fai clic su una riga per aprire la scheda.

L'elenco mostra **Codice**, **Descrizione**, **Reparto**, **Tipo** (etichetta **interno** o
**esterno**) e **Costo**: per i processi interni vedi il costo all'ora (per esempio *30,00 € / h*),
per quelli esterni il costo al pezzo (per esempio *4,00 € / pz*).

### Come creare un processo interno

1. Premi **+ Nuovo processo**.
2. Compila **Codice \*** (per esempio `TAGLIO`). Il codice viene scritto in maiuscolo.
3. Compila **Descrizione \*** (per esempio *Taglio a misura*).
4. Indica il **Reparto**. Mentre scrivi, il programma ti propone i reparti già usati: sceglierne uno
   evita doppioni scritti in modo diverso.
5. Lascia senza spunta **Lavorazione esterna (terzista)**.
6. Indica il **Costo orario**. Comprendi il costo della persona e della macchina.
7. Lascia spuntato **Attivo** e premi **Salva**.

### Come creare un processo esterno (terzista)

1. Premi **+ Nuovo processo** e compila **Codice \***, **Descrizione \*** e, se vuoi, **Reparto**.
2. Spunta **Lavorazione esterna (terzista)**. Il campo **Costo orario** viene sostituito da
   **Costo per pezzo**.
3. Indica il **Costo per pezzo** che ti fa pagare il terzista.
4. Premi **Salva**.

Sotto il costo il programma ti ricorda come verrà usato nel ciclo:
*"Nel ciclo della distinta il costo della fase è il costo per pezzo moltiplicato per la quantità"*
per i processi esterni, oppure *"Nel ciclo della distinta il costo della fase è il costo orario
applicato ai tempi di attrezzaggio (ripartito sul lotto) e di ciclo"* per quelli interni.

### Come modificare un processo

1. Fai clic sulla riga del processo.
2. Cambia i dati e premi **Salva**.

Il nuovo costo vale subito per tutte le distinte che usano quel processo: costi standard, schede
**Costi** e **Tempi** si ricalcolano da sole la prossima volta che le apri.

### Come disattivare un processo

1. Apri la scheda del processo.
2. Togli la spunta da **Attivo** e premi **Salva**.

Il processo resta nell'elenco con l'etichetta **disattivo**. Non lo puoi più aggiungere a un nuovo
ciclo di lavorazione, ma rimane nei cicli dove era già presente e continua a essere calcolato.

### Come eliminare un processo

1. Apri la scheda del processo.
2. Premi **Elimina** e conferma.

Puoi eliminare solo un processo che non compare in nessun ciclo di lavorazione.

## Regole e controlli del programma

| Controllo | Messaggio che appare |
|---|---|
| Il codice deve essere unico. | *Esiste già un processo con codice ...* |
| Un processo usato in un ciclo non si elimina. | *Il processo ... è usato nel ciclo di N distinte base: non si può eliminare, ma si può disattivare.* |
| Un processo disattivato non si aggiunge a un ciclo. | *Il processo ... è disattivato: riattivalo nell'anagrafica dei processi* |

Altri comportamenti da conoscere:

- I costi non possono essere negativi.
- Il programma usa solo il costo che corrisponde al tipo: il costo orario per i processi interni,
  il costo per pezzo per quelli esterni. Se cambi tipo, l'altro valore resta memorizzato ma non
  viene usato.
- Il controllo sull'eliminazione conta tutte le versioni delle distinte, anche quelle non attive.

## Domande frequenti

**Cosa metto nel costo orario?**
Il costo di un'ora di lavoro di quel processo: la persona, la macchina, l'energia e le spese
generali che vuoi caricare sul prodotto. Concordalo con l'amministrazione, perché finisce nel costo
standard di tutti i prodotti.

**Una lavorazione la facciamo a volte in casa e a volte fuori. Come la gestisco?**
Crea due processi, uno interno e uno esterno (per esempio `VERNICIATURA` e `VERNICIATURA-EST`), e
usa nel ciclo quello che corrisponde a come lavori davvero.

**Ho cambiato il costo orario: devo risalvare tutte le distinte?**
No. I costi delle distinte vengono calcolati ogni volta con i valori aggiornati.

**Non vedo un processo nell'elenco quando aggiungo una fase.**
È disattivato. Apri **Produzione › Processi**, apri il processo, spunta **Attivo** e premi
**Salva**.

**Come faccio a non usare più un processo vecchio?**
Disattivalo. Poi, nelle distinte che lo usano, sostituiscilo nelle fasi del ciclo con il processo
nuovo. Quando non compare più in nessun ciclo puoi anche eliminarlo.

**A cosa serve il reparto se è facoltativo?**
Nella scheda **Tempi** della distinta i minuti di lavoro vengono sommati per reparto: così vedi
quanto carico di lavoro porta ogni prodotto a ciascun reparto. I processi senza reparto compaiono
come *senza reparto*.

## Collegamenti con altri capitoli

- [5. Distinta base e produzione](05-distinta-base-e-produzione.md): ciclo di lavorazione, costi e tempi.

---
*Ultimo aggiornamento: 23 novembre 2026*
