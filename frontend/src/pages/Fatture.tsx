import { useState } from 'react'
import { useNavigate } from 'react-router'
import { api } from '../api/client'
import type { FatturaSintesi, StatoFattura } from '../api/types'
import { Alert, Badge, CampoNumero, Empty, Field, Loading, PageHeader, StatoBadge } from '../components/ui'
import { usePuoScrivere } from '../context/TenantContext'
import { data, etichetta, euro } from '../utils/format'
import { useApi, useDebounce } from '../utils/useApi'

const STATI: StatoFattura[] = ['BOZZA', 'EMESSA', 'INVIATA', 'CONSEGNATA', 'NON_CONSEGNATA', 'SCARTATA']

export default function Fatture() {
  const puoScrivere = usePuoScrivere('FATTURAZIONE')
  const navigate = useNavigate()
  const [anno, setAnno] = useState(() => new Date().getFullYear())
  const [stato, setStato] = useState('')
  const [q, setQ] = useState('')
  const annoFiltro = useDebounce(anno)
  const qFiltro = useDebounce(q)
  const { data: fatture, error, loading } = useApi(
    () => api.get<FatturaSintesi[]>('/fatture', { anno: annoFiltro || null, stato, q: qFiltro }),
    [annoFiltro, stato, qFiltro],
  )
  const totale = (k: 'imponibile' | 'iva' | 'totale' | 'residuo') =>
    fatture?.reduce((s, f) => s + (f.tipoDocumento === 'TD04' ? -f[k] : f[k]), 0) ?? 0

  return (
    <>
      <PageHeader title="Fatturazione elettronica" subtitle="Fatture e note di credito in formato FatturaPA (FPR12) verso lo SDI">
        {puoScrivere && <button className="primary" onClick={() => navigate('/fatture/nuova')}>+ Nuova fattura</button>}
      </PageHeader>
      <div className="card">
        <div className="filters">
          <Field label="Anno"><CampoNumero value={anno} onChange={setAnno} placeholder="Tutti" style={{ width: 100 }} /></Field>
          <Field label="Stato">
            <select value={stato} onChange={(e) => setStato(e.target.value)}>
              <option value="">Tutti</option>
              {STATI.map((s) => <option key={s} value={s}>{etichetta(s)}</option>)}
            </select>
          </Field>
          <Field label="Cerca"><input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Cliente o causale" /></Field>
        </div>
        {error && <Alert>{error}</Alert>}
        {loading && !fatture ? <Loading /> : fatture && fatture.length > 0 ? (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Numero</th>
                  <th>Data</th>
                  <th>Tipo</th>
                  <th>Cliente</th>
                  <th className="num">Imponibile</th>
                  <th className="num">IVA</th>
                  <th className="num">Totale</th>
                  <th className="num">Da incassare</th>
                  <th>Stato</th>
                </tr>
              </thead>
              <tbody>
                {fatture.map((f) => (
                  <tr key={f.id} className="clickable" onClick={() => navigate(`/fatture/${f.id}`)}>
                    <td><strong>{f.numero ?? <span className="muted">—</span>}</strong></td>
                    <td>{data(f.data)}</td>
                    <td>{f.tipoDocumento === 'TD04' ? <Badge color="orange">Nota credito</Badge> : f.tipoDocumento}</td>
                    <td>{f.cliente}</td>
                    <td className="num">{euro(f.imponibile)}</td>
                    <td className="num">{euro(f.iva)}</td>
                    <td className="num">{euro(f.totale)}</td>
                    <td className={`num ${f.residuo > 0 ? 'neg' : ''}`}>{f.stato === 'BOZZA' ? '' : f.residuo > 0 ? euro(f.residuo) : 'incassata'}</td>
                    <td><StatoBadge stato={f.stato} /></td>
                  </tr>
                ))}
              </tbody>
              <tfoot>
                <tr>
                  <td colSpan={4}>Totali (note di credito sottratte)</td>
                  <td className="num">{euro(totale('imponibile'))}</td>
                  <td className="num">{euro(totale('iva'))}</td>
                  <td className="num">{euro(totale('totale'))}</td>
                  <td className="num">{euro(totale('residuo'))}</td>
                  <td></td>
                </tr>
              </tfoot>
            </table>
          </div>
        ) : <Empty>Nessuna fattura</Empty>}
      </div>
    </>
  )
}
