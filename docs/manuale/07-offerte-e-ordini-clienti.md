# 7. Offerte e ordini clienti

> **Dove si trova:** **Vendite › Offerte** e **Vendite › Ordini clienti** · **Chi può usarlo:** Modifica per Amministratore, Amministrazione e contabilità e Commerciale; Consultazione per Produzione e magazzino e Sola lettura.

## A cosa serve

Con le **offerte** prepari i preventivi per i clienti e tieni traccia di quali sono stati inviati,
accettati o rifiutati. Quando il cliente accetta, l'offerta diventa un **ordine cliente** senza
riscrivere le righe. L'ordine raccoglie cosa devi consegnare e quando: il programma segue da solo
quanto è già stato consegnato o fatturato e quanto resta da fare.

## Concetti da conoscere

- **Numero**: offerte e ordini ricevono il numero appena li salvi la prima volta, nella forma
  numero/anno (per esempio 12/2026). La numerazione riparte ogni anno.
- **Righe**: ogni riga ha **Articolo** (oppure **— libera —** per una descrizione a testo libero),
  **Descrizione**, **Q.tà**, **UM**, **Prezzo**, **Sconto %**, **IVA %** e **Natura**. Scegliendo un articolo,
  descrizione, unità di misura, prezzo di vendita e IVA arrivano dall'anagrafica. Se lasci vuota l'IVA
  vale 22%; con IVA 0% devi indicare la **Natura**.
- **Evaso**: quantità di una riga d'ordine già consegnata con DDT emessi o fatturata con fatture emesse.
- **Residuo**: quantità ancora da consegnare. Si azzera anche quando chiudi la riga a saldo.
- **Impegnato**: il residuo degli ordini aperti e parziali è impegnato nel deposito di uscita
  dell'ordine (o nel predefinito) e si vede nel [Controllo magazzino](06-magazzino.md). Si aggiorna da
  solo a ogni modifica, consegna, fattura, chiusura a saldo o annullamento.

## Come fare...

### Come creare un'offerta

1. Apri **Vendite › Offerte** e premi **+ Nuova offerta**.
2. Scegli il **Cliente** e controlla la **Data**.
3. Nel campo **Valida fino al** indica fino a quando valgono i prezzi.
4. Se il cliente ti ha mandato una richiesta, scrivila in **Riferimento del cliente** (per esempio "richiesta del 10/11").
5. Scegli **Modalità di pagamento** e **Condizioni**, scrivi i **Termini di consegna** e le eventuali **Note**.
6. Compila le righe. Premi **+ Aggiungi riga** per aggiungerne altre; il cestino toglie una riga.
7. Premi **Salva**. L'offerta riceve il numero e compare il messaggio "Offerta salvata".

### Come seguire un'offerta

1. Quando hai mandato l'offerta al cliente premi **Segna come inviata**. Se ti sei sbagliato, premi
   **Riporta in bozza**.
