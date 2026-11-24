import { useState, type FormEvent } from 'react'
import Logo from '../components/Logo'
import { Alert, Field, Icona, Modal } from '../components/ui'
import { useAuth } from '../context/AuthContext'
import { messaggioErrore } from '../utils/useApi'

/** Regole della password (le stesse del backend): restituisce i requisiti con lo stato di ciascuno. */
// eslint-disable-next-line react-refresh/only-export-components
export function requisitiPassword(password: string, username: string, conferma?: string) {
  const elenco = [
    { testo: 'Almeno 10 caratteri', ok: password.length >= 10 },
    { testo: 'Almeno una lettera', ok: /\p{L}/u.test(password) },
    { testo: 'Almeno una cifra', ok: /\d/.test(password) },
    { testo: 'Non contiene il nome utente', ok: !!password && !(username && password.toLowerCase().includes(username.toLowerCase())) },
  ]
  if (conferma !== undefined) elenco.push({ testo: 'Le due password coincidono', ok: !!password && password === conferma })
  return elenco
}

export function ElencoRequisiti({ requisiti }: { requisiti: { testo: string; ok: boolean }[] }) {
  return (
    <ul className="requisiti">
      {requisiti.map((r) => (
        <li key={r.testo} className={r.ok ? 'ok' : ''}>
          <Icona nome={r.ok ? 'spunta' : 'punto'} size={14} /> {r.testo}
        </li>
      ))}
    </ul>
  )
}

function ModuloCambio({ onFatto, onAnnulla }: { onFatto: () => void; onAnnulla?: () => void }) {
  const { profilo, cambiaPassword } = useAuth()
  const [attuale, setAttuale] = useState('')
  const [nuova, setNuova] = useState('')
  const [conferma, setConferma] = useState('')
  const [errore, setErrore] = useState<string | null>(null)
  const [occupato, setOccupato] = useState(false)
  const requisiti = requisitiPassword(nuova, profilo?.username ?? '', conferma)
  const valida = !!attuale && requisiti.every((r) => r.ok)

  const invia = async (e: FormEvent) => {
    e.preventDefault()
    if (!valida) return
    setOccupato(true)
    setErrore(null)
    try {
      await cambiaPassword(attuale, nuova)
      onFatto()
    } catch (err) {
      setErrore(messaggioErrore(err))
    } finally {
      setOccupato(false)
    }
  }

  return (
    <form onSubmit={invia} noValidate>
      {errore && <Alert>{errore}</Alert>}
      <Field label="Password attuale">
        <input type="password" value={attuale} onChange={(e) => setAttuale(e.target.value)} autoComplete="current-password" autoFocus />
      </Field>
      <Field label="Nuova password" style={{ marginTop: 12 }}>
        <input type="password" value={nuova} onChange={(e) => setNuova(e.target.value)} autoComplete="new-password" />
      </Field>
      <Field label="Conferma nuova password" style={{ marginTop: 12 }}>
        <input type="password" value={conferma} onChange={(e) => setConferma(e.target.value)} autoComplete="new-password" />
      </Field>
      <ElencoRequisiti requisiti={requisiti} />
      <div className="form-actions">
        {onAnnulla && <button type="button" onClick={onAnnulla}>Annulla</button>}
        <button type="submit" className="primary" disabled={!valida || occupato}>
          Cambia password
        </button>
      </div>
    </form>
  )
}

/** Schermata a pagina intera: cambio password obbligatorio (primo accesso o password reimpostata). */
export default function CambioPasswordObbligatorio() {
  const { profilo, logout } = useAuth()
  return (
    <div className="accesso">
      <div className="accesso-marchio">
        <Logo variante="scuro" width={150} />
      </div>
      <div className="accesso-card">
        <h1>Cambia la password</h1>
        <p className="muted">
          {profilo?.nome ? `${profilo.nome}, prima` : 'Prima'} di continuare devi scegliere una nuova password personale.
        </p>
        <ModuloCambio onFatto={() => undefined} />
        <div className="accesso-esci">
          <button type="button" className="link" onClick={() => void logout()}>
            Esci
          </button>
        </div>
      </div>
    </div>
  )
}

/** Cambio password volontario, dal menu dell'utente. */
export function CambioPasswordModal({ onClose, onFatto }: { onClose: () => void; onFatto: () => void }) {
  return (
    <Modal title="Cambia password" onClose={onClose}>
      <ModuloCambio onFatto={onFatto} onAnnulla={onClose} />
    </Modal>
  )
}
