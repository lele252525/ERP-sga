# 9. Fatturazione elettronica

> **Dove si trova:** **Vendite › Fatturazione elettronica** · **Chi può usarlo:** Amministratore, Amministrazione e contabilità, Commerciale (Modifica); Sola lettura (Consultazione). Il ruolo Produzione e magazzino non vede il modulo.

## A cosa serve

Qui prepari, emetti e segui le fatture di vendita in formato elettronico (FatturaPA), comprese note di credito e note di debito.
All'emissione il programma assegna il numero, crea il file XML da inviare al Sistema di Interscambio (SDI), scarica il magazzino e registra la scrittura contabile.
Dalla fattura registri anche gli esiti dello SDI e gli incassi del cliente.

## Concetti da conoscere

- **Tipo documento**: il codice che lo SDI usa per riconoscere il documento.
  - **TD01 - Fattura**: fattura immediata (anche quella generata da un ordine).
  - **TD04 - Nota di credito**: storno totale o parziale di una fattura; può ricaricare a magazzino la merce resa.
  - **TD05 - Nota di debito**: addebito integrativo; non muove mai il magazzino.
  - **TD24 - Fattura differita (DDT)**: fattura che raccoglie i DDT di un mese.
  - **TD25 - Fattura differita**: fattura differita senza DDT (art. 21, comma 4, lettera b).
- **Natura IVA**: il codice che spiega perché una riga ha IVA a zero (per esempio **N2.2** non soggetta, **N3.1** esportazione, **N4** esente). È obbligatoria su ogni riga con aliquota 0%.
- **Codice destinatario**: il codice di 7 caratteri con cui lo SDI recapita la fattura al cliente. Si imposta nell'anagrafica del cliente; se manca vale 0000000 e, se c'è, si usa la PEC.
- **Bollo virtuale**: imposta di bollo di 2,00 euro dovuta quando la fattura contiene più di 77,47 euro di operazioni senza IVA soggette a bollo (nature N1, N2.1, N2.2, N3.5, N3.6, N4).
- **Numerazione**: fatture, note di credito e note di debito hanno un'unica numerazione per anno, nella forma numero/anno (per esempio 15/2026).

## Come fare...

### Come cercare una fattura

1. Apri **Vendite › Fatturazione elettronica**.
2. Imposta l'**Anno**, scegli uno **Stato** oppure **Tutti**, e scrivi nel campo **Cerca** il nome del cliente o una parola della causale.
3. Premi sulla riga della fattura per aprirla.

La colonna **Da incassare** mostra il residuo del cliente, oppure la scritta **incassata**. Nella riga **Totali (note di credito sottratte)** le note di credito, indicate con **Nota credito**, vengono sottratte.

### Come preparare una fattura nuova

1. Premi **+ Nuova fattura**.
2. Scegli il **Tipo documento**, la **Data \*** e il **Cliente \***. Per una **TD04 - Nota di credito** o una
   **TD05 - Nota di debito** compare anche **Fattura rettificata \***: vedi sotto.
3. Scegli la **Modalità di pagamento** (per esempio **MP05 - Bonifico**) e le **Condizioni** (**TP02 - Pagamento completo**, **TP01 - A rate**, **TP03 - Anticipo**). Se serve, indica la **Scadenza pagamento**.
4. Scrivi la **Causale (riportata in fattura)** se vuoi un testo descrittivo nel documento. Le **Note interne** restano solo nel gestionale.
5. Lascia spuntato **Scarica il magazzino all'emissione** se vendi merce gestita a magazzino, e scegli il **Deposito per scarico** (**Predefinito** usa il deposito principale).
6. Compila le righe (vedi sotto) e premi **Salva bozza**.

La fattura resta in **Bozza** finché non la emetti: puoi modificarla quante volte vuoi.

### Come indicare la fattura rettificata da una nota di credito o di debito

1. Con il tipo **TD04 - Nota di credito** o **TD05 - Nota di debito**, scegli prima il **Cliente \***.
2. In **Fattura rettificata \*** scegli la fattura: l'elenco mostra le fatture emesse di quel cliente con data
   non successiva a quella della nota. Numero e data li prende il programma.
