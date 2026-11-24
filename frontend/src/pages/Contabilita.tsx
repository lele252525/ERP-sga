import { Fragment, useState } from 'react'
import { api } from '../api/client'
import type { BilancioVerifica, CausaleContabile, Conto, LiquidazioneIva, Registrazione, RegistroIva, RigaRegistrazione, TipoConto } from '../api/types'
import { Alert, Badge, Empty, Field, Loading, Modal, PageHeader, Tabs, Icona, CampoNumero } from '../components/ui'
import { usePuoScrivere } from '../context/TenantContext'
import { data, etichetta, euro, inizioAnno, inizioMese, oggi, perc } from '../utils/format'
import { messaggioErrore, useApi, useDebounce, useInvio } from '../utils/useApi'

type Tab = 'registrazioni' | 'conti' | 'bilancio' | 'registri' | 'liquidazione'

export default function Contabilita() {
  const [tab, setTab] = useState<Tab>('registrazioni')
  return (
    <>
      <PageHeader title="Contabilità" subtitle="Partita doppia semplificata, piano dei conti, bilancio di verifica e IVA" />
      <Tabs<Tab>
        value={tab}
        onChange={setTab}
        tabs={[
          ['registrazioni', 'Registrazioni'],
          ['conti', 'Piano dei conti'],
          ['bilancio', 'Bilancio di verifica'],
          ['registri', 'Registri IVA'],
          ['liquidazione', 'Liquidazione IVA'],
        ]}
      />
      {tab === 'registrazioni' && <Registrazioni />}
      {tab === 'conti' && <PianoConti />}
      {tab === 'bilancio' && <Bilancio />}
      {tab === 'registri' && <RegistriIva />}
      {tab === 'liquidazione' && <Liquidazione />}
    </>
  )
}

// ------------------------------------------------------------------ registrazioni

const CAUSALI: CausaleContabile[] = ['FATTURA_VENDITA', 'NOTA_CREDITO_VENDITA', 'FATTURA_ACQUISTO', 'INCASSO', 'PAGAMENTO', 'GIROCONTO', 'GENERICA']

function Registrazioni() {
  const puoScrivere = usePuoScrivere('CONTABILITA')
  const [dal, setDal] = useState(inizioAnno())
  const [al, setAl] = useState(oggi())
  const [causale, setCausale] = useState('')
  const [nuova, setNuova] = useState(false)
  const [errore, setErrore] = useState<string | null>(null)
  const [aperta, setAperta] = useState<number | null>(null)
  const { data: righe, error, loading, reload } = useApi(() => api.get<Registrazione[]>('/contabilita/registrazioni', { dal, al, causale }), [dal, al, causale])

  const elimina = async (r: Registrazione) => {
    if (!confirm(`Eliminare la registrazione n. ${r.numero}/${r.anno}?`)) return
    try {
      await api.del(`/contabilita/registrazioni/${r.id}`)
      reload()
    } catch (e) {
      setErrore(messaggioErrore(e))
    }
  }

  return (
    <div className="card">
      <div className="filters">
        <Field label="Dal"><input type="date" value={dal} onChange={(e) => setDal(e.target.value)} /></Field>
        <Field label="Al"><input type="date" value={al} onChange={(e) => setAl(e.target.value)} /></Field>
        <Field label="Causale">
          <select value={causale} onChange={(e) => setCausale(e.target.value)}>
            <option value="">Tutte</option>
            {CAUSALI.map((c) => <option key={c} value={c}>{etichetta(c)}</option>)}
          </select>
        </Field>
        {puoScrivere && <div style={{ marginLeft: 'auto' }}><button className="primary" onClick={() => setNuova(true)}>+ Registrazione libera</button></div>}
      </div>
      {(error || errore) && <Alert onClose={() => setErrore(null)}>{error || errore}</Alert>}
      {loading && !righe ? <Loading /> : righe && righe.length > 0 ? (
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Prot.</th><th>Data</th><th>Causale</th><th>Descrizione</th><th className="num">Importo</th><th></th></tr>
            </thead>
            <tbody>
              {righe.map((r) => (
                <Fragment key={r.id}>
                  <tr className="clickable" onClick={() => setAperta(aperta === r.id ? null : r.id)}>
                    <td>{r.numero}/{r.anno}</td>
                    <td>{data(r.dataRegistrazione)}</td>
                    <td><Badge color={r.causale.includes('VENDITA') || r.causale === 'INCASSO' ? 'green' : r.causale.includes('ACQUISTO') || r.causale === 'PAGAMENTO' ? 'orange' : ''}>{etichetta(r.causale)}</Badge></td>
                    <td>{r.descrizione}</td>
                    <td className="num">{euro(r.totaleDare)}</td>
                    <td>
                      {puoScrivere && !r.causale.includes('VENDITA') && (
                        <button className="danger small" onClick={(e) => { e.stopPropagation(); void elimina(r) }} aria-label="Elimina" title="Elimina"><Icona nome="elimina" /></button>
                      )}
                    </td>
                  </tr>
                  {aperta === r.id && (
                    <tr>
                      <td></td>
                      <td colSpan={5}>
                        <table>
                          <thead><tr><th>Conto</th><th>Descrizione</th><th className="num">Dare</th><th className="num">Avere</th></tr></thead>
                          <tbody>
                            {r.righe.map((x) => (
                              <tr key={x.id}>
                                <td>{x.contoCodice} {x.contoDescrizione}</td>
                                <td className="muted">{x.descrizione}</td>
                                <td className="num">{x.dare ? euro(x.dare) : ''}</td>
                                <td className="num">{x.avere ? euro(x.avere) : ''}</td>
                              </tr>
                            ))}
                          </tbody>
                        </table>
                        {r.righeIva.length > 0 && (
                          <p className="muted">IVA: {r.righeIva.map((i) => `${i.registro} ${i.aliquota > 0 ? perc(i.aliquota) : i.natura} imponibile ${euro(i.imponibile)} imposta ${euro(i.imposta)}`).join(' · ')}</p>
                        )}
                      </td>
                    </tr>
                  )}
                </Fragment>
              ))}
            </tbody>
          </table>
        </div>
      ) : <Empty>Nessuna registrazione nel periodo</Empty>}
      {nuova && <NuovaRegistrazione onClose={() => setNuova(false)} onSaved={() => { setNuova(false); reload() }} />}
    </div>
  )
}

