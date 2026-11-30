# SGA – Frontend

Interfaccia web del gestionale SGA: **React 19 + TypeScript + Vite**, React Router.
Non usa librerie UI né CSS framework: c'è un solo foglio di stile, `src/index.css`.

## Avvio

```bash
npm install
npm run dev        # http://localhost:5173, /api viene girato al backend su :8080
npm run build      # produzione (.env.production)
npm run build:test # ambiente di test (.env.test)
npm run lint       # oxlint
```

Il backend (Spring Boot) deve girare su `localhost:8080`: la configurazione è in `.env.development`.

## Struttura

| Percorso | Contenuto |
|---|---|
| `src/api/client.ts` | Client HTTP. Aggiunge l'header `X-Tenant-ID` e trasforma gli errori ProblemDetail in `ApiError` |
| `src/api/types.ts` | Tipi TypeScript, specchio dei DTO del backend: vanno aggiornati quando cambia un DTO |
| `src/context/TenantContext.tsx` | Azienda (tenant) selezionata in alto a destra. Cambiandola le pagine si ricaricano |
| `src/components/` | `Layout` (menu e barra) e i componenti base in `ui.tsx` (Modal, Tabs, Field, Alert, Badge…) |
| `src/pages/` | Una pagina per modulo: articoli, categorie articoli (albero), unità di misura, clienti/fornitori, distinta base (con configuratore, riepilogo, livelli e distinte uguali), ordini di produzione, piano fabbisogni, processi, magazzino, offerte, ordini clienti, DDT, fatture, prima nota, contabilità, impostazioni, utenti e registro attività, più login e cambio password |
| `src/components/Vendite.tsx` | Parti comuni dei documenti di vendita: editor delle righe, totali, stati |
| `src/components/Categorie.tsx` | Filtro per categoria degli elenchi (con tutto il ramo e "Senza categoria") e scelta della categoria nella scheda articolo |
| `src/utils/moduli.ts` | Menu e modulo di permesso di ogni pagina (un solo punto per menu e pagine protette) |
| `src/utils/` | Formattazione (`format.ts`), hook comuni (`useApi.ts`), etichette dei campi (`campi.ts`), unità ammesse per articolo (`unita.ts`), scelte del configuratore (`configurazione.ts`), albero e filtri delle categorie (`categorie.ts`), tema (`tema.ts`) |
| `src/pages/Configuratore.tsx` | Questionario del configuratore (varianti, accessori, parametri), usato dalla distinta e dal nuovo ordine di produzione |

## Convenzioni

- **Caricare dati**: `useApi(() => api.get(...), [dipendenze])` restituisce `data`, `error`, `loading` e `reload`.
- **Salvare**: `useInvio()` impedisce il doppio invio e raccoglie l'errore. Usa `occupato` per disabilitare il pulsante.
- **Filtri digitati** (ricerche, anno, quantità): passali da `useDebounce(valore)` prima di usarli nella chiamata.
- **Errori sui campi**: se il backend risponde con la mappa `errori` (chiavi = nomi dei campi del DTO), `useInvio`
  evidenzia da solo i `<Field>` corrispondenti e scrive il motivo sotto il campo; il messaggio in alto usa le
  etichette, non i nomi interni. Il campo si riconosce dall'etichetta; se non coincide passa `campo="nomeDto"`.
  Le etichette dei nomi interni sono in `utils/campi.ts`: aggiungi lì i campi nuovi.
- **File e stampe**: le API vogliono il token, quindi niente link diretti. `<PulsanteStampa percorso="/offerte/1/pdf">`
  apre il PDF in una nuova scheda (`api.apriPdf`); `api.download` salva un file; `api.leggiFile` e `api.inviaFile`
  leggono e inviano file binari (es. il logo in Impostazioni).
- **Conferme** (`confirm(...)`): chiedile prima di avviare l'azione, non dentro.
- **Campi numerici**: usa sempre `<CampoNumero>` di `ui.tsx`, mai `<input type="number">`. Entrando nel campo seleziona il
  valore, così si scrive sopra lo 0; si può svuotare mentre si digita, e all'uscita un campo vuoto vale 0 (`null` con
  `facoltativo`). Inoltre la rotellina del mouse non cambia il valore per errore.
- **Icone**: usa `<Icona nome="...">` di `ui.tsx`, mai emoji o simboli Unicode.
- **Colori e tema scuro**: nei componenti e in `index.css` usa solo le variabili (`var(--c-...)`, `var(--b-...)`), mai colori
  scritti a mano: i valori del tema scuro sono nel blocco `:root[data-tema='scuro']` di `index.css`. Un colore nuovo va
  definito in tutti e due i blocchi. Il tema (Chiaro / Scuro / Come il sistema) si sceglie nel menu dell'utente,
  resta nel browser (`localStorage`, chiave `sga-tema`) e si applica con `data-tema` su `<html>` (`utils/tema.ts`; lo
  script in `index.html` lo applica prima del primo disegno). Menu laterale, Dashboard e accesso sono scuri in entrambi.
