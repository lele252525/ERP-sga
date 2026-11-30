# Manuale d'uso di SGA

Questo manuale è per chi usa il gestionale ogni giorno: ufficio commerciale, amministrazione,
magazzino e produzione. Spiega cosa fa ogni modulo, come si svolgono le operazioni più comuni e
quali controlli fa il programma per evitare errori.

Ogni capitolo è dedicato a un modulo e si può leggere da solo.

Per una visione d'insieme del gestionale (cosa fa, come si collegano i moduli, punti di forza e
limiti) vedi la [presentazione del prodotto](../presentazione-sga.html).

## Indice

| Capitolo | Modulo | Dove si trova nel menu |
|---|---|---|
| [1. Accesso e primi passi](01-accesso-e-primi-passi.md) | Accesso, cambio password, tema chiaro o scuro, scelta dell'azienda, Dashboard | Pagina di accesso · **Dashboard** |
| [2. Articoli](02-articoli.md) | Anagrafica degli articoli, categorie, unità di misura e conversioni | **Anagrafiche › Articoli**, **Anagrafiche › Categorie articoli**, **Anagrafiche › Unità di misura** |
| [3. Clienti e fornitori](03-clienti-e-fornitori.md) | Anagrafica di clienti e fornitori | **Anagrafiche › Clienti e fornitori** |
| [4. Processi](04-processi.md) | Lavorazioni interne ed esterne | **Produzione › Processi** |
| [5. Distinta base e produzione](05-distinta-base-e-produzione.md) | Distinte e loro versioni, cicli, costi, tempi, distinte configurabili e configuratore, ordini di produzione, piano fabbisogni | **Produzione › Distinta base**, **Produzione › Ordini di produzione**, **Produzione › Piano fabbisogni** |
| [6. Controllo magazzino](06-magazzino.md) | Depositi, movimenti e storni, giacenze al costo medio, impegni, inventario | **Magazzino › Controllo magazzino** |
| [7. Offerte e ordini clienti](07-offerte-e-ordini-clienti.md) | Preventivi, ordini, consegne da fare | **Vendite › Offerte**, **Vendite › Ordini clienti** |
| [8. DDT](08-ddt.md) | Documenti di trasporto | **Vendite › DDT** |
| [9. Fatturazione elettronica](09-fatturazione-elettronica.md) | Fatture, note di credito, invio allo SDI, incassi | **Vendite › Fatturazione elettronica** |
| [10. Prima nota e fatture d'acquisto](10-prima-nota-e-fatture-acquisto.md) | Movimenti di cassa e banca, fatture dei fornitori | **Amministrazione › Prima nota**, **Amministrazione › Fatture d'acquisto** |
| [11. Contabilità](11-contabilita.md) | Piano dei conti, registrazioni, bilancio, registri e liquidazione IVA | **Amministrazione › Contabilità** |
| [12. Impostazioni azienda](12-impostazioni-azienda.md) | Dati dell'azienda usati su documenti e fatture, logo, politica di costo, moduli attivi | **Sistema › Impostazioni azienda** |
| [13. Utenti e registro attività](13-utenti-e-registro-attivita.md) | Utenti, ruoli, sblocchi, tracciabilità | **Sistema › Utenti**, **Sistema › Registro attività** |

## Il percorso di una vendita

```
Offerta ──► Ordine cliente ──► DDT ──► Fattura differita ──► Invio allo SDI ──► Incasso
                     └──────────────────► Fattura immediata ──┘
```

- L'**offerta** accettata diventa un **ordine** senza riscrivere le righe.
- Il **DDT** accompagna la merce: quando lo emetti scarica il magazzino e segna come consegnata la parte dell'ordine spedita.
- La **fattura differita** raccoglie i DDT di un mese; in alternativa la **fattura immediata** fattura direttamente l'ordine.
- All'emissione la fattura genera da sola la registrazione contabile; l'incasso chiude il credito verso il cliente.

## Ruoli e permessi

Ogni utente ha un ruolo per ciascuna azienda in cui lavora. Il ruolo stabilisce cosa può fare in
ogni modulo: **Modifica** (inserire, modificare, emettere), **Consultazione** (solo vedere) oppure
**—** (il modulo non compare nel menu).

| Modulo | Amministratore | Amministrazione e contabilità | Commerciale | Produzione e magazzino | Sola lettura |
|---|---|---|---|---|---|
| Dashboard | Consultazione | Consultazione | Consultazione | Consultazione | Consultazione |
| Articoli | Modifica | Consultazione | Consultazione | Modifica | Consultazione |
| Clienti e fornitori | Modifica | Modifica | Modifica | Consultazione | Consultazione |
| Processi | Modifica | Consultazione | Consultazione | Modifica | Consultazione |
| Distinta base e produzione | Modifica | Consultazione | Consultazione | Modifica | Consultazione |
| Controllo magazzino | Modifica | Consultazione | Consultazione | Modifica | Consultazione |
| Offerte e ordini clienti | Modifica | Modifica | Modifica | Consultazione | Consultazione |
| Documenti di trasporto (DDT) | Modifica | Modifica | Modifica | Modifica | Consultazione |
| Fatturazione elettronica | Modifica | Modifica | Modifica | — | Consultazione |
| Contabilità e prima nota | Modifica | Modifica | — | — | Consultazione |
| Impostazioni azienda | Modifica | Consultazione | Consultazione | Consultazione | Consultazione |
| Utenti e registro attività | Modifica | — | — | — | — |

Il **super-amministratore** gestisce tutte le aziende e gli utenti di tutte le aziende; in ogni
azienda ha i permessi dell'Amministratore.

Se un'operazione non è consentita al tuo ruolo, il pulsante non compare; se il ruolo cambia mentre
lavori, il programma lo segnala con un messaggio e aggiorna il menu.

## Parole che ricorrono

| Termine | Significato |
|---|---|
| **Bozza** | Documento ancora modificabile, senza numero definitivo (tranne offerte e ordini, numerati subito). |
| **Emissione** | Il passaggio che rende definitivo un documento: gli assegna il numero e ne applica gli effetti (magazzino, contabilità). |
| **Riapertura** | Riporta in bozza un documento emesso, annullandone gli effetti ma mantenendo il numero. Non è sempre possibile. |
| **Residuo** | La parte di un ordine ancora da consegnare o fatturare. |
| **Evaso** | La parte di un ordine già consegnata (con DDT) o fatturata. |
| **Chiusura a saldo** | Si decide che il residuo di un ordine non verrà più consegnato: l'ordine risulta evaso. |
| **Giacenza** | Quantità presente in magazzino, calcolata da tutti i carichi e scarichi. |
| **Impegnato** | Quantità promessa ai clienti con ordini aperti e non ancora consegnata. |
| **Disponibile** | Giacenza meno impegnato: quanto si può ancora promettere. |
| **SDI** | Sistema di Interscambio dell'Agenzia delle Entrate, che recapita le fatture elettroniche. |

## Convenzioni di questo manuale

- Le scritte in **grassetto** sono quelle che vedi sullo schermo (voci di menu, pulsanti, campi).
- Il simbolo › indica un percorso nel menu: **Vendite › DDT** vuol dire "nel gruppo Vendite, la voce DDT".
- Ogni capitolo ha in apertura *a cosa serve* e *chi può usarlo*, poi le operazioni passo per passo, le regole del programma e le domande frequenti.

## Aggiornamento

Il manuale si aggiorna insieme al programma: ogni modulo nuovo ha il suo capitolo e ogni modifica a un
modulo esistente si riporta nel capitolo corrispondente. In fondo a ogni capitolo c'è la data
dell'ultimo aggiornamento.
