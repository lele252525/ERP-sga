import { Link, useNavigate } from 'react-router'
import { api } from '../api/client'
import type { Dashboard as DashboardDto } from '../api/types'
import { Alert, Empty, Loading, StatoBadge } from '../components/ui'
import { useTenant } from '../context/TenantContext'
import { data, euro, num } from '../utils/format'
import { useApi } from '../utils/useApi'

const dataEstesa = new Intl.DateTimeFormat('it-IT', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })
/** Data di oggi per esteso (es. "Mercoledì 18 novembre 2026"), calcolata a ogni visualizzazione. */
function oggiEsteso() {
  const s = dataEstesa.format(new Date())
  return s.charAt(0).toUpperCase() + s.slice(1)
}

/**
 * Le sezioni arrivano null quando il ruolo non può leggere il modulo:
 * fatture e crediti (FATTURAZIONE), debiti e liquidità (CONTABILITA), sotto scorta (MAGAZZINO).
 */
export default function Dashboard() {
  const { data: d, error, loading } = useApi(() => api.get<DashboardDto>('/dashboard'))
  const navigate = useNavigate()
  const { azienda, tenant, permesso } = useTenant()
  const puoCreareFatture = permesso('FATTURAZIONE') === 'SCRITTURA'

  if (loading) return <Loading />
  if (error || !d) return <Alert>{error}</Alert>

  const kpi = [
    d.fatturatoAnno != null && (
      <div className="kpi" key="fatturato">
        <div className="label">Fatturato {d.anno}</div>
        <div className="value">{euro(d.fatturatoAnno)}</div>
        {d.fattureEmesse != null && d.fattureInBozza != null && (
          <div className="hint">
            {d.fattureEmesse} {d.fattureEmesse === 1 ? 'documento emesso' : 'documenti emessi'} · {d.fattureInBozza} {d.fattureInBozza === 1 ? 'bozza' : 'bozze'}
          </div>
        )}
      </div>
    ),
    d.creditiDaIncassare != null && (
      <div className="kpi" key="crediti">
        <div className="label">Crediti da incassare</div>
        <div className="value">{euro(d.creditiDaIncassare)}</div>
        <div className="hint"><Link to="/fatture">Vai alle fatture</Link></div>
      </div>
    ),
    d.debitiDaPagare != null && (
      <div className="kpi" key="debiti">
        <div className="label">Debiti verso fornitori</div>
        <div className="value">{euro(d.debitiDaPagare)}</div>
        <div className="hint"><Link to="/fatture-acquisto">Vai agli acquisti</Link></div>
      </div>
    ),
    d.liquidita != null && (
      <div className="kpi" key="liquidita">
        <div className="label">Liquidità (cassa + banca)</div>
        <div className="value">{euro(d.liquidita)}</div>
        <div className="hint">{(d.saldiLiquidita ?? []).map((s) => `${s.descrizione}: ${euro(s.saldo)}`).join(' · ')}</div>
      </div>
    ),
  ].filter(Boolean)

  const sezioni = [
    d.ultimeFatture && (
      <div className="card" key="fatture">
        <div className="card-header">
          <h2>Ultime fatture</h2>
          {puoCreareFatture && <Link to="/fatture/nuova">+ Nuova fattura</Link>}
        </div>
        {d.ultimeFatture.length === 0 ? (
          <Empty>Nessuna fattura quest'anno</Empty>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Numero</th>
                  <th>Data</th>
                  <th>Cliente</th>
                  <th className="num">Totale</th>
                  <th>Stato</th>
                </tr>
              </thead>
              <tbody>
                {d.ultimeFatture.map((f) => (
                  <tr key={f.id} className="clickable" onClick={() => navigate(`/fatture/${f.id}`)}>
                    <td>{f.numero ?? <span className="muted">bozza</span>}</td>
                    <td>{data(f.data)}</td>
                    <td>{f.cliente}</td>
                    <td className="num">{euro(f.totale)}</td>
                    <td><StatoBadge stato={f.stato} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    ),
    d.sottoScorta && (
      <div className="card" key="scorte">
        <div className="card-header">
          <h2>Articoli sotto scorta</h2>
          <Link to="/magazzino">Controllo magazzino</Link>
        </div>
        {d.sottoScorta.length === 0 ? (
          <Empty>Nessun articolo sotto la scorta minima</Empty>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Codice</th>
                  <th>Descrizione</th>
                  <th className="num">Giacenza</th>
                  <th className="num">Scorta min.</th>
                </tr>
              </thead>
              <tbody>
                {d.sottoScorta.map((g) => (
                  <tr key={g.articoloId}>
                    <td>{g.codice}</td>
                    <td>{g.descrizione}</td>
                    <td className="num neg">{num(g.giacenza)} {g.unitaMisura}</td>
                    <td className="num">{num(g.scortaMinima)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    ),
  ].filter(Boolean)

  return (
    <>
      <div className="barra-dashboard">
        <div>
          <h1>Dashboard</h1>
          <p>Situazione aggiornata dell'anno {d.anno}</p>
        </div>
        <div className="dettagli">
          <strong>{azienda?.ragioneSociale ?? tenant}</strong>
          {oggiEsteso()}
        </div>
      </div>

      {kpi.length > 0 && <div className={`grid grid-${Math.min(4, kpi.length)}`} style={{ marginBottom: 18 }}>{kpi}</div>}
      {sezioni.length > 0 && <div className={`grid grid-${sezioni.length}`}>{sezioni}</div>}
      {kpi.length === 0 && sezioni.length === 0 && (
        <Empty>Il tuo ruolo non prevede indicatori in dashboard: usa il menu per aprire i moduli a cui hai accesso.</Empty>
      )}
    </>
  )
}