- **Niente dati precompilati**: i moduli nuovi partono vuoti, con un segnaposto (`placeholder`) che mostra un esempio
  o il valore applicato se il campo resta vuoto (UM vuota = PZ, aliquota vuota = 22%, nazione vuota = IT, importo
  di incasso o pagamento vuoto = intero residuo). Un campo numerico a 0 si mostra vuoto, con segnaposto "0".
- **Select**: si usano le normali `<select>`. Lo stile della lista aperta è in `index.css` (`appearance: base-select`):
  nei browser recenti la tendina ha lo stile del gestionale, negli altri resta quella di sistema con la nostra freccia.
- **Numeri e date**: usa sempre `euro()`, `num()`, `data()` e `durata()` di `format.ts`. Gli importi hanno sempre il separatore delle migliaia (`9.230,00 €`).
- **Calcoli**: i totali li calcola il backend. I calcoli lato client servono solo come anteprima, per esempio in una fattura in bozza.

## Documenti con stato

Distinte (bozza / attiva / obsoleta) e ordini di produzione (bozza / confermato / stornato): si modifica solo la bozza.
Sulle altre versioni i campi stanno in un `fieldset` disabilitato e i pulsanti di modifica non si mostrano. I movimenti
di magazzino non si cancellano: si stornano (`POST /magazzino/movimenti/{id}/storno`).

## Logo – "Sole a righe"

Il marchio è un sole a righe sull'orizzonte, con arco, stella e riflessi, accompagnato dalla scritta
**SGA – Sistema Gestione Aziendale**. Il file grafico originale è `public/A · Sole a righe.png`,
con la versione chiara e quella scura affiancate.

Nel frontend il logo è ridisegnato in SVG, quindi resta nitido a qualsiasi dimensione:

- `src/components/Logo.tsx`:
  - `<Logo variante="scuro" | "chiaro" />` è il logo completo, usato nella barra laterale;
  - `<MarchioSole />` è il solo sole.

  `scuro` va sui fondi scuri (sole che parte dal porpora, arco e stella oro, orizzonte bianco);
  `chiaro` va sui fondi chiari (sole che parte dal viola, stella viola, orizzonte nero).
- `public/favicon.svg` è l'icona della scheda del browser: il sole su un quadrato `#140a10`.
- Su schermi stretti il logo diventa orizzontale (marchio piccolo accanto a "SGA").

## Colori – palette "tramonto"

I colori vengono da un'immagine di tramonto: il cielo va dal viola in alto all'oro e al rosso
dell'orizzonte, sopra la silhouette scura delle colline. Sono definiti come variabili in cima a
`src/index.css`, quindi si cambiano in un punto solo.

| Variabile | Colore | Dove si usa |
|---|---|---|
| `--tr-viola` | `#6a1bd9` | Colore primario: pulsanti, link, voce di menu attiva, badge viola |
| `--tr-porpora` | `#9327e3` | Bordo dei campi attivi, hover delle schede |
| `--tr-magenta` | `#c443d9` | Sfumatura dei pulsanti primari, badge magenta, secondo KPI |
| `--tr-rosa` | `#ef6fb8` | Logo, titoli dei gruppi nel menu, badge rosa |
| `--tr-corallo` | `#ff7f5c` | Linea del tramonto, fascia della dashboard |
| `--tr-arancio` | `#ff8a1f` | Avvisi, badge arancio, terzo KPI, etichetta SVILUPPO |
| `--tr-oro` | `#ffbf1f` | Il sole: quarto KPI, badge oro, luce in fondo al menu |
| `--tr-rosso` | `#e2321b` | Orizzonte: errori, scarti, valori negativi |
| `--tr-notte` | `#140a10` | Silhouette: fondo del menu laterale, box dell'XML |

Le sfumature pronte sono `--g-tramonto` (tutto il cielo: linea sotto la barra in alto e sopra le
finestre) e `--g-primario` (dal viola al magenta, per i pulsanti principali). La Dashboard ha in
testa una barra sobria (`.barra-dashboard`): fondo scuro del marchio, titolo, azienda e data, con una
linea sottile nei colori del logo. Le altre pagine hanno titolo e sottotitolo su fondo chiaro.

**Badge** (`<Badge color="...">`): `viola` (oppure `blue`), `magenta`, `pink`, `orange`, `yellow`, `red`, `green`.

- **Tipi di articolo**: materia prima arancio, semilavorato magenta, prodotto finito viola, merce rosa, servizio oro.
- **Stati della fattura**: emessa viola, inviata magenta, mancata consegna arancio, scartata rosso, consegnata verde.

**Eccezione voluta**: il verde (`--c-success`, `#12805c`) non viene dal tramonto. Resta solo come
colore semantico di "positivo" (consegnata, incassata, bilancio quadrato, versione attiva), così si
distingue subito dagli errori in rosso.
