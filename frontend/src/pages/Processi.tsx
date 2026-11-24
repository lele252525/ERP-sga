import { useState } from 'react'
import { api } from '../api/client'
import type { Processo } from '../api/types'
import { Alert, Badge, Empty, Field, Loading, Modal, PageHeader, CampoNumero } from '../components/ui'
import { usePuoScrivere } from '../context/TenantContext'
import { euro } from '../utils/format'
import { useApi, useDebounce, useInvio } from '../utils/useApi'

const nuovo = (): Processo => ({
  codice: '',
  descrizione: '',
  reparto: '',
  esterno: false,
  costoOrario: 0,
  costoPezzo: 0,
  attivo: true,
  note: '',
})

/** Costo che conta per il processo: orario se interno, per pezzo se esterno (terzista). */
export function CostoProcesso({ p }: { p: Processo }) {
  return <>{p.esterno ? `${euro(p.costoPezzo)} / pz` : `${euro(p.costoOrario)} / h`}</>
}

export default function Processi() {
  const puoScrivere = usePuoScrivere('PROCESSI')
  const [q, setQ] = useState('')
  const [reparto, setReparto] = useState('')
  const [tipo, setTipo] = useState('')
  const qFiltro = useDebounce(q)
  const { data, error, loading, reload } = useApi(
    () => api.get<Processo[]>('/processi', { q: qFiltro, reparto, esterno: tipo === '' ? null : tipo === 'ESTERNO' }),
    [qFiltro, reparto, tipo],
  )
  const reparti = useApi(() => api.get<string[]>('/processi/reparti'))
  const [modifica, setModifica] = useState<Processo | null>(null)

  return (
    <>
      <PageHeader title="Processi" subtitle="Lavorazioni interne (costo orario) ed esterne presso terzisti (costo per pezzo) usate nei cicli delle distinte base">
        {puoScrivere && (
        <button className="primary" onClick={() => setModifica(nuovo())}>
          + Nuovo processo
        </button>
        )}
      </PageHeader>

      <div className="card">
        <div className="filters">
          <Field label="Cerca">
            <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Codice o descrizione" />
          </Field>
          <Field label="Reparto">
            <select value={reparto} onChange={(e) => setReparto(e.target.value)}>
              <option value="">Tutti</option>
              {reparti.data?.map((r) => <option key={r} value={r}>{r}</option>)}
            </select>
          </Field>
          <Field label="Tipo">
            <select value={tipo} onChange={(e) => setTipo(e.target.value)}>
              <option value="">Tutti</option>
              <option value="INTERNO">Interni</option>
              <option value="ESTERNO">Esterni (terzisti)</option>
            </select>
          </Field>
        </div>
        {error && <Alert>{error}</Alert>}
        {loading && !data ? (
          <Loading />
        ) : data && data.length > 0 ? (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Codice</th>
                  <th>Descrizione</th>
                  <th>Reparto</th>
                  <th>Tipo</th>
                  <th className="num">Costo</th>
                </tr>
              </thead>
              <tbody>
                {data.map((p) => (
                  <tr key={p.id} className="clickable" onClick={() => setModifica(p)}>
                    <td><strong>{p.codice}</strong></td>
                    <td>{p.descrizione} {!p.attivo && <Badge>disattivo</Badge>}</td>
                    <td>{p.reparto}</td>
                    <td>{p.esterno ? <Badge color="orange">esterno</Badge> : <Badge color="blue">interno</Badge>}</td>
                    <td className="num"><CostoProcesso p={p} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <Empty>Nessun processo trovato</Empty>
        )}
      </div>

      {modifica && (
        <ProcessoForm
          processo={modifica}
          reparti={reparti.data ?? []}
          onClose={() => setModifica(null)}
          onSaved={() => {
            setModifica(null)
            reload()
            reparti.reload()
          }}
        />
      )}
    </>
  )
}

function ProcessoForm({ processo, reparti, onClose, onSaved }: { processo: Processo; reparti: string[]; onClose: () => void; onSaved: () => void }) {
  const puoScrivere = usePuoScrivere('PROCESSI')
  const [p, setP] = useState<Processo>(processo)
  const { occupato, errore, esegui } = useInvio()
  const set = <K extends keyof Processo>(k: K, v: Processo[K]) => setP((prev) => ({ ...prev, [k]: v }))

  const salva = async () => {
    const ok = await esegui(() => (p.id ? api.put(`/processi/${p.id}`, p) : api.post('/processi', p)))
    if (ok) onSaved()
  }

  const elimina = async () => {
    if (!p.id || !confirm(`Eliminare il processo ${p.codice}?`)) return
    if (await esegui(() => api.del(`/processi/${p.id}`))) onSaved()
  }

  return (
    <Modal title={p.id ? `Processo ${processo.codice}` : 'Nuovo processo'} onClose={onClose}>
      {errore && <Alert>{errore}</Alert>}
      <fieldset className="senza-bordo" disabled={!puoScrivere}>
      <div className="grid grid-3">
        <Field label="Codice *">
          {/* Il backend salva il codice in maiuscolo: lo mostriamo già così */}
          <input value={p.codice} onChange={(e) => set('codice', e.target.value.toUpperCase())} maxLength={50} placeholder="es. TAGLIO" autoFocus />
        </Field>
        <div style={{ gridColumn: 'span 2' }}>
          <Field label="Descrizione *">
            <input value={p.descrizione} onChange={(e) => set('descrizione', e.target.value)} maxLength={500} placeholder="es. Taglio a misura" />
          </Field>
        </div>
      </div>
      <div className="grid grid-3" style={{ marginTop: 12, alignItems: 'end' }}>
        <Field label="Reparto">
          <input value={p.reparto ?? ''} onChange={(e) => set('reparto', e.target.value)} list="reparti-processi" maxLength={100} placeholder="es. Falegnameria" />
          <datalist id="reparti-processi">
            {reparti.map((r) => <option key={r} value={r} />)}
          </datalist>
        </Field>
        <label className="check">
          <input type="checkbox" checked={p.esterno} onChange={(e) => set('esterno', e.target.checked)} />
          Lavorazione esterna (terzista)
        </label>
        {p.esterno ? (
          <Field label="Costo per pezzo">
            <CampoNumero step="0.0001" min="0" value={p.costoPezzo} onChange={(v) => set('costoPezzo', v)} />
          </Field>
        ) : (
          <Field label="Costo orario">
            <CampoNumero step="0.01" min="0" value={p.costoOrario} onChange={(v) => set('costoOrario', v)} />
          </Field>
        )}
      </div>
      <p className="muted" style={{ fontSize: '0.8rem' }}>
        {p.esterno
          ? 'Nel ciclo della distinta il costo della fase è il costo per pezzo moltiplicato per la quantità.'
          : 'Nel ciclo della distinta il costo della fase è il costo orario applicato ai tempi di attrezzaggio (ripartito sul lotto) e di ciclo.'}
      </p>
      <div className="grid" style={{ marginTop: 12 }}>
        <label className="check">
          <input type="checkbox" checked={p.attivo} onChange={(e) => set('attivo', e.target.checked)} />
          Attivo
        </label>
        <Field label="Note">
          <textarea value={p.note ?? ''} onChange={(e) => set('note', e.target.value)} />
        </Field>
      </div>
      </fieldset>
      <div className="form-actions">
        {p.id && puoScrivere && (
          <button className="danger" onClick={elimina} disabled={occupato} style={{ marginRight: 'auto' }}>
            Elimina
          </button>
        )}
        <button onClick={onClose}>{puoScrivere ? 'Annulla' : 'Chiudi'}</button>
        {puoScrivere && (<button className="primary" onClick={salva} disabled={occupato}>Salva</button>)}
      </div>
    </Modal>
  )
}
