# 6. Controllo magazzino

> **Dove si trova:** **Magazzino › Controllo magazzino** · **Chi può usarlo:** Modifica per Amministratore e Produzione e magazzino; Consultazione per Amministrazione e contabilità, Commerciale e Sola lettura.

## A cosa serve

Il modulo ti dice quanta merce hai, dove si trova e quanto vale. Ogni entrata e ogni uscita è un
**movimento** di carico o di scarico: la giacenza non si scrive mai a mano, si calcola sommando i
movimenti. Da qui registri i carichi e gli scarichi che non nascono da altri documenti, controlli gli
articoli sotto scorta e confermi l'inventario fisico.

## Concetti da conoscere

- **Deposito**: un luogo in cui tieni la merce (magazzino principale, secondo capannone, conto lavoro).
  Un solo deposito è il **predefinito**: lo usa il programma quando un documento non ne indica un altro.
- **Movimento**: una riga con data, articolo, deposito, causale, quantità e costo. Il **carico** aumenta
  la giacenza, lo **scarico** la diminuisce.
- **Causale**: il motivo del movimento. Alcune le scegli tu, altre le assegna il programma quando il
  movimento nasce da un DDT, da una fattura o dalla produzione.
- **Giacenza**: la somma di tutti i carichi meno tutti gli scarichi.
- **Storno**: i movimenti non si cancellano. Per annullarne uno il programma registra il movimento
  opposto (uno scarico per un carico e viceversa) collegato all'originale: la giacenza torna come prima
  e resta traccia di cosa è successo.
- **Costo medio**: il costo con cui il magazzino valorizza ogni articolo. Ogni carico lo ricalcola come
  media ponderata (1.000 pezzi a 0,10 € e 1.000 a 0,20 € danno un costo medio di 0,15 €); gli scarichi
  escono al costo medio del momento. Vale per l'articolo in tutti i depositi dell'azienda.
- **Impegnato**: quantità riservata nel deposito: ancora da consegnare sugli ordini clienti aperti o
  parziali, oppure componenti degli ordini di produzione in bozza.
- **Disponibile**: giacenza meno impegnato, cioè quanto puoi ancora promettere ai clienti.
- **Sotto scorta**: l'articolo ha una scorta minima e la giacenza è scesa sotto quel valore.
- Compaiono solo gli articoli con la casella **Gestito a magazzino** attiva nell'anagrafica
  (vedi il capitolo [Articoli](02-articoli.md)). I servizi non hanno giacenza.

## Come fare...

La pagina ha quattro schede: **Giacenze**, **Movimenti**, **Inventario** (solo se il tuo ruolo può
modificare) e **Depositi**.

### Come controllare le giacenze

1. Apri **Magazzino › Controllo magazzino**. Si apre la scheda **Giacenze**.
2. Per cercare un articolo scrivi nel campo **Cerca** il codice o una parte della descrizione.
3. Nel campo **Deposito** lascia **Tutti i depositi** per il totale dell'azienda, oppure scegli un deposito.
4. Spunta **Solo sotto scorta** per vedere solo gli articoli da riordinare.
5. Leggi le colonne: **Giacenza**, **Impegnato**, **Disponibile**, **Scorta minima**, **Costo medio**, **Valore**.
   In fondo alla tabella trovi il **Valore totale del magazzino**. Fermando il mouse sul costo medio
   vedi l'**ultimo costo d'acquisto**.

Gli articoli sotto scorta hanno l'etichetta rossa **sotto scorta** accanto alla descrizione. Un
**Disponibile** in rosso vuol dire che gli ordini aperti superano la giacenza.

Per sapere chi impegna la merce fai clic sul numero nella colonna **Impegnato**: si apre l'elenco
degli impegni con il documento (per esempio *Ordine cliente 1/2026* o l'ordine di produzione in
bozza), il deposito, la data prevista e la quantità. Il nome del documento apre il documento, se il
tuo ruolo lo può consultare.

Se sopra la tabella compare l'avviso *"Il controllo di coerenza ha trovato ... saldi che non
coincidono con i movimenti"*, una giacenza registrata non corrisponde alla somma dei movimenti: non
dovrebbe succedere mai, segnalalo all'assistenza.

### Come registrare un carico o uno scarico

1. Premi **+ Nuovo movimento**.
2. Scegli l'**Articolo**. L'elenco mostra solo gli articoli attivi gestiti a magazzino.
3. Scegli il **Deposito**. Se lo lasci su **Predefinito**, il movimento va nel deposito predefinito.
4. Scegli la **Causale** (vedi la tabella qui sotto).
5. Se la causale lo consente, scegli il **Tipo**: **Carico (+)** o **Scarico (−)**. Per le altre causali
   il tipo è fisso e il campo non si modifica.
