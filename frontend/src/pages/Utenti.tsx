import { useState } from 'react'
import { api } from '../api/client'
import type { CatalogoRuoli, LivelloPermesso, Ruolo, UtenteAziendale, UtenteConPassword } from '../api/types'
import { Alert, Badge, Empty, Field, Loading, Modal, PageHeader } from '../components/ui'
import { useAuth } from '../context/AuthContext'
import { usePuoScrivere, useTenant } from '../context/TenantContext'
import { dataOra } from '../utils/format'
import { useApi, useInvio } from '../utils/useApi'
import { ElencoRequisiti, requisitiPassword } from './CambioPassword'

const nomeCompleto = (u: UtenteAziendale) => [u.nome, u.cognome].filter(Boolean).join(' ') || u.username

const coloreLivello: Record<LivelloPermesso, string> = { SCRITTURA: 'green', LETTURA: 'viola', NESSUNO: '' }
const testoLivello: Record<LivelloPermesso, string> = { SCRITTURA: 'Modifica', LETTURA: 'Consultazione', NESSUNO: '—' }

export default function Utenti() {
  const { azienda } = useTenant()
  const puoScrivere = usePuoScrivere('UTENTI')
  const catalogo = useApi(() => api.get<CatalogoRuoli>('/utenti/ruoli'))
  const { data: utenti, error, loading, reload } = useApi(() => api.get<UtenteAziendale[]>('/utenti'))
  const [modifica, setModifica] = useState<UtenteAziendale | null>(null)
  const [nuovo, setNuovo] = useState(false)
  const [password, setPassword] = useState<{ utente: UtenteAziendale; password: string } | null>(null)
  const [avviso, setAvviso] = useState<string | null>(null)
  const descrizioneRuolo = (r: Ruolo) => catalogo.data?.ruoli.find((x) => x.ruolo === r)?.descrizione ?? r

  /** Dopo creazione o reset: se il backend ha generato una password provvisoria va mostrata (una sola volta). */
  const conPassword = (r: UtenteConPassword) => {
    reload()
    if (r.passwordProvvisoria) setPassword({ utente: r.utente, password: r.passwordProvvisoria })
  }

  return (
    <>
      <PageHeader title="Utenti" subtitle={`Chi può accedere a ${azienda?.ragioneSociale ?? 'questa azienda'} e con quale ruolo`}>
        {puoScrivere && <button className="primary" onClick={() => setNuovo(true)}>+ Nuovo utente</button>}
      </PageHeader>

      {avviso && <Alert type="info" onClose={() => setAvviso(null)}>{avviso}</Alert>}
      <div className="card">
        {error && <Alert>{error}</Alert>}
        {loading && !utenti ? (
          <Loading />
        ) : utenti && utenti.length > 0 ? (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Utente</th>
                  <th>Email</th>
                  <th>Ruolo</th>
                  <th>Stato</th>
                  <th>Ultimo accesso</th>
                </tr>
              </thead>
              <tbody>
                {utenti.map((u) => (
                  <tr key={u.id} className={puoScrivere ? 'clickable' : ''} onClick={() => puoScrivere && setModifica(u)}>
                    <td>
                      <strong>{nomeCompleto(u)}</strong>
                      <div className="muted" style={{ fontSize: '0.8rem' }}>
                        {u.username}
                        {typeof u.altreAziende === 'number' && u.altreAziende > 0 && (u.altreAziende === 1 ? " · anche su un'altra azienda" : ` · anche su altre ${u.altreAziende} aziende`)}
                      </div>
                    </td>
                    <td>{u.email}</td>
                    <td>
                      {descrizioneRuolo(u.ruolo)} {u.superAmministratore && <Badge color="magenta">super-amministratore</Badge>}
                    </td>
                    <td>
                      {u.attivo ? <Badge color="green">attivo</Badge> : <Badge>disattivato</Badge>}{' '}
                      {u.bloccato && <Badge color="red">bloccato</Badge>}{' '}
                      {u.deveCambiarePassword && <Badge color="orange">deve cambiare password</Badge>}
                    </td>
                    <td className="muted">{u.ultimoAccesso ? dataOra(u.ultimoAccesso) : 'mai'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <Empty>Nessun utente</Empty>
        )}
      </div>

      {catalogo.data && (
        <div className="card">
          <h2>Cosa può fare ogni ruolo</h2>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Ruolo</th>
                  {catalogo.data.moduli.map((m) => <th key={m.modulo}>{m.descrizione}</th>)}
                </tr>
              </thead>
              <tbody>
                {catalogo.data.ruoli.map((r) => (
                  <tr key={r.ruolo}>
                    <td><strong>{r.descrizione}</strong></td>
                    {catalogo.data!.moduli.map((m) => {
                      const livello = r.permessi[m.modulo] ?? 'NESSUNO'
                      return (
                        <td key={m.modulo}>
                          {livello === 'NESSUNO' ? <span className="muted">—</span> : <Badge color={coloreLivello[livello]}>{testoLivello[livello]}</Badge>}
                        </td>
                      )
                    })}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {nuovo && catalogo.data && (
        <NuovoUtente
          catalogo={catalogo.data}
          onClose={() => setNuovo(false)}
          onCreato={(r) => {
            setNuovo(false)
            // Nome utente già presente su un'altra azienda: il backend lo abilita qui senza toccare nome e password
            const esistente = !r.passwordProvvisoria && typeof r.utente.altreAziende === 'number' && r.utente.altreAziende > 0
            setAvviso(esistente ? `Utente esistente abilitato all'azienda: ${r.utente.username}. Nome e password restano quelli attuali.` : null)
            conPassword(r)
          }}
        />
      )}
      {modifica && catalogo.data && (
        <ModificaUtente
          utente={modifica}
          catalogo={catalogo.data}
          onClose={() => setModifica(null)}
          onSalvato={() => {
            setModifica(null)
            reload()
          }}
          onPasswordReimpostata={(r) => {
            setModifica(null)
            conPassword(r)
          }}
        />
      )}
      {password && <PasswordProvvisoria utente={password.utente} password={password.password} onClose={() => setPassword(null)} />}
    </>
  )
}

function SceltaRuolo({ catalogo, value, onChange, disabled }: { catalogo: CatalogoRuoli; value: Ruolo; onChange: (r: Ruolo) => void; disabled?: boolean }) {
  return (
    <select value={value} disabled={disabled} onChange={(e) => onChange(e.target.value as Ruolo)}>
      {catalogo.ruoli.map((r) => <option key={r.ruolo} value={r.ruolo}>{r.descrizione}</option>)}
    </select>
  )
}

function NuovoUtente({ catalogo, onClose, onCreato }: { catalogo: CatalogoRuoli; onClose: () => void; onCreato: (r: UtenteConPassword) => void }) {
  const [u, setU] = useState({ username: '', nome: '', cognome: '', email: '', ruolo: 'LETTURA' as Ruolo })
  const [sceltaPassword, setSceltaPassword] = useState(false)
  const [password, setPassword] = useState('')
  const { occupato, errore, esegui } = useInvio()
  const requisiti = requisitiPassword(password, u.username)
  const valido = !!u.username.trim() && (!sceltaPassword || requisiti.every((r) => r.ok))

  const salva = async () => {
    let risultato: UtenteConPassword | null = null
    const ok = await esegui(async () => {
      risultato = await api.post<UtenteConPassword>('/utenti', { ...u, username: u.username.trim().toLowerCase(), password: sceltaPassword ? password : null })
    })
    if (ok && risultato) onCreato(risultato)
  }

  return (
    <Modal title="Nuovo utente" onClose={onClose}>
      {errore && <Alert>{errore}</Alert>}
      <div className="grid grid-2">
        <Field label="Nome utente *">
          <input value={u.username} onChange={(e) => setU({ ...u, username: e.target.value })} placeholder="es. m.rossi" autoFocus autoComplete="off" />
        </Field>
        <Field label="Ruolo *">
          <SceltaRuolo catalogo={catalogo} value={u.ruolo} onChange={(ruolo) => setU({ ...u, ruolo })} />
        </Field>
        <Field label="Nome">
          <input value={u.nome} onChange={(e) => setU({ ...u, nome: e.target.value })} placeholder="es. Mario" />
        </Field>
        <Field label="Cognome">
          <input value={u.cognome} onChange={(e) => setU({ ...u, cognome: e.target.value })} placeholder="es. Rossi" />
        </Field>
        <div style={{ gridColumn: 'span 2' }}>
          <Field label="Email">
            <input type="email" value={u.email} onChange={(e) => setU({ ...u, email: e.target.value })} placeholder="nome@azienda.it" />
          </Field>
        </div>
      </div>
      <h3 style={{ margin: '18px 0 8px' }}>Password iniziale</h3>
      <label className="check">
        <input type="radio" name="password" checked={!sceltaPassword} onChange={() => setSceltaPassword(false)} />
        Genera una password provvisoria (consigliato): l'utente la cambierà al primo accesso
      </label>
      <label className="check" style={{ marginTop: 6 }}>
        <input type="radio" name="password" checked={sceltaPassword} onChange={() => setSceltaPassword(true)} />
        Scelgo io la password
      </label>
      {sceltaPassword && (
        <>
          <Field label="Password" style={{ marginTop: 10 }}>
            <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="new-password" />
          </Field>
          <ElencoRequisiti requisiti={requisiti} />
        </>
      )}
      <div className="form-actions">
        <button onClick={onClose}>Annulla</button>
        <button className="primary" onClick={salva} disabled={!valido || occupato}>Crea utente</button>
      </div>
    </Modal>
  )
}

function ModificaUtente({ utente, catalogo, onClose, onSalvato, onPasswordReimpostata }: {
  utente: UtenteAziendale
  catalogo: CatalogoRuoli
  onClose: () => void
  onSalvato: () => void
  onPasswordReimpostata: (r: UtenteConPassword) => void
}) {
  const { profilo } = useAuth()
  const [u, setU] = useState(utente)
  const { occupato, errore, esegui } = useInvio()
  const gestibile = utente.accountGestibile !== false
  const seStesso = profilo?.id === utente.id

  const salva = async () => {
    const ok = await esegui(() => api.put(`/utenti/${utente.id}`, { nome: u.nome, cognome: u.cognome, email: u.email, ruolo: u.ruolo, attivo: u.attivo }))
    if (ok) onSalvato()
  }
  const reimposta = async () => {
    if (!confirm(`Reimpostare la password di ${nomeCompleto(utente)}? Verrà generata una password provvisoria e le sue sessioni aperte verranno chiuse.`)) return
    let r: UtenteConPassword | null = null
    const ok = await esegui(async () => {
      r = await api.post<UtenteConPassword>(`/utenti/${utente.id}/reset-password`)
    })
    if (ok && r) onPasswordReimpostata(r)
  }
  const sblocca = async () => {
    if (await esegui(() => api.post(`/utenti/${utente.id}/sblocca`))) onSalvato()
  }
  const rimuovi = async () => {
    if (!confirm(`Togliere a ${nomeCompleto(utente)} l'accesso a questa azienda?`)) return
    if (await esegui(() => api.del(`/utenti/${utente.id}`))) onSalvato()
  }

  return (
    <Modal title={nomeCompleto(utente)} onClose={onClose}>
      {errore && <Alert>{errore}</Alert>}
      {!gestibile && (
        <Alert type="info">
          L'account è usato anche in altre aziende o è un super-amministratore: qui puoi cambiare solo il suo ruolo in questa azienda.
        </Alert>
      )}
      {utente.bloccato && (
        <Alert type="warning">
          Account bloccato per troppi tentativi di accesso errati.{' '}
          <button className="link" onClick={sblocca} disabled={occupato}>Sblocca ora</button>
        </Alert>
      )}
      <div className="grid grid-2">
        <Field label="Nome utente">
          <input value={utente.username} disabled />
        </Field>
        <Field label="Ruolo">
          <SceltaRuolo catalogo={catalogo} value={u.ruolo} onChange={(ruolo) => setU({ ...u, ruolo })} />
        </Field>
        <Field label="Nome">
          <input value={u.nome ?? ''} disabled={!gestibile} onChange={(e) => setU({ ...u, nome: e.target.value })} />
        </Field>
        <Field label="Cognome">
          <input value={u.cognome ?? ''} disabled={!gestibile} onChange={(e) => setU({ ...u, cognome: e.target.value })} />
        </Field>
        <div style={{ gridColumn: 'span 2' }}>
          <Field label="Email">
            <input type="email" value={u.email ?? ''} disabled={!gestibile} onChange={(e) => setU({ ...u, email: e.target.value })} />
          </Field>
        </div>
      </div>
      <label className="check" style={{ marginTop: 12 }} title={seStesso ? 'Non puoi disattivare il tuo utente' : undefined}>
        <input type="checkbox" checked={u.attivo} disabled={!gestibile || seStesso} onChange={(e) => setU({ ...u, attivo: e.target.checked })} />
        Attivo (se disattivato non può accedere e le sue sessioni vengono chiuse)
      </label>
      <p className="muted" style={{ fontSize: '0.8rem' }}>Ultimo accesso: {utente.ultimoAccesso ? dataOra(utente.ultimoAccesso) : 'mai'}</p>
      <div className="form-actions">
        {!seStesso && (
          <button className="danger" onClick={rimuovi} disabled={occupato} style={{ marginRight: 'auto' }}>
            Togli accesso
          </button>
        )}
        {gestibile && <button onClick={reimposta} disabled={occupato}>Reimposta password</button>}
        <button onClick={onClose}>Annulla</button>
        <button className="primary" onClick={salva} disabled={occupato}>Salva</button>
      </div>
    </Modal>
  )
}

/** Password provvisoria: mostrata una sola volta, con copia negli appunti. */
function PasswordProvvisoria({ utente, password, onClose }: { utente: UtenteAziendale; password: string; onClose: () => void }) {
  const [copiata, setCopiata] = useState(false)
  const copia = async () => {
    try {
      await navigator.clipboard.writeText(password)
      setCopiata(true)
    } catch {
      setCopiata(false)
    }
  }
  return (
    <Modal title="Password provvisoria" onClose={onClose}>
      <p style={{ marginTop: 0 }}>
        Comunica a <strong>{nomeCompleto(utente)}</strong> ({utente.username}) questa password. Al primo accesso dovrà sceglierne una nuova.
      </p>
      <div className="password-provvisoria">
        <code>{password}</code>
        <button onClick={copia}>{copiata ? 'Copiata' : 'Copia'}</button>
      </div>
      <Alert type="warning">Per sicurezza non verrà più mostrata: annotala o copiala adesso.</Alert>
      <div className="form-actions">
        <button className="primary" onClick={onClose}>Ho annotato la password</button>
      </div>
    </Modal>
  )
}
