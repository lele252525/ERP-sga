import { useState } from 'react'
import { api } from '../api/client'
import type { Conto, FatturaAcquisto, Soggetto } from '../api/types'
import { Alert, Empty, Field, Loading, Modal, PageHeader, Icona, CampoNumero } from '../components/ui'
import { usePuoScrivere } from '../context/TenantContext'
import { data, euro, oggi } from '../utils/format'
import { useApi, useInvio } from '../utils/useApi'
import { ALIQUOTA_PREDEFINITA, NATURE_IVA } from '../utils/costanti'

interface RigaIva {
  /** null = campo vuoto, vale ALIQUOTA_PREDEFINITA */
  aliquota: number | null
  natura: string
  imponibile: number
}

export default function FattureAcquisto() {
  const puoScrivere = usePuoScrivere('CONTABILITA')
  const [soloDaPagare, setSoloDaPagare] = useState(false)
  const [nuova, setNuova] = useState(false)
  const [pagamento, setPagamento] = useState<FatturaAcquisto | null>(null)
  const conti = useApi(() => api.get<Conto[]>('/contabilita/conti'))
  const { data: fatture, error, loading, reload } = useApi(
    () => api.get<FatturaAcquisto[]>('/prima-nota/fatture-acquisto', { soloDaPagare }),
    [soloDaPagare],
  )

  return (
    <>
      <PageHeader title="Fatture d'acquisto" subtitle="Registrazione delle fatture dei fornitori (registro IVA acquisti) e relativi pagamenti">
        {puoScrivere && <button className="primary" onClick={() => setNuova(true)}>+ Registra fattura fornitore</button>}
      </PageHeader>
      <div className="card">
        <div className="filters">
          <label className="check"><input type="checkbox" checked={soloDaPagare} onChange={(e) => setSoloDaPagare(e.target.checked)} /> Solo da pagare</label>
        </div>
        {error && <Alert>{error}</Alert>}
        {loading && !fatture ? <Loading /> : fatture && fatture.length > 0 ? (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Prot.</th>
                  <th>Data reg.</th>
                  <th>Fornitore</th>
                  <th>Documento</th>
                  <th className="num">Imponibile</th>
                  <th className="num">IVA</th>
                  <th className="num">Totale</th>
                  <th className="num">Residuo</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                {fatture.map((f) => (
                  <tr key={f.registrazioneId}>
                    <td className="muted">{f.numeroProtocollo}</td>
                    <td>{data(f.dataRegistrazione)}</td>
                    <td>{f.fornitore}</td>
                    <td>n. {f.numeroDocumento} del {data(f.dataDocumento)}</td>
                    <td className="num">{euro(f.imponibile)}</td>
                    <td className="num">{euro(f.imposta)}</td>
                    <td className="num">{euro(f.totale)}</td>
                    <td className={`num ${f.residuo > 0 ? 'neg' : 'pos'}`}>{f.residuo > 0 ? euro(f.residuo) : 'pagata'}</td>
                    <td>{puoScrivere && f.residuo > 0 && <button className="small" onClick={() => setPagamento(f)}>Paga</button>}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : <Empty>Nessuna fattura d'acquisto registrata</Empty>}
      </div>

      {nuova && (
        <NuovaFatturaAcquisto conti={conti.data ?? []} onClose={() => setNuova(false)} onSaved={() => { setNuova(false); reload() }} />
      )}
      {pagamento && (
        <PagamentoModal fattura={pagamento} conti={conti.data ?? []} onClose={() => setPagamento(null)} onSaved={() => { setPagamento(null); reload() }} />
      )}
    </>
  )
}

function NuovaFatturaAcquisto({ conti, onClose, onSaved }: { conti: Conto[]; onClose: () => void; onSaved: () => void }) {
  const fornitori = useApi(() => api.get<Soggetto[]>('/soggetti', { ruolo: 'FORNITORE' }))
  const [f, setF] = useState({ fornitoreId: '', numeroDocumento: '', dataDocumento: oggi(), dataRegistrazione: oggi(), contoCostoId: '', descrizione: '' })
  const [righe, setRighe] = useState<RigaIva[]>([{ aliquota: null, natura: '', imponibile: 0 }])
  const { occupato, errore, esegui } = useInvio()
  const contiCosto = conti.filter((c) => c.tipo === 'COSTO' || (c.tipo === 'ATTIVITA' && !c.liquidita && !c.ruoloSistema))
  const aliquotaDi = (r: RigaIva) => r.aliquota ?? ALIQUOTA_PREDEFINITA
  const imposta = (r: RigaIva) => Math.round(r.imponibile * aliquotaDi(r)) / 100
  const totale = righe.reduce((s, r) => s + r.imponibile + imposta(r), 0)

  const salva = async () => {
    const ok = await esegui(() =>
      api.post('/prima-nota/fatture-acquisto', {
        ...f,
        fornitoreId: f.fornitoreId ? Number(f.fornitoreId) : null,
        contoCostoId: f.contoCostoId ? Number(f.contoCostoId) : null,
        castelletto: righe.map((r) => ({ aliquota: aliquotaDi(r), natura: aliquotaDi(r) > 0 ? null : r.natura || null, imponibile: r.imponibile })),
      }),
    )
    if (ok) onSaved()
  }

  return (
    <Modal title="Registra fattura fornitore" onClose={onClose} wide>
      {errore && <Alert>{errore}</Alert>}
      <div className="grid grid-3">
        <Field label="Fornitore *">
          <select value={f.fornitoreId} onChange={(e) => setF({ ...f, fornitoreId: e.target.value })}>
            <option value="">Seleziona…</option>
            {fornitori.data?.filter((s) => s.attivo !== false).map((s) => <option key={s.id} value={s.id}>{s.nomeVisualizzato}</option>)}
          </select>
        </Field>
        <Field label="Numero documento *"><input value={f.numeroDocumento} placeholder="es. FA-2026/118" onChange={(e) => setF({ ...f, numeroDocumento: e.target.value })} /></Field>
        <Field label="Data documento *"><input type="date" value={f.dataDocumento} onChange={(e) => setF({ ...f, dataDocumento: e.target.value })} /></Field>
        <Field label="Data registrazione"><input type="date" value={f.dataRegistrazione} onChange={(e) => setF({ ...f, dataRegistrazione: e.target.value })} /></Field>
        <Field label="Conto di costo">
          <select value={f.contoCostoId} onChange={(e) => setF({ ...f, contoCostoId: e.target.value })}>
            <option value="">Acquisti materie prime e merci (predefinito)</option>
            {contiCosto.map((c) => <option key={c.id} value={c.id}>{c.codice} {c.descrizione}</option>)}
          </select>
        </Field>
        <Field label="Descrizione"><input value={f.descrizione} placeholder="es. Acquisto legname" onChange={(e) => setF({ ...f, descrizione: e.target.value })} /></Field>
      </div>
      <div className="card-header" style={{ marginTop: 18 }}>
        <h3>Castelletto IVA</h3>
        <button className="small" onClick={() => setRighe([...righe, { aliquota: null, natura: '', imponibile: 0 }])}>+ Aliquota</button>
      </div>
      <table>
        <thead><tr><th className="num">Imponibile</th><th className="num">Aliquota %</th><th>Natura</th><th className="num">Imposta</th><th></th></tr></thead>
        <tbody>
          {righe.map((r, i) => (
            <tr key={i}>
              <td><CampoNumero step="0.01" value={r.imponibile} onChange={(v) => setRighe(righe.map((x, j) => (j === i ? { ...x, imponibile: v } : x)))} /></td>
              <td><CampoNumero facoltativo placeholder={String(ALIQUOTA_PREDEFINITA)} title={`Vuoto = ${ALIQUOTA_PREDEFINITA}%`} step="0.01" min="0" value={r.aliquota} onChange={(v) => setRighe(righe.map((x, j) => (j === i ? { ...x, aliquota: v } : x)))} /></td>
              <td>
                <select value={r.natura} disabled={aliquotaDi(r) > 0} onChange={(e) => setRighe(righe.map((x, j) => (j === i ? { ...x, natura: e.target.value } : x)))}>
                  <option value="">—</option>
                  {NATURE_IVA.map((n) => <option key={n} value={n}>{n}</option>)}
                </select>
              </td>
              <td className="num">{euro(imposta(r))}</td>
              <td>{righe.length > 1 && <button className="danger small" onClick={() => setRighe(righe.filter((_, j) => j !== i))} aria-label="Elimina" title="Elimina"><Icona nome="elimina" /></button>}</td>
            </tr>
          ))}
        </tbody>
        <tfoot><tr><td colSpan={3}>Totale documento</td><td className="num">{euro(totale)}</td><td></td></tr></tfoot>
      </table>
      <div className="form-actions">
        <button onClick={onClose}>Annulla</button>
        <button className="primary" onClick={salva} disabled={occupato}>Registra</button>
      </div>
    </Modal>
  )
}

function PagamentoModal({ fattura, conti, onClose, onSaved }: { fattura: FatturaAcquisto; conti: Conto[]; onClose: () => void; onSaved: () => void }) {
  // Importo vuoto = intero residuo (mostrato come segnaposto)
  const [p, setP] = useState({ data: oggi(), importo: null as number | null, contoLiquiditaId: '', descrizione: '' })
  const { occupato, errore, esegui } = useInvio()
  const salva = async () => {
    const ok = await esegui(() =>
      api.post(`/prima-nota/fatture-acquisto/${fattura.registrazioneId}/pagamenti`, {
        ...p,
        importo: p.importo ?? fattura.residuo,
        contoLiquiditaId: p.contoLiquiditaId ? Number(p.contoLiquiditaId) : null,
      }),
    )
    if (ok) onSaved()
  }
  return (
    <Modal title={`Pagamento a ${fattura.fornitore}`} onClose={onClose}>
      {errore && <Alert>{errore}</Alert>}
      <p>Fattura n. {fattura.numeroDocumento} del {data(fattura.dataDocumento)} — residuo {euro(fattura.residuo)}</p>
      <div className="grid grid-2">
        <Field label="Data"><input type="date" value={p.data} onChange={(e) => setP({ ...p, data: e.target.value })} /></Field>
        <Field label="Importo (vuoto = intero residuo)"><CampoNumero facoltativo placeholder={euro(fattura.residuo)} step="0.01" min="0" value={p.importo} onChange={(v) => setP({ ...p, importo: v })} /></Field>
        <Field label="Da conto">
          <select value={p.contoLiquiditaId} onChange={(e) => setP({ ...p, contoLiquiditaId: e.target.value })}>
            <option value="">Banca (predefinito)</option>
            {conti.filter((c) => c.liquidita && c.attivo !== false).map((c) => <option key={c.id} value={c.id}>{c.codice} {c.descrizione}</option>)}
          </select>
        </Field>
        <Field label="Descrizione"><input value={p.descrizione} onChange={(e) => setP({ ...p, descrizione: e.target.value })} /></Field>
      </div>
      <div className="form-actions">
        <button onClick={onClose}>Annulla</button>
        <button className="success" onClick={salva} disabled={occupato}>Registra pagamento</button>
      </div>
    </Modal>
  )
}
