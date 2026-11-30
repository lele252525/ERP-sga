import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api } from '../api/client'
import type { AzioneCodice, DistintaSintesi, GruppoDuplicati, LivelloArticolo, StatoDistinta, VoceCategoria } from '../api/types'
import { Alert, Badge, Empty, Field, Loading, PageHeader, Tabs } from '../components/ui'
import { usePuoScrivere } from '../context/TenantContext'
import { useApi } from '../utils/useApi'
import { TipoArticoloBadge } from './Articoli'
import { FiltroCategoria } from '../components/Categorie'
import { parametriCategoria } from '../utils/categorie'

const STATI_DISTINTA: Record<StatoDistinta, [string, string]> = {
  BOZZA: ['orange', 'bozza'],
  RILASCIATA: ['green', 'attiva'],
  OBSOLETA: ['', 'obsoleta'],
}

/** Stato della versione: bozza (si modifica), attiva (rilasciata, una per articolo), obsoleta (sostituita). */
export function StatoDistintaBadge({ stato }: { stato: StatoDistinta }) {
  const [colore, testo] = STATI_DISTINTA[stato]
  return <Badge color={colore}>{testo}</Badge>
}

const AZIONI: Record<AzioneCodice, [string, string]> = {
  PRODURRE: ['viola', 'produrre'],
  ACQUISTARE: ['orange', 'acquistare'],
  FANTASMA: ['magenta', 'fantasma'],
  PIANIFICAZIONE: ['', 'pianificazione'],
}

/** Cosa fare di un codice nei calcoli: produrre (ha distinta), acquistare, fantasma (si esplode), pianificazione (fittizio). */
export function AzioneBadge({ azione }: { azione: AzioneCodice }) {
  const [colore, testo] = AZIONI[azione]
  return <Badge color={colore}>{testo}</Badge>
}

/** Etichette di una distinta: configurabile (varianti, accessori, parametri) e di pianificazione (codice fittizio). */
export function TipoDistintaBadge({ d }: { d: { configurabile?: boolean; pianificazione?: boolean } }) {
  return (
    <>
      {d.configurabile && <Badge color="blue">configurabile</Badge>}{' '}
      {d.pianificazione && <Badge>pianificazione</Badge>}
    </>
  )
}

type Vista = 'distinte' | 'livelli' | 'duplicati'

export default function DistinteBase() {
  const puoScrivere = usePuoScrivere('DISTINTA_BASE')
  const navigate = useNavigate()
  const [vista, setVista] = useState<Vista>('distinte')

  return (
    <>
      <PageHeader title="Distinta base" subtitle="Composizione multilivello di prodotti finiti e semilavorati, costi e fabbisogni">
        {puoScrivere && (
        <button className="primary" onClick={() => navigate('/distinte-base/nuova')}>
          + Nuova distinta
        </button>
        )}
      </PageHeader>
      <Tabs<Vista>
        value={vista}
        onChange={setVista}
        tabs={[
          ['distinte', 'Distinte'],
          ['livelli', 'Livelli dei codici'],
          ['duplicati', 'Distinte uguali'],
        ]}
      />
      {vista === 'distinte' && <ElencoDistinte />}
      {vista === 'livelli' && <Livelli />}
      {vista === 'duplicati' && <Duplicati />}
    </>
  )
}

