# 2. Articoli

> **Dove si trova:** **Anagrafiche › Articoli**, **Anagrafiche › Categorie articoli** e **Anagrafiche › Unità di misura** · **Chi può usarlo:** Modifica: Amministratore, Produzione e magazzino · Consultazione: Amministrazione e contabilità, Commerciale, Sola lettura

## A cosa serve

L'anagrafica articoli è l'elenco di tutto ciò che l'azienda compra, produce, vende o fattura:
materie prime, semilavorati, prodotti finiti, merci e servizi. Ogni articolo ha un codice, una
descrizione, l'unità di misura, i prezzi e l'IVA. Questi dati vengono ripresi in automatico da
distinte base, magazzino, offerte, ordini, DDT e fatture, quindi vanno tenuti in ordine qui.

## Concetti da conoscere

- **Tipo dell'articolo.** Indica il ruolo dell'articolo:
  - **Materia prima**: si compra e si usa per produrre.
  - **Semilavorato**: si produce in azienda e diventa componente di un altro articolo.
  - **Prodotto finito**: si produce e si vende.
  - **Merce**: si compra e si rivende così com'è.
  - **Servizio**: una prestazione (trasporto, manodopera, consulenza). Non ha giacenza.
  - **Fittizio**: un codice che non esiste fisicamente e serve a pianificare: una famiglia di
    prodotti, un prodotto medio, un modulo di opzioni. Non è mai gestito a magazzino.
- Solo i **prodotti finiti**, i **semilavorati** e i codici **fittizi** possono avere una distinta base.
- **Famiglia**: raggruppa codici con caratteristiche comuni (per esempio un ciclo produttivo simile).
- **Categoria**: classifica gli articoli in un albero. In cima ci sono le **macro categorie** (per
  esempio *Materie prime*, *Prodotti finiti*); sotto ogni macro categoria ci sono le **categorie**
  (per esempio *Legno*, *Ferramenta*) e, se servono, altre sottocategorie, fino a 5 livelli. Un
  articolo sta in una sola categoria, di qualsiasi livello, oppure in nessuna. Il percorso della
  categoria si legge dall'alto: *Materie prime › Legno › Tavole*. La categoria serve a ordinare e
  cercare gli articoli; la famiglia serve alla pianificazione (vedi il capitolo 5).
- **Lead time (giorni)**: quanto serve per comprare o produrre l'articolo. Il programma lo usa per il
  profilo temporale della distinta.
- **Lotto di riordino**: gli ordini suggeriti dal piano dei fabbisogni si arrotondano a multipli di
  questa quantità (0 = nessun arrotondamento).
- **Fornitore abituale**: il fornitore da cui si compra di solito; compare nel piano dei fabbisogni.
- **Gestito a magazzino**: se è spuntato, il programma tiene conto di carichi, scarichi e giacenza
  dell'articolo. I servizi non sono mai gestiti a magazzino.
- **Natura IVA**: è il motivo per cui su un articolo non si applica l'IVA (aliquota 0%). Va scelta
  dall'elenco **N1 ... N7** secondo le regole della fattura elettronica. Se non sai quale usare,
  chiedi all'amministrazione o al commercialista.

## Come fare...

### Come cercare un articolo

1. Apri **Anagrafiche › Articoli**.
2. Scrivi nel campo **Cerca** una parte del codice o della descrizione. L'elenco si aggiorna da solo
   mentre scrivi.
3. Se vuoi, scegli un tipo nel campo **Tipo** (per esempio **Materia prima**). Con **Tutti** vedi
   ogni tipo.
4. Se vuoi, scegli una categoria nel campo **Categoria**: vedi gli articoli di quella categoria e di
   tutte le sue sottocategorie. **Senza categoria** mostra gli articoli ancora da classificare; con
   **Tutte** vedi ogni articolo.
5. Fai clic su una riga per aprire la scheda dell'articolo.

L'elenco mostra **Codice**, **Descrizione**, **Tipo**, **UM**, **Costo**, **Prezzo vendita**, **IVA**
e **Scorta min.**. Gli articoli non più attivi hanno accanto alla descrizione l'etichetta
**disattivo**. Se l'articolo ha una categoria o una famiglia, le leggi sotto la descrizione (per
esempio *Materie prime › Collanti e vernici · famiglia VERNICI*).

### Come creare un articolo