function NuovaRegistrazione({ onClose, onSaved }: { onClose: () => void; onSaved: () => void }) {
  const conti = useApi(() => api.get<Conto[]>('/contabilita/conti'))
  const [testata, setTestata] = useState({ dataRegistrazione: oggi(), causale: 'GENERICA', descrizione: '', numeroDocumento: '' })
  const [righe, setRighe] = useState<RigaRegistrazione[]>([
    { contoId: null, dare: 0, avere: 0 },
    { contoId: null, dare: 0, avere: 0 },
  ])
  const { occupato, errore, esegui } = useInvio()
  const dare = righe.reduce((s, r) => s + r.dare, 0)
  const avere = righe.reduce((s, r) => s + r.avere, 0)
  const quadrata = Math.abs(dare - avere) < 0.005 && dare > 0
  const setRiga = (i: number, p: Partial<RigaRegistrazione>) => setRighe(righe.map((r, j) => (j === i ? { ...r, ...p } : r)))

  const salva = async () => {
    if (await esegui(() => api.post('/contabilita/registrazioni', { ...testata, righe }))) onSaved()
  }

  return (
    <Modal title="Registrazione in partita doppia" onClose={onClose} wide>
      {errore && <Alert>{errore}</Alert>}
      <div className="grid grid-4">
        <Field label="Data"><input type="date" value={testata.dataRegistrazione} onChange={(e) => setTestata({ ...testata, dataRegistrazione: e.target.value })} /></Field>
        <Field label="Causale">
          <select value={testata.causale} onChange={(e) => setTestata({ ...testata, causale: e.target.value })}>
            <option value="GENERICA">Generica</option>
            <option value="GIROCONTO">Giroconto</option>
          </select>
        </Field>
        <div style={{ gridColumn: 'span 2' }}>
          <Field label="Descrizione *"><input value={testata.descrizione} placeholder="es. Rettifica di fine mese" onChange={(e) => setTestata({ ...testata, descrizione: e.target.value })} /></Field>
        </div>
      </div>
      <table style={{ marginTop: 16 }}>
        <thead><tr><th>Conto</th><th>Descrizione riga</th><th className="num">Dare</th><th className="num">Avere</th><th></th></tr></thead>
        <tbody>
          {righe.map((r, i) => (
            <tr key={i}>
              <td>
                <select value={r.contoId ?? ''} onChange={(e) => setRiga(i, { contoId: e.target.value ? Number(e.target.value) : null })}>
                  <option value="">Seleziona…</option>
                  {conti.data?.filter((c) => c.attivo !== false).map((c) => <option key={c.id} value={c.id}>{c.codice} {c.descrizione}</option>)}
                </select>
              </td>
              <td><input value={r.descrizione ?? ''} onChange={(e) => setRiga(i, { descrizione: e.target.value })} /></td>
              <td><CampoNumero step="0.01" min="0" value={r.dare} onChange={(v) => setRiga(i, { dare: v, avere: 0 })} /></td>
              <td><CampoNumero step="0.01" min="0" value={r.avere} onChange={(v) => setRiga(i, { avere: v, dare: 0 })} /></td>
              <td>{righe.length > 2 && <button className="danger small" onClick={() => setRighe(righe.filter((_, j) => j !== i))} aria-label="Elimina" title="Elimina"><Icona nome="elimina" /></button>}</td>
            </tr>
          ))}
        </tbody>
        <tfoot>
          <tr>
            <td><button className="small" onClick={() => setRighe([...righe, { contoId: null, dare: 0, avere: 0 }])}>+ Riga</button></td>
            <td className={quadrata ? 'pos' : 'neg'}>{quadrata ? 'Quadrata' : `Sbilancio ${euro(dare - avere)}`}</td>
            <td className="num">{euro(dare)}</td>
            <td className="num">{euro(avere)}</td>
            <td></td>
          </tr>
        </tfoot>
      </table>
      <div className="form-actions">
        <button onClick={onClose}>Annulla</button>
        <button className="primary" disabled={!quadrata || occupato} onClick={salva}>Registra</button>
      </div>
    </Modal>
  )
}

