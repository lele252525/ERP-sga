# 3. Clienti e fornitori

> **Dove si trova:** **Anagrafiche › Clienti e fornitori** · **Chi può usarlo:** Modifica: Amministratore, Amministrazione e contabilità, Commerciale · Consultazione: Produzione e magazzino, Sola lettura

## A cosa serve

Qui registri le aziende e le persone con cui lavori: i clienti a cui vendi e i fornitori da cui
compri. Il programma chiama ognuno di loro **soggetto**. I dati inseriti qui vengono ripresi da
offerte, ordini, DDT, fatture di vendita e fatture d'acquisto. Per i clienti sono anche i dati
che finiscono nella fattura elettronica: se sono sbagliati, la fattura può essere scartata.

## Concetti da conoscere

- **Tipo**: **Cliente**, **Fornitore** oppure **Cliente e fornitore**, per chi è entrambe le cose.
  Un soggetto "Cliente e fornitore" compare sia tra i clienti sia tra i fornitori.
- **Società o persona fisica**: per una società indichi la **Ragione sociale**; per un privato o
  una ditta individuale spunti **Persona fisica / privato** e indichi **Nome** e **Cognome**.
- **Codice destinatario SDI**: codice di 7 caratteri che il cliente ti comunica. Dice allo SDI
  (il sistema che recapita le fatture elettroniche) dove consegnare la fattura. Per la pubblica
  amministrazione il codice ha 6 caratteri.
- **PEC**: indirizzo di posta certificata del cliente. Lo SDI lo usa per consegnare la fattura
  quando il codice destinatario è `0000000`.
- **Attivo**: un soggetto non attivo resta in archivio ma non viene più proposto nei nuovi
  documenti.

## Come fare...

### Come cercare un cliente o un fornitore

1. Apri **Anagrafiche › Clienti e fornitori**.
2. Scrivi nel campo **Cerca** una parte del nome, della ragione sociale, della partita IVA o del
   codice fiscale.
3. Nel campo **Ruolo** scegli **Clienti** o **Fornitori** per restringere l'elenco. **Clienti**
   comprende anche chi è "Cliente e fornitore"; lo stesso vale per **Fornitori**.
4. Fai clic su una riga per aprire la scheda.

L'elenco mostra **Nome / ragione sociale**, **Tipo**, **P.IVA**, **Codice fiscale**, **Comune** e
**Cod. destinatario / PEC**. In quest'ultima colonna vedi il codice destinatario se è stato
indicato, altrimenti la PEC, altrimenti `0000000` in grigio.

### Come inserire una società

1. Premi **+ Nuovo soggetto**.
2. Scegli il **Tipo \***.
3. Compila **Ragione sociale \*** (per esempio *Rossi S.r.l.*).
4. Lascia **Nazione (ISO)** vuoto per l'Italia (vale **IT**). Per un soggetto estero scrivi la sigla
   di 2 lettere del paese, per esempio **DE** o **FR**.
5. Compila **Partita IVA** (11 cifre; se scrivi anche il prefisso IT o degli spazi, il programma li toglie da solo) e, se diverso, il **Codice fiscale**.
6. Nella sezione **Sede** compila **Indirizzo**, **Civico**, **CAP**, **Comune** e **Provincia**
   (sigla di 2 lettere).
7. Nella sezione **Fatturazione elettronica e contatti** compila **Codice destinatario SDI** e,
   se la hai, la **PEC**. Aggiungi **Email** e **Telefono** se ti servono.
8. Se serve, compila **IBAN** e **Note**.
9. Premi **Salva**.

### Come inserire un privato o una ditta individuale

1. Premi **+ Nuovo soggetto** e scegli il **Tipo \***.
2. Spunta **Persona fisica / privato**. Al posto della ragione sociale compaiono **Nome \*** e
   **Cognome \***.
3. Compila il **Codice fiscale** (16 caratteri). Se la persona ha anche una partita IVA, compila
   anche quella.
4. Compila la **Sede**.
5. Lascia vuoto **Codice destinatario SDI**: vale `0000000`. Se il cliente ha una PEC, indicala.
6. Premi **Salva**.

### Come modificare un soggetto

1. Cerca il soggetto e fai clic sulla sua riga.
2. Cambia i dati e premi **Salva**. Per uscire senza salvare premi **Annulla**.

Le modifiche valgono per i documenti che fai da ora in avanti.

### Come disattivare un soggetto

1. Apri la scheda del soggetto.
2. Togli la spunta da **Attivo** e premi **Salva**.

Nell'elenco il soggetto mostra l'etichetta **disattivo**. Non compare più nella scelta del cliente
o del fornitore su offerte, ordini, DDT e fatture, ma i documenti già fatti restano intatti.

### Come eliminare un soggetto

1. Apri la scheda del soggetto.
2. Premi **Elimina** e conferma.

Puoi eliminare solo un soggetto che non compare in nessun documento. Se ha già offerte, ordini,
DDT o fatture, il programma lo impedisce: disattivalo.

