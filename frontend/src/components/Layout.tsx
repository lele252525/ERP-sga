import { useEffect, useRef, useState } from 'react'
import { Link, NavLink, Outlet } from 'react-router'
import { useAuth } from '../context/AuthContext'
import { useTenant } from '../context/TenantContext'
import { CambioPasswordModal } from '../pages/CambioPassword'
import { MENU } from '../utils/moduli'
import { impostaTema, useTema, type SceltaTema } from '../utils/tema'
import Logo from './Logo'
import { Alert, Icona } from './ui'

/** Menu dell'utente: chi è, con quale ruolo nell'azienda corrente, cambio password e uscita. */
function MenuUtente() {
  const { profilo, logout } = useAuth()
  const { azienda } = useTenant()
  const [aperto, setAperto] = useState(false)
  const [cambio, setCambio] = useState(false)
  const [esito, setEsito] = useState<string | null>(null)
  const ref = useRef<HTMLDivElement>(null)
  const tema = useTema()

  // Chiusura cliccando fuori o con Esc
  useEffect(() => {
    if (!aperto) return
    const fuori = (e: MouseEvent) => ref.current && !ref.current.contains(e.target as Node) && setAperto(false)
    const esc = (e: KeyboardEvent) => e.key === 'Escape' && setAperto(false)
    document.addEventListener('mousedown', fuori)
    document.addEventListener('keydown', esc)
    return () => {
      document.removeEventListener('mousedown', fuori)
      document.removeEventListener('keydown', esc)
    }
  }, [aperto])

  if (!profilo) return null
  const nomeCompleto = [profilo.nome, profilo.cognome].filter(Boolean).join(' ') || profilo.username
  const ruolo = profilo.superAmministratore ? 'Super-amministratore' : azienda?.ruoloDescrizione

  return (
    <div className="menu-utente" ref={ref}>
      <button onClick={() => setAperto(!aperto)} aria-haspopup="menu" aria-expanded={aperto}>
        <Icona nome="utente" size={18} />
        <span className="nome">
          {nomeCompleto}
          {ruolo && <small>{ruolo}</small>}
        </span>
        <Icona nome="giu" size={12} />
      </button>
      {aperto && (
        <div className="tendina" role="menu">
          <div className="intestazione">
            <strong>{nomeCompleto}</strong>
            {profilo.username}
            {profilo.email ? ` · ${profilo.email}` : ''}
          </div>
          <div className="gruppo-tema" role="group" aria-label="Tema">
            <span>Tema</span>
            {([['chiaro', 'Chiaro'], ['scuro', 'Scuro'], ['sistema', 'Come il sistema']] as [SceltaTema, string][]).map(([valore, testo]) => (
              <button key={valore} role="menuitemradio" aria-checked={tema === valore} className={tema === valore ? 'scelto' : undefined} onClick={() => impostaTema(valore)}>
                {testo}
                {tema === valore && <Icona nome="spunta" />}
              </button>
            ))}
          </div>
          <button role="menuitem" onClick={() => { setAperto(false); setCambio(true) }}>
            <Icona nome="chiave" /> Cambia password
          </button>
          <button role="menuitem" onClick={() => void logout()}>
            <Icona nome="esci" /> Esci
          </button>
        </div>
      )}
      {cambio && (
        <CambioPasswordModal
          onClose={() => setCambio(false)}
          onFatto={() => {
            setCambio(false)
            setEsito('Password cambiata. Le altre sessioni aperte con il tuo utente sono state chiuse.')
          }}
        />
      )}
      {esito && (
        <div className="avviso-flottante">
          <Alert type="success" onClose={() => setEsito(null)}>{esito}</Alert>
        </div>
      )}
    </div>
  )
}

export default function Layout() {
  const { tenants, tenant, cambiaTenant, permesso } = useTenant()
  const envLabel = import.meta.env.VITE_ENV_LABEL
  // Si mostrano solo le voci dei moduli che il ruolo può almeno consultare
  const menu = MENU.map((g) => ({ ...g, voci: g.voci.filter((v) => permesso(v.modulo) !== 'NESSUNO') })).filter((g) => g.voci.length > 0)

  return (
    <div className="app">
      <aside className="sidebar">
        <Link to="/" className="brand" aria-label="SGA – Sistema Gestione Aziendale, vai alla dashboard">
          <Logo variante="scuro" width={104} />
        </Link>
        <nav>
          {menu.map((g) => (
            <div key={g.gruppo || 'home'}>
              {g.gruppo && <div className="nav-group">{g.gruppo}</div>}
              {g.voci.map((v) => (
                <NavLink key={v.percorso} to={v.percorso} end={v.percorso === '/'}>
                  {v.etichetta}
                </NavLink>
              ))}
            </div>
          ))}
        </nav>
        <div className="footer">v0.1.0</div>
      </aside>
      <div className="main">
        <header className="topbar">
          {envLabel && <span className="env-badge">{envLabel}</span>}
          <div className="spacer" />
          {tenants.length > 1 ? (
            <label className="check" title="Azienda su cui stai operando">
              Azienda
              <select value={tenant ?? ''} onChange={(e) => cambiaTenant(e.target.value)}>
                {tenants.map((t) => (
                  <option key={t.id} value={t.id}>
                    {t.ragioneSociale}
                  </option>
                ))}
              </select>
            </label>
          ) : (
            tenants[0] && <span className="azienda-unica">{tenants[0].ragioneSociale}</span>
          )}
          <MenuUtente />
        </header>
        <main className="content">
          {!tenant && <Alert type="info">Il tuo utente non è abilitato su nessuna azienda: rivolgiti all'amministratore.</Alert>}
          {/* La key forza il ricaricamento delle pagine quando cambia azienda */}
          {tenant && (
            <div key={tenant}>
              <Outlet />
            </div>
          )}
        </main>
      </div>
    </div>
  )
}
