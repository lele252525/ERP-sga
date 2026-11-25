# 13. Utenti e registro attività

> **Dove si trova:** **Sistema › Utenti**, **Sistema › Registro attività** · **Chi può usarlo:** Amministratore (Modifica). Gli altri ruoli non vedono queste voci.

## A cosa serve

La pagina **Utenti** permette all'amministratore di decidere chi può entrare nell'azienda e con quale
ruolo: si creano gli utenti, si cambia il loro ruolo, si disattivano, si sbloccano e si reimposta la
password. Il **Registro attività** tiene traccia di chi ha fatto cosa e quando, per poter ricostruire
un'operazione o controllare un accesso sospetto.

## Concetti da conoscere

- **Utente** (o account): la persona che accede, con un nome utente e una password. Lo stesso utente
  può lavorare in più aziende, con un ruolo diverso in ciascuna.
- **Ruolo**: uno tra **Amministratore**, **Amministrazione e contabilità**, **Commerciale**,
  **Produzione e magazzino**, **Sola lettura**. Vale solo per l'azienda in cui lo assegni.
- **Password provvisoria**: password generata dal programma, da consegnare alla persona. Al primo
  accesso dovrà sostituirla con una sua.
- **Disattivare**: l'utente resta nell'elenco ma non può più entrare, in nessuna azienda.
- **Togliere l'accesso**: l'utente non può più lavorare su questa azienda; se lavora anche su altre,
  lì continua a lavorare.
- **Super-amministratore**: utente speciale che gestisce tutte le aziende; in ciascuna ha i permessi
  dell'Amministratore.

## Come fare...

### Come leggere l'elenco degli utenti

Apri **Sistema › Utenti**. Sotto il titolo leggi *Chi può accedere a* seguito dal nome dell'azienda.
L'elenco ha queste colonne:

| Colonna | Cosa mostra |
|---|---|
| **Utente** | Nome e cognome; sotto, il nome utente. Se la persona lavora anche su altre aziende compare *anche su un'altra azienda* oppure *anche su altre N aziende*. |
| **Email** | L'indirizzo email, se inserito. |
| **Ruolo** | Il ruolo in questa azienda. Un'etichetta **super-amministratore** segnala gli utenti speciali. |
| **Stato** | **attivo** oppure **disattivato**; in più **bloccato** e **deve cambiare password**, quando servono. |
| **Ultimo accesso** | Data e ora dell'ultimo accesso riuscito, oppure *mai*. |

Più in basso il riquadro **Cosa può fare ogni ruolo** riassume, per ogni ruolo e ogni modulo, se il
ruolo permette **Modifica**, **Consultazione** oppure nulla (**—**). Usalo per scegliere il ruolo
giusto prima di assegnarlo.

### Come creare un nuovo utente

1. Premi **+ Nuovo utente**.
2. Compila **Nome utente \*** (ad esempio `m.rossi`). Il programma lo salva sempre in minuscolo.
3. Scegli il **Ruolo \***. Se non lo cambi resta **Sola lettura**.
4. Compila **Nome**, **Cognome** ed **Email** (facoltativi, ma utili per riconoscere la persona).
5. Nella sezione **Password iniziale** scegli una delle due opzioni:
   - **Genera una password provvisoria (consigliato): l'utente la cambierà al primo accesso**;
   - **Scelgo io la password**: compare il campo **Password**, con l'elenco dei requisiti da
     rispettare (almeno 10 caratteri, una lettera, una cifra, senza il nome utente).
6. Premi **Crea utente** (oppure **Annulla**).
7. Se hai scelto la password provvisoria, si apre la finestra **Password provvisoria** (vedi sotto).

In entrambi i casi la persona, al primo accesso, dovrà scegliere una password personale.

### Come consegnare la password provvisoria

La finestra **Password provvisoria** compare dopo la creazione di un utente e dopo una reimpostazione
della password.

1. Leggi la password mostrata. Contiene 14 caratteri e non usa caratteri facili da confondere, come lo
   zero e la O, o l'uno e la l.
