# 12. Impostazioni azienda

> **Dove si trova:** **Sistema › Impostazioni azienda** · **Chi può usarlo:** Amministratore (Modifica); Amministrazione e contabilità, Commerciale, Produzione e magazzino, Sola lettura (Consultazione). La scheda **Tutte le aziende** è riservata al super-amministratore.

## A cosa serve

Qui si tengono i dati anagrafici dell'azienda su cui stai lavorando: ragione sociale, partita IVA,
sede legale, contatti e IBAN. Il programma li riporta come cedente (chi vende) in ogni fattura
elettronica emessa. Se mancano alcuni dati obbligatori, le fatture non si possono emettere.

Il super-amministratore usa la stessa pagina anche per creare nuove aziende e per modificare o
disattivare quelle esistenti.

## Concetti da conoscere

- **Codice azienda**: un codice breve che identifica l'azienda nel programma (ad esempio
  `rossi-srl`). Si sceglie alla creazione e poi non si cambia più.
- **Cedente/prestatore**: è il nome che la fattura elettronica dà a chi emette la fattura, cioè la
  tua azienda.
- **Regime fiscale**: il regime IVA dell'azienda, scritto in fattura con un codice (ad esempio
  **RF01 - Ordinario**).
- **Dati separati**: ogni azienda ha anagrafiche, magazzino, fatture e contabilità proprie. Cambiare i
  dati di un'azienda non tocca le altre.

## Come fare...

### Come consultare i dati dell'azienda

1. Apri **Sistema › Impostazioni azienda**.
2. In cima alla scheda leggi il **Codice azienda** e la nota *Questi dati compaiono come
   cedente/prestatore nelle fatture elettroniche.*
3. Se il tuo ruolo consente solo la consultazione, la nota termina con **Il tuo ruolo consente solo la
   consultazione.** I campi sono visibili ma non modificabili e il pulsante **Salva** non compare.

Se sei super-amministratore vedi in alto due schede: **Azienda corrente** e **Tutte le aziende**. I
dati descritti qui sono nella scheda **Azienda corrente**.

### Come modificare i dati dell'azienda

Operazione riservata all'**Amministratore**.

1. Apri **Sistema › Impostazioni azienda**.
2. Compila o correggi i campi. I campi sono raggruppati così:

   | Gruppo | Campi |
   |---|---|
   | (in alto) | **Ragione sociale \***, **Partita IVA**, **Codice fiscale**, **Regime fiscale** |
   | **Sede legale** | **Indirizzo**, **Civico**, **CAP**, **Comune**, **Provincia**, **Nazione** |
   | **Contatti e pagamenti** | **Email**, **PEC**, **Telefono**, **IBAN (riportato in fattura)** |

3. Premi **Salva**.
4. Compare il messaggio **Dati salvati**. Il nuovo nome dell'azienda compare subito anche in alto,
   accanto al tuo nome.

Alcuni aiuti durante la compilazione:

- **Partita IVA**: 11 cifre, senza la sigla `IT` davanti.
- **Codice fiscale**: fino a 16 caratteri (per le società coincide spesso con la partita IVA).
- **Regime fiscale**: scegli tra **RF01 - Ordinario**, **RF02 - Contribuenti minimi**,
  **RF04 - Agricoltura e pesca**, **RF19 - Regime forfettario**, **RF18 - Altro**. Se non scegli
  nulla vale **RF01 - Ordinario**.
- **Provincia**: la sigla di 2 lettere (ad esempio `MI`). Il programma la scrive da solo in maiuscolo.
- **Nazione**: la sigla di 2 lettere (ad esempio `IT`). Se la lasci vuota il programma usa `IT`.
- **IBAN**: è il conto su cui i clienti pagano. Compare in fattura quando la modalità di pagamento è
  **Bonifico**.

### Come caricare il logo

Il logo compare in testa alle stampe di offerte, conferme d'ordine, DDT e copie di cortesia delle fatture.
Lo carica chi ha il permesso di modifica (Amministratore).

1. Apri **Sistema › Impostazioni azienda** e scorri fino al riquadro **Logo**.
2. Premi **Carica logo** e scegli il file: un'immagine **PNG** o **JPEG** di al massimo **1 MB**.
3. Il logo compare nell'anteprima con il messaggio **Logo caricato** e le sue dimensioni in pixel.

Per cambiarlo premi **Sostituisci logo**; per toglierlo **Elimina logo** e conferma: le stampe usciranno
senza logo. Se il file non è un'immagine PNG o JPEG, o supera 1 MB, il programma lo rifiuta con un messaggio.
Un logo largo e poco alto (per esempio 600 × 200 pixel) rende meglio in stampa.

### Come controllare che le fatture si possano emettere