6. Controlla la **Data** (propone oggi) e scrivi la **Quantità**.
7. Nel campo **Costo unitario (solo carichi)** scrivi il costo, oppure lascialo vuoto per usare
   il costo medio dell'articolo (o, per un articolo mai movimentato, il suo costo d'acquisto). Negli
   scarichi il campo è bloccato: la merce esce sempre al costo medio.
8. Nel campo **Riferimento (es. DDT n. 123)** scrivi il documento di origine, per esempio "DDT n. 123 del 15/11" del fornitore.
9. Aggiungi eventuali **Note** e premi **Registra**.

Causali che puoi usare a mano:

| Causale | Tipo |
|---|---|
| Acquisto | sempre carico |
| Giacenza iniziale | sempre carico |
| Reso cliente | sempre carico |
| Reso fornitore | sempre scarico |
| Rettifica inventariale | carico o scarico, a scelta |
| Trasferimento | carico o scarico, a scelta |
| Altro | carico o scarico, a scelta |

Con la causale **Acquisto** il costo indicato diventa l'**ultimo costo d'acquisto** dell'articolo e
entra nel costo medio. Il prezzo d'acquisto scritto in anagrafica **non** cambia: lo modifichi tu
quando vuoi (vedi il capitolo [Articoli](02-articoli.md)).

### Come spostare merce da un deposito a un altro

Un trasferimento si registra con due movimenti:

1. Registra un movimento con causale **Trasferimento**, tipo **Scarico (−)**, nel deposito di partenza.
2. Registra un secondo movimento con causale **Trasferimento**, tipo **Carico (+)**, nel deposito di arrivo,
   con la stessa quantità e la stessa data.

### Come consultare e annullare i movimenti