3. Se la fattura non è nel programma (per esempio è del gestionale precedente), scegli
   **Fattura non presente nel programma** e compila **Numero fattura rettificata \*** e
   **Data fattura rettificata \***.

Senza fattura rettificata la nota di credito o di debito non si emette: compare il messaggio *Indica la
fattura a cui si riferisce la nota di credito (numero e data)*. Nelle note già emesse il riferimento si
legge sotto l'intestazione; se la fattura è nel programma, il collegamento la apre.

### Come compilare le righe

1. Premi **+ Aggiungi riga** per ogni bene o servizio.
2. Nella colonna **Articolo** scegli il codice: il programma riempie descrizione, unità di misura, prezzo, aliquota e natura dall'anagrafica. Per una riga senza articolo lascia **— libera —** e scrivi tu la **Descrizione**.
3. Indica **Q.tà**, **UM**, **Prezzo** e, se c'è, lo **Sconto %**.
4. Nella colonna **IVA %** lascia vuoto per applicare il 22%, oppure scrivi un'altra aliquota.
5. Se l'aliquota è 0, scegli la **Natura** (per esempio N2.2 o N4). Con aliquota maggiore di zero il campo è bloccato.
6. Per togliere una riga premi l'icona di eliminazione a destra.

Sotto le righe trovi il riepilogo per **Aliquota / natura** e i totali **Imponibile**, **IVA** e **Totale documento**. In bozza sono un'anteprima: all'emissione fanno fede i totali ricalcolati dal programma.

### Come emettere la fattura

1. Controlla cliente, date e righe.
2. Premi **Emetti fattura** e conferma il messaggio "Emettere la fattura? Verrà assegnato il numero, generato l'XML, scaricato il magazzino e registrata la scrittura contabile."
3. Compare **Fattura emessa** e lo stato diventa **Emessa**.

Con l'emissione il programma, in un'unica operazione:

