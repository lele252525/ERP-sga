# 10. Prima nota e fatture d'acquisto

> **Dove si trova:** **Amministrazione › Prima nota** e **Amministrazione › Fatture d'acquisto** · **Chi può usarlo:** Amministratore, Amministrazione e contabilità (Modifica); Sola lettura (Consultazione). I ruoli Commerciale e Produzione e magazzino non vedono il modulo.

## A cosa serve

La **Prima nota** mostra tutti i movimenti di cassa e banca con il saldo progressivo, e ti permette di registrare spese, versamenti, prelievi e giroconti.
Le **Fatture d'acquisto** servono a registrare in contabilità le fatture ricevute dai fornitori, con il loro castelletto IVA, e a seguirne i pagamenti.
Ogni operazione registrata qui diventa una scrittura in partita doppia, visibile anche in [Contabilità](11-contabilita.md).

## Concetti da conoscere

- **Conto di cassa / banca**: un conto del piano dei conti segnato come liquidità (per esempio **Cassa** e **Banca c/c**). Solo questi conti compaiono in prima nota.
- **Contropartita**: l'altro conto del movimento: il costo pagato, il ricavo incassato, il debito saldato, oppure un'altra cassa o banca nel caso del giroconto.
- **Castelletto IVA**: il riepilogo della fattura del fornitore diviso per aliquota (o natura IVA), con imponibile e imposta.
- **Residuo**: la parte della fattura del fornitore ancora da pagare.

## Come fare...

### Come consultare la prima nota

1. Apri **Amministrazione › Prima nota**.
2. In alto vedi un riquadro per ogni conto di cassa e banca con il **Saldo ad oggi**.
3. Imposta il periodo con **Dal** e **Al** (all'apertura vale dall'inizio del mese a oggi).
4. Nel campo **Conto** lascia **Cassa e banche** per vedere tutti i conti insieme, oppure scegline uno.

La tabella parte dalla riga **Saldo iniziale al** (il saldo alla data **Dal**) e per ogni movimento mostra **Data**, **Prot.** (protocollo contabile), **Descrizione** con la causale e il cliente o fornitore, **Conto**, **Contropartita**, **Entrate**, **Uscite** e **Saldo** progressivo. In fondo trovi i **Totali periodo**.

Nella prima nota compaiono anche gli incassi registrati dalle fatture di vendita e i pagamenti ai fornitori.

### Come registrare un movimento di cassa o banca

1. Premi **+ Nuovo movimento**.
2. Nel campo **Tipo** scegli **Uscita (spesa, pagamento, prelievo)** oppure **Entrata (incasso, versamento, finanziamento)**.
3. Indica la **Data**.
4. Scegli la **Cassa / banca \*** su cui avviene il movimento.
5. Scegli la **Contropartita (conto) \***, per esempio **Utenze** per una bolletta o **Oneri bancari** per le spese di tenuta conto.
6. Scrivi l'**Importo \*** e, se c'è, il **N. documento**.
7. Scrivi la **Descrizione \***, per esempio "Pagamento bolletta energia elettrica".
8. Premi **Registra**.

Non usare questa finestra per incassare le fatture dei clienti o pagare i fornitori: per l'incasso usa **Registra incasso** nella fattura, per il pagamento usa **Fatture d'acquisto**. Così il residuo del documento si aggiorna.

### Come spostare denaro tra cassa e banca (giroconto)

1. Premi **+ Nuovo movimento**.
2. Per un versamento in banca dei contanti scegli **Tipo** **Uscita**, **Cassa / banca** **Cassa** e **Contropartita** **Banca c/c**.
3. Scrivi importo e descrizione e premi **Registra**.

Quando la contropartita è anch'essa un conto di cassa o banca, il programma registra il movimento con causale **Giroconto**; negli altri casi con causale **Generica**.

### Come registrare una fattura di un fornitore

1. Apri **Amministrazione › Fatture d'acquisto** e premi **+ Registra fattura fornitore**.
2. Scegli il **Fornitore \***.
3. Scrivi il **Numero documento \*** come riportato sulla fattura (per esempio FA-2026/118) e la **Data documento \***.
4. Controlla la **Data registrazione**: è la data che decide in quale periodo IVA entra la fattura.
5. Scegli il **Conto di costo**. Se non scegli nulla vale **Acquisti materie prime e merci (predefinito)**. Per un bene strumentale puoi scegliere un conto di attività, per esempio **Immobilizzazioni materiali**.
6. Se vuoi, scrivi una **Descrizione** (per esempio "Acquisto legname"). Se la lasci vuota, il programma usa numero e fornitore.
7. Compila il **Castelletto IVA**: per ogni aliquota scrivi l'**Imponibile**; nella colonna **Aliquota %** lascia vuoto per il 22% oppure scrivi l'aliquota. Con aliquota 0 scegli la **Natura**.
8. Se la fattura ha più aliquote premi **+ Aliquota** per aggiungere una riga.
9. Controlla l'**Imposta** calcolata e il **Totale documento**, poi premi **Registra**.