// ------------------------------------------------------------------ piano dei conti

const TIPI_CONTO: TipoConto[] = ['ATTIVITA', 'PASSIVITA', 'PATRIMONIO_NETTO', 'COSTO', 'RICAVO']

function PianoConti() {
  const puoScrivere = usePuoScrivere('CONTABILITA')
  const { data: conti, error, loading, reload } = useApi(() => api.get<Conto[]>('/contabilita/conti'))
  const [modifica, setModifica] = useState<Conto | null>(null)
  const { occupato, errore, setErrore, esegui } = useInvio()
  /** Apre (o chiude, con null) la finestra di modifica senza l'errore del tentativo precedente. */
  const apri = (c: Conto | null) => {
    setErrore(null)
    setModifica(c)
  }

  const salva = async () => {
    if (!modifica) return
    const ok = await esegui(() =>
      modifica.id ? api.put(`/contabilita/conti/${modifica.id}`, modifica) : api.post('/contabilita/conti', modifica),
    )
    if (ok) {
      apri(null)
      reload()
    }
  }

  return (
    <div className="card">
      <div className="card-header">
        <h2>Piano dei conti</h2>
        {puoScrivere && <button onClick={() => apri({ codice: '', descrizione: '', tipo: 'COSTO', liquidita: false, attivo: true })}>+ Nuovo conto</button>}
      </div>
      {error && <Alert>{error}</Alert>}
      {loading ? <Loading /> : (
        <table>
          <thead><tr><th>Codice</th><th>Descrizione</th><th>Tipo</th><th></th></tr></thead>
          <tbody>
            {conti?.map((c) => (
              <tr key={c.id} className="clickable" onClick={() => apri(c)}>
                <td><strong>{c.codice}</strong></td>
                <td>{c.descrizione}</td>
                <td>{etichetta(c.tipo)}</td>
                <td>
                  {c.liquidita && <Badge color="yellow">cassa/banca</Badge>} {c.ruoloSistema && <Badge color="blue">sistema</Badge>} {c.attivo === false && <Badge>disattivo</Badge>}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
      {modifica && (
        <Modal title={modifica.id ? `Conto ${modifica.codice}` : 'Nuovo conto'} onClose={() => apri(null)}>
          {errore && <Alert>{errore}</Alert>}
          {modifica.ruoloSistema && <Alert type="info">Conto di sistema ({etichetta(modifica.ruoloSistema)}): usato dalle registrazioni automatiche.</Alert>}
          <fieldset className="senza-bordo" disabled={!puoScrivere}>
          <div className="grid grid-2">
            <Field label="Codice *"><input value={modifica.codice} placeholder="es. 5.10" onChange={(e) => setModifica({ ...modifica, codice: e.target.value })} /></Field>
            <Field label="Tipo *">
              <select value={modifica.tipo} disabled={!!modifica.ruoloSistema} onChange={(e) => setModifica({ ...modifica, tipo: e.target.value as TipoConto })}>
                {TIPI_CONTO.map((t) => <option key={t} value={t}>{etichetta(t)}</option>)}
              </select>
            </Field>
          </div>
          <Field label="Descrizione *" style={{ marginTop: 12 }}><input value={modifica.descrizione} onChange={(e) => setModifica({ ...modifica, descrizione: e.target.value })} /></Field>
          <div className="grid grid-2" style={{ marginTop: 12 }}>
            <label className="check"><input type="checkbox" checked={!!modifica.liquidita} onChange={(e) => setModifica({ ...modifica, liquidita: e.target.checked })} /> Conto di cassa / banca (prima nota)</label>
            <label className="check"><input type="checkbox" checked={modifica.attivo !== false} disabled={!!modifica.ruoloSistema} onChange={(e) => setModifica({ ...modifica, attivo: e.target.checked })} /> Attivo</label>
          </div>
          </fieldset>
          <div className="form-actions">
            <button onClick={() => apri(null)}>{puoScrivere ? 'Annulla' : 'Chiudi'}</button>
            {puoScrivere && <button className="primary" onClick={salva} disabled={occupato}>Salva</button>}
          </div>
        </Modal>
      )}
    </div>
  )
}

// ------------------------------------------------------------------ bilancio

function Bilancio() {
  const [dal, setDal] = useState(inizioAnno())
  const [al, setAl] = useState(oggi())
  const { data: b, error, loading } = useApi(() => api.get<BilancioVerifica>('/contabilita/bilancio-verifica', { dal, al }), [dal, al])

  return (
    <div className="card">
      <div className="filters">
        <Field label="Dal"><input type="date" value={dal} onChange={(e) => setDal(e.target.value)} /></Field>
        <Field label="Al"><input type="date" value={al} onChange={(e) => setAl(e.target.value)} /></Field>
      </div>
      {error && <Alert>{error}</Alert>}
      {loading && !b ? <Loading /> : b && (
        <>
          <div className="table-wrap">
            <table>
              <thead>
                <tr><th>Conto</th><th>Tipo</th><th className="num">Movimenti dare</th><th className="num">Movimenti avere</th><th className="num">Saldo dare</th><th className="num">Saldo avere</th></tr>
              </thead>
              <tbody>
                {b.conti.map((c) => (
                  <tr key={c.contoId}>
                    <td>{c.codice} {c.descrizione}</td>
                    <td className="muted">{etichetta(c.tipo)}</td>
                    <td className="num">{euro(c.totaleDare)}</td>
                    <td className="num">{euro(c.totaleAvere)}</td>
                    <td className="num">{c.saldoDare ? euro(c.saldoDare) : ''}</td>
                    <td className="num">{c.saldoAvere ? euro(c.saldoAvere) : ''}</td>
                  </tr>
                ))}
              </tbody>
              <tfoot>
                <tr>
                  <td colSpan={2}>Totali</td>
                  <td className="num">{euro(b.totaleDare)}</td>
                  <td className="num">{euro(b.totaleAvere)}</td>
                  <td colSpan={2} className={Math.abs(b.totaleDare - b.totaleAvere) < 0.005 ? 'pos' : 'neg'} style={{ textAlign: 'right' }}>
                    {Math.abs(b.totaleDare - b.totaleAvere) < 0.005 ? 'Bilancio quadrato' : 'Bilancio NON quadrato'}
                  </td>
                </tr>
              </tfoot>
            </table>
          </div>
          {b.conti.length === 0 && <Empty>Nessun movimento nel periodo</Empty>}
          <div className="totali">
            <div><div className="label">Ricavi</div><div className="value">{euro(b.totaleRicavi)}</div></div>
            <div><div className="label">Costi</div><div className="value">{euro(b.totaleCosti)}</div></div>
            <div><div className="label">Risultato del periodo</div><div className={`value ${b.risultato >= 0 ? 'pos' : 'neg'}`}>{euro(b.risultato)}</div></div>
          </div>
        </>
      )}
    </div>
  )
}

// ------------------------------------------------------------------ registri IVA

function RegistriIva() {
  const [registro, setRegistro] = useState<'VENDITE' | 'ACQUISTI'>('VENDITE')
  const [dal, setDal] = useState(inizioMese())
  const [al, setAl] = useState(oggi())
  const { data: r, error, loading } = useApi(() => api.get<RegistroIva>(`/contabilita/registri-iva/${registro}`, { dal, al }), [registro, dal, al])

  return (
    <div className="card">
      <div className="filters">
        <Field label="Registro">
          <select value={registro} onChange={(e) => setRegistro(e.target.value as 'VENDITE' | 'ACQUISTI')}>
            <option value="VENDITE">IVA vendite</option>
            <option value="ACQUISTI">IVA acquisti</option>
          </select>
        </Field>
        <Field label="Dal"><input type="date" value={dal} onChange={(e) => setDal(e.target.value)} /></Field>
        <Field label="Al"><input type="date" value={al} onChange={(e) => setAl(e.target.value)} /></Field>
      </div>
      {error && <Alert>{error}</Alert>}
      {loading && !r ? <Loading /> : r && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Prot.</th><th>Data reg.</th><th>Documento</th><th>{registro === 'VENDITE' ? 'Cliente' : 'Fornitore'}</th><th className="num">Aliquota</th><th className="num">Imponibile</th><th className="num">Imposta</th></tr>
            </thead>
            <tbody>
              {r.righe.map((x, i) => (
                <tr key={i}>
                  <td>{x.protocollo}</td>
                  <td>{data(x.dataRegistrazione)}</td>
                  <td>{x.numeroDocumento} {x.dataDocumento && `del ${data(x.dataDocumento)}`}</td>
                  <td>{x.soggetto}</td>
                  <td className="num">{x.aliquota > 0 ? perc(x.aliquota) : x.natura}</td>
                  <td className="num">{euro(x.imponibile)}</td>
                  <td className="num">{euro(x.imposta)}</td>
                </tr>
              ))}
            </tbody>
            <tfoot>
              <tr><td colSpan={5}>Totali</td><td className="num">{euro(r.totaleImponibile)}</td><td className="num">{euro(r.totaleImposta)}</td></tr>
            </tfoot>
          </table>
          {r.righe.length === 0 && <Empty>Nessuna registrazione nel periodo</Empty>}
        </div>
      )}
    </div>
  )
}

// ------------------------------------------------------------------ liquidazione IVA

function Liquidazione() {
  const [anno, setAnno] = useState(() => new Date().getFullYear())
  const [periodicita, setPeriodicita] = useState<'MENSILE' | 'TRIMESTRALE'>('MENSILE')
  // Ritardo: mentre si digita l'anno ("2", "20", ...) non si interroga il backend con valori parziali
  const annoFiltro = useDebounce(anno, 500)
  const { data: l, error, loading } = useApi(
    () => api.get<LiquidazioneIva>('/contabilita/liquidazione-iva', { anno: annoFiltro, periodicita }),
    [annoFiltro, periodicita],
  )

  return (
    <div className="card">
      <div className="filters">
        <Field label="Anno"><CampoNumero value={anno} onChange={(v) => setAnno(v)} style={{ width: 100 }} /></Field>
        <Field label="Periodicità">
          <select value={periodicita} onChange={(e) => setPeriodicita(e.target.value as 'MENSILE' | 'TRIMESTRALE')}>
            <option value="MENSILE">Mensile</option>
            <option value="TRIMESTRALE">Trimestrale (interessi 1%)</option>
          </select>
        </Field>
      </div>
      {error && <Alert>{error}</Alert>}
      {loading && !l ? <Loading /> : l && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Periodo</th><th className="num">IVA vendite</th><th className="num">IVA acquisti</th><th className="num">Riporto prec.</th><th className="num">Saldo</th><th className="num">Interessi</th><th className="num">Da versare</th><th>Esito</th></tr>
            </thead>
            <tbody>
              {l.periodi.map((p) => (
                <tr key={p.periodo}>
                  <td>{p.descrizione}</td>
                  <td className="num">{euro(p.ivaVendite)}</td>
                  <td className="num">{euro(p.ivaAcquisti)}</td>
                  <td className="num muted">{p.riportoPrecedente ? euro(p.riportoPrecedente) : ''}</td>
                  <td className={`num ${p.saldo > 0 ? 'neg' : 'pos'}`}>{euro(p.saldo)}</td>
                  <td className="num">{p.interessi ? euro(p.interessi) : ''}</td>
                  <td className="num"><strong>{p.daVersare ? euro(p.daVersare) : ''}</strong></td>
                  <td><Badge color={p.daVersare > 0 ? 'red' : 'green'}>{p.esito}</Badge></td>
                </tr>
              ))}
            </tbody>
            <tfoot>
              <tr><td>Totale anno</td><td className="num">{euro(l.totaleIvaVendite)}</td><td className="num">{euro(l.totaleIvaAcquisti)}</td><td colSpan={5}></td></tr>
            </tfoot>
          </table>
          <p className="muted">Calcolo indicativo: verificare sempre con il proprio consulente (acconto di dicembre, plafond e casi particolari non sono gestiti).</p>
        </div>
      )}
    </div>
  )
}