Prima di emettere la prima fattura verifica che siano compilati almeno:

1. **Partita IVA**, con 11 cifre corrette;
2. **Indirizzo**;
3. **CAP**;
4. **Comune**.

Sono i dati senza i quali il programma rifiuta l'emissione. La **Ragione sociale** è sempre
obbligatoria, anche solo per salvare. Gli altri dati non bloccano l'emissione ma, se presenti,
finiscono in fattura.

### Quali dati finiscono in fattura

| Dato | Dove compare |
|---|---|
| **Ragione sociale** | Nome del cedente in fattura (i primi 80 caratteri). Compare anche nella scelta dell'azienda in alto, nella Dashboard e nella pagina **Utenti**. |
| **Partita IVA** | Dati fiscali del cedente; serve anche a comporre il nome del file della fattura elettronica. |
| **Codice fiscale** | Dati fiscali del cedente, se compilato. |
| **Regime fiscale** | Dati fiscali del cedente. |
| **Indirizzo**, **Civico**, **CAP**, **Comune**, **Provincia**, **Nazione** | Sede del cedente. |
| **Telefono**, **Email** | Contatti del cedente, se compilati (del telefono sono riportati al massimo 12 caratteri). |
| **IBAN (riportato in fattura)** | Dati di pagamento, solo quando la modalità di pagamento della fattura è **Bonifico**. |
| **PEC** | Resta nell'anagrafica dell'azienda; non viene riportata in fattura. |

I dati vengono copiati in fattura al momento dell'emissione. Se li cambi dopo, le fatture già emesse
restano come erano.

### Come scegliere il costo dei materiali nelle distinte (politica di costo)

La **politica di costo** dice quale costo usano le distinte base per i materiali acquistati:

| Politica | Costo usato |
|---|---|
| **Anagrafica** (impostazione iniziale) | il **Costo / prezzo d'acquisto** scritto nell'articolo |
| **Ultimo acquisto** | il costo dell'ultimo carico con causale **Acquisto** |
| **Medio ponderato** | il costo medio di magazzino |

Se il dato richiesto manca (per esempio un articolo mai acquistato) vale il prezzo d'acquisto
dell'anagrafica. La politica cambia solo i calcoli delle distinte: il magazzino si valorizza sempre
al costo medio.

1. Nella scheda dell'azienda, sezione **Costi**, scegli la **Politica di costo dei materiali**.
   Accanto una nota spiega quale costo useranno le distinte.
2. Premi **Salva**.

Nelle distinte, sotto la tabella dei componenti, una nota ricorda quale politica vale.

### Quali moduli può usare l'azienda (super-amministratore)

Ogni azienda ha i suoi **moduli attivi**: Processi, Distinta base, Ordini di produzione, Controllo
magazzino, Offerte e ordini clienti, DDT, Fatturazione elettronica, Contabilità e prima nota. Articoli,
clienti e fornitori, Dashboard, Impostazioni azienda e Utenti fanno parte della base e ci sono sempre.

Un modulo non attivo, o con la data di scadenza passata, non si usa con nessun ruolo: non compare nel
menu e chi prova ad aprirlo legge *Il modulo ... non è attivo per questa azienda*. Le aziende
esistenti hanno tutti i moduli attivi; una nuova azienda nasce con tutti i moduli attivi.

Tutti vedono in fondo a **Impostazioni azienda** il riquadro **Moduli attivi**: per ogni modulo lo
stato (**attivo**, **non attivo**, **scaduto** o **sempre incluso**), **Attivo dal**, **Scadenza** e
**Note**.

Il super-amministratore attiva e disattiva i moduli:

1. Nella scheda **Tutte le aziende** fai clic sull'azienda.
2. Nella sezione **Moduli** spunta o togli **Attivo** e indica, se serve, la data **Dal**, la
   **Scadenza** (vuota = senza scadenza) e le **Note**.
3. Premi **Salva moduli**: si salvano a parte rispetto ai dati dell'azienda. Il menu degli utenti si
   aggiorna alla loro prossima richiesta.

### Come creare una nuova azienda (super-amministratore)

1. Apri **Sistema › Impostazioni azienda** e scegli la scheda **Tutte le aziende**.
2. Premi **+ Nuova azienda**.
3. Nel campo **Codice azienda \*** scrivi un codice breve in lettere minuscole, cifre, trattino o
   trattino basso (ad esempio `rossi-srl`).
4. Compila **Ragione sociale \*** e gli altri dati, come per l'azienda corrente.
5. Premi **Crea azienda** (oppure **Annulla** per rinunciare).
6. Il programma prepara la nuova azienda con il deposito principale, il piano dei conti, le unità di misura e tutti i moduli attivi, e ti porta
   subito a lavorare su di essa.