function ElencoDistinte() {
  const navigate = useNavigate()
  const [categoria, setCategoria] = useState('')
  const categorie = useApi(() => api.get<VoceCategoria[]>('/categorie-articoli/elenco'))
  const { data, error, loading } = useApi(() => api.get<DistintaSintesi[]>('/distinte-base', parametriCategoria(categoria)), [categoria])
  return (
    <div className="card">
      <div className="filters">
        <FiltroCategoria value={categoria} onChange={setCategoria} elenco={categorie.data ?? []} />
      </div>
      {error && <Alert>{error}</Alert>}
      {loading && !data ? (
        <Loading />
      ) : data && data.length > 0 ? (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Articolo</th>
                <th>Descrizione</th>
                <th>Tipo</th>
                <th>Categoria</th>
                <th>Versione</th>
                <th className="num">Componenti</th>
                <th className="num">Fasi</th>
                <th>Stato</th>
              </tr>
            </thead>
            <tbody>
              {data.map((d) => (
                <tr key={d.id} className="clickable" onClick={() => navigate(`/distinte-base/${d.id}`)}>
                  <td><strong>{d.articoloCodice}</strong></td>
                  <td>{d.articoloDescrizione}{d.descrizione && <div className="muted">{d.descrizione}</div>}</td>
                  <td><TipoArticoloBadge tipo={d.articoloTipo} /></td>
                  <td className="muted">{d.categoria ?? '—'}</td>
                  <td>v{d.versione}</td>
                  <td className="num">{d.numeroComponenti}</td>
                  <td className="num">{d.numeroFasi || <span className="muted">—</span>}</td>
                  <td><StatoDistintaBadge stato={d.stato ?? (d.attiva ? 'RILASCIATA' : 'BOZZA')} /> <TipoDistintaBadge d={d} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : (
        <Empty>{categoria ? 'Nessuna distinta base in questa categoria' : 'Nessuna distinta base definita'}</Empty>
      )}
    </div>
  )
}

/** Low-level code: ogni codice delle distinte in uso con il livello più basso a cui compare. */
function Livelli() {
  const { data, error, loading } = useApi(() => api.get<LivelloArticolo[]>('/distinte-base/livelli'))
  const [q, setQ] = useState('')
  const filtro = q.trim().toUpperCase()
  const righe = (data ?? []).filter((l) => !filtro || l.codice.toUpperCase().includes(filtro) || l.descrizione.toUpperCase().includes(filtro))
  return (
    <div className="card">
      <div className="filters">
        <Field label="Cerca">
          <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Codice o descrizione" />
        </Field>
      </div>
      {error && <Alert>{error}</Alert>}
      {loading ? <Loading /> : righe.length === 0 ? <Empty>Nessun codice nelle distinte in uso</Empty> : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th className="num" title="Livello più basso a cui il codice compare: 0 = prodotto che nessun altro contiene">Livello</th>
                <th>Codice</th>
                <th>Tipo</th>
                <th></th>
                <th className="num" title="Quanti articoli diversi lo contengono direttamente">Padri</th>
              </tr>
            </thead>
            <tbody>
              {righe.map((l) => (
                <tr key={l.articoloId}>
                  <td className="num"><strong>{l.livello}</strong></td>
                  <td>{l.codice} — {l.descrizione}</td>
                  <td><TipoArticoloBadge tipo={l.tipo} /></td>
                  <td>
                    {l.haDistinta && <Badge color="blue">ha distinta</Badge>}{' '}
                    {l.fantasma && <Badge color="magenta">fantasma</Badge>}
                  </td>
                  <td className="num">{l.numeroPadri || <span className="muted">—</span>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <p className="muted" style={{ fontSize: '0.8rem' }}>
        Un codice usato a più livelli prende il livello più basso a cui compare: è l'ordine in cui si calcolano i fabbisogni, dopo
        tutti i suoi padri. Sono considerate solo le versioni attive.
      </p>
    </div>
  )
}

/** Distinte attive con gli stessi componenti e quantità: candidate alla standardizzazione. */
function Duplicati() {
  const { data, error, loading } = useApi(() => api.get<GruppoDuplicati[]>('/distinte-base/duplicati'))
  return (
    <div className="card">
      {error && <Alert>{error}</Alert>}
      {loading ? <Loading /> : !data || data.length === 0 ? <Empty>Nessuna distinta uguale a un'altra</Empty> : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Gruppo</th>
                <th>Distinte uguali</th>
                <th className="num">Componenti</th>
              </tr>
            </thead>
            <tbody>
              {data.map((g, i) => (
                <tr key={i}>
                  <td className="muted">{i + 1}</td>
                  <td>
                    {g.distinte.map((d) => (
                      <div key={d.distintaId}><Link to={`/distinte-base/${d.distintaId}`}>{d.codice} v{d.versione}</Link> — {d.descrizione}</div>
                    ))}
                  </td>
                  <td className="num">{g.numeroComponenti}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <p className="muted" style={{ fontSize: '0.8rem' }}>
        Distinte attive con gli stessi componenti e le stesse quantità: si può tenerne una sola (standardizzazione) e usare lo stesso
        codice al posto degli altri.
      </p>
    </div>
  )
}