1. Premi **+ Nuovo articolo**.
2. Compila **Codice \***. Usa un codice breve e parlante, per esempio `MP-LEGNO`. Il programma lo
   salva sempre in maiuscolo.
3. Scegli il **Tipo \***.
4. Scegli l'**Unità di misura** dall'elenco (per esempio KG — Chilogrammi). La prima voce, **PZ
   (predefinita)**, vale pezzi. L'elenco mostra le unità attive dell'azienda: il programma ne prepara
   15 (PZ, NR, CF, KG, G, T, M, CM, MM, MQ, MC, LT, ML, H, MIN) e se ne aggiungono altre in
   **Anagrafiche › Unità di misura** (vedi sotto). È l'**unità base** dell'articolo: giacenze e
   movimenti sono sempre in questa unità.
5. Compila **Descrizione \***. È il testo che compare in distinta e in fattura.
6. Indica il **Costo / prezzo d'acquisto** e il **Prezzo di vendita**.
7. Indica l'**Aliquota IVA %**. Se la lasci vuota vale **22%**.
8. Se l'aliquota è 0, scegli la **Natura IVA (se 0%)**. Con un'aliquota maggiore di zero il campo
   resta bloccato.
9. Lascia spuntato **Gestito a magazzino** se vuoi seguirne la giacenza, e indica la **Scorta
   minima**.
10. Se vuoi, scegli la **Categoria** (vedi *Come organizzare le categorie*). Con **— nessuna —**
    l'articolo resta senza categoria.
11. Se servono, compila i campi per la pianificazione:
    - **Famiglia**: scrivi il nome o scegline uno già usato dall'elenco che si apre (il programma lo
      salva in maiuscolo);
    - **Lead time (giorni)**: i giorni che servono per comprare o produrre l'articolo;
    - **Lotto di riordino**: la quantità a cui si arrotondano gli ordini suggeriti (vuoto = nessun
      arrotondamento);
    - **Fornitore abituale**: scegli il fornitore dall'elenco (ci sono i fornitori e i
      clienti-fornitori).

    Per un articolo **Fittizio** **Lotto di riordino** e **Fornitore abituale** sono bloccati e sotto
    leggi a cosa serve un codice fittizio.
12. Lascia spuntato **Attivo**.
13. Se serve, scrivi delle **Note**.
14. Se serve, aggiungi le **Conversioni dell'articolo** (vedi sotto).
15. Premi **Salva**.

### Come indicare le conversioni proprie di un articolo

Servono quando nelle distinte vuoi scrivere la quantità di un componente in un'unità che le
conversioni generali non coprono, per esempio le confezioni di viti: 1 CF = 100 PZ.

1. Apri l'articolo. In fondo alla finestra trovi **Conversioni dell'articolo** (non c'è per i
   servizi e i codici fittizi).
2. Premi **+ Aggiungi conversione**.
3. Ogni riga si legge *1 [unità] vale [quantità] [unità base]*: scegli l'**Unità** (per esempio
   **CF**), scrivi in **Vale (PZ)** la quantità nell'unità base (per esempio 100) e, se vuoi, una
   nota.
4. Premi **Salva**: le conversioni si salvano insieme all'articolo. Per toglierne una premi
   **Elimina conversione** sulla riga.

Le distinte già salvate tengono il fattore con cui le hai scritte: una conversione cambiata vale
quando le risalvi.

### Come gestire le unità di misura e le conversioni generali

Apri **Anagrafiche › Unità di misura**. A sinistra c'è l'elenco **Unità** con **Codice**,
**Descrizione**, **Grandezza** e **Decimali**; a destra le **Conversioni generali**.

Per aggiungere un'unità:

1. Premi **+ Nuova unità**.
2. Compila **Codice *** (da 1 a 10 caratteri: lettere, numeri, punto, trattino, barra; per esempio
   **RT**) e **Descrizione *** (per esempio *Rotoli*).
3. Scegli la **Grandezza** (Pezzi, Massa, Lunghezza, Superficie, Volume, Tempo, Altro) e i
   **Decimali** ammessi nelle quantità (da 0 a 4).
4. Premi **Salva**.

Facendo clic su un'unità la modifichi: il **Codice** non si cambia più. Togli la spunta da
**Attiva** per non proporla più negli articoli nuovi. **Elimina** funziona solo con un'unità mai
usata.

Per le conversioni generali:

