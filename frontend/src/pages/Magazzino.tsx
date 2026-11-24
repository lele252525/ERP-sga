import { useState } from 'react'
import { api } from '../api/client'
import type { Articolo, CausaleMovimento, Deposito, Giacenza, Movimento, TipoMovimento } from '../api/types'
import { Alert, Badge, Empty, Field, Loading, Modal, PageHeader, Tabs, Icona, CampoNumero } from '../components/ui'
import { usePuoScrivere } from '../context/TenantContext'
import { data, etichetta, euro, inizioAnno, num, oggi } from '../utils/format'
import { messaggioErrore, useApi, useDebounce, useInvio } from '../utils/useApi'
import { TipoArticoloBadge } from './Articoli'

type Tab = 'giacenze' | 'movimenti' | 'inventario' | 'depositi'

const CAUSALI_MANUALI: { causale: CausaleMovimento; tipo?: TipoMovimento }[] = [
  { causale: 'ACQUISTO', tipo: 'CARICO' },
  { causale: 'GIACENZA_INIZIALE', tipo: 'CARICO' },
  { causale: 'RESO_CLIENTE', tipo: 'CARICO' },
  { causale: 'RESO_FORNITORE', tipo: 'SCARICO' },
  { causale: 'RETTIFICA_INVENTARIALE' },
  { causale: 'TRASFERIMENTO' },
  { causale: 'ALTRO' },
]

export default function Magazzino() {
  const puoScrivere = usePuoScrivere('MAGAZZINO')
  const [tab, setTab] = useState<Tab>('giacenze')
  const [nuovoMovimento, setNuovoMovimento] = useState(false)
  const [versione, setVersione] = useState(0)
  const depositi = useApi(() => api.get<Deposito[]>('/magazzino/depositi'), [versione])

  return (
    <>
      <PageHeader title="Controllo magazzino" subtitle="Giacenze, movimenti di carico/scarico, sottoscorta e inventario">
        {puoScrivere && <button className="primary" onClick={() => setNuovoMovimento(true)}>+ Nuovo movimento</button>}
      </PageHeader>
      <Tabs<Tab>
        value={tab}
        onChange={setTab}
        tabs={[
          ['giacenze', 'Giacenze'],
          ['movimenti', 'Movimenti'],
          ...(puoScrivere ? ([['inventario', 'Inventario']] as [Tab, string][]) : []),
          ['depositi', 'Depositi'],
        ]}
      />
      {tab === 'giacenze' && <Giacenze key={versione} depositi={depositi.data ?? []} />}
      {tab === 'movimenti' && <Movimenti key={versione} depositi={depositi.data ?? []} />}
      {puoScrivere && tab === 'inventario' && <Inventario depositi={depositi.data ?? []} onDone={() => setVersione((v) => v + 1)} />}
      {tab === 'depositi' && <Depositi depositi={depositi.data ?? []} onChange={() => setVersione((v) => v + 1)} />}
      {nuovoMovimento && (
        <NuovoMovimento
          depositi={depositi.data ?? []}
          onClose={() => setNuovoMovimento(false)}
          onSaved={() => {
            setNuovoMovimento(false)
            setVersione((v) => v + 1)
          }}
        />
      )}
    </>
  )
}

function SelectDeposito({ depositi, value, onChange, tutti = true }: { depositi: Deposito[]; value: string; onChange: (v: string) => void; tutti?: boolean }) {
  return (
    <select value={value} onChange={(e) => onChange(e.target.value)}>
      {tutti ? <option value="">Tutti i depositi</option> : <option value="">Predefinito</option>}
      {depositi.map((d) => (
        <option key={d.id} value={d.id}>{d.codice} — {d.descrizione}</option>
      ))}
    </select>
  )
}

// ------------------------------------------------------------------ giacenze