2. Premi **Copia** per copiarla (il pulsante diventa **Copiata**), oppure annotala.
3. Premi **Ho annotato la password**.
4. Consegna la password alla persona in modo riservato.

Attenzione: come dice il messaggio **Per sicurezza non verrà più mostrata: annotala o copiala
adesso.** Se la chiudi senza annotarla, l'unico rimedio è reimpostare di nuovo la password.

### Come modificare un utente o cambiargli il ruolo

1. Premi la riga dell'utente: si apre una finestra con il suo nome.
2. Il **Nome utente** non si può cambiare.
3. Scegli il nuovo **Ruolo** e, se serve, correggi **Nome**, **Cognome** ed **Email**.
4. Premi **Salva**.

Il nuovo ruolo vale subito. Se la persona sta lavorando, il suo menu si aggiorna da solo alla prima
operazione che il nuovo ruolo non permette; altrimenti al prossimo accesso o ricaricando la pagina.

Se in cima alla finestra compare **L'account è usato anche in altre aziende o è un
super-amministratore: qui puoi cambiare solo il suo ruolo in questa azienda.**, nome, cognome, email,
stato e password sono bloccati: puoi cambiare solo il ruolo. Per il resto serve il super-amministratore.

### Come disattivare o riattivare un utente

1. Apri l'utente premendo la sua riga.
2. Togli la spunta da **Attivo (se disattivato non può accedere e le sue sessioni vengono chiuse)**.
   Per riattivarlo, rimettila.
3. Premi **Salva**.

Un utente disattivato viene scollegato subito, anche se sta lavorando, e non può più entrare. Resta
nell'elenco con lo stato **disattivato**, e il suo storico nel registro resta consultabile.

### Come sbloccare un utente

Un utente viene bloccato per 15 minuti dopo 5 password errate di fila. Nell'elenco compare lo stato
**bloccato**.

1. Apri l'utente premendo la sua riga.
2. In cima alla finestra compare **Account bloccato per troppi tentativi di accesso errati.**
3. Premi **Sblocca ora**.

La persona può accedere subito, con la sua password. Se non la ricorda, reimpostala.

### Come reimpostare la password di un utente

1. Apri l'utente premendo la sua riga.
2. Premi **Reimposta password**.
3. Conferma il messaggio **Reimpostare la password di ... ? Verrà generata una password provvisoria e
   le sue sessioni aperte verranno chiuse.**
4. Si apre la finestra **Password provvisoria**: consegnala alla persona come descritto sopra.

La reimpostazione sblocca anche l'utente, se era bloccato. Al primo accesso la persona dovrà scegliere
una nuova password.

### Come togliere a un utente l'accesso all'azienda

1. Apri l'utente premendo la sua riga.
2. Premi **Togli accesso**.
3. Conferma il messaggio **Togliere a ... l'accesso a questa azienda?**

Cosa succede dopo:

- se l'utente lavora anche su altre aziende, perde solo l'accesso a questa e continua a lavorare sulle
  altre;
- se questa era la sua unica azienda, l'utente viene eliminato del tutto e non compare più
  nell'elenco. Le operazioni che ha fatto restano nel registro attività.

Se vuoi solo sospendere una persona per un periodo, usa la disattivazione invece di togliere
l'accesso.

### Come consultare il registro attività

1. Apri **Sistema › Registro attività**. Si apre l'elenco degli eventi degli ultimi 7 giorni, dal più
   recente.
2. Usa i filtri in alto:
   - **Nome utente**: scrivi il nome utente completo ed esatto (ad esempio `m.rossi`, non solo `rossi`);
   - **Azione**: **Tutte**, **Accesso**, **Accesso fallito**, **Uscita**, **Cambio password**,
     **Operazione**;
   - **Dal** e **Al**: il periodo da consultare (entrambe le date sono comprese).