1. Apri la scheda **Movimenti**.
2. Imposta il periodo con **Dal** e **Al** (all'apertura: dall'inizio dell'anno a oggi) ed eventualmente il **Deposito**.
3. Ogni riga mostra **Data**, **Articolo**, **Deposito**, **Causale**, **Quantità** (in verde con + i carichi,
   in rosso con − gli scarichi), **Costo unit.** e **Riferimento**. Sotto il riferimento dei movimenti di
   produzione c'è il collegamento **ordine di produzione**.
4. Per annullare un movimento inserito a mano premi **Storna** sulla riga. Si apre la finestra **Storno
   del movimento** con i dati del movimento: scrivi, se vuoi, il **Motivo (facoltativo)** e premi **Storna
   movimento**.

Il movimento **non sparisce**: il programma registra lo storno, con la stessa data, la stessa quantità e
il riferimento *"Storno:"* seguito da quello originale. Nella colonna **Causale** il movimento annullato
ha l'etichetta **stornato** e lo storno l'etichetta **storno**: fermando il mouse sull'etichetta vedi a
quale movimento si collega. Un movimento si storna una sola volta, e uno storno non si storna: se hai
annullato per errore, registra di nuovo il movimento giusto.

Il pulsante **Storna** non compare sui movimenti nati da DDT, fatture e produzione: quelli si annullano
dal documento che li ha creati (riapertura del DDT o della fattura, storno dell'ordine di produzione), e
anche in quel caso il programma registra gli storni.

### Come fare l'inventario

1. Apri la scheda **Inventario**.
2. Scegli il **Deposito** che hai contato (all'apertura è proposto il predefinito) e la **Data inventario**.
3. Per ogni articolo contato scrivi la quantità nella colonna **Quantità rilevata**. La colonna
   **Differenza** mostra subito lo scostamento dalla **Giacenza contabile**.
4. Lascia vuote le righe degli articoli che non hai contato: il programma non le tocca.
5. Premi **Conferma inventario**.

Il programma crea un movimento con causale **Rettifica inventariale** per ogni articolo con una
differenza: un carico se hai contato di più, uno scarico se hai contato di meno. Il riferimento del
movimento è "Inventario del" seguito dalla data. Al termine compare il messaggio
"Generate N rettifiche inventariali." oppure "Nessuna differenza: nessuna rettifica necessaria.".

Se cambi deposito dopo aver scritto delle quantità, il programma chiede conferma e le azzera: un
conteggio vale solo per il deposito in cui l'hai fatto.

### Come creare o modificare un deposito

1. Apri la scheda **Depositi** e premi **+ Nuovo deposito**, oppure fai clic su un deposito esistente.
2. Scrivi il **Codice** (per esempio MAG2, viene salvato in maiuscolo) e la **Descrizione**.
3. Spunta **Deposito predefinito** se deve diventare il deposito usato quando un documento non ne indica uno.
   Il deposito che era predefinito prima perde l'etichetta.
4. Togli la spunta da **Attivo** per segnare un deposito non più in uso.
5. Premi **Salva**.

## Regole e controlli del programma

- **Niente giacenze negative.** Uno scarico che porterebbe la giacenza di un deposito sotto zero viene
  bloccato, che arrivi da un movimento manuale, da un DDT, da una fattura o dalla produzione. Il
  messaggio è del tipo: "Giacenza insufficiente per ART01 nel deposito MAG: disponibile 5, richiesto 8".
  Prima registra il carico mancante, poi ripeti l'operazione. Il controllo vale anche quando più
  persone scaricano lo stesso articolo nello stesso istante: il programma le mette in fila e la
  giacenza non va mai sotto zero.
- **Causali automatiche.** **Vendita**, **Produzione carico** e **Produzione scarico** non si scelgono a
  mano: nascono da DDT, fatture e produzione.
- **Movimenti protetti.** Nessun movimento si modifica o si cancella, nemmeno dal database: si storna.
  Uno creato da una fattura si annulla riaprendo la fattura ("Il movimento è stato generato da una
  fattura: per annullarlo riapri la fattura"); uno creato da un DDT riaprendo il DDT; quelli di
  produzione stornando l'ordine di produzione.
- **Quantità.** Deve essere maggiore di zero: il verso lo dà il tipo, carico o scarico.
- **Articoli non gestiti a magazzino.** Non si movimentano ("L'articolo ... non è gestito a magazzino").
- **Deposito predefinito obbligatorio.** Se nessun deposito è predefinito, le operazioni che non indicano
  un deposito si fermano con "Nessun deposito predefinito configurato".
- **Valorizzazione.** Il valore è la giacenza per il **costo medio** dell'articolo; per un articolo mai
  movimentato vale il costo d'acquisto dell'anagrafica. Gli articoli con giacenza zero o negativa
  valgono zero.
- **Impegnato.** È registrato per deposito: l'ordine cliente impegna nel suo deposito di uscita (o nel
  predefinito), l'ordine di produzione in bozza nel deposito da cui produce. Filtrando un deposito vedi
  giacenza e impegnato dello stesso deposito.
- **Inventario.** La giacenza contabile è quella attuale, con tutti i movimenti già registrati. Conferma
  l'inventario prima di registrare carichi e scarichi successivi al conteggio.

## Domande frequenti

**Ho sbagliato la quantità di un carico d'acquisto. Come correggo?**
Registra prima il movimento con la quantità giusta, poi annulla quello sbagliato dalla scheda
**Movimenti** con il pulsante **Storna**. In questo ordine la giacenza non
resta mai scoperta per gli altri colleghi che stanno scaricando merce.

**Perché vedo ancora il movimento che ho stornato?**
Perché i movimenti non si cancellano: accanto c'è lo storno che lo annulla, con il riferimento
*"Storno:"*. La giacenza ne tiene già conto.

**Non vedo il pulsante Storna su un movimento. Perché?**
Il movimento è già stornato o è a sua volta uno storno, oppure è nato da un DDT, da una fattura o dalla
produzione. Per la produzione apri l'ordine di produzione e premi **Storna**. Per un DDT apri il documento e premi
**Riapri**; per una fattura vedi il capitolo [Fatturazione elettronica](09-fatturazione-elettronica.md).

**Perché un articolo non compare nelle giacenze?**
Nell'anagrafica non è spuntato **Gestito a magazzino**, oppure è un servizio. Controlla anche il filtro **Cerca**.

**Cosa vuol dire "Disponibile" negativo?**
I clienti hanno ordinato più di quanto hai in giacenza. Devi produrre o acquistare la differenza.

**Come carico le giacenze all'avvio del programma?**
Registra un movimento per articolo con causale **Giacenza iniziale**, oppure usa la scheda **Inventario**
scrivendo le quantità contate: il programma crea le rettifiche di carico.

**Chi vede la scheda Inventario?**
Solo chi ha il permesso di modifica sul magazzino. Gli altri ruoli vedono giacenze, movimenti e depositi.

**Un DDT di vendita è stato bloccato per giacenza insufficiente. Cosa faccio?**
Controlla nella scheda **Giacenze** il deposito indicato nel messaggio. Registra il carico mancante (acquisto
o produzione) oppure scegli nel DDT un altro **Deposito di uscita**.

## Collegamenti con altri capitoli

- [2. Articoli](02-articoli.md): gestione a magazzino, scorta minima e costo d'acquisto.
- [5. Distinta base e produzione](05-distinta-base-e-produzione.md): carichi e scarichi di produzione.
- [7. Offerte e ordini clienti](07-offerte-e-ordini-clienti.md): da dove nasce l'impegnato.
- [8. DDT](08-ddt.md): lo scarico all'emissione del DDT.
- [9. Fatturazione elettronica](09-fatturazione-elettronica.md): lo scarico della fattura immediata e il reso delle note di credito.

---
*Ultimo aggiornamento: 25 novembre 2026*
