// Client HTTP verso il backend: aggiunge token (Authorization: Bearer) e azienda (X-Tenant-ID),
// normalizza gli errori ProblemDetail e avvisa l'app quando la sessione finisce o serve il cambio password.

const BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '/api'
const TENANT_HEADER = 'X-Tenant-ID'
const TENANT_STORAGE_KEY = 'sga.tenant'
const TOKEN_STORAGE_KEY = 'sga.token'

// ---------------------------------------------------------------- memoria locale

function leggi(chiave: string): string | null {
  try {
    return localStorage.getItem(chiave)
  } catch {
    return null
  }
}

function scrivi(chiave: string, valore: string | null) {
  try {
    if (valore) localStorage.setItem(chiave, valore)
    else localStorage.removeItem(chiave)
  } catch {
    /* storage non disponibile: si mantiene solo in memoria */
  }
}

let tenantCorrente: string | null = leggi(TENANT_STORAGE_KEY) || import.meta.env.VITE_DEFAULT_TENANT || null
let tokenCorrente: string | null = leggi(TOKEN_STORAGE_KEY)

export function getTenant(): string | null {
  return tenantCorrente
}

export function setTenant(tenant: string | null) {
  tenantCorrente = tenant
  scrivi(TENANT_STORAGE_KEY, tenant)
}

export function getToken(): string | null {
  return tokenCorrente
}

export function setToken(token: string | null) {
  tokenCorrente = token
  scrivi(TOKEN_STORAGE_KEY, token)
}

// ---------------------------------------------------------------- eventi di sessione

/** Motivi per cui l'app deve reagire a una risposta del backend. */
export type EventoSessione =
  | { tipo: 'sessione-terminata'; codice: string; messaggio: string }
  | { tipo: 'cambio-password' }
  /** 403 PERMESSO_NEGATO o MODULO_NON_ATTIVO: ruolo o moduli possono essere cambiati nel frattempo, il profilo va riletto */
  | { tipo: 'permesso-negato' }

const ascoltatori = new Set<(e: EventoSessione) => void>()

/** Registra un ascoltatore degli eventi di sessione; restituisce la funzione per rimuoverlo. */
export function ascoltaSessione(fn: (e: EventoSessione) => void) {
  ascoltatori.add(fn)
  return () => {
    ascoltatori.delete(fn)
  }
}

function notifica(e: EventoSessione) {
  ascoltatori.forEach((fn) => fn(e))
}

// ---------------------------------------------------------------- errori

/** Errore restituito dal backend in formato RFC 9457 (ProblemDetail), con il codice stabile. */
export class ApiError extends Error {
  readonly status: number
  /** Codice stabile del backend (es. PERMESSO_NEGATO, SESSIONE_SCADUTA); assente per errori di rete. */
  readonly codice?: string
  readonly errori?: Record<string, string>

  constructor(status: number, message: string, errori?: Record<string, string>, codice?: string) {
    super(message)
    this.status = status
    this.errori = errori
    this.codice = codice
  }
}

/** Legge il ProblemDetail di una risposta di errore (se c'è) e lo trasforma in ApiError. */
async function erroreDaRisposta(response: Response): Promise<ApiError> {
  let message = `Errore ${response.status}`
  let errori: Record<string, string> | undefined
  let codice: string | undefined
  try {
    const problem = await response.json()
    // ProblemDetail (detail/title) oppure il corpo d'errore predefinito di Spring Boot (message/error)
    message = problem.detail || problem.title || problem.message || problem.error || message
    errori = problem.errori
    codice = problem.codice
  } catch {
    /* risposta non JSON */
  }
  return new ApiError(response.status, message, errori, codice)
}

const CODICI_FINE_SESSIONE = new Set(['NON_AUTENTICATO', 'SESSIONE_SCADUTA'])

/**
 * Reazioni comuni agli errori: fine sessione -> login, cambio password obbligatorio -> relativa schermata,
 * permesso negato -> rilettura del profilo (menu e pulsanti seguono il ruolo attuale).
 */
function gestisciErrore(path: string, errore: ApiError) {
  if (path.startsWith('/auth/login')) return // le credenziali sbagliate le mostra il modulo di login
  if (errore.status === 401 && (!errore.codice || CODICI_FINE_SESSIONE.has(errore.codice))) {
    setToken(null)
    notifica({ tipo: 'sessione-terminata', codice: errore.codice ?? 'NON_AUTENTICATO', messaggio: errore.message })
  } else if (errore.status === 403 && errore.codice === 'CAMBIO_PASSWORD_RICHIESTO') {
    notifica({ tipo: 'cambio-password' })
  } else if (errore.status === 403 && (errore.codice === 'PERMESSO_NEGATO' || errore.codice === 'MODULO_NON_ATTIVO') && !path.startsWith('/auth/')) {
    notifica({ tipo: 'permesso-negato' })
  }
}