3. L'elenco si aggiorna da solo a ogni modifica dei filtri e riparte dalla prima pagina.
4. Per ogni evento vedi:

   | Colonna | Cosa mostra |
   |---|---|
   | **Data e ora** | Quando è avvenuto, al secondo. |
   | **Utente** | Il nome utente di chi l'ha fatto. |
   | **Azione** | Il tipo di evento. |
   | **Operazione** | Per le operazioni sui dati, cosa è stato fatto e in quale sezione, con le voci del menu: per esempio *Modifica · Offerte*, *Creazione da ordini · DDT*, *Incasso · Fatturazione elettronica*. Per accessi, uscite e cambi password resta vuota. Fermando il mouse sulla scritta compare l'indicazione tecnica. |
   | **Esito** | **Riuscita**, **Rifiutata** oppure **Errore**. Sotto **Rifiutata** compare il motivo, per esempio *permesso negato* (il ruolo non lo permette), *operazione non consentita* (un controllo del programma) o *credenziali o sessione non valide* (accesso fallito). **Errore** indica un problema del programma. |
   | **Indirizzo IP** | L'indirizzo del computer da cui è partita l'operazione. |

5. In fondo leggi quanti eventi sono stati trovati e la pagina in cui ti trovi. Ogni pagina mostra 50
   eventi: usa **Precedente** e **Successiva** per scorrerle.

Se nel periodo non c'è nulla compare **Nessun evento nel periodo**.

### Cosa registra il registro attività

- Ogni operazione che **modifica** dati nell'azienda: inserimenti, modifiche, cancellazioni,
  emissioni, e anche le operazioni nella pagina **Utenti**. Vengono registrate anche le operazioni
  rifiutate, ad esempio quelle che il ruolo non permetteva.
- Gli accessi, gli accessi falliti (con il motivo, ad esempio *password errata* o *account bloccato*),
  le uscite e i cambi di password.

La semplice consultazione dei dati (aprire un elenco, guardare un documento) non viene registrata.

Accessi, uscite e cambi di password riguardano la persona e non una singola azienda: nel registro
dell'azienda compaiono quelli degli utenti abilitati all'azienda. I tentativi di accesso con un nome
utente inesistente non compaiono nel registro dell'azienda: li vede solo il super-amministratore.

### Come lavora il super-amministratore

Il super-amministratore:

- vede nell'elenco **Azienda** in alto tutte le aziende attive, e in ciascuna ha i permessi
  dell'**Amministratore**;
- sotto il suo nome, in alto a destra, vede scritto **Super-amministratore**;
- crea, modifica e disattiva le aziende dalla scheda **Tutte le aziende** in **Sistema › Impostazioni
  azienda** (vedi il [capitolo 12](12-impostazioni-azienda.md));
- può modificare nome, email, stato e password di qualunque utente, anche di chi lavora su più
  aziende.

**Per abilitare a un'azienda un utente che esiste già in un'altra:**

1. Passa all'azienda in cui vuoi abilitarlo e apri **Sistema › Utenti**.
2. Premi **+ Nuovo utente** e scrivi nel **Nome utente \*** il suo nome utente esistente.
3. Scegli il **Ruolo \*** e premi **Crea utente**.

L'utente viene aggiunto a questa azienda con il ruolo scelto e continua a usare la sua password: la
scelta fatta in **Password iniziale** non viene applicata e non compare nessuna password provvisoria.
In cima alla pagina compare l'avviso **Utente esistente abilitato all'azienda: ... Nome e password
restano quelli attuali.**

In questa versione non ci sono schermate per vedere in un'unica pagina tutti gli utenti o il registro
di tutte le aziende: il super-amministratore lavora azienda per azienda, passando dall'una all'altra.

## Regole e controlli del programma

- **Almeno un amministratore attivo.** In ogni azienda deve restare almeno un Amministratore attivo.
  Non puoi cambiare il ruolo, disattivare o togliere l'accesso all'ultimo Amministratore: compare
  **Deve restare almeno un amministratore attivo nell'azienda.**