function Giacenze({ depositi }: { depositi: Deposito[] }) {
  const [depositoId, setDepositoId] = useState('')
  const [soloSottoScorta, setSoloSottoScorta] = useState(false)
  const [q, setQ] = useState('')
  const qFiltro = useDebounce(q)
  const { data: righe, error, loading } = useApi(
    () => api.get<Giacenza[]>('/magazzino/giacenze', { depositoId, soloSottoScorta, q: qFiltro }),
    [depositoId, soloSottoScorta, qFiltro],
  )
  const valore = righe?.reduce((s, g) => s + g.valore, 0) ?? 0

  return (
    <div className="card">
      <div className="filters">
        <Field label="Cerca"><input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Codice o descrizione" /></Field>
        <Field label="Deposito"><SelectDeposito depositi={depositi} value={depositoId} onChange={setDepositoId} /></Field>
        <label className="check"><input type="checkbox" checked={soloSottoScorta} onChange={(e) => setSoloSottoScorta(e.target.checked)} /> Solo sotto scorta</label>
      </div>
      {error && <Alert>{error}</Alert>}
      {loading && !righe ? <Loading /> : righe && righe.length > 0 ? (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Codice</th>
                <th>Descrizione</th>
                <th>Tipo</th>
                <th className="num">Giacenza</th>
                <th className="num" title="Quantità ancora da consegnare sugli ordini clienti aperti">Impegnato</th>
                <th className="num" title="Giacenza meno impegnato">Disponibile</th>
                <th className="num">Scorta minima</th>
                <th className="num">Costo unit.</th>
                <th className="num">Valore</th>
              </tr>
            </thead>
            <tbody>
              {righe.map((g) => (
                <tr key={g.articoloId}>
                  <td><strong>{g.codice}</strong></td>
                  <td>{g.descrizione} {g.sottoScorta && <Badge color="red">sotto scorta</Badge>}</td>
                  <td><TipoArticoloBadge tipo={g.tipo} /></td>
                  <td className={`num ${g.giacenza < 0 || g.sottoScorta ? 'neg' : ''}`}>{num(g.giacenza)} {g.unitaMisura}</td>
                  <td className="num muted">{g.impegnato ? num(g.impegnato) : ''}</td>
                  <td className={`num ${(g.disponibile ?? 0) < 0 ? 'neg' : ''}`} title={(g.disponibile ?? 0) < 0 ? 'Gli ordini aperti superano la giacenza' : undefined}>{g.disponibile != null ? num(g.disponibile) : ''}</td>
                  <td className="num">{num(g.scortaMinima)}</td>
                  <td className="num">{euro(g.costoUnitario)}</td>
                  <td className="num">{euro(g.valore)}</td>
                </tr>
              ))}
            </tbody>
            <tfoot>
              <tr>
                <td colSpan={8}>Valore totale del magazzino</td>
                <td className="num">{euro(valore)}</td>
              </tr>
            </tfoot>
          </table>
        </div>
      ) : <Empty>Nessun articolo</Empty>}
    </div>
  )
}

// ------------------------------------------------------------------ movimenti

