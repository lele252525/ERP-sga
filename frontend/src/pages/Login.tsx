import { useState, type FormEvent } from 'react'
import { ApiError } from '../api/client'
import Logo from '../components/Logo'
import { Alert, Field, Icona } from '../components/ui'
import { useAuth } from '../context/AuthContext'
import { messaggioErrore } from '../utils/useApi'

/** Messaggi per i codici d'errore del login (per gli altri si usa il testo del backend). */
const MESSAGGI_LOGIN: Record<string, string> = {
  CREDENZIALI_NON_VALIDE: 'Nome utente o password non corretti.',
}

export default function Login() {
  const { login, avviso } = useAuth()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [mostra, setMostra] = useState(false)
  const [errore, setErrore] = useState<string | null>(null)
  const [occupato, setOccupato] = useState(false)

  const invia = async (e: FormEvent) => {
    e.preventDefault()
    if (!username.trim() || !password) {
      setErrore('Inserisci nome utente e password.')
      return
    }
    setOccupato(true)
    setErrore(null)
    try {
      await login(username.trim(), password)
    } catch (err) {
      setErrore(err instanceof ApiError && err.codice && MESSAGGI_LOGIN[err.codice] ? MESSAGGI_LOGIN[err.codice] : messaggioErrore(err))
      setPassword('')
    } finally {
      setOccupato(false)
    }
  }

  return (
    <div className="accesso">
      <div className="accesso-marchio">
        <Logo variante="scuro" width={150} />
      </div>
      <form className="accesso-card" onSubmit={invia} noValidate>
        <h1>Accedi</h1>
        <p className="muted">Inserisci le credenziali fornite dall'amministratore.</p>
        {avviso && !errore && <Alert type="info">{avviso}</Alert>}
        {errore && <Alert>{errore}</Alert>}
        <Field label="Nome utente">
          <input value={username} onChange={(e) => setUsername(e.target.value)} autoComplete="username" autoFocus placeholder="es. m.rossi" />
        </Field>
        <Field label="Password" style={{ marginTop: 12 }}>
          <div className="campo-password">
            <input
              type={mostra ? 'text' : 'password'}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete="current-password"
              placeholder="Password"
            />
            <button type="button" className="link" onClick={() => setMostra(!mostra)} aria-label={mostra ? 'Nascondi password' : 'Mostra password'} title={mostra ? 'Nascondi password' : 'Mostra password'}>
              <Icona nome={mostra ? 'occhioBarrato' : 'occhio'} size={16} />
            </button>
          </div>
        </Field>
        <button type="submit" className="primary accesso-invia" disabled={occupato}>
          {occupato ? 'Accesso in corso…' : 'Accedi'}
        </button>
      </form>
      {import.meta.env.VITE_ENV_LABEL && <div className="accesso-ambiente">Ambiente: {import.meta.env.VITE_ENV_LABEL}</div>}
    </div>
  )
}