- **Non su te stesso.** Non puoi disattivare il tuo utente (la casella **Attivo** è bloccata; il
  programma risponde **Non puoi disattivare il tuo account.**) e non puoi toglierti l'accesso
  all'azienda (il pulsante **Togli accesso** non compare; il programma risponde **Non puoi togliere a
  te stesso l'accesso all'azienda.**). Puoi invece cambiare il tuo ruolo, se c'è un altro
  Amministratore attivo: in quel caso perdi l'accesso a questa pagina.
- **Nome utente.** Da 3 a 100 caratteri tra lettere, cifre e i segni `.` `_` `@` `-`, iniziando con
  una lettera o una cifra. Altrimenti compare **Nome utente non valido: da 3 a 100 caratteri tra
  lettere, cifre e . _ @ -, iniziando con una lettera o una cifra.**
- **Nome utente già usato.** Se il nome esiste già compare **Il nome utente ... è già in uso:
  scegline un altro.** Se la persona è già in questa azienda compare **L'utente ... è già abilitato a
  questa azienda.**
- **Utenti di più aziende.** Se un utente lavora anche in aziende di cui non sei amministratore, puoi
  cambiare solo il suo ruolo in questa azienda. Nome, email, stato e password li modifica solo il
  super-amministratore; il pulsante **Reimposta password** non compare.
- **Password scelta dall'amministratore.** Deve rispettare le stesse regole della password personale
  (almeno 10 caratteri, una lettera, una cifra, senza il nome utente). L'utente dovrà comunque
  cambiarla al primo accesso.
- **Disattivazione e reimpostazione chiudono le sessioni.** L'utente viene scollegato subito da tutti
  i computer.
- **Il registro non si modifica.** Le voci del registro non si possono correggere né cancellare dalla
  pagina.

## Domande frequenti

**Ho chiuso la finestra della password provvisoria senza annotarla. Come la recupero?**
Non si può recuperare. Apri l'utente e premi **Reimposta password**: ne verrà generata una nuova.

**Un collega ha cambiato reparto. Devo creare un nuovo utente?**
No. Apri il suo utente, scegli il nuovo **Ruolo** e premi **Salva**.

**Un dipendente ha lasciato l'azienda. Lo disattivo o gli tolgo l'accesso?**
Se vuoi conservarlo nell'elenco, ad esempio perché potrebbe tornare, disattivalo. Se lavorava solo in
questa azienda e non serve più, **Togli accesso** lo elimina. In entrambi i casi il registro conserva
le sue operazioni.

**Perché non riesco a modificare nome ed email di un utente?**
Perché lavora anche in aziende di cui non sei amministratore, oppure è un super-amministratore. Puoi
cambiare solo il suo ruolo; per il resto rivolgiti al super-amministratore.

**Un utente è bloccato ma ricorda la password. Cosa faccio?**
Premi **Sblocca ora** nella sua finestra: può rientrare subito con la sua password. Non serve
reimpostarla.

**Nel registro cerco "rossi" e non trovo nulla. Perché?**
Il filtro **Nome utente** vuole il nome utente completo ed esatto, ad esempio `m.rossi`.

**Nel registro vedo operazioni con esito Rifiutata. Sono errori del programma?**
No: sono operazioni che il programma ha rifiutato, ad esempio perché mancava un dato o il
ruolo non le permetteva. Se si ripetono spesso per la stessa persona, verifica che abbia il ruolo
giusto.

**Perché non vedo le voci Utenti e Registro attività?**
Sono riservate al ruolo **Amministratore**.

## Collegamenti con altri capitoli

- [1. Accesso e primi passi](01-accesso-e-primi-passi.md): primo accesso, regole della password, blocco
- [12. Impostazioni azienda](12-impostazioni-azienda.md): scheda **Tutte le aziende** per il super-amministratore
- [README: ruoli e permessi](README.md#ruoli-e-permessi)

---
*Ultimo aggiornamento: 24 novembre 2026*