## Regole e controlli del programma

| Controllo | Messaggio che appare |
|---|---|
| Serve la ragione sociale, oppure nome e cognome. | *Indicare la ragione sociale oppure nome e cognome* |
| Serve almeno uno tra partita IVA e codice fiscale. | *Indicare almeno partita IVA o codice fiscale (obbligatori per la fattura elettronica)* |
| Per i soggetti italiani la partita IVA deve essere corretta. | *Partita IVA ... non valida* |
| Codice fiscale: da 11 a 16 lettere o cifre. | *codice fiscale non valido* |
| Provincia: 2 lettere. | *sigla provincia di 2 lettere* |
| Nazione: 2 lettere. | *codice nazione ISO di 2 lettere* |
| Codice destinatario: 7 caratteri (6 per la PA). | *codice destinatario SDI di 7 caratteri (6 per la PA)* |
| Non si elimina un soggetto già usato. | *Il dato è usato da altri documenti o movimenti (es. fatture, DDT, distinte, movimenti di magazzino): non si può eliminare. Se non serve più, disattivalo.* |

Altri comportamenti da conoscere:

- **Controllo della partita IVA.** Per i soggetti con nazione **IT** il programma verifica che la
  partita IVA sia di 11 cifre e che l'ultima cifra (la cifra di controllo) sia giusta. Così trova
  gli errori di battitura più comuni. Il controllo non dice se la partita IVA è attiva: per
  questo serve una verifica presso l'Agenzia delle Entrate. Per i soggetti esteri il controllo
  non si applica.
- Codice fiscale, provincia e IBAN vengono salvati in maiuscolo; dal codice fiscale e dall'IBAN
  vengono tolti gli spazi.
- Se lasci vuoto il codice destinatario, il programma salva `0000000`.
- **Perché codice destinatario e PEC sono importanti.** Quando emetti una fattura a un cliente
  italiano, il programma scrive nella fattura elettronica il suo codice destinatario. Se il codice
  è `0000000` e hai indicato una PEC, scrive anche la PEC. Se il codice è `0000000` e non c'è PEC,
  lo SDI mette la fattura a disposizione del cliente nella sua area riservata dell'Agenzia delle
  Entrate. Per i clienti esteri il programma imposta da solo il codice previsto per l'estero.
- L'**IBAN** del soggetto è un dato di promemoria (per esempio per pagare un fornitore). Nelle tue
  fatture di vendita compare l'IBAN della tua azienda, impostato in **Sistema › Impostazioni
  azienda**.
- Quando passi da società a persona fisica (o viceversa), al salvataggio il programma cancella i
  campi dell'altra forma: la ragione sociale per un privato, nome e cognome per una società.

## Domande frequenti

**Il cliente mi ha dato la partita IVA con "IT" davanti. Come la scrivo?**
Puoi scriverla come te l'hanno data: per i soggetti italiani il programma toglie da solo il prefisso
"IT" e gli spazi, e salva solo le 11 cifre.

**Il programma dice che la partita IVA non è valida, ma il cliente giura che è giusta.**
Ricontrolla le cifre una per una: basta un'inversione per far fallire il controllo. Verifica anche
che la **Nazione (ISO)** sia corretta: per un cliente estero deve essere la sigla del suo paese.

**Un cliente privato non ha codice destinatario né PEC. Posso fatturargli?**
Sì. Lascia vuoto il codice destinatario e indica il codice fiscale. La fattura gli sarà consegnata
nella sua area riservata dell'Agenzia delle Entrate; dagli comunque una copia di cortesia.

**Un fornitore è diventato anche cliente. Devo crearlo di nuovo?**
No. Apri la sua scheda e cambia il **Tipo** in **Cliente e fornitore**.

**Ho cambiato l'indirizzo di un cliente. Le vecchie fatture cambiano?**
No. Le fatture già emesse restano come sono state inviate. Il nuovo indirizzo vale per i documenti
nuovi.

**Non trovo un cliente nell'elenco di scelta di un ordine.**
Controlla che sia **Attivo** e che il **Tipo** sia Cliente o Cliente e fornitore.

**Non riesco a eliminare un cliente.**
Ha già dei documenti collegati. Togli la spunta da **Attivo**: non verrà più proposto.

## Collegamenti con altri capitoli

- [7. Offerte e ordini clienti](07-offerte-e-ordini-clienti.md) e [8. DDT](08-ddt.md): scelta del cliente.
- [9. Fatturazione elettronica](09-fatturazione-elettronica.md): come vengono usati codice destinatario e PEC.
- [10. Prima nota e fatture d'acquisto](10-prima-nota-e-fatture-acquisto.md): scelta del fornitore.
- [12. Impostazioni azienda](12-impostazioni-azienda.md): i dati della tua azienda, IBAN compreso.

---
*Ultimo aggiornamento: 23 novembre 2026*
