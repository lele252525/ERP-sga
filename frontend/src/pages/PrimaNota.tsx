import { useState } from 'react'
import { api } from '../api/client'
import type { Conto, PrimaNota as PrimaNotaDto, SaldoLiquidita } from '../api/types'
import { Alert, Empty, Field, Loading, Modal, PageHeader, CampoNumero } from '../components/ui'
import { usePuoScrivere } from '../context/TenantContext'
import { data, etichetta, euro, inizioMese, oggi } from '../utils/format'
import { useApi, useInvio } from '../utils/useApi'

export default function PrimaNota() {
  const puoScrivere = usePuoScrivere('CONTABILITA')
  const [dal, setDal] = useState(inizioMese())
  const [al, setAl] = useState(oggi())
  const [contoId, setContoId] = useState('')
  const [nuovo, setNuovo] = useState(false)
  const [versione, setVersione] = useState(0)
  const conti = useApi(() => api.get<Conto[]>('/contabilita/conti'))
  const saldi = useApi(() => api.get<SaldoLiquidita[]>('/prima-nota/saldi'), [versione])
  const { data: pn, error, loading } = useApi(() => api.get<PrimaNotaDto>('/prima-nota', { dal, al, contoId }), [dal, al, contoId, versione])
  const liquidita = conti.data?.filter((c) => c.liquidita) ?? []

  return (
    <>
      <PageHeader title="Prima nota" subtitle="Movimenti di cassa e banca: incassi, pagamenti, spese e giroconti">
        {puoScrivere && <button className="primary" onClick={() => setNuovo(true)}>+ Nuovo movimento</button>}
      </PageHeader>

      <div className="grid grid-4" style={{ marginBottom: 18 }}>
        {saldi.data?.map((s) => (
          <div className="kpi" key={s.contoId}>
            <div className="label">{s.descrizione}</div>
            <div className={`value ${s.saldo < 0 ? 'neg' : ''}`}>{euro(s.saldo)}</div>
            <div className="hint">Saldo ad oggi · conto {s.codice}</div>
          </div>
        ))}
      </div>

      <div className="card">
        <div className="filters">
          <Field label="Dal"><input type="date" value={dal} onChange={(e) => setDal(e.target.value)} /></Field>
          <Field label="Al"><input type="date" value={al} onChange={(e) => setAl(e.target.value)} /></Field>
          <Field label="Conto">
            <select value={contoId} onChange={(e) => setContoId(e.target.value)}>
              <option value="">Cassa e banche</option>
              {liquidita.map((c) => <option key={c.id} value={c.id}>{c.codice} {c.descrizione}</option>)}
            </select>
          </Field>
        </div>
        {error && <Alert>{error}</Alert>}
        {loading && !pn ? <Loading /> : pn && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Data</th>
                  <th>Prot.</th>
                  <th>Descrizione</th>
                  <th>Conto</th>
                  <th>Contropartita</th>
                  <th className="num">Entrate</th>
                  <th className="num">Uscite</th>
                  <th className="num">Saldo</th>
                </tr>
              </thead>
              <tbody>
                <tr>
                  <td colSpan={7} className="muted">Saldo iniziale al {data(pn.dal)}</td>
                  <td className="num">{euro(pn.saldoIniziale)}</td>
                </tr>
                {pn.movimenti.map((m, i) => (
                  <tr key={i}>
                    <td>{data(m.data)}</td>
                    <td className="muted">{m.numero}</td>
                    <td>{m.descrizione}<div className="muted" style={{ fontSize: '0.75rem' }}>{etichetta(m.causale)}{m.soggetto ? ` · ${m.soggetto}` : ''}</div></td>
                    <td>{m.contoDescrizione}</td>
                    <td className="muted">{m.contropartita}</td>
                    <td className="num pos">{m.entrata ? euro(m.entrata) : ''}</td>
                    <td className="num neg">{m.uscita ? euro(m.uscita) : ''}</td>
                    <td className="num">{euro(m.saldoProgressivo)}</td>
                  </tr>
                ))}
              </tbody>
              <tfoot>
                <tr>
                  <td colSpan={5}>Totali periodo</td>
                  <td className="num">{euro(pn.totaleEntrate)}</td>
                  <td className="num">{euro(pn.totaleUscite)}</td>
                  <td className="num">{euro(pn.saldoFinale)}</td>
                </tr>
              </tfoot>
            </table>
            {pn.movimenti.length === 0 && <Empty>Nessun movimento nel periodo</Empty>}
          </div>
        )}
      </div>

      {nuovo && (
        <NuovoMovimento
          conti={conti.data ?? []}
          onClose={() => setNuovo(false)}
          onSaved={() => {
            setNuovo(false)
            setVersione((v) => v + 1)
          }}
        />
      )}
    </>
  )
}