2. Se il cliente rifiuta premi **Rifiutata**, scrivi il **Motivo (facoltativo)** (per esempio "prezzo troppo
   alto") e premi **Segna come rifiutata**. Il motivo resta visibile in cima all'offerta.
3. Nell'elenco usa i filtri **Anno**, **Stato**, **Cerca** (cliente, riferimento o numero, ad esempio 12 oppure 12/2026) e **Solo scadute**.
   Le offerte inviate con la data di validità superata hanno l'etichetta **scaduta** e la data in rosso.

### Come trasformare un'offerta in ordine

1. Apri l'offerta (in bozza o inviata) e premi **Genera ordine**.
2. Nella finestra **Genera ordine dall'offerta** controlla la **Data ordine** e la **Consegna prevista**.
3. Scrivi il **N. ordine del cliente** e la **Data ordine del cliente**, se il cliente ti ha mandato un suo ordine.
4. Scegli il **Deposito di spedizione** oppure lascia **Predefinito**.
5. Premi **Genera ordine**.

L'offerta diventa **Accettata** e si apre il nuovo ordine, con le stesse righe, gli stessi prezzi, le
stesse condizioni di pagamento e le stesse note. Nell'offerta compare il collegamento all'ordine; nell'ordine
quello all'offerta.

### Come inserire un ordine senza offerta

1. Apri **Vendite › Ordini clienti** e premi **+ Nuovo ordine**.
2. Scegli il **Cliente** e controlla la **Data**.
3. Indica la **Consegna prevista** per tutto l'ordine.
4. Scrivi **N. ordine del cliente** e **Data ordine del cliente**: servono per ritrovare l'ordine e per i documenti.
5. Scegli il **Deposito di spedizione** (o lascia **Predefinito**), **Modalità di pagamento** e **Condizioni**.
6. Compila le righe. Nella colonna **Consegna** puoi dare a una singola riga una data diversa da quella dell'ordine.
7. Premi **Salva**.

### Come modificare un ordine

1. Apri l'ordine (deve essere **Aperto** o **Parziale**).
2. Cambia i dati o le righe e premi **Salva**.

Sulle righe già consegnate in tutto o in parte valgono dei limiti: non puoi toglierle, non puoi cambiare
articolo e la quantità non può scendere sotto l'evaso. La colonna **Evaso** mostra quanto è stato
consegnato e, sotto, il **residuo**. Dopo una consegna non puoi più cambiare il cliente.

### Come vedere cosa c'è da consegnare

1. In **Vendite › Ordini clienti** apri la scheda **Da evadere**.
2. Scegli un **Cliente** oppure lascia **Tutti**.
3. Ogni riga mostra **Ordine**, **Cliente**, **Articolo**, **Ordinata**, **Evasa**, **Da consegnare**,
   **Consegna** e **Giacenza**. Le righe sono in ordine di data di consegna.

La data di consegna in rosso indica una consegna in ritardo. La giacenza in rosso indica che la merce in
magazzino (tutti i depositi) non basta per il residuo.

### Come creare un DDT dagli ordini

Hai tre strade:

- dentro un ordine aperto o parziale premi **Crea DDT**;
- nella scheda **Ordini** spunta uno o più ordini dello stesso cliente e premi **Crea DDT da ordini**;
- nella scheda **Da evadere** spunta le righe e premi **Crea DDT**.

In tutti i casi il programma crea un DDT in bozza con **tutto il residuo** degli ordini scelti e lo apre.
Nel DDT riduci le quantità se la consegna è parziale. Il seguito è nel capitolo [DDT](08-ddt.md).

### Come fatturare direttamente un ordine

Se consegni con la fattura, senza DDT:

- dentro l'ordine premi **Fattura ordine**, oppure
- nella scheda **Ordini** spunta gli ordini dello stesso cliente e premi **Fattura ordini**.

Il programma crea una fattura immediata in bozza con il residuo e la apre. L'ordine risulta evaso
quando la fattura viene emessa. Vedi il capitolo [Fatturazione elettronica](09-fatturazione-elettronica.md).

### Come chiudere, annullare, riattivare o eliminare un ordine

- **Chiudi a saldo**: il residuo non verrà più consegnato. Tutte le righe risultano chiuse e l'ordine
  diventa **Evaso**. Usalo quando il cliente rinuncia alla parte mancante.
- **Annulla ordine**: per un ordine **Aperto** che non è in nessun DDT né in nessuna fattura.
- **Riattiva**: toglie l'annullamento o la chiusura a saldo. L'ordine torna aperto o parziale secondo quanto
  è stato consegnato.
- **Elimina**: per un ordine **Aperto** mai inserito in un DDT o in una fattura. Se l'ordine era nato da
  un'offerta, l'offerta torna **Inviata**.

Ogni operazione chiede conferma.

### Come stampare un'offerta o una conferma d'ordine

Il pulsante **Stampa**, in alto nella scheda del documento, apre il PDF in una nuova scheda del browser:
da lì lo stampi o lo salvi per mandarlo per email. Il pulsante c'è anche per chi ha solo la consultazione.
La stampa riporta i dati salvati: se hai appena modificato il documento, premi prima **Salva**.
In testa compaiono il logo (se caricato in **Impostazioni azienda**, vedi il capitolo
[12. Impostazioni azienda](12-impostazioni-azienda.md)) e i dati dell'azienda.

- **Offerta**: intestazione **Offerta** con numero e data, cliente, **Vostro riferimento**, **Valida fino al**,
  **Pagamento** e **Termini di consegna**, righe con codice, descrizione, quantità, prezzo, sconto e IVA,
  riepilogo IVA e **Totale offerta**. In fondo c'è lo spazio **Per accettazione (timbro e firma del cliente)**.
- **Ordine**: si stampa come **Conferma d'ordine**: numero e data, cliente, **Vostro ordine** (il numero
  d'ordine del cliente con la sua data), **Consegna richiesta** e **Pagamento**, righe, riepilogo IVA e
  **Totale ordine**. In fondo si chiede al cliente di verificare i dati e segnalare subito le differenze.
  Un ordine annullato esce con la scritta **ANNULLATO** di traverso.

## Stati

Offerte:

| Stato | Significato | Cosa puoi fare |
|---|---|---|
| Bozza | Offerta in preparazione | Modificare, segnare come inviata o rifiutata, generare l'ordine, eliminare |
| Inviata | Mandata al cliente | Modificare, riportare in bozza, segnare come rifiutata, generare l'ordine, eliminare |
| Accettata | Ha generato un ordine | Solo consultare |
| Rifiutata | Il cliente non l'ha accettata | Consultare, riportare in bozza, eliminare |

Ordini (lo stato lo calcola il programma, tranne Annullato):

| Stato | Significato |
|---|---|
| Aperto | Nulla ancora consegnato o fatturato |
| Parziale | Una parte consegnata o fatturata, resta un residuo |
| Evaso | Tutte le righe consegnate o chiuse a saldo |
| Annullato | Annullato da te; si può riattivare |

## Regole e controlli del programma

- **Anno di numerazione.** La data di un'offerta o di un ordine già salvati deve restare nello stesso anno
  ("La data deve restare nell'anno ...").
- **Validità.** La data **Valida fino al** non può essere prima della data dell'offerta.
- **Solo clienti.** Il soggetto scelto deve essere un cliente; per generare l'ordine il cliente deve essere attivo.
- **Offerte chiuse.** Un'offerta accettata non si modifica più; una rifiutata si modifica solo dopo averla
  riportata in bozza con **Riapri in bozza**. Un'offerta accettata non si
  elimina: "L'offerta accettata ha generato un ordine: elimina prima l'ordine".
- **Un solo ordine per offerta.** "L'offerta ha già generato un ordine".
- **Righe consegnate.** Una riga già in un DDT o in una fattura non si toglie ("chiudila a saldo"); la sua
  quantità non scende sotto l'evaso e l'articolo non cambia.
- **Annullamento ed eliminazione.** Non sono possibili se l'ordine compare in un DDT o in una fattura,
  anche solo in bozza: elimina prima quella bozza, oppure chiudi l'ordine a saldo.
- **Riattiva.** Il pulsante compare solo per gli ordini annullati o chiusi a saldo. Un ordine evaso perché
  tutto consegnato non si riattiva.
- **Stesso cliente.** DDT e fatture si creano da ordini dello stesso cliente; nell'elenco le caselle degli
  ordini di altri clienti si disattivano.
- **Ordini da evadere.** DDT e fatture si creano solo da ordini aperti o parziali.
- **Evasione automatica.** L'evaso non si scrive a mano: si aggiorna quando emetti o riapri un DDT o una fattura.

## Domande frequenti

**Il cliente vuole cambiare una quantità dopo l'ordine. Come faccio?**
Apri l'ordine, correggi la **Q.tà** e premi **Salva**. Se la riga è già stata consegnata in parte, la
quantità non può scendere sotto l'evaso.

**Il cliente non vuole più la merce mancante.**
Premi **Chiudi a saldo**: il residuo sparisce dall'impegnato e dalla scheda **Da evadere**.

**Ho chiuso a saldo per errore.**
Premi **Riattiva**: le righe tornano aperte e il residuo ricompare.

**Perché non riesco ad annullare un ordine?**
L'ordine è già in un DDT o in una fattura, anche in bozza. Elimina la bozza del documento, oppure chiudi
l'ordine a saldo se una parte è già stata consegnata.

**Un'offerta è stata rifiutata ma il cliente ci ha ripensato.**
Apri l'offerta e premi **Riapri in bozza**. L'offerta torna in bozza con lo stesso numero: puoi
aggiornare prezzi e righe, segnarla di nuovo come inviata o generare l'ordine.

**Dove vedo il numero d'ordine del cliente?**
Nell'elenco degli ordini, sotto il nome del cliente ("Rif. cliente ..."); lo puoi cercare con **Cerca**.

**La colonna "Da evadere" dell'elenco cosa indica?**
L'imponibile delle quantità ancora da consegnare, ai prezzi dell'ordine. Nell'ordine lo stesso valore
compare come **Imponibile da evadere** sotto i totali.

## Esempio completo: dall'offerta alla fattura

Il cliente Rossi Impianti chiede 100 valvole a 12,50 euro l'una.

1. **Offerta.** Il 3 novembre crei l'offerta: cliente Rossi Impianti, **Valida fino al** 30 novembre, una riga
   con l'articolo VAL-50, **Q.tà** 100, **Prezzo** 12,50. Premi **Salva** (riceve il numero 15/2026) e poi
   **Segna come inviata**.
2. **Ordine.** Il 6 novembre il cliente conferma con il suo ordine OA-2026/45. Apri l'offerta, premi
   **Genera ordine**, scrivi **N. ordine del cliente** OA-2026/45 e la **Consegna prevista**, premi **Genera
   ordine**. L'offerta è **Accettata**; l'ordine 40/2026 è **Aperto**. In magazzino le 100 valvole risultano impegnate.
3. **Prima consegna.** Il 10 novembre hai pronte 60 valvole. Nell'ordine premi **Crea DDT**: il DDT riporta 100
   pezzi, li riduci a 60 e premi **Emetti DDT**. Il magazzino scende di 60, l'ordine diventa **Parziale** con residuo 40.
4. **Seconda consegna.** Il 20 novembre dalla scheda **Da evadere** spunti la riga e premi **Crea DDT**: il DDT
   riporta i 40 pezzi mancanti. Premi **Emetti DDT**. L'ordine diventa **Evaso**.
5. **Fattura.** Il 30 novembre apri **Vendite › DDT**, spunta **Solo da fatturare**, seleziona i due DDT di
   Rossi Impianti e premi **Fattura DDT**. Si apre la bozza della fattura differita con le righe dei due DDT; i
   DDT diventano **Fatturato**.
6. **Emissione.** Emetti la fattura e inviala allo SDI come descritto nel capitolo
   [Fatturazione elettronica](09-fatturazione-elettronica.md). Il magazzino non viene scaricato una seconda volta.

## Collegamenti con altri capitoli

- [3. Clienti e fornitori](03-clienti-e-fornitori.md): anagrafica dei clienti.
- [6. Controllo magazzino](06-magazzino.md): giacenza, impegnato e disponibile.
- [8. DDT](08-ddt.md): consegna della merce ordinata.
- [9. Fatturazione elettronica](09-fatturazione-elettronica.md): fattura immediata e fattura differita.

---
*Ultimo aggiornamento: 25 novembre 2026*