// ---------------------------------------------------------------- richieste

type Params = Record<string, string | number | boolean | null | undefined>

function buildUrl(path: string, params?: Params) {
  const query = new URLSearchParams()
  Object.entries(params ?? {}).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') query.set(k, String(v))
  })
  const qs = query.toString()
  return `${BASE_URL}${path}${qs ? `?${qs}` : ''}`
}

function intestazioni(path: string, extra: Record<string, string> = {}) {
  const headers: Record<string, string> = { ...extra }
  if (tokenCorrente) headers.Authorization = `Bearer ${tokenCorrente}`
  // L'azienda serve alle API dei moduli; non a quelle di accesso e di amministrazione generale
  if (tenantCorrente && !path.startsWith('/admin/') && !path.startsWith('/auth/')) headers[TENANT_HEADER] = tenantCorrente
  return headers
}

async function esegui(path: string, init: RequestInit): Promise<Response> {
  let response: Response
  try {
    response = await fetch(path, init)
  } catch {
    throw new ApiError(0, 'Impossibile contattare il server. Verifica che il backend sia avviato.')
  }
  return response
}

async function request<T>(method: string, path: string, body?: unknown, params?: Params): Promise<T> {
  const headers = intestazioni(path, { Accept: 'application/json', ...(body !== undefined ? { 'Content-Type': 'application/json' } : {}) })
  const response = await esegui(buildUrl(path, params), {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  if (!response.ok) {
    const errore = await erroreDaRisposta(response)
    gestisciErrore(path, errore)
    throw errore
  }
  if (response.status === 204) return undefined as T
  const contentType = response.headers.get('content-type') ?? ''
  return (contentType.includes('json') ? response.json() : response.text()) as Promise<T>
}

export const api = {
  get: <T>(path: string, params?: Params) => request<T>('GET', path, undefined, params),
  post: <T>(path: string, body?: unknown, params?: Params) => request<T>('POST', path, body ?? {}, params),
  put: <T>(path: string, body: unknown) => request<T>('PUT', path, body),
  del: (path: string) => request<void>('DELETE', path),

  /** Scarica un file (es. XML della fattura) con token e azienda. */
  async download(path: string, nomeFile: string) {
    const response = await esegui(buildUrl(path), { headers: intestazioni(path) })
    if (!response.ok) {
      const errore = await erroreDaRisposta(response)
      gestisciErrore(path, errore)
      throw errore
    }
    const blob = await response.blob()
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = nomeFile
    document.body.appendChild(a)
    a.click()
    a.remove()
    // Revoca differita: alcuni browser avviano il download in modo asincrono
    setTimeout(() => URL.revokeObjectURL(url), 1000)
  },

  /**
   * Apre un PDF del backend in una nuova scheda. Serve il token, quindi niente link diretto: si scarica il file
   * e lo si apre come blob. La scheda si apre subito, al clic, così il browser non la blocca come popup.
   */
  async apriPdf(path: string) {
    const scheda = window.open('', '_blank')
    try {
      const blob = await leggiFile(path)
      if (!blob) throw new ApiError(404, 'Documento non disponibile')
      const url = URL.createObjectURL(new Blob([blob], { type: 'application/pdf' }))
      if (scheda) scheda.location.href = url
      else window.location.assign(url)
      // La scheda tiene il PDF caricato; l'URL si libera dopo qualche minuto (serve anche per salvarlo dalla scheda)
      setTimeout(() => URL.revokeObjectURL(url), 5 * 60 * 1000)
    } catch (e) {
      scheda?.close()
      throw e
    }
  },

  /** Legge un file del backend (es. il logo); null se non c'è (204). */
  leggiFile: (path: string) => leggiFile(path),

  /** Invia un file così com'è (es. PUT del logo), con il suo Content-Type. */
  async inviaFile<T>(path: string, file: File): Promise<T> {
    const headers = intestazioni(path, { 'Content-Type': file.type || 'application/octet-stream', Accept: 'application/json' })
    const response = await esegui(buildUrl(path), { method: 'PUT', headers, body: file })
    if (!response.ok) {
      const errore = await erroreDaRisposta(response)
      gestisciErrore(path, errore)
      throw errore
    }
    if (response.status === 204) return undefined as T
    return (await response.json()) as T
  },
}

async function leggiFile(path: string): Promise<Blob | null> {
  const response = await esegui(buildUrl(path), { headers: intestazioni(path) })
  if (!response.ok) {
    const errore = await erroreDaRisposta(response)
    gestisciErrore(path, errore)
    throw errore
  }
  return response.status === 204 ? null : response.blob()
}