function NuovoMovimento({ conti, onClose, onSaved }: { conti: Conto[]; onClose: () => void; onSaved: () => void }) {
  // Il backend rifiuta i conti disattivati: non li proponiamo
  const liquidita = conti.filter((c) => c.liquidita && c.attivo !== false)
  const [m, setM] = useState({
    data: oggi(),
    verso: 'USCITA' as 'ENTRATA' | 'USCITA',
    contoLiquiditaId: '',
    contropartitaId: '',
    importo: 0,
    descrizione: '',
    numeroDocumento: '',
  })
  const { occupato, errore, esegui } = useInvio()
  // Finché l'utente non sceglie vale il primo conto di liquidità (i conti possono arrivare dopo l'apertura)
  const contoLiquiditaId = m.contoLiquiditaId || (liquidita[0]?.id ? String(liquidita[0].id) : '')
  const contropartite = conti.filter((c) => c.attivo !== false && String(c.id) !== contoLiquiditaId)

  const salva = async () => {
    const ok = await esegui(() =>
      api.post('/prima-nota/movimenti', {
        ...m,
        contoLiquiditaId: contoLiquiditaId ? Number(contoLiquiditaId) : null,
        contropartitaId: m.contropartitaId ? Number(m.contropartitaId) : null,
      }),
    )
    if (ok) onSaved()
  }

  return (
    <Modal title="Nuovo movimento di prima nota" onClose={onClose}>
      {errore && <Alert>{errore}</Alert>}
      <p className="muted" style={{ marginTop: 0 }}>
        Per incassare una fattura usa il pulsante "Registra incasso" nella fattura; per pagare un fornitore usa "Fatture d'acquisto".
      </p>
      <div className="grid grid-2">
        <Field label="Tipo">
          <select value={m.verso} onChange={(e) => setM({ ...m, verso: e.target.value as 'ENTRATA' | 'USCITA' })}>
            <option value="USCITA">Uscita (spesa, pagamento, prelievo)</option>
            <option value="ENTRATA">Entrata (incasso, versamento, finanziamento)</option>
          </select>
        </Field>
        <Field label="Data"><input type="date" value={m.data} onChange={(e) => setM({ ...m, data: e.target.value })} /></Field>
        <Field label="Cassa / banca *">
          <select value={contoLiquiditaId} onChange={(e) => setM({ ...m, contoLiquiditaId: e.target.value })}>
            {liquidita.length === 0 && <option value="">Nessun conto di cassa/banca</option>}
            {liquidita.map((c) => <option key={c.id} value={c.id}>{c.codice} {c.descrizione}</option>)}
          </select>
        </Field>
        <Field label="Contropartita (conto) *">
          <select value={m.contropartitaId} onChange={(e) => setM({ ...m, contropartitaId: e.target.value })}>
            <option value="">Seleziona…</option>
            {contropartite.map((c) => <option key={c.id} value={c.id}>{c.codice} {c.descrizione}</option>)}
          </select>
        </Field>
        <Field label="Importo *"><CampoNumero step="0.01" min="0" value={m.importo} onChange={(v) => setM({ ...m, importo: v })} /></Field>
        <Field label="N. documento"><input value={m.numeroDocumento} onChange={(e) => setM({ ...m, numeroDocumento: e.target.value })} /></Field>
      </div>
      <Field label="Descrizione *" style={{ marginTop: 12 }}>
        <input value={m.descrizione} onChange={(e) => setM({ ...m, descrizione: e.target.value })} placeholder="Es. Pagamento bolletta energia elettrica" />
      </Field>
      <div className="form-actions">
        <button onClick={onClose}>Annulla</button>
        <button className="primary" onClick={salva} disabled={occupato}>Registra</button>
      </div>
    </Modal>
  )
}