Il programma registra in contabilità il costo e l'**IVA a credito** in dare e il **Debiti verso fornitori** in avere, e riporta la fattura nel registro IVA acquisti.

### Come pagare una fattura del fornitore

1. In **Fatture d'acquisto** spunta **Solo da pagare** per vedere solo quelle con residuo.
2. Premi **Paga** sulla riga della fattura.
3. La finestra **Pagamento a** ... mostra numero, data e residuo.
4. Indica la **Data**.
5. Nel campo **Importo (vuoto = intero residuo)** lascia vuoto per saldare tutto, oppure scrivi l'importo di un acconto.
6. Scegli **Da conto**; se non scegli nulla vale **Banca (predefinito)**.
7. Se vuoi, scrivi una **Descrizione**, poi premi **Registra pagamento**.

La colonna **Residuo** si aggiorna; quando è saldata compare **pagata**. Il pagamento compare anche in prima nota.

### Come correggere un movimento o una fattura d'acquisto

Movimenti e fatture d'acquisto non si modificano. Per correggerli:

1. Apri **Amministrazione › Contabilità**, scheda **Registrazioni**.
2. Trova la registrazione (puoi filtrare per **Causale**) e premi l'icona di eliminazione.
3. Registrala di nuovo con i dati giusti.

Per eliminare una fattura d'acquisto già pagata, elimina prima i suoi pagamenti.

## Regole e controlli del programma

- **Conti di cassa e banca**: nel campo **Cassa / banca** compaiono solo i conti di liquidità attivi. La contropartita deve essere diversa: "Il conto di contropartita deve essere diverso dal conto di cassa/banca".
- **Conti disattivati**: non si possono usare: "Il conto ... è disattivato".
- **Campi obbligatori**: il movimento richiede conto, contropartita, importo maggiore di zero e descrizione.
- **Fornitore**: il soggetto scelto deve essere un fornitore: "... non è un fornitore".
- **Date**: "La data di registrazione non può precedere la data del documento".
- **Natura IVA**: "Per le righe con aliquota 0% indicare la natura IVA".
- **Totale**: "Il totale della fattura deve essere positivo".
- **Conto di costo**: deve essere un conto di costo o di attività: "Il conto di imputazione deve essere un conto di costo (o di attività per i beni strumentali)".
- **Pagamenti**: l'importo non può superare il residuo: "Importo superiore al residuo da pagare (... €)".
- **Eliminazione**: una fattura d'acquisto con pagamenti non si elimina: "Alla registrazione sono collegati dei pagamenti: eliminarli prima".

## Domande frequenti

**Perché il saldo iniziale non è zero?**
Il **Saldo iniziale al** è la somma di tutti i movimenti precedenti alla data **Dal**. Per vedere la storia completa sposta **Dal** più indietro.

**Ho incassato una fattura di vendita: la registro da qui?**
No. Apri la fattura in **Vendite › Fatturazione elettronica** e premi **Registra incasso**. Il movimento comparirà da solo in prima nota e il residuo del cliente si aggiornerà.

**La fattura del fornitore è arrivata in ritardo. Che data di registrazione metto?**
La data in cui la registri, purché non precedente alla data del documento. È la data di registrazione a decidere in quale periodo IVA entra.

**Il fornitore non compare nell'elenco.**
Nell'elenco compaiono solo i soggetti attivi indicati come fornitori. Controlla l'anagrafica in **Anagrafiche › Clienti e fornitori**.

**Ho pagato in contanti.**
Nel campo **Da conto** scegli **Cassa** invece di lasciare la banca predefinita.

**Il programma avvisa se registro due volte la stessa fattura del fornitore?**
No. Prima di registrare controlla nell'elenco che numero e fornitore non siano già presenti.

**Posso dividere il costo su più conti?**
Dalla finestra della fattura d'acquisto no: tutto l'imponibile va su un unico conto di costo. Per spostare una parte su un altro conto usa una **Registrazione libera** in [Contabilità](11-contabilita.md).

## Collegamenti con altri capitoli

- [3. Clienti e fornitori](03-clienti-e-fornitori.md): anagrafica dei fornitori.
- [9. Fatturazione elettronica](09-fatturazione-elettronica.md): incassi delle fatture di vendita.
- [11. Contabilità](11-contabilita.md): piano dei conti, registrazioni, registro IVA acquisti e liquidazione.

---
*Ultimo aggiornamento: 23 novembre 2026*