1. Premi **+ Aggiungi conversione**: compare una riga *1 [Da] vale [quantità] [A]*.
2. Scegli l'unità **Da** (per esempio **KG**), scrivi la quantità (1000) e scegli l'unità **A**
   (**G**). Le due unità devono misurare la stessa grandezza: l'elenco propone solo quelle.
3. Premi **Salva conversioni**: si salvano tutte insieme (il pulsante si attiva dopo una modifica).

Una conversione vale anche al contrario: con 1 KG = 1000 G il programma sa anche che 1 G = 0,001 KG.
Tra grandezze diverse (per esempio confezioni e pezzi) la conversione si indica nel singolo
articolo.

### Come modificare un articolo

1. Cerca l'articolo e fai clic sulla sua riga.
2. Cambia i campi che ti servono.
3. Premi **Salva**. Per uscire senza salvare premi **Annulla**.

Se il tuo ruolo è di sola consultazione, i campi sono bloccati e trovi solo il pulsante **Chiudi**.

### Come vedere in quali distinte è usato un articolo

1. Nell'elenco, sulla riga dell'articolo, premi **dove usato**. Si apre la finestra **Dove è usato**
   con tre schede.
2. **Primo livello**: le distinte (tutte le versioni) in cui l'articolo è un componente diretto, con
   **Articolo padre**, **Versione** con lo stato (**bozza**, **attiva**, **obsoleta**) e **Quantità per
   1 unità**. Il codice del padre è un collegamento che apre la distinta. Se l'articolo non compare in
   nessuna distinta leggi *"L'articolo non è componente di nessuna distinta base"*.
3. **Tutti i livelli (implosione)**: i semilavorati e i prodotti delle distinte attive che contengono
   l'articolo a qualunque livello, con **Livello** e **Quantità per 1 unità** (sommando tutti i
   percorsi, scarto compreso). L'etichetta **diretto** indica un componente diretto, la scritta
   *tramite semilavorati* che ci arriva attraverso altri codici, l'etichetta **con opzione** che è
   contenuto solo con una certa variante o accessorio. Esempio: nei dati dimostrativi MP-VITE è
   contenuta in PF-TAVOLO per 16,8 PZ (16 viti più lo scarto del 5%).
4. **Prima di eliminare**: dice se l'articolo è ancora componente di qualche distinta (in quel caso
   va prima tolto da lì) e mostra i **Componenti usati solo da** lui, con **Livello**, **Quantità per
   1 unità** e **Giacenza**, in rosso se diversa da zero. Sono i codici da eliminare o disattivare
   insieme a lui per non lasciare rimanenze inutili a magazzino.

È utile prima di cambiare il costo di un componente o di smettere di usarlo.

### Come disattivare un articolo

1. Apri la scheda dell'articolo.
2. Togli la spunta da **Attivo**.
3. Premi **Salva**.

Un articolo disattivato resta nell'elenco con l'etichetta **disattivo** e nei documenti già fatti,
ma non compare più negli elenchi di scelta di distinte base, movimenti di magazzino, offerte,
ordini, DDT e fatture. Per riusarlo rimetti la spunta su **Attivo**.

### Come eliminare un articolo

1. Apri la scheda dell'articolo.
2. Premi **Elimina** e conferma.

L'eliminazione riesce solo se l'articolo non è mai stato usato. Se compare in una distinta, in un
movimento di magazzino o in un documento, il programma lo impedisce: in quel caso disattivalo. Prima
di eliminare o disattivare un prodotto guarda la scheda **Prima di eliminare** del **dove usato**:
elenca i componenti che servono solo a lui.

### Come organizzare le categorie

Le categorie si gestiscono una volta per tutta l'azienda in **Anagrafiche › Categorie articoli**;
poi si scelgono sugli articoli. La pagina mostra l'albero con le colonne **Categoria** (descrizione
e codice), **Livello** (*macro categoria*, *livello 2* e così via), **Articoli** (assegnati proprio a
quella categoria), **Nel ramo** (anche quelli delle sottocategorie) e **Ordine**. Il numero in **Nel
ramo** è un collegamento: apre l'elenco degli articoli già filtrato su quella categoria.

Per costruire l'albero:

1. Premi **+ Nuova macro categoria**. Compila **Codice \*** (fino a 30 caratteri, salvato in
   maiuscolo, per esempio `MP`) e **Descrizione \*** (per esempio *Materie prime*). Lascia la
   **Categoria superiore** su **— nessuna (macro categoria) —** e premi **Salva**.
