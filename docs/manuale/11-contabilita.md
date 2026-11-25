# 11. Contabilità

> **Dove si trova:** **Amministrazione › Contabilità** · **Chi può usarlo:** Amministratore, Amministrazione e contabilità (Modifica); Sola lettura (Consultazione). I ruoli Commerciale e Produzione e magazzino non vedono il modulo.

## A cosa serve

La contabilità di SGA è una partita doppia semplificata. Raccoglie le scritture generate da fatture, incassi, fatture dei fornitori e pagamenti, e ti permette di aggiungere registrazioni libere.
Da qui consulti il piano dei conti, il bilancio di verifica con il risultato del periodo, i registri IVA vendite e acquisti e il calcolo della liquidazione IVA.
La pagina è divisa in cinque schede: **Registrazioni**, **Piano dei conti**, **Bilancio di verifica**, **Registri IVA** e **Liquidazione IVA**.

## Concetti da conoscere

- **Partita doppia**: ogni registrazione ha almeno due righe; il totale in **Dare** deve essere uguale al totale in **Avere**.
- **Protocollo**: il numero progressivo della registrazione, che riparte da 1 ogni anno (per esempio 37/2026). L'anno è quello della data di registrazione.
- **Causale**: il tipo di registrazione: **Fattura vendita**, **Nota credito vendita**, **Fattura acquisto**, **Incasso**, **Pagamento**, **Giroconto**, **Generica**. Solo le ultime due si inseriscono a mano; le altre nascono dalle funzioni dedicate.
- **Conti di sistema**: i conti che il programma usa per le scritture automatiche (Cassa, Banca c/c, Crediti verso clienti, Debiti verso fornitori, IVA a credito, IVA a debito, Erario c/IVA, Ricavi delle vendite, Acquisti materie prime e merci). Nel piano dei conti sono segnati con **sistema**.

## Come fare...

### Come consultare le registrazioni

