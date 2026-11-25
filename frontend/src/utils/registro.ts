/**
 * Testi leggibili per il registro attività: il backend registra metodo HTTP, percorso dell'API e codice di risposta,
 * qui diventano "Modifica · Offerte" e "Riuscita / Rifiutata / Errore".
 */

/** Area del gestionale: prima parte del percorso dopo /api, con le stesse parole del menu. */
const AREE: Record<string, string> = {
  articoli: 'Articoli',
  'unita-misura': 'Unità di misura',
  soggetti: 'Clienti e fornitori',
  processi: 'Processi',
  'distinte-base': 'Distinta base',
  produzione: 'Ordini di produzione',
  magazzino: 'Controllo magazzino',
  offerte: 'Offerte',
  'ordini-clienti': 'Ordini clienti',
  ddt: 'DDT',
  fatture: 'Fatturazione elettronica',
  'prima-nota': 'Prima nota',
  contabilita: 'Contabilità',
  azienda: 'Impostazioni azienda',
  utenti: 'Utenti',
  auth: 'Accesso',
  admin: 'Amministrazione',
  dashboard: 'Dashboard',
}

/** Elenchi interni a un'area (es. /contabilita/conti). */
const SEZIONI: Record<string, string> = {
  conti: 'Piano dei conti',
  registrazioni: 'Registrazioni',
  depositi: 'Depositi',
  movimenti: 'Movimenti',
  conversioni: 'Conversioni',
  moduli: 'Moduli attivi',
  'fatture-acquisto': "Fatture d'acquisto",
  tenants: 'Aziende',
  utenti: 'Utenti',
}

/** Azioni con un proprio percorso (es. POST /ordini-clienti/5/chiudi). */
const AZIONI: Record<string, string> = {
  stato: 'Cambio stato',
  ordine: 'Generazione ordine',
  chiudi: 'Chiusura a saldo',
  annulla: 'Annullamento',
  riattiva: 'Riattivazione',
  emetti: 'Emissione',
  riapri: 'Riapertura',
  invia: 'Invio allo SDI',
  'esito-sdi': 'Esito SDI',
  incassi: 'Incasso',
  pagamenti: 'Pagamento',
  'da-ordini': 'Creazione da ordini',
  'da-ddt': 'Creazione da DDT',
  attiva: 'Attivazione versione',
  rilascia: 'Attivazione versione',
  obsoleta: "Tolta dall'uso",
  'nuova-versione': 'Nuova versione',
  conferma: 'Conferma',
  storno: 'Storno',
  produzione: 'Registrazione produzione',
  inventario: 'Inventario',
  sblocca: 'Sblocco',
  'reset-password': 'Reimpostazione password',
  'cambio-password': 'Cambio password',
  login: 'Accesso',
  logout: 'Uscita',
}

const VERBI: Record<string, string> = { POST: 'Creazione', PUT: 'Modifica', PATCH: 'Modifica', DELETE: 'Eliminazione' }

/** "PUT /api/offerte/12" -> "Modifica · Offerte"; "POST /api/contabilita/conti" -> "Creazione · Contabilità – Piano dei conti". */
export function descriviOperazione(metodo?: string | null, percorso?: string | null): string {
  if (!percorso) return metodo ?? ''
  const parti = percorso.split('?')[0].split('/').filter((p) => p && p !== 'api')
  if (parti.length === 0) return `${metodo ?? ''} ${percorso}`.trim()
  const [radice, ...resto] = parti
  const area = AREE[radice] ?? radice
  const nomi = resto.filter((p) => !/^\d+$/.test(p))
  const ultimo = nomi[nomi.length - 1]
  const sezione = nomi.find((p) => SEZIONI[p] && p !== radice)
  const operazione = (ultimo && AZIONI[ultimo]) ?? VERBI[metodo ?? ''] ?? metodo ?? ''
  // Accesso, uscita e cambio password non hanno un'area: basta il nome dell'azione
  if (radice === 'auth') return operazione
  return `${operazione} · ${area}${sezione ? ` – ${SEZIONI[sezione]}` : ''}`
}

const MOTIVI: Record<number, string> = {
  400: 'dati non validi',
  401: 'credenziali o sessione non valide',
  403: 'permesso negato',
  404: 'non trovato',
  409: 'in conflitto con altri dati',
  422: 'operazione non consentita',
  423: 'utente bloccato',
  429: 'troppi tentativi',
}

/** Esito dal codice di risposta: 2xx Riuscita, 4xx Rifiutata (con il motivo), 5xx Errore. */
export function descriviEsito(esito?: number | string | null): { testo: string; colore: string; motivo?: string } | null {
  const codice = Number(esito)
  if (esito == null || esito === '' || Number.isNaN(codice)) return null
  if (codice < 400) return { testo: 'Riuscita', colore: 'green' }
  if (codice < 500) return { testo: 'Rifiutata', colore: 'orange', motivo: MOTIVI[codice] }
  return { testo: 'Errore', colore: 'red' }
}