function Movimenti({ depositi }: { depositi: Deposito[] }) {
  const puoScrivere = usePuoScrivere('MAGAZZINO')
  const [dal, setDal] = useState(inizioAnno())
  const [al, setAl] = useState(oggi())
  const [depositoId, setDepositoId] = useState('')
  const [errore, setErrore] = useState<string | null>(null)
  const { data: righe, error, loading, reload } = useApi(
    () => api.get<Movimento[]>('/magazzino/movimenti', { dal, al, depositoId }),
    [dal, al, depositoId],
  )

  const elimina = async (m: Movimento) => {
    if (!confirm(`Eliminare il movimento di ${m.articoloCodice} del ${data(m.data)}?`)) return
    try {
      await api.del(`/magazzino/movimenti/${m.id}`)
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
        <Field label="Deposito"><SelectDeposito depositi={depositi} value={depositoId} onChange={setDepositoId} /></Field>
      </div>
      {(error || errore) && <Alert onClose={() => setErrore(null)}>{error || errore}</Alert>}
      {loading && !righe ? <Loading /> : righe && righe.length > 0 ? (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Data</th>
                <th>Articolo</th>
                <th>Deposito</th>
                <th>Causale</th>
                <th className="num">Quantità</th>
                <th className="num">Costo unit.</th>
                <th>Riferimento</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {righe.map((m) => (
                <tr key={m.id}>
                  <td>{data(m.data)}</td>
                  <td>{m.articoloCodice} — {m.articoloDescrizione}</td>
                  <td>{m.depositoCodice}</td>
                  <td>{etichetta(m.causale)}</td>
                  <td className={`num ${m.tipo === 'CARICO' ? 'pos' : 'neg'}`}>
                    {m.tipo === 'CARICO' ? '+' : '−'}{num(m.quantita)} {m.unitaMisura}
                  </td>
                  <td className="num">{euro(m.costoUnitario)}</td>
                  <td className="muted">{m.riferimento}</td>
                  <td>
                    {puoScrivere && !m.fatturaId && !m.ddtId && !m.causale.startsWith('PRODUZIONE') && (
                      <button className="danger small" onClick={() => elimina(m)} aria-label="Elimina" title="Elimina"><Icona nome="elimina" /></button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : <Empty>Nessun movimento nel periodo</Empty>}
    </div>
  )
}

function NuovoMovimento({ depositi, onClose, onSaved }: { depositi: Deposito[]; onClose: () => void; onSaved: () => void }) {
  const articoli = useApi(() => api.get<Articolo[]>('/articoli', { soloAttivi: true }))
  const [m, setM] = useState({
    data: oggi(),
    articoloId: '',
    depositoId: '',
    causale: 'ACQUISTO' as CausaleMovimento,
    tipo: 'CARICO' as TipoMovimento,
    quantita: 0,
    costoUnitario: '' as number | '',
    riferimento: '',
    note: '',
  })
  const { occupato, errore, esegui } = useInvio()
  const versoObbligato = CAUSALI_MANUALI.find((c) => c.causale === m.causale)?.tipo

  const salva = async () => {
    const ok = await esegui(() =>
      api.post('/magazzino/movimenti', {
        ...m,
        articoloId: m.articoloId ? Number(m.articoloId) : null,
        depositoId: m.depositoId ? Number(m.depositoId) : null,
        tipo: versoObbligato ?? m.tipo,
        costoUnitario: m.costoUnitario === '' ? null : m.costoUnitario,
      }),
    )
    if (ok) onSaved()
  }

  return (
    <Modal title="Nuovo movimento di magazzino" onClose={onClose}>
      {errore && <Alert>{errore}</Alert>}
      <div className="grid grid-2">
        <Field label="Articolo *">
          <select value={m.articoloId} onChange={(e) => setM({ ...m, articoloId: e.target.value })}>
            <option value="">Seleziona…</option>
            {articoli.data?.filter((a) => a.gestitoAMagazzino).map((a) => (
              <option key={a.id} value={a.id}>{a.codice} — {a.descrizione}</option>
            ))}
          </select>
        </Field>
        <Field label="Deposito"><SelectDeposito depositi={depositi} value={m.depositoId} onChange={(v) => setM({ ...m, depositoId: v })} tutti={false} /></Field>
        <Field label="Causale *">
          <select value={m.causale} onChange={(e) => setM({ ...m, causale: e.target.value as CausaleMovimento })}>
            {CAUSALI_MANUALI.map((c) => <option key={c.causale} value={c.causale}>{etichetta(c.causale)}</option>)}
          </select>
        </Field>
        <Field label="Tipo">
          <select value={versoObbligato ?? m.tipo} disabled={!!versoObbligato} onChange={(e) => setM({ ...m, tipo: e.target.value as TipoMovimento })}>
            <option value="CARICO">Carico (+)</option>
            <option value="SCARICO">Scarico (−)</option>
          </select>
        </Field>
        <Field label="Data"><input type="date" value={m.data} onChange={(e) => setM({ ...m, data: e.target.value })} /></Field>
        <Field label="Quantità *"><CampoNumero min="0" step="0.0001" value={m.quantita} onChange={(v) => setM({ ...m, quantita: v })} /></Field>
        <Field label="Costo unitario (vuoto = costo articolo)">
          <CampoNumero facoltativo min="0" step="0.0001" value={m.costoUnitario === '' ? null : m.costoUnitario} onChange={(v) => setM({ ...m, costoUnitario: v ?? '' })} />
        </Field>
        <Field label="Riferimento (es. DDT n. 123)"><input value={m.riferimento} placeholder="es. DDT n. 123 del 15/11" onChange={(e) => setM({ ...m, riferimento: e.target.value })} /></Field>
      </div>
      <Field label="Note" style={{ marginTop: 12 }}><textarea value={m.note} onChange={(e) => setM({ ...m, note: e.target.value })} /></Field>
      <div className="form-actions">
        <button onClick={onClose}>Annulla</button>
        <button className="primary" onClick={salva} disabled={occupato}>Registra</button>
      </div>
    </Modal>
  )
}

// ------------------------------------------------------------------ inventario

function Inventario({ depositi, onDone }: { depositi: Deposito[]; onDone: () => void }) {
  const [depositoId, setDepositoId] = useState('')
  const [dataInv, setDataInv] = useState(oggi())
  const [rilevate, setRilevate] = useState<Record<number, string>>({})
  const [esito, setEsito] = useState<Movimento[] | null>(null)
  const { occupato, errore, setErrore, esegui } = useInvio()
  // Senza deposito scelto si usa il predefinito, altrimenti il primo: l'inventario è sempre di un deposito preciso
  const iniziale = depositi.find((d) => d.predefinito) ?? depositi[0]
  const depositoEffettivo = depositoId || (iniziale?.id ? String(iniziale.id) : '')
  const { data: giacenze, error, loading, reload } = useApi(
    () => (depositoEffettivo ? api.get<Giacenza[]>('/magazzino/giacenze', { depositoId: depositoEffettivo }) : Promise.resolve([])),
    [depositoEffettivo],
  )

  const cambiaDeposito = (id: string) => {
    if (id === depositoEffettivo) return
    const inserite = Object.values(rilevate).some((v) => v !== '')
    if (inserite && !confirm('Cambiando deposito le quantità rilevate inserite verranno azzerate. Continuare?')) return
    // Le quantità contate valgono solo per il deposito in cui sono state rilevate
    setRilevate({})
    setEsito(null)
    setDepositoId(id)
  }

  const conferma = async () => {
    const righe = Object.entries(rilevate)
      .filter(([, v]) => v !== '')
      .map(([articoloId, v]) => ({ articoloId: Number(articoloId), quantitaRilevata: Number(v) }))
    if (righe.length === 0) {
      setErrore('Inserisci almeno una quantità rilevata')
      return
    }
    await esegui(async () => {
      setEsito(await api.post<Movimento[]>('/magazzino/inventario', { depositoId: depositoEffettivo ? Number(depositoEffettivo) : null, data: dataInv, righe }))
      setRilevate({})
      reload()
      onDone()
    })
  }

  return (
    <div className="card">
      <p className="muted" style={{ marginTop: 0 }}>
        Inserisci le quantità contate fisicamente: per gli articoli con differenze verranno generate automaticamente le rettifiche inventariali.
      </p>
      <div className="filters">
        <Field label="Deposito">
          <select value={depositoEffettivo} onChange={(e) => cambiaDeposito(e.target.value)}>
            {depositi.length === 0 && <option value="">Nessun deposito</option>}
            {depositi.map((d) => <option key={d.id} value={d.id}>{d.codice} — {d.descrizione}</option>)}
          </select>
        </Field>
        <Field label="Data inventario"><input type="date" value={dataInv} onChange={(e) => setDataInv(e.target.value)} /></Field>
        <button className="primary" onClick={conferma} disabled={occupato || !depositoEffettivo}>Conferma inventario</button>
      </div>
      {error && <Alert>{error}</Alert>}
      {errore && <Alert>{errore}</Alert>}
      {esito && <Alert type="success">{esito.length === 0 ? 'Nessuna differenza: nessuna rettifica necessaria.' : `Generate ${esito.length} rettifiche inventariali.`}</Alert>}
      {loading && !giacenze ? <Loading /> : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Articolo</th>
                <th className="num">Giacenza contabile</th>
                <th className="num" style={{ width: 160 }}>Quantità rilevata</th>
                <th className="num">Differenza</th>
              </tr>
            </thead>
            <tbody>
              {giacenze?.map((g) => {
                const v = rilevate[g.articoloId] ?? ''
                const diff = v === '' ? null : Number(v) - g.giacenza
                return (
                  <tr key={g.articoloId}>
                    <td>{g.codice} — {g.descrizione}</td>
                    <td className="num">{num(g.giacenza)} {g.unitaMisura}</td>
                    <td><input type="number" min="0" step="0.0001" value={v} onChange={(e) => setRilevate({ ...rilevate, [g.articoloId]: e.target.value })} /></td>
                    <td className={`num ${diff == null ? '' : diff < 0 ? 'neg' : diff > 0 ? 'pos' : ''}`}>{diff == null ? '' : num(diff)}</td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}
    </div>
  )
}

// ------------------------------------------------------------------ depositi

function Depositi({ depositi, onChange }: { depositi: Deposito[]; onChange: () => void }) {
  const puoScrivere = usePuoScrivere('MAGAZZINO')
  const [modifica, setModifica] = useState<Deposito | null>(null)
  const { occupato, errore, setErrore, esegui } = useInvio()
  /** Apre (o chiude, con null) la finestra di modifica senza l'errore del tentativo precedente. */
  const apri = (d: Deposito | null) => {
    setErrore(null)
    setModifica(d)
  }

  const salva = async () => {
    if (!modifica) return
    const ok = await esegui(() =>
      modifica.id ? api.put(`/magazzino/depositi/${modifica.id}`, modifica) : api.post('/magazzino/depositi', modifica),
    )
    if (ok) {
      apri(null)
      onChange()
    }
  }

  return (
    <div className="card">
      <div className="card-header">
        <h2>Depositi</h2>
        {puoScrivere && <button onClick={() => apri({ codice: '', descrizione: '', predefinito: false, attivo: true })}>+ Nuovo deposito</button>}
      </div>
      <table>
        <thead><tr><th>Codice</th><th>Descrizione</th><th>Stato</th></tr></thead>
        <tbody>
          {depositi.map((d) => (
            <tr key={d.id} className="clickable" onClick={() => apri(d)}>
              <td><strong>{d.codice}</strong></td>
              <td>{d.descrizione}</td>
              <td>{d.predefinito && <Badge color="blue">predefinito</Badge>} {d.attivo === false && <Badge>disattivo</Badge>}</td>
            </tr>
          ))}
        </tbody>
      </table>
      {modifica && (
        <Modal title={modifica.id ? `Deposito ${modifica.codice}` : 'Nuovo deposito'} onClose={() => apri(null)}>
          {errore && <Alert>{errore}</Alert>}
          <fieldset className="senza-bordo" disabled={!puoScrivere}>
          <div className="grid grid-2">
            <Field label="Codice *"><input value={modifica.codice} placeholder="es. MAG2" onChange={(e) => setModifica({ ...modifica, codice: e.target.value })} /></Field>
            <Field label="Descrizione *"><input value={modifica.descrizione} onChange={(e) => setModifica({ ...modifica, descrizione: e.target.value })} /></Field>
            <label className="check"><input type="checkbox" checked={!!modifica.predefinito} onChange={(e) => setModifica({ ...modifica, predefinito: e.target.checked })} /> Deposito predefinito</label>
            <label className="check"><input type="checkbox" checked={modifica.attivo !== false} onChange={(e) => setModifica({ ...modifica, attivo: e.target.checked })} /> Attivo</label>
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