1. Apri **Amministrazione › Contabilità**, scheda **Registrazioni**.
2. Imposta il periodo con **Dal** e **Al** (all'apertura vale dall'inizio dell'anno a oggi) e, se vuoi, una **Causale**.
3. Premi su una riga per vedere il dettaglio: conti, descrizioni di riga, importi in **Dare** e **Avere** e, se presenti, le righe IVA.

### Quali registrazioni crea il programma da solo

| Operazione | Dove si fa | Scrittura |
|---|---|---|
| Emissione di una fattura | [Fatturazione elettronica](09-fatturazione-elettronica.md) | Dare **Crediti verso clienti** (totale); Avere **Ricavi delle vendite** (imponibile) e **IVA a debito** (imposta). |
| Emissione di una nota di credito | Fatturazione elettronica | La stessa scrittura al contrario; nel registro IVA vendite gli importi sono negativi. |
| Incasso di una fattura | Pulsante **Registra incasso** nella fattura | Dare cassa o banca; Avere **Crediti verso clienti**. Per il rimborso di una nota di credito, al contrario. |
| Fattura di un fornitore | [Fatture d'acquisto](10-prima-nota-e-fatture-acquisto.md) | Dare conto di costo (imponibile) e **IVA a credito** (imposta); Avere **Debiti verso fornitori** (totale). |
| Pagamento a un fornitore | Pulsante **Paga** nelle fatture d'acquisto | Dare **Debiti verso fornitori**; Avere cassa o banca. |
| Movimento di prima nota | [Prima nota](10-prima-nota-e-fatture-acquisto.md) | Cassa o banca contro la contropartita scelta. |

La data di registrazione di una fattura di vendita è la data della fattura.

### Come inserire una registrazione libera

Usala per rettifiche, giroconti tra conti o scritture che non hanno una funzione dedicata.

1. Nella scheda **Registrazioni** premi **+ Registrazione libera**.
2. Indica la **Data** e scegli la **Causale**: **Generica** oppure **Giroconto**.
3. Scrivi la **Descrizione \***, per esempio "Rettifica di fine mese".
4. Per ogni riga scegli il **Conto**, scrivi se vuoi una **Descrizione riga** e l'importo in **Dare** oppure in **Avere** (se scrivi in una colonna, l'altra si azzera).
5. Premi **+ Riga** se ti servono più di due righe.
6. Controlla in fondo: deve comparire **Quadrata**. Se compare **Sbilancio** con un importo, correggi le righe.
7. Premi **Registra**. Il pulsante è attivo solo quando la registrazione è quadrata.

### Come eliminare una registrazione

1. Nella scheda **Registrazioni** premi l'icona di eliminazione sulla riga e conferma.

Le registrazioni delle fatture di vendita e delle note di credito non hanno l'icona: si annullano solo riaprendo la fattura.

### Come gestire il piano dei conti

1. Apri la scheda **Piano dei conti**.
2. Per aggiungere un conto premi **+ Nuovo conto**; per modificarne uno premi sulla sua riga.
3. Compila **Codice \*** (per esempio 4.60), **Tipo \*** (**Attività**, **Passività**, **Patrimonio netto**, **Costo**, **Ricavo**) e **Descrizione \***.
4. Spunta **Conto di cassa / banca (prima nota)** se è una cassa o un conto corrente: comparirà in prima nota e tra i conti di incasso e pagamento.
5. Togli la spunta **Attivo** per non usare più il conto.
6. Premi **Salva**.

Il piano dei conti iniziale è già pronto, con i conti principali divisi in attività (1.xx), passività (2.xx), patrimonio netto (3.xx), costi (4.xx) e ricavi (5.xx).

### Come leggere il bilancio di verifica

1. Apri la scheda **Bilancio di verifica**.
2. Imposta **Dal** e **Al** (all'apertura vale dall'inizio dell'anno a oggi).
3. Per ogni conto movimentato vedi **Movimenti dare**, **Movimenti avere**, **Saldo dare** e **Saldo avere**.
4. In fondo il programma indica **Bilancio quadrato** quando i totali dare e avere coincidono.
5. Sotto la tabella trovi **Ricavi**, **Costi** e **Risultato del periodo** (ricavi meno costi): verde se è un utile, rosso se è una perdita.

### Come consultare i registri IVA

1. Apri la scheda **Registri IVA**.
2. Nel campo **Registro** scegli **IVA vendite** oppure **IVA acquisti**.
3. Imposta **Dal** e **Al** (all'apertura vale il mese in corso).
4. Per ogni documento e aliquota vedi **Prot.**, **Data reg.**, **Documento**, **Cliente** o **Fornitore**, **Aliquota** (o la natura IVA se l'aliquota è zero), **Imponibile** e **Imposta**, con i **Totali** in fondo.

Il periodo si riferisce alla data di registrazione. Le note di credito compaiono nel registro vendite con importi negativi.

### Come calcolare la liquidazione IVA

1. Apri la scheda **Liquidazione IVA**.
2. Scrivi l'**Anno** e scegli la **Periodicità**: **Mensile** oppure **Trimestrale (interessi 1%)**.
3. Per ogni mese o trimestre il programma mostra **IVA vendite**, **IVA acquisti**, **Riporto prec.**, **Saldo**, **Interessi**, **Da versare** ed **Esito**.

Come si legge il risultato di ogni periodo:

- **Saldo** = IVA vendite meno IVA acquisti meno il credito o il debito riportato dal periodo precedente.
- **A CREDITO**: l'IVA a credito supera quella a debito; il credito passa al periodo successivo come **Riporto prec.**
- **DEBITO SOTTO SOGLIA (riportato)**: il debito è inferiore a 25,82 euro; non si versa e si somma al periodo successivo.
- **A DEBITO**: l'importo in **Da versare** va pagato. Per i trimestrali, nel 1°, 2° e 3° trimestre si aggiungono gli interessi dell'1%.
- **A DEBITO (saldo annuale)**: il 4° trimestre dei trimestrali, senza interessi, da versare con il saldo annuale.
- **NESSUN VERSAMENTO**: saldo pari a zero.

Il calcolo è indicativo: lo ricorda anche il programma ("verificare sempre con il proprio consulente (acconto di dicembre, plafond e casi particolari non sono gestiti)"). La liquidazione non crea registrazioni contabili.

## Regole e controlli del programma

- **Quadratura**: "Registrazione non quadrata: DARE ... ≠ AVERE ...". Servono almeno due righe e un importo maggiore di zero: "Una registrazione deve avere almeno due righe", "La registrazione non può avere importo zero".
- **Una colonna per riga**: "Ogni riga deve avere un importo solo in DARE oppure solo in AVERE".
- **Causali riservate**: fatture, incassi e pagamenti non si inseriscono come registrazioni libere: "Per fatture, incassi e pagamenti usare le funzioni dedicate".
- **Registrazioni da fattura**: "La registrazione deriva da una fattura emessa: per annullarla riaprire la fattura".
- **Registrazioni con pagamenti collegati**: "Alla registrazione sono collegati dei pagamenti: eliminarli prima".
- **Conti disattivati**: non si usano nelle nuove registrazioni: "Il conto ... è disattivato". I conti non si eliminano: si disattivano.
- **Codice del conto**: deve essere unico: "Esiste già un conto con codice ...".
- **Conti di cassa e banca**: devono essere di tipo attività: "Un conto di liquidità (cassa/banca) deve essere di tipo ATTIVITA".
- **Conti di sistema**: non puoi cambiarne il tipo né disattivarli: "Non è possibile cambiare il tipo di un conto di sistema".

## Domande frequenti

**Perché non trovo l'icona per eliminare la registrazione di una fattura di vendita?**
Perché è legata alla fattura emessa. Per annullarla apri la fattura e premi **Riapri** (possibile solo se è emessa e non inviata, oppure scartata).

**Devo riaprire una fattura che ha già un incasso.**
Prima elimina la registrazione dell'incasso: in **Registrazioni** filtra per causale **Incasso**, trova quella della fattura e premi l'icona di eliminazione. Poi riapri la fattura.

**Il bilancio di verifica dice "Bilancio NON quadrato". Cosa faccio?**
Non dovrebbe succedere, perché il programma accetta solo registrazioni quadrate. Avvisa l'amministratore del sistema.

**Il risultato del periodo è già l'utile dell'esercizio?**
È la differenza tra ricavi e costi registrati nel periodo scelto. Non comprende scritture di chiusura come ammortamenti, ratei o variazioni delle rimanenze, se non le hai registrate tu.

**Nella liquidazione di gennaio non vedo il credito IVA dell'anno scorso.**
Il calcolo riparte da zero all'inizio di ogni anno: il credito dell'anno precedente non viene riportato. Tienine conto con il tuo consulente.

**Una fattura d'acquisto è finita nel mese sbagliato della liquidazione.**
Il periodo dipende dalla data di registrazione. Elimina la registrazione e registrala di nuovo con la data corretta.

**Posso creare un secondo conto corrente bancario?**
Sì. Nel **Piano dei conti** premi **+ Nuovo conto**, scegli il tipo **Attività** e spunta **Conto di cassa / banca (prima nota)**.

## Collegamenti con altri capitoli

- [9. Fatturazione elettronica](09-fatturazione-elettronica.md): scritture automatiche delle fatture di vendita e degli incassi.
- [10. Prima nota e fatture d'acquisto](10-prima-nota-e-fatture-acquisto.md): movimenti di cassa e banca, fatture dei fornitori e pagamenti.
- [13. Utenti e registro attività](13-utenti-e-registro-attivita.md): ruoli che possono usare la contabilità.

---
*Ultimo aggiornamento: 24 novembre 2026*
