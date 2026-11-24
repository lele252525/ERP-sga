import { useNavigate } from 'react-router'
import { api } from '../api/client'
import type { DistintaSintesi } from '../api/types'
import { Alert, Badge, Empty, Loading, PageHeader } from '../components/ui'
import { usePuoScrivere } from '../context/TenantContext'
import { useApi } from '../utils/useApi'
import { TipoArticoloBadge } from './Articoli'

export default function DistinteBase() {
  const puoScrivere = usePuoScrivere('DISTINTA_BASE')
  const navigate = useNavigate()
  const { data, error, loading } = useApi(() => api.get<DistintaSintesi[]>('/distinte-base'))

  return (
    <>
      <PageHeader title="Distinta base" subtitle="Composizione multilivello di prodotti finiti e semilavorati, costi e fabbisogni">
        {puoScrivere && (
        <button className="primary" onClick={() => navigate('/distinte-base/nuova')}>
          + Nuova distinta
        </button>
        )}
      </PageHeader>
      <div className="card">
        {error && <Alert>{error}</Alert>}
        {loading ? (
          <Loading />
        ) : data && data.length > 0 ? (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Articolo</th>
                  <th>Descrizione</th>
                  <th>Tipo</th>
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
                    <td>v{d.versione}</td>
                    <td className="num">{d.numeroComponenti}</td>
                    <td className="num">{d.numeroFasi || <span className="muted">—</span>}</td>
                    <td>{d.attiva ? <Badge color="green">attiva</Badge> : <Badge>non attiva</Badge>}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <Empty>Nessuna distinta base definita</Empty>
        )}
      </div>
    </>
  )
}