Dopo la creazione, apri **Sistema › Utenti** nella nuova azienda per abilitare le persone che ci
lavoreranno.

### Come modificare o disattivare un'azienda (super-amministratore)

1. Nella scheda **Tutte le aziende** trovi l'elenco con **Codice**, **Ragione sociale**, **P.IVA** e
   **Comune**. Nell'ultima colonna:
   - **in uso** indica l'azienda su cui stai lavorando;
   - **disattivata** indica un'azienda spenta;
   - **Passa a questa** ti sposta su quell'azienda.
2. Premi la riga dell'azienda: si apre la finestra con i suoi dati.
3. Modifica i campi. Il **Codice azienda** non si può cambiare.
4. Per spegnere l'azienda togli la spunta da **Attiva (se disattivata nessun utente può lavorarci)**;
   per riaccenderla rimettila.
5. Premi **Salva**.

Un'azienda disattivata sparisce dall'elenco delle aziende in alto per tutti gli utenti, ma i suoi
dati restano conservati.

## Regole e controlli del programma

- **Solo l'Amministratore modifica.** Gli altri ruoli vedono i dati senza poterli cambiare.
- **Controlli al salvataggio.** Se un dato non ha il formato giusto il salvataggio viene rifiutato con
  il messaggio **Controlla i campi evidenziati**, seguito dall'elenco dei campi con il problema di ciascuno;
  i campi sbagliati hanno il bordo rosso e il motivo scritto sotto. I controlli sono:
  - ragione sociale obbligatoria;
  - partita IVA di 11 cifre (*la partita IVA deve avere 11 cifre*);
  - CAP di 5 cifre (*CAP di 5 cifre*);
  - provincia di 2 lettere maiuscole (*sigla provincia di 2 lettere maiuscole*);
  - nazione di 2 lettere (*codice nazione ISO di 2 lettere*).
- **Controllo all'emissione della fattura.** Se mancano dati, l'emissione viene rifiutata con un
  messaggio come **Completa i dati dell'azienda (Sistema › Impostazioni azienda): partita IVA valida,
  indirizzo, CAP, comune**, che elenca solo i dati mancanti.
- **Controllo della partita IVA al salvataggio.** Oltre alle 11 cifre, il programma controlla la cifra
  finale di controllo già quando salvi i dati: una partita IVA scritta male viene segnalata subito con
  il messaggio *La partita IVA ... non è valida: controlla le cifre*.
- **Codice azienda unico e definitivo.** Non si possono creare due aziende con lo stesso codice, e il
  codice non si può cambiare dopo la creazione.
- **Aziende disattivate.** Su un'azienda disattivata nessun utente può lavorare, nemmeno chi era
  abilitato.

## Domande frequenti

**Ho cambiato l'indirizzo della sede. Le fatture già emesse si aggiornano?**
No. Ogni fattura conserva i dati dell'azienda del momento in cui è stata emessa. Il nuovo indirizzo
vale per le fatture emesse da ora in poi.

**Emettendo una fattura compare "Completa i dati dell'azienda". Cosa devo fare?**
Chiedi all'Amministratore di aprire **Sistema › Impostazioni azienda** e completare i dati indicati
nel messaggio, poi riprova a emettere la fattura.

**Salvando i dati compare "La partita IVA ... non è valida: controlla le cifre". Perché?**
Il programma controlla la cifra finale di controllo già al salvataggio. Verifica di non aver invertito
o sbagliato una cifra. Se l'emissione di una fattura chiede comunque una "partita IVA valida", la
partita IVA era stata salvata prima che questo controllo esistesse: correggila e salva di nuovo.

**L'IBAN non compare in fattura. Perché?**
L'IBAN viene riportato solo quando la modalità di pagamento della fattura è **Bonifico**. Controlla
la modalità di pagamento sulla fattura.

**Non vedo la scheda Tutte le aziende.**
È riservata al super-amministratore. Gli altri utenti vedono solo i dati dell'azienda corrente.

**Posso cancellare un'azienda?**
No, si può solo disattivare. I dati restano conservati e l'azienda può essere riattivata.

## Collegamenti con altri capitoli

- [9. Fatturazione elettronica](09-fatturazione-elettronica.md): emissione delle fatture e invio allo SDI
- [1. Accesso e primi passi](01-accesso-e-primi-passi.md): scelta dell'azienda in alto
- [13. Utenti e registro attività](13-utenti-e-registro-attivita.md): abilitare gli utenti a una nuova azienda
- [6. Controllo magazzino](06-magazzino.md): il deposito principale creato con l'azienda
- [11. Contabilità](11-contabilita.md): il piano dei conti creato con l'azienda

---
*Ultimo aggiornamento: 25 novembre 2026*
