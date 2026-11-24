import { useState } from 'react'
import { api } from '../api/client'
import type { AzioneRegistro, Pagina, VoceRegistro } from '../api/types'
import { Alert, Badge, Empty, Field, Icona, Loading, PageHeader } from '../components/ui'
import { isoDate, num, oggi } from '../utils/format'
import { descriviEsito, descriviOperazione } from '../utils/registro'
import { useApi, useDebounce } from '../utils/useApi'

const AZIONI: [AzioneRegistro, string, string][] = [
  ['ACCESSO', 'Accesso', 'green'],
  ['ACCESSO_FALLITO', 'Accesso fallito', 'red'],
  ['USCITA', 'Uscita', ''],
  ['CAMBIO_PASSWORD', 'Cambio password', 'orange'],
  ['OPERAZIONE', 'Operazione', 'viola'],
]

const dataOraCompleta = new Intl.DateTimeFormat('it-IT', { dateStyle: 'short', timeStyle: 'medium' })
const DIMENSIONE = 50

/** Registro delle attività degli utenti dell'azienda corrente (accessi e operazioni). */
export default function RegistroAttivita() {
  const [username, setUsername] = useState('')
  const [azione, setAzione] = useState('')
  // Periodo iniziale: ultimi 7 giorni (calcolato una volta, all'apertura della pagina)
  const [da, setDa] = useState(() => isoDate(new Date(Date.now() - 6 * 24 * 3600 * 1000)))
  const [a, setA] = useState(oggi())
  const [pagina, setPagina] = useState(0)
  const utenteFiltro = useDebounce(username.trim().toLowerCase())
  // Cambiando un filtro si riparte dalla prima pagina
  const filtri = `${utenteFiltro}|${azione}|${da}|${a}`
  const [filtriPrecedenti, setFiltriPrecedenti] = useState(filtri)
  if (filtri !== filtriPrecedenti) {
    setFiltriPrecedenti(filtri)
    setPagina(0)
  }

  const { data: r, error, loading } = useApi(
    () => api.get<Pagina<VoceRegistro>>('/registro-attivita', { username: utenteFiltro, azione, da, a, pagina, dimensione: DIMENSIONE }),
    [utenteFiltro, azione, da, a, pagina],
  )

  return (
    <>
      <PageHeader title="Registro attività" subtitle="Accessi, uscite, cambi password e operazioni degli utenti di questa azienda" />
      <div className="card">
        <div className="filters">
          <Field label="Nome utente">
            <input value={username} onChange={(e) => setUsername(e.target.value)} placeholder="Nome utente esatto" />
          </Field>
          <Field label="Azione">
            <select value={azione} onChange={(e) => setAzione(e.target.value)}>
              <option value="">Tutte</option>
              {AZIONI.map(([k, l]) => <option key={k} value={k}>{l}</option>)}
            </select>
          </Field>
          <Field label="Dal"><input type="date" value={da} onChange={(e) => setDa(e.target.value)} /></Field>
          <Field label="Al"><input type="date" value={a} onChange={(e) => setA(e.target.value)} /></Field>
        </div>
        {error && <Alert>{error}</Alert>}
        {loading && !r ? (
          <Loading />
        ) : r && r.contenuto.length > 0 ? (
          <>
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Data e ora</th>
                    <th>Utente</th>
                    <th>Azione</th>
                    <th>Operazione</th>
                    <th>Esito</th>
                    <th>Indirizzo IP</th>
                  </tr>
                </thead>
                <tbody>
                  {r.contenuto.map((v) => {
                    const [, etichetta, colore] = AZIONI.find(([k]) => k === v.azione) ?? [v.azione, v.azione, '']
                    const esito = descriviEsito(v.esito)
                    return (
                      <tr key={v.id}>
                        <td style={{ whiteSpace: 'nowrap' }}>{dataOraCompleta.format(new Date(v.dataOra))}</td>
                        <td>{v.username ?? <span className="muted">—</span>}</td>
                        <td><Badge color={colore}>{etichetta}</Badge></td>
                        <td>
                          {/* Per gli accessi l'azione basta; il percorso tecnico resta nel suggerimento */}
                          {v.metodo && v.azione === 'OPERAZIONE' && <span title={`${v.metodo} ${v.percorso ?? ''}`}>{descriviOperazione(v.metodo, v.percorso)}</span>}
                          {v.dettaglio && <div className="muted" style={{ fontSize: '0.8rem' }}>{v.dettaglio}</div>}
                        </td>
                        <td title={v.esito != null ? `Codice ${v.esito}` : undefined}>
                          {esito ? (
                            <>
                              <Badge color={esito.colore}>{esito.testo}</Badge>
                              {esito.motivo && <div className="muted" style={{ fontSize: '0.78rem' }}>{esito.motivo}</div>}
                            </>
                          ) : <span className="muted">—</span>}
                        </td>
                        <td className="muted">{v.indirizzoIp}</td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>
            <div className="paginazione">
              <span className="muted">
                {num(r.totaleElementi)} {r.totaleElementi === 1 ? 'evento' : 'eventi'} · pagina {r.pagina + 1} di {Math.max(1, r.totalePagine)}
              </span>
              <button onClick={() => setPagina(pagina - 1)} disabled={pagina === 0 || loading}>
                <Icona nome="indietro" /> Precedente
              </button>
              <button onClick={() => setPagina(pagina + 1)} disabled={pagina + 1 >= r.totalePagine || loading}>
                Successiva
              </button>
            </div>
          </>
        ) : (
          <Empty>Nessun evento nel periodo</Empty>
        )}
      </div>
    </>
  )
}
