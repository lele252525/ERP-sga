import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from 'react'
import { api, ascoltaSessione, getToken, setToken } from '../api/client'
import type { Profilo, RispostaLogin } from '../api/types'

type Stato = 'verifica' | 'anonimo' | 'autenticato'

interface AuthState {
  stato: Stato
  profilo: Profilo | null
  /** Messaggio da mostrare sulla pagina di login (es. sessione scaduta). */
  avviso: string | null
  /** true quando il backend richiede il cambio password prima di qualsiasi altra operazione. */
  cambioPasswordObbligatorio: boolean
  login: (username: string, password: string) => Promise<void>
  logout: () => Promise<void>
  cambiaPassword: (passwordAttuale: string, nuovaPassword: string) => Promise<void>
  ricaricaProfilo: () => Promise<void>
}

const Ctx = createContext<AuthState | null>(null)

const MESSAGGI_FINE_SESSIONE: Record<string, string> = {
  SESSIONE_SCADUTA: 'La sessione è scaduta. Accedi di nuovo per continuare.',
  NON_AUTENTICATO: 'Accedi per continuare.',
}

/**
 * Sessione dell'utente: token Bearer (conservato dal client HTTP) e profilo con aziende, ruoli e permessi.
 * All'avvio, se c'è un token salvato, il profilo viene riletto da /auth/me.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [stato, setStato] = useState<Stato>(getToken() ? 'verifica' : 'anonimo')
  const [profilo, setProfilo] = useState<Profilo | null>(null)
  const [avviso, setAvviso] = useState<string | null>(null)
  const [cambioForzato, setCambioForzato] = useState(false)
  // Ultima rilettura del profilo dopo un 403: al massimo una ogni pochi secondi, anche se falliscono più chiamate insieme
  const ultimaRilettura = useRef(0)

  const entra = useCallback((p: Profilo) => {
    setProfilo(p)
    setCambioForzato(p.deveCambiarePassword)
    setStato('autenticato')
  }, [])

  const esci = useCallback((messaggio: string | null) => {
    setToken(null)
    setProfilo(null)
    setCambioForzato(false)
    setAvviso(messaggio)
    setStato('anonimo')
  }, [])

  const ricaricaProfilo = useCallback(async () => {
    entra(await api.get<Profilo>('/auth/me'))
  }, [entra])

  // Ripresa della sessione salvata (il client ha già ripulito il token se il backend risponde 401)
  useEffect(() => {
    if (!getToken()) return
    api
      .get<Profilo>('/auth/me')
      .then(entra)
      .catch(() => esci(null))
  }, [entra, esci])

  // Reazioni globali alle risposte del backend
  useEffect(
    () =>
      ascoltaSessione((e) => {
        if (e.tipo === 'sessione-terminata') esci(MESSAGGI_FINE_SESSIONE[e.codice] ?? e.messaggio)
        else if (e.tipo === 'cambio-password') setCambioForzato(true)
        else if (Date.now() - ultimaRilettura.current > 5000) {
          // Il ruolo può essere cambiato da un amministratore: si aggiorna il profilo solo se è davvero diverso
          ultimaRilettura.current = Date.now()
          api
            .get<Profilo>('/auth/me')
            .then((p) => setProfilo((attuale) => (JSON.stringify(attuale) === JSON.stringify(p) ? attuale : p)))
            .catch(() => {})
        }
      }),
    [esci],
  )

  const login = useCallback(
    async (username: string, password: string) => {
      const r = await api.post<RispostaLogin>('/auth/login', { username, password })
      setToken(r.token)
      setAvviso(null)
      entra(r.utente)
    },
    [entra],
  )

  const logout = useCallback(async () => {
    try {
      await api.post('/auth/logout')
    } catch {
      /* anche se il server non risponde, localmente la sessione si chiude */
    }
    esci(null)
  }, [esci])

  const cambiaPassword = useCallback(
    async (passwordAttuale: string, nuovaPassword: string) => {
      entra(await api.post<Profilo>('/auth/cambio-password', { passwordAttuale, nuovaPassword }))
    },
    [entra],
  )

  return (
    <Ctx.Provider value={{ stato, profilo, avviso, cambioPasswordObbligatorio: cambioForzato, login, logout, cambiaPassword, ricaricaProfilo }}>
      {children}
    </Ctx.Provider>
  )
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth() {
  const ctx = useContext(Ctx)
  if (!ctx) throw new Error('useAuth deve essere usato dentro AuthProvider')
  return ctx
}