2. Sulla riga della macro categoria premi **+ Sottocategoria**: la finestra **Nuova sottocategoria**
   ha già la **Categoria superiore** giusta. Compila codice e descrizione (per esempio `LEGNO`,
   *Legno*) e premi **Salva**. Allo stesso modo crei sottocategorie dentro le categorie, fino al 5°
   livello: lì il pulsante non compare più.
3. Il campo **Ordine** decide in che ordine compaiono le categorie dello stesso livello, dal numero
   più basso; a parità vale il codice. Il programma propone il numero dopo l'ultima categoria, a passi
   di 10, così puoi inserirne una in mezzo.
4. Nella scheda dell'articolo scegli la **Categoria**: l'elenco mostra ogni categoria rientrata sotto
   la sua categoria superiore e, passando con il mouse sul campo, leggi il percorso completo.

Per consultare l'albero, la freccia accanto a una categoria la chiude o la apre; **Apri tutte** e
**Chiudi tutte** agiscono su tutto l'albero. **Cerca** trova le categorie per codice o descrizione e le
mostra dentro il loro ramo. **Nascondi le disattivate** toglie dall'albero le categorie disattivate.

Per modificare una categoria fai clic sulla sua riga. In alto leggi il percorso completo, in fondo
quanti articoli e quante sottocategorie contiene.

- Per **spostarla** cambia la **Categoria superiore**: compare un avviso e, dopo **Salva**, la
  categoria si sposta con tutte le sue sottocategorie; gli articoli restano assegnati. L'elenco non
  propone la categoria stessa, le sue sottocategorie, le categorie disattivate né quelle sotto cui il
  ramo supererebbe i 5 livelli.
- Per **disattivarla** togli la spunta da **Attiva** e premi **Salva**: la riga mostra l'etichetta
  **disattivata** e le sue sottocategorie **ramo disattivato**. Non si assegna più agli articoli e non
  riceve sottocategorie; gli articoli che ce l'hanno la tengono. Per riusarla rimetti la spunta.
- Per **eliminarla** premi **Elimina** e conferma. Riesce solo con una categoria senza sottocategorie e
  senza articoli; altrimenti il programma lo spiega: spostali prima, oppure disattiva la categoria.

Per **cercare** gli articoli di un ramo, nell'elenco articoli scegli una categoria nel campo
**Categoria**: vedi anche quelli delle sue sottocategorie. Scegliendo una macro categoria vedi tutti
gli articoli che le appartengono. **Senza categoria** mostra gli articoli ancora da classificare.

## Regole e controlli del programma

| Controllo | Messaggio che appare |
|---|---|
| Il codice deve essere unico. | *Esiste già un articolo con codice ...* |
| Il codice di una categoria deve essere unico. | *Esiste già una categoria con codice ...* |
| Una categoria non può stare sotto se stessa né sotto una sua sottocategoria. | *La categoria ... non può stare sotto ..., che è una sua sottocategoria* |
| L'albero ha al massimo 5 livelli, anche quando si sposta un ramo. | *Sotto ... la categoria ... supererebbe i 5 livelli dell'albero* |
| Sotto una categoria disattivata non si creano sottocategorie. | *La categoria ... è disattivata: riattivala prima di metterci sottocategorie* |
| Una categoria disattivata (o che sta sotto una disattivata) non si assegna agli articoli. | *La categoria ... è disattivata: scegline un'altra o riattivala* |
| Si elimina solo una categoria senza sottocategorie e senza articoli. | *La categoria ... ha 2 sottocategorie: spostale o eliminale prima, oppure disattiva la categoria* · *La categoria ... è assegnata a 3 articoli: spostali in un'altra categoria oppure disattiva la categoria* |
| Con aliquota IVA 0% serve la natura. | *Per gli articoli con aliquota IVA 0% è obbligatoria la natura (N1..N7)* |
| Un servizio non ha giacenza. | *I servizi non possono essere gestiti a magazzino* |
| Un articolo con giacenza diversa da zero resta gestito a magazzino (anche se diventa fittizio). | *... non può diventare non gestito a magazzino: ha una giacenza diversa da zero* |
| Il fornitore abituale deve essere un fornitore. | *... è un cliente, non un fornitore* |
| Non si elimina un articolo già usato. | *Il dato è usato da altri documenti o movimenti (es. fatture, DDT, distinte, movimenti di magazzino): non si può eliminare. Se non serve più, disattivalo.* |

Altri comportamenti da conoscere:

