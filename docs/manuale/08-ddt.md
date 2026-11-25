# 8. DDT

> **Dove si trova:** **Vendite › DDT** · **Chi può usarlo:** Modifica per Amministratore, Amministrazione e contabilità, Commerciale e Produzione e magazzino; Consultazione per Sola lettura. Per creare la fattura dai DDT serve anche il permesso di modifica sulla Fatturazione elettronica.

## A cosa serve

Il DDT (documento di trasporto) accompagna la merce che esce dall'azienda. Quando lo **emetti** il
programma gli dà il numero, scarica il magazzino e segna come consegnata la parte di ordine spedita. A
fine mese i DDT di vendita di un cliente si raccolgono in una **fattura differita**.

## Concetti da conoscere

- **Bozza**: il DDT si prepara e si corregge senza effetti. Non ha ancora un numero (nell'elenco compare "bozza").
- **Emissione**: rende il DDT definitivo, con numero, scarico di magazzino ed evasione degli ordini.
- **Riapertura**: riporta in bozza un DDT emesso. Il numero resta lo stesso.
- **Causale del trasporto**: il motivo della spedizione. Solo i DDT con causale **Vendita** si fatturano.
- **Destinatario**: può essere un cliente o un fornitore (per esempio per un reso).
- **Deposito di uscita**: il deposito da cui la merce viene scaricata. Se lo lasci su **Predefinito**
  vale il deposito predefinito.

Causali del trasporto:

| Causale | Si fattura | Movimento di magazzino all'emissione |
|---|---|---|
| Vendita | Sì | Scarico con causale Vendita |
| Conto visione | No | Scarico con causale Altro |
| Riparazione | No | Scarico con causale Altro |
| Omaggio | No | Scarico con causale Altro |
| Reso a fornitore | No | Scarico con causale Reso fornitore |
| Altro | No | Scarico con causale Altro |

## Come fare...

### Come creare un DDT da un ordine

1. Apri l'ordine in **Vendite › Ordini clienti** e premi **Crea DDT** (oppure usa **Crea DDT da ordini**
   nell'elenco o **Crea DDT** nella scheda **Da evadere**, vedi il capitolo [Offerte e ordini clienti](07-offerte-e-ordini-clienti.md)).
2. Si apre un DDT in bozza con causale **Vendita**, il cliente, il deposito e le condizioni di pagamento
   dell'ordine, e una riga per ogni quantità ancora da consegnare.
3. Sotto la descrizione di ogni riga trovi il riferimento all'ordine (per esempio "Ordine 40/2026").
4. Per una consegna parziale riduci la **Q.tà**. Togli con il cestino le righe che non spedisci.
5. Compila i dati del trasporto (vedi più avanti) e premi **Salva bozza**.

Sulle righe che vengono da un ordine articolo, descrizione e prezzo sono quelli dell'ordine: puoi
cambiare solo la quantità.

### Come creare un DDT senza ordine

1. Apri **Vendite › DDT** e premi **+ Nuovo DDT**.
2. Scegli il **Destinatario**, la **Data** e la **Causale del trasporto**.
3. Scegli il **Deposito di uscita**, la **Modalità di pagamento** e le **Condizioni**.
4. Nella sezione **Merce consegnata** compila le righe. Premi **+ Aggiungi riga** per aggiungerne.
   Sulle righe senza articolo il campo **UM** suggerisce PZ; se lasci vuota l'IVA vale 22%.
5. Premi **Salva bozza**.

### Come indicare un luogo di consegna diverso

1. Spunta **Luogo di consegna diverso dalla sede del destinatario**.
2. Compila **Presso** (per esempio "Cantiere Via Verdi"), **Indirizzo**, **CAP**, **Comune**, **Provincia** e **Nazione**.

Se togli la spunta, il programma non conserva il luogo di consegna e la merce va alla sede del destinatario.

### Come compilare i dati del trasporto

Nella sezione **Trasporto**:

1. **Trasporto a cura del**: **Mittente**, **Destinatario** o **Vettore**. Se lo lasci vuoto vale Mittente.
2. Se scegli **Vettore**, compare il campo **Vettore**: scrivi il nome del trasportatore.
3. **Porto**: **Franco** (il trasporto lo paga il mittente) o **Assegnato** (lo paga il destinatario).
4. **Aspetto dei beni** (per esempio "Scatole, bancali"), **N. colli**, **Peso lordo (kg)**, **Peso netto (kg)**.
5. **Inizio trasporto**: data e ora in cui la merce parte.
6. Eventuali **Note**.

### Come emettere il DDT

1. Controlla destinatario, righe e quantità.
2. Premi **Emetti DDT** e conferma.

Il programma salva il DDT e, in un'unica operazione:

- gli assegna il numero progressivo dell'anno (per esempio 25/2026);
- scarica dal deposito di uscita gli articoli gestiti a magazzino;
- aggiorna evaso e residuo delle righe d'ordine e lo stato degli ordini.

Se un controllo non va a buon fine (giacenza, residuo, numerazione), il DDT resta in bozza con le tue
modifiche salvate, ma senza numero e senza effetti su magazzino e ordini. Quando tutto è andato bene
compare il messaggio "DDT emesso".

### Come correggere un DDT emesso

1. Apri il DDT emesso e premi **Riapri**, poi conferma.
2. Il DDT torna in bozza con lo stesso numero. Gli scarichi di magazzino del DDT vengono annullati con
   uno storno (nei movimenti restano lo scarico e il carico che lo annulla) e gli ordini riprendono il residuo.
3. Correggi e premi di nuovo **Emetti DDT**.

### Come eliminare un DDT

Premi **Elimina** in una bozza mai emessa e conferma. Un DDT che ha già avuto un numero non si elimina:
riaprilo e correggilo.

### Come fare la fattura differita dai DDT

1. Apri **Vendite › DDT** e spunta **Solo da fatturare**: vedi i DDT di vendita emessi e non ancora fatturati.
2. Spunta i DDT dello stesso cliente e dello stesso mese. Le caselle dei DDT di altri clienti si disattivano.
3. Premi **Fattura DDT** nella barra che compare in alto.
4. Si apre la bozza della fattura differita con tutte le righe dei DDT scelti. Sotto ogni riga trovi
   "DDT n del data" del documento di provenienza.
5. Completa ed emetti la fattura come spiegato nel capitolo [Fatturazione elettronica](09-fatturazione-elettronica.md).

Per un solo DDT puoi anche aprirlo e premere **Fattura DDT**.

### Come stampare il DDT

Il pulsante **Stampa**, in alto nella scheda del documento, apre il PDF in una nuova scheda del browser:
da lì lo stampi o lo salvi per mandarlo per email. Il pulsante c'è anche per chi ha solo la consultazione.
La stampa riporta i dati salvati: se hai appena modificato il documento, premi prima **Salva**.
In testa compaiono il logo (se caricato in **Impostazioni azienda**, vedi il capitolo
[12. Impostazioni azienda](12-impostazioni-azienda.md)) e i dati dell'azienda.

Il DDT stampato non riporta i prezzi. Contiene:
- mittente e destinatario, più il **Luogo di destinazione** se è diverso dall'indirizzo del cliente;
- **Causale del trasporto**, **Trasporto a cura del**, **Porto** e **Inizio trasporto**;
- le righe con codice, descrizione, unità di misura e quantità; sotto ogni riga presa da un ordine compare
  il riferimento, per esempio "Ordine 5/2026";
- il riquadro **Trasporto** con vettore, aspetto esteriore dei beni, numero colli, peso lordo e peso netto
  (solo i dati compilati);
- gli spazi per le firme: **Firma del mittente**, **Firma del destinatario** e, se il trasporto è a cura del
  vettore, anche **Firma del vettore**.

Un DDT ancora in bozza esce con la scritta **BOZZA** di traverso, la dicitura "Non ancora numerato" e
l'avviso "DDT non ancora emesso: non può accompagnare la merce". È utile per un controllo, ma il documento
da consegnare è quello emesso, con il numero.

## Stati

| Stato | Significato | Cosa puoi fare |
|---|---|---|
| Bozza | In preparazione, senza effetti | Modificare, **Salva bozza**, **Emetti DDT**, **Elimina** (solo se mai emesso) |
| Emesso | Numerato, magazzino scaricato, ordini evasi | **Riapri**, **Fattura DDT** (solo causale Vendita) |
| Fatturato | Incluso in una fattura | Solo consultare; il collegamento **fattura** apre la fattura |

Un DDT riaperto torna **Bozza** ma conserva il numero.

## Regole e controlli del programma

- **Numerazione senza buchi e in ordine di data.** Il numero si assegna all'emissione. Non puoi emettere un DDT
  con data precedente a un DDT già emesso con numero inferiore: "Esistono DDT con numero inferiore e data
  successiva al ...: la numerazione deve rispettare l'ordine cronologico". Per questo una bozza che ha già
  avuto un numero non si elimina ("Si possono eliminare solo le bozze mai emesse (per non creare buchi nella
  numerazione)").
- **Destinatario giusto.** Con causale **Vendita** il destinatario deve essere un cliente; con **Reso a
  fornitore** deve essere un fornitore.
- **Indirizzo obbligatorio.** Serve l'indirizzo della sede in anagrafica oppure il luogo di consegna:
  "Indicare l'indirizzo del destinatario (in anagrafica) o il luogo di destinazione".
- **Almeno una riga.** "Il DDT non ha righe".
- **Non oltre il residuo.** Una riga che viene da un ordine non può consegnare più del residuo: "DDT: la riga
  ... dell'ordine ... supera il residuo da evadere (...)". Anche gli ordini annullati o già evasi non si
  possono più evadere.
- **Ordini solo con la vendita.** Le righe d'ordine stanno solo in DDT con causale **Vendita**, intestati allo
  stesso cliente dell'ordine.
- **Giacenza.** All'emissione il magazzino non può andare sotto zero (vedi [Controllo magazzino](06-magazzino.md)).
- **Solo bozze modificabili.** "Solo i DDT in bozza sono modificabili".
- **Riapertura.** Solo per DDT emessi e non fatturati: "Il DDT è in una fattura: si libera solo eliminando la fattura, se è una bozza mai emessa".
- **Movimenti del DDT.** Gli scarichi creati dal DDT non si eliminano dal magazzino: si annullano riaprendo il DDT.
- **Fattura differita:**
  - solo DDT emessi, con causale Vendita, dello stesso cliente;
  - un solo mese per fattura: "Una fattura differita raccoglie i DDT di un solo mese: qui ce ne sono di N mesi diversi";
  - la data della fattura non può essere precedente al DDT più recente; se non la cambi è oggi;
  - un DDT si fattura per intero e con le sue quantità: le righe che vengono dai DDT non si aggiungono né si
    tolgono dalla bozza;
  - i DDT diventano **Fatturato** appena la bozza della fattura viene creata;
  - se elimini la bozza della fattura, i DDT tornano **Emesso** e di nuovo da fatturare;
  - la fattura differita non scarica di nuovo il magazzino: lo ha già fatto il DDT.

## Domande frequenti

**Ho emesso un DDT con la quantità sbagliata. Cosa faccio?**
Se non è ancora fatturato, premi **Riapri**, correggi la quantità e premi **Emetti DDT**. Il numero resta lo stesso.

**Il DDT è già in una fattura e devo correggerlo.**
Se la fattura è ancora una bozza mai emessa, eliminala: il DDT torna **Emesso** e puoi riaprirlo. Se la
fattura è già stata emessa, il DDT resta fatturato e non si riapre: per correggere l'importo fatturato
vedi il capitolo [Fatturazione elettronica](09-fatturazione-elettronica.md).

**Non riesco a emettere un DDT con la data di ieri.**
Esiste già un DDT con numero più basso e data successiva. Usa una data uguale o successiva a quella
dell'ultimo DDT emesso.

**Perché non vedo la casella per fatturare un DDT?**
Il DDT non ha causale **Vendita**, è ancora in bozza, è già fatturato, oppure il tuo ruolo non può
modificare la fatturazione.

**Posso mettere in una fattura DDT di ottobre e di novembre?**
No. Una fattura differita raccoglie i DDT di un solo mese: fai una fattura per ogni mese.

**Come mando merce in riparazione a un fornitore?**
Crea un DDT con il fornitore come **Destinatario** e causale **Riparazione**. All'emissione il magazzino
viene scaricato con causale Altro; al rientro registra un carico dal [Controllo magazzino](06-magazzino.md).

**Il DDT consegna meno di quanto ordinato. L'ordine si chiude?**
No: l'ordine diventa **Parziale** e il residuo resta nella scheda **Da evadere**. Se il cliente non vuole
il resto, chiudi l'ordine a saldo.

## Collegamenti con altri capitoli

- [3. Clienti e fornitori](03-clienti-e-fornitori.md): indirizzo della sede del destinatario.
- [6. Controllo magazzino](06-magazzino.md): scarichi del DDT e giacenze.
- [7. Offerte e ordini clienti](07-offerte-e-ordini-clienti.md): ordini da evadere ed esempio completo.
- [9. Fatturazione elettronica](09-fatturazione-elettronica.md): emissione e invio della fattura differita.

---
*Ultimo aggiornamento: 25 novembre 2026*