- salva la bozza e assegna il numero successivo della numerazione dell'anno della data fattura;
- crea il file XML; se la fattura supera 77,47 euro di operazioni soggette a bollo, nel file indica il bollo virtuale di 2,00 euro (l'importo non si aggiunge al totale della fattura);
- se è spuntato lo scarico, scarica il magazzino per gli articoli gestiti a magazzino (per la nota di credito, li ricarica come reso del cliente);
- registra la scrittura contabile: **Crediti verso clienti** in dare, **Ricavi delle vendite** e **IVA a debito** in avere (al contrario per la nota di credito).

Nella scheda **Fattura elettronica**, in fondo alla pagina, trovi **Nome file**, **Progressivo invio**, **Emessa il**, **Inviata il**, **Identificativo SDI** ed **Esito / messaggio**.

### Come inviare la fattura allo SDI

Per ora il programma non è collegato a un intermediario: prepara il file XML, che carichi tu sul portale **Fatture e Corrispettivi** dell'Agenzia delle Entrate.

1. Apri la fattura in stato **Emessa** e premi **Invia allo SDI**.
2. Compare il messaggio **File XML pronto: caricalo sul portale Fatture e Corrispettivi** e lo stato diventa **Inviata**. In **Esito / messaggio** il programma ricorda che il file XML è pronto e va caricato sul portale, e indica dove ne ha salvato una copia. Finché non lo carichi, la fattura non è arrivata al cliente.
3. Premi **Scarica XML** per salvare il file sul tuo computer. Con **Vedi XML** puoi controllarne il contenuto.
4. Carica il file sul portale **Fatture e Corrispettivi**.
5. Quando ricevi la ricevuta dallo SDI, registra l'esito (vedi sotto).

Se il programma non riesce a preparare l'invio, compare "Trasmissione allo SDI non accettata" con il motivo e la fattura resta **Emessa**.

### Come registrare l'esito dello SDI

1. Apri la fattura **Inviata** e premi **Registra esito SDI**.
2. Nel campo **Esito** scegli:
   - **RC - Ricevuta di consegna**: la fattura è arrivata al cliente;
   - **MC - Mancata consegna**: lo SDI non è riuscito a recapitarla (la fattura è comunque emessa; il cliente la trova nella sua area riservata dell'Agenzia);
   - **NS - Notifica di scarto**: lo SDI ha rifiutato il file.
3. Scrivi l'**Identificativo SDI** riportato nella ricevuta e, in **Messaggio / motivo**, il testo dello scarto o una nota.
4. Premi **Salva esito**. Compare **Esito registrato**.

Su una fattura in **Non consegnata** puoi registrare un nuovo esito, per esempio la consegna arrivata in seguito.

### Come correggere una fattura scartata o non ancora inviata

1. Apri la fattura in stato **Emessa** oppure **Scartata** e premi **Riapri**.
2. Conferma il messaggio: movimenti di magazzino e scrittura contabile vengono annullati, il numero resta assegnato. I movimenti di magazzino non si cancellano: il programma registra gli storni.
3. La fattura torna in **Bozza** (compare **Fattura riaperta in bozza**): correggi e premi di nuovo **Emetti fattura**.
4. Invia di nuovo il file allo SDI.

Per le fatture scartate il programma ricorda: "Riaprila, correggi e riemettila entro 5 giorni mantenendo numero e data". La data si può correggere, ma deve restare nello stesso anno: il programma non lascia cambiare l'anno di una fattura che ha già un numero.

### Come registrare un incasso

1. Apri la fattura emessa e premi **Registra incasso** (per una nota di credito il pulsante è **Registra rimborso**).
2. Indica la **Data**.
3. Nel campo **Importo (vuoto = intero residuo)** lascia vuoto per incassare tutto il residuo, oppure scrivi l'importo di un acconto.
4. Scegli il **Conto (cassa / banca)** tra i conti di cassa e banca attivi; se non scegli nulla vale **Banca (predefinito)**.
5. Se vuoi, scrivi una **Descrizione (facoltativa)**, per esempio "Bonifico del cliente".
6. Premi **Registra**. Compare **Incasso registrato in prima nota**.

Il riquadro **Da incassare** (o **Da rimborsare**) si aggiorna. Con **Scritture contabili** vedi tutte le registrazioni collegate alla fattura, incassi compresi.

### Come fatturare un ordine (fattura immediata)

1. In **Vendite › Ordini clienti** seleziona uno o più ordini dello stesso cliente e premi **Fattura ordini**, oppure apri l'ordine e premi **Fattura ordine**.
2. Il programma crea una bozza **TD01 - Fattura** con le quantità ancora da consegnare, il deposito e le condizioni di pagamento dell'ordine, e la apre.
3. Controlla e premi **Emetti fattura**. Il magazzino si scarica all'emissione e l'ordine risulta evaso.

### Come fatturare i DDT (fattura differita)

1. In **Vendite › DDT** spunta **Solo da fatturare**, seleziona i DDT emessi dello stesso cliente e premi **Fattura DDT**. Puoi anche premere **Fattura DDT** dentro un singolo DDT.
2. Il programma crea una bozza **TD24 - Fattura differita (DDT)** con tutte le righe dei DDT. La data proposta è oggi, mai prima del DDT più recente.
3. Sotto ogni descrizione vedi il riferimento al DDT. Il file XML riporterà numero e data di ogni DDT.
4. Puoi cambiare prezzi, sconti e aliquote, e aggiungere righe libere (per esempio il trasporto). Le righe che vengono dai DDT non si possono togliere e la loro quantità deve restare quella del DDT.
5. Premi **Emetti fattura**. Il magazzino non si scarica di nuovo: lo ha già fatto il DDT.

Per cambiare i DDT inclusi, elimina la bozza (i DDT tornano da fatturare) e generala di nuovo.

### Come eliminare una bozza

1. Apri la bozza e premi **Elimina**, poi conferma.

Il pulsante compare solo sulle bozze mai emesse. Una fattura riaperta ha già il suo numero e non si può eliminare.

### Come stampare la copia di cortesia

Il pulsante **Stampa**, in alto nella scheda del documento, apre il PDF in una nuova scheda del browser:
da lì lo stampi o lo salvi per mandarlo per email. Il pulsante c'è anche per chi ha solo la consultazione.
La stampa riporta i dati salvati: se hai appena modificato il documento, premi prima **Salva**.
In testa compaiono il logo (se caricato in **Impostazioni azienda**, vedi il capitolo
[12. Impostazioni azienda](12-impostazioni-azienda.md)) e i dati dell'azienda.

La stampa della fattura è la **Copia di cortesia** da mandare al cliente insieme al file XML: riporta righe,
riepilogo IVA, **Totale documento**, il riquadro **Pagamento** (modalità, condizioni e **IBAN per il bonifico**),
la causale e, nelle note di credito e di debito, la fattura rettificata. In fondo c'è la dicitura che la copia
è priva di valore fiscale: l'originale è il file XML passato dallo SDI. Una bozza esce con la scritta **BOZZA**
di traverso, una fattura scartata con **SCARTATA**.

## Stati

| Stato | Significato | Cosa puoi fare |
|---|---|---|
| **Bozza** | Documento in preparazione, senza numero (o con il numero mantenuto dopo una riapertura). | Modificare, **Salva bozza**, **Emetti fattura**, **Elimina** (solo se mai emessa). |
| **Emessa** | Numerata, con XML, magazzino e contabilità aggiornati. Non ancora inviata. | **Invia allo SDI**, **Riapri**, **Registra incasso**, **Scarica XML**. |
| **Inviata** | File preparato per lo SDI, in attesa di esito. | **Registra esito SDI**, **Registra incasso**. |
| **Consegnata** | Lo SDI ha recapitato la fattura al cliente. | **Registra incasso**, consultare. |
| **Non consegnata** | Mancata consegna: la fattura è emessa ma non recapitata. | **Registra esito SDI**, **Registra incasso**. |
| **Scartata** | Lo SDI ha rifiutato il file. | **Riapri**, correggere e riemettere. Non si incassa. |

## Regole e controlli del programma

- **Righe**: ogni riga deve avere una descrizione e una quantità maggiore di zero. Con aliquota 0% la natura è obbligatoria: "Riga "...": con aliquota 0% indicare una natura IVA valida (es. N2.2, N3.1, N4)".
- **Solo le bozze si modificano**: "Solo le fatture in bozza sono modificabili".
- **Totale**: "La fattura non ha righe" oppure "Il totale della fattura deve essere maggiore di zero". Anche la nota di credito si scrive con importi positivi.
- **Note di credito e di debito**: per emetterle va indicata la fattura che rettificano: "Indica la fattura a cui si riferisce la nota di credito (numero e data)". La fattura scelta deve essere emessa, dello stesso cliente, non successiva alla nota e non essere a sua volta una nota ("La fattura ... è intestata a un altro cliente"). Se la scrivi a mano servono sia il numero sia la data: "Della fattura da rettificare indica sia il numero sia la data".
- **Dati dell'azienda**: per emettere servono partita IVA valida, indirizzo, CAP e comune. Altrimenti: "Completa i dati dell'azienda (Sistema › Impostazioni azienda): ...". Se è indicato l'IBAN dell'azienda, viene riportato nelle fatture pagate con bonifico.
- **Dati del cliente**: servono partita IVA o codice fiscale, indirizzo, comune e, per i clienti italiani, un CAP di 5 cifre. Altrimenti: "Dati del cliente incompleti per la fattura elettronica: ...". Per i clienti esteri il codice destinatario è sempre XXXXXXX.
- **Pubblica Amministrazione**: le fatture verso enti pubblici (codice ufficio di 6 caratteri) non sono ancora gestite.
- **Ordine cronologico**: non puoi emettere una fattura con data precedente a quella di fatture con numero inferiore: "Esistono fatture con numero inferiore e data successiva al ...: la numerazione deve rispettare l'ordine cronologico".
- **Numerazione senza buchi**: il numero si assegna solo all'emissione e si conserva alla riapertura. Per questo si eliminano solo le bozze mai emesse: "Si possono eliminare solo le bozze mai emesse (per non creare buchi nella numerazione)".
- **Riapertura**: solo per fatture **Emessa** o **Scartata**. Se la fattura ha già incassi: "La fattura ha incassi registrati: eliminarli prima di riaprirla" (gli incassi si eliminano in **Amministrazione › Contabilità**, scheda **Registrazioni**).
- **Incassi**: non si incassano bozze e fatture scartate, e l'importo non può superare il residuo: "Importo superiore al residuo da incassare (... €)".
- **Ordini**: all'emissione la quantità fatturata non può superare il residuo dell'ordine ("... supera il residuo da evadere ...").
- **DDT**: si fatturano solo DDT emessi, con causale di vendita, dello stesso cliente e dello stesso mese, ciascuno per intero. Una fattura con DDT deve essere di tipo TD24 e non può avere data precedente al DDT più recente. Messaggi tipici: "Il DDT ... va fatturato per intero", "Una fattura differita raccoglie i DDT di un solo mese...", "Le righe che vengono dai DDT non si aggiungono né si tolgono: per cambiare i DDT inclusi elimina la bozza e generala di nuovo dai DDT".

## Domande frequenti

**Ho emesso una fattura con un errore, ma non l'ho ancora inviata. Cosa faccio?**
Premi **Riapri**, correggi e premi **Emetti fattura**. Il numero resta lo stesso.

**La fattura è già consegnata al cliente e c'è un errore.**
Non si può riaprire. Emetti una **TD04 - Nota di credito** per stornarla e, se serve, una nuova fattura corretta.

**Come collego la nota di credito alla fattura che storna?**
Nella nota di credito (e nella nota di debito) compili **Fattura rettificata \***. Se la fattura è nel programma basta sceglierla: numero e data si prendono da lì. Se è una fattura del gestionale precedente, scegli **Fattura non presente nel programma** e scrivi **Numero fattura rettificata \*** e **Data fattura rettificata \***. Il riferimento finisce nel file XML (dati della fattura collegata) e sulla copia di cortesia, alla voce **Rettifica la fattura**.

**Il bollo viene addebitato al cliente?**
No. Il programma segnala nel file XML il bollo virtuale di 2,00 euro, ma non lo aggiunge al totale e non lo registra in contabilità. Se vuoi riaddebitarlo, aggiungi una riga apposita.

**Perché non posso eliminare una riga della fattura differita?**
Perché viene da un DDT, che va fatturato per intero. Per cambiare i DDT inclusi elimina la bozza e rigenerala da **Vendite › DDT**.

**Il cliente ha pagato solo una parte. Come lo registro?**
Premi **Registra incasso** e scrivi l'importo dell'acconto. Il residuo resta visibile in **Da incassare** finché non registri il saldo.

**Nel campo Conto dell'incasso non trovo il conto che mi serve.**
L'elenco mostra i conti di cassa e banca attivi del piano dei conti, anche a chi non ha accesso alla contabilità (per esempio il Commerciale). Se manca un conto, chiedi all'amministrazione di crearlo o riattivarlo in **Contabilità › Piano dei conti**, spuntando **Conto di cassa / banca (prima nota)**.

**Ho registrato l'esito sbagliato.**
Se la fattura è **Non consegnata** puoi registrare un nuovo esito. Negli altri casi l'esito non si cambia da questa pagina: rivolgiti all'amministratore.

## Collegamenti con altri capitoli

- [3. Clienti e fornitori](03-clienti-e-fornitori.md): codice destinatario, PEC e dati obbligatori del cliente.
- [6. Controllo magazzino](06-magazzino.md): depositi e movimenti di scarico e di reso.
- [7. Offerte e ordini clienti](07-offerte-e-ordini-clienti.md): fattura immediata dagli ordini.
- [8. DDT](08-ddt.md): fattura differita dai DDT.
- [10. Prima nota e fatture d'acquisto](10-prima-nota-e-fatture-acquisto.md): gli incassi in prima nota.
- [11. Contabilità](11-contabilita.md): scritture automatiche e registro IVA vendite.
- [12. Impostazioni azienda](12-impostazioni-azienda.md): dati dell'azienda richiesti in fattura.

---
*Ultimo aggiornamento: 25 novembre 2026*