- Quando scegli il tipo **Servizio** o **Fittizio**, la spunta **Gestito a magazzino** si toglie da
  sola e non si può rimettere.
- Un articolo non gestito a magazzino ma con una distinta attiva è un **fantasma**: in produzione si
  prelevano i suoi componenti (vedi il capitolo 5).
- Se togli **Gestito a magazzino**, il campo **Scorta minima** si blocca e nell'elenco la colonna
  **Scorta min.** mostra un trattino.
- Se porti l'aliquota sopra zero, la natura IVA scelta in precedenza viene cancellata.
- Quando scegli un articolo su una riga di offerta, ordine o fattura, il programma copia
  descrizione, unità di misura, prezzo di vendita, aliquota e natura IVA. Puoi poi cambiarli sulla
  riga del documento.
- La **Scorta minima** serve a segnalare gli articoli sotto scorta nel controllo magazzino e nella
  Dashboard.
- Il **Costo / prezzo d'acquisto** lo scrivi tu e il programma non lo cambia da solo: né i carichi
  d'acquisto né la produzione lo modificano. Il costo dei movimenti è il **costo medio** di magazzino
  (vedi il capitolo 6).
- L'**unità base** non si cambia più quando l'articolo ha movimenti di magazzino o è componente di
  una distinta: le quantità già registrate cambierebbero significato. Il messaggio è *L'unità base di
  ... non si può più cambiare da ... a ...: ha già movimenti di magazzino*.
- **Unità e conversioni.** Le conversioni generali (1 KG = 1.000 G, 1 M = 100 CM, 1 H = 60 MIN, ...)
  valgono per tutti gli articoli; quelle dell'articolo (per esempio 1 CF = 100 PZ per una scatola di
  viti) valgono solo per lui. Servono a scrivere le quantità delle distinte in un'unità diversa da
  quella base. Un'unità usata non si elimina, si può solo disattivare.

## Domande frequenti

**Ho scritto il codice in minuscolo: è un problema?**
No. Il programma lo salva in maiuscolo. Ricorda che `mp-legno` e `MP-LEGNO` sono lo stesso codice,
quindi il secondo verrà rifiutato come doppione.

**Che differenza c'è tra Merce e Prodotto finito?**
La merce si compra e si rivende senza lavorarla. Il prodotto finito si fabbrica in azienda e può
avere una distinta base.

**Perché non riesco a spuntare Gestito a magazzino?**
Perché l'articolo è di tipo **Servizio**. Se è un bene fisico, cambia il tipo.

**Cosa scrivo in Costo / prezzo d'acquisto per un prodotto finito?**
Puoi lasciarlo a zero: il costo del prodotto finito viene dalla sua distinta base, e quando registri
la produzione il costo di produzione entra nel costo medio di magazzino del prodotto.

**Ho cambiato il prezzo di vendita: cambiano le fatture già fatte?**
No. Il nuovo prezzo vale solo per le righe che inserisci da adesso in poi.

**Non trovo un articolo nell'elenco di scelta di una fattura.**
Controlla che sia **Attivo**. Gli articoli disattivati non compaiono negli elenchi di scelta.

**Che differenza c'è tra categoria e famiglia?**
La categoria classifica l'articolo in un albero (macro categoria, categoria, sottocategoria) e serve a
cercarlo e a leggere i costi per gruppo. La famiglia è un'etichetta per la pianificazione, usata nel
piano dei fabbisogni e nelle distinte di pianificazione. Un articolo può avere entrambe.

**Ho disattivato una categoria: cosa succede agli articoli che ci sono dentro?**
Restano nella categoria e si possono modificare normalmente. La categoria però non si può più
scegliere per altri articoli finché non la riattivi, e lo stesso vale per le sue sottocategorie.

**Non riesco a eliminare un articolo.**
È già stato usato in una distinta, in un movimento o in un documento. Toglilo dalla distinta se
serve, oppure disattivalo: resta nello storico ma non dà più fastidio.

## Collegamenti con altri capitoli

- [5. Distinta base e produzione](05-distinta-base-e-produzione.md): componenti, costi e produzione.
- [6. Controllo magazzino](06-magazzino.md): giacenze, sottoscorta e movimenti.
- [7. Offerte e ordini clienti](07-offerte-e-ordini-clienti.md) e [9. Fatturazione elettronica](09-fatturazione-elettronica.md): uso degli articoli sulle righe dei documenti.

---
*Ultimo aggiornamento: 27 novembre 2026*
