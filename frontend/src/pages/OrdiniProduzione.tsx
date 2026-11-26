import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../api/client'
import type { Deposito, DistintaSintesi, OpzioniConfigurazione, OrdineProduzione, OrdineProduzioneSintesi, StatoOrdineProduzione } from '../api/types'
import { Questionario } from './Configuratore'
import { haDomande, richiesta, SCELTE_VUOTE, type Scelte } from '../utils/configurazione'
import { Alert, Badge, CampoNumero, Empty, Field, Icona, Loading, Modal, PageHeader } from '../components/ui'
import { usePuoScrivere, useTenant } from '../context/TenantContext'
import { data, dataOra, etichetta, euro, num, oggi } from '../utils/format'
import { messaggioErrore, useApi, useDebounce, useInvio } from '../utils/useApi'

const STATI: Record<StatoOrdineProduzione, [string, string]> = {
  BOZZA: ['orange', 'bozza'],
  CONFERMATO: ['green', 'confermato'],
  STORNATO: ['red', 'stornato'],
}

export function StatoOrdineBadge({ stato }: { stato: StatoOrdineProduzione }) {
  const [colore, testo] = STATI[stato]
  return <Badge color={colore}>{testo}</Badge>
}

// ------------------------------------------------------------------ elenco

export default function OrdiniProduzione() {
  const puoScrivere = usePuoScrivere('PRODUZIONE')
  const navigate = useNavigate()
  const [anno, setAnno] = useState<number | null>(() => new Date().getFullYear())
  const [stato, setStato] = useState('')
  const annoFiltro = useDebounce(anno)
  const { data: ordini, error, loading } = useApi(
    () => api.get<OrdineProduzioneSintesi[]>('/produzione', { anno: annoFiltro, stato }),
    [annoFiltro, stato],
  )
  const [nuovo, setNuovo] = useState(false)

  return (
    <>
      <PageHeader title="Ordini di produzione" subtitle="Produzioni da distinta base: la bozza impegna i componenti, la conferma registra i movimenti">
        {puoScrivere && <button className="primary" onClick={() => setNuovo(true)}>+ Nuovo ordine</button>}
      </PageHeader>
      <div className="card">
        <div className="filters">
          <Field label="Anno">
            <CampoNumero facoltativo min="2000" step="1" placeholder="tutti" value={anno} onChange={(v) => setAnno(v || null)} />
          </Field>
          <Field label="Stato">
            <select value={stato} onChange={(e) => setStato(e.target.value)}>
              <option value="">Tutti</option>
              {(Object.keys(STATI) as StatoOrdineProduzione[]).map((s) => <option key={s} value={s}>{etichetta(s)}</option>)}
            </select>
          </Field>
        </div>
        {error && <Alert>{error}</Alert>}
        {loading && !ordini ? <Loading /> : ordini && ordini.length > 0 ? (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Numero</th>
                  <th>Data</th>
                  <th>Articolo</th>
                  <th>Distinta</th>
                  <th className="num">Quantità</th>
                  <th>Deposito</th>
                  <th className="num" title="Costo standard della distinta per 1 unità">Costo standard</th>
                  <th className="num" title="Costo effettivo per 1 unità (dopo la conferma)">Costo effettivo</th>
                  <th>Stato</th>
                </tr>
              </thead>
              <tbody>
                {ordini.map((o) => (
                  <tr key={o.id} className="clickable" onClick={() => navigate(`/produzione/${o.id}`)}>
                    <td><strong>{o.numero}</strong></td>
                    <td>{data(o.data)}</td>
                    <td>
                      {o.articoloCodice} — {o.articoloDescrizione}
                      {o.configurazione && <div className="muted" style={{ fontSize: '0.75rem' }}>{o.configurazione}</div>}
                    </td>
                    <td>v{o.distintaVersione}</td>
                    <td className="num">{num(o.quantita)} {o.unitaMisura}</td>
                    <td>{o.depositoCodice}</td>
                    <td className="num">{euro(o.costoStandard)}</td>
                    <td className="num">{o.stato === 'BOZZA' ? '' : euro(o.costoUnitario)}</td>
                    <td><StatoOrdineBadge stato={o.stato} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : <Empty>Nessun ordine di produzione{annoFiltro ? ` nel ${annoFiltro}` : ''}</Empty>}
      </div>
      {nuovo && <NuovoOrdine onClose={() => setNuovo(false)} onCreato={(id) => navigate(`/produzione/${id}`)} />}
    </>
  )
}

function NuovoOrdine({ onClose, onCreato }: { onClose: () => void; onCreato: (id: number) => void }) {
  const distinte = useApi(() => api.get<DistintaSintesi[]>('/distinte-base'))
  const depositi = useApi(() => api.get<Deposito[]>('/magazzino/depositi'))
  const [o, setO] = useState({ distintaId: '', quantita: 0, depositoId: '', data: '', note: '' })
  const [scelte, setScelte] = useState<Scelte>(SCELTE_VUOTE)
  const { occupato, errore, esegui } = useInvio()
  // Si produce solo dalla versione attiva (rilasciata) di una distinta; i codici fittizi non si producono
  const attive = (distinte.data ?? []).filter((d) => (d.stato ?? (d.attiva ? 'RILASCIATA' : 'BOZZA')) === 'RILASCIATA' && !d.pianificazione)
  const scelta = attive.find((d) => String(d.id) === o.distintaId)
  // Distinta configurabile: si chiedono varianti, accessori e parametri
  const opzioni = useApi<OpzioniConfigurazione | null>(
    () => (scelta?.configurabile ? api.get<OpzioniConfigurazione>(`/distinte-base/${scelta.id}/opzioni`) : Promise.resolve(null)),
    [scelta?.id, scelta?.configurabile],
  )
  const domande = scelta?.configurabile && opzioni.data && haDomande(opzioni.data) ? opzioni.data : null

  const crea = () =>
    esegui(async () => {
      const creato = await api.post<OrdineProduzione>('/produzione', {
        distintaId: o.distintaId ? Number(o.distintaId) : null,
        quantita: o.quantita,
        depositoId: o.depositoId ? Number(o.depositoId) : null,
        data: o.data || null,
        note: o.note || null,
        configurazione: domande ? richiesta(domande, scelte) : null,
      })
      onCreato(creato.id)
    })

  return (
    <Modal title="Nuovo ordine di produzione" onClose={onClose} wide={!!domande}>
      {errore && <Alert>{errore}</Alert>}
      {distinte.error && <Alert>{distinte.error}</Alert>}
      <div className="grid grid-2">
        <Field label="Distinta base *" campo="distintaId">
          <select value={o.distintaId} onChange={(e) => { setO({ ...o, distintaId: e.target.value }); setScelte(SCELTE_VUOTE) }} autoFocus>
            <option value="">Seleziona…</option>
            {attive.map((d) => <option key={d.id} value={d.id}>{d.articoloCodice} — {d.articoloDescrizione} (v{d.versione}){d.configurabile ? ' — configurabile' : ''}</option>)}
          </select>
        </Field>
        <Field label="Quantità da produrre *" campo="quantita">
          <CampoNumero min="0" step="1" value={o.quantita} onChange={(v) => setO({ ...o, quantita: v })} />
        </Field>
        <Field label="Deposito" campo="depositoId">
          <select value={o.depositoId} onChange={(e) => setO({ ...o, depositoId: e.target.value })}>
            <option value="">Predefinito</option>
            {depositi.data?.filter((d) => d.attivo !== false).map((d) => <option key={d.id} value={d.id}>{d.codice} — {d.descrizione}</option>)}
          </select>
        </Field>
        <Field label="Data">
          <input type="date" value={o.data} placeholder={oggi()} title="Vuota = oggi" onChange={(e) => setO({ ...o, data: e.target.value })} />
        </Field>
      </div>
      <Field label="Note" style={{ marginTop: 12 }}>
        <input value={o.note} maxLength={500} onChange={(e) => setO({ ...o, note: e.target.value })} />
      </Field>
      {scelta?.configurabile && opzioni.error && <Alert>{opzioni.error}</Alert>}
      {domande && scelta && (
        <div style={{ marginTop: 16 }}>
          <h3 style={{ marginTop: 0 }}>Configurazione</h3>
          <Questionario opzioni={domande} scelte={scelte} onChange={setScelte} codiceRadice={scelta.articoloCodice} />
          <p className="muted" style={{ fontSize: '0.8rem' }}>
            Sono proposte le scelte predefinite della distinta. L'ordine copia solo i materiali delle scelte fatte e le conserva anche se
            cambi la quantità.
          </p>
        </div>
      )}
      <p className="muted" style={{ fontSize: '0.8rem' }}>
        Si usa la versione attiva della distinta. L'ordine nasce in bozza: impegna i componenti nel deposito senza muovere il
        magazzino; i movimenti si registrano con la conferma.
      </p>
      <div className="form-actions">
        <button onClick={onClose}>Annulla</button>
        <button className="primary" onClick={crea} disabled={occupato}>Crea bozza</button>
      </div>
    </Modal>
  )
}

// ------------------------------------------------------------------ dettaglio

interface Modifiche {
  quantita: number
  depositoId: string
  data: string
  note: string
  /** Righe con quantità effettiva o note cambiate, per id */
  righe: Record<number, { quantitaEffettiva: number; note: string }>
}

const daOrdine = (o: OrdineProduzione): Modifiche => ({
  quantita: o.quantita,
  depositoId: String(o.depositoId),
  data: o.data,
  note: o.note ?? '',
  righe: {},
})

export function OrdineProduzioneDettaglio() {
  const { id } = useParams()
  const navigate = useNavigate()
  const puoScrivere = usePuoScrivere('PRODUZIONE')
  const vedeDistinte = useTenant().permesso('DISTINTA_BASE') !== 'NESSUNO'
  const [ordine, setOrdine] = useState<OrdineProduzione | null>(null)
  const [m, setM] = useState<Modifiche | null>(null)
  const [modificato, setModificato] = useState(false)
  const [messaggio, setMessaggio] = useState<string | null>(null)
  const [storno, setStorno] = useState(false)
  const invio = useInvio()
  const { errore, setErrore, occupato } = invio
  const depositi = useApi(() => api.get<Deposito[]>('/magazzino/depositi'))

  const carica = (o: OrdineProduzione) => {
    setOrdine(o)
    setM(daOrdine(o))
    setModificato(false)
  }

  useEffect(() => {
    api.get<OrdineProduzione>(`/produzione/${id}`).then(carica).catch((e) => setErrore(messaggioErrore(e)))
  }, [id, setErrore])

  if (!ordine || !m) return errore ? <Alert>{errore}</Alert> : <Loading />

  const bozza = ordine.stato === 'BOZZA'
  const modificabile = bozza && puoScrivere
  const cambia = (patch: Partial<Modifiche>) => {
    setM({ ...m, ...patch })
    setModificato(true)
    setMessaggio(null)
  }
  const setRiga = (rigaId: number, patch: Partial<{ quantitaEffettiva: number; note: string }>) => {
    const r = ordine.righe.find((x) => x.id === rigaId)!
    const attuale = m.righe[rigaId] ?? { quantitaEffettiva: r.quantitaEffettiva, note: r.note ?? '' }
    cambia({ righe: { ...m.righe, [rigaId]: { ...attuale, ...patch } } })
  }

  const corpo = () => ({
    quantita: m.quantita,
    depositoId: m.depositoId ? Number(m.depositoId) : null,
    data: m.data,
    note: m.note || null,
    // Solo le righe cambiate: con una quantità diversa le altre si ricalcolano dalla distinta
    righe: Object.entries(m.righe).map(([rigaId, r]) => ({ id: Number(rigaId), quantitaEffettiva: r.quantitaEffettiva, note: r.note || null })),
  })

  const esegui = async (azione: () => Promise<unknown>, ok: string) => {
    setMessaggio(null)
    if (await invio.esegui(azione)) setMessaggio(ok)
  }

  const salva = () => esegui(async () => carica(await api.put<OrdineProduzione>(`/produzione/${ordine.id}`, corpo())), 'Ordine salvato')

  const conferma = async () => {
    if (!confirm(`Confermare l'ordine ${ordine.numero}? Vengono scaricati i componenti (quantità effettive) e caricate ${num(m.quantita)} ${ordine.unitaMisura} di ${ordine.articoloCodice}. Dopo la conferma l'ordine non si modifica: si può solo stornare.`)) return
    await esegui(async () => {
      if (modificato) await api.put(`/produzione/${ordine.id}`, corpo())
      carica(await api.post<OrdineProduzione>(`/produzione/${ordine.id}/conferma`))
    }, 'Ordine confermato: movimenti di magazzino registrati')
  }

  const elimina = async () => {
    if (!confirm(`Eliminare la bozza ${ordine.numero}? I componenti impegnati tornano disponibili; il numero non si recupera.`)) return
    await esegui(async () => {
      await api.del(`/produzione/${ordine.id}`)
      navigate('/produzione')
    }, 'Ordine eliminato')
  }

  const deposito = depositi.data?.find((d) => String(d.id) === m.depositoId)

  return (
    <>
      <PageHeader title={`Ordine di produzione ${ordine.numero}`} subtitle={`${ordine.articoloCodice} — ${ordine.articoloDescrizione}`}>
        <button onClick={() => navigate('/produzione')}><Icona nome="indietro" /> Elenco</button>
        {modificabile && <button onClick={salva} disabled={occupato || !modificato}>Salva</button>}
        {modificabile && <button className="success" onClick={conferma} disabled={occupato}>Conferma produzione</button>}
        {modificabile && <button className="danger" onClick={elimina} disabled={occupato}>Elimina</button>}
        {puoScrivere && ordine.stato === 'CONFERMATO' && <button className="danger" onClick={() => setStorno(true)} disabled={occupato}>Storna</button>}
      </PageHeader>
      {errore && <Alert onClose={() => setErrore(null)}>{errore}</Alert>}
      {messaggio && <Alert type="success" onClose={() => setMessaggio(null)}>{messaggio}</Alert>}
      {ordine.stato === 'CONFERMATO' && (
        <Alert type="info">
          Confermato il {dataOra(ordine.confermatoIl)}{ordine.confermatoDa ? ` da ${ordine.confermatoDa}` : ''}: i movimenti sono registrati e l'ordine non si modifica.
          {puoScrivere && ' Per annullarlo premi Storna: il prodotto esce dal magazzino e i componenti rientrano.'}
        </Alert>
      )}
      {ordine.stato === 'STORNATO' && (
        <Alert type="warning">
          Stornato il {dataOra(ordine.stornatoIl)}{ordine.stornatoDa ? ` da ${ordine.stornatoDa}` : ''}. Motivo: {ordine.motivoStorno}. I movimenti sono stati annullati da movimenti opposti.
        </Alert>
      )}

      <div className="card">
        <fieldset className="senza-bordo" disabled={!modificabile}>
          <div className="grid grid-4">
            <Field label="Quantità da produrre *" campo="quantita">
              <CampoNumero min="0" step="1" value={m.quantita} onChange={(v) => cambia({ quantita: v })} />
            </Field>
            <Field label="Deposito" campo="depositoId">
              <select value={m.depositoId} onChange={(e) => cambia({ depositoId: e.target.value })}>
                {depositi.data?.filter((d) => d.attivo !== false || String(d.id) === m.depositoId).map((d) => (
                  <option key={d.id} value={d.id}>{d.codice} — {d.descrizione}</option>
                ))}
                {!deposito && <option value={m.depositoId}>{ordine.depositoCodice}</option>}
              </select>
            </Field>
            <Field label="Data *" campo="data">
              <input type="date" value={m.data} onChange={(e) => cambia({ data: e.target.value })} />
            </Field>
            <div style={{ paddingBottom: 8, alignSelf: 'end' }}>
              <StatoOrdineBadge stato={ordine.stato} />{' '}
              <span className="muted">
                distinta{' '}
                {vedeDistinte ? <Link to={`/distinte-base/${ordine.distintaId}`}>v{ordine.distintaVersione}</Link> : `v${ordine.distintaVersione}`}
              </span>
            </div>
          </div>
          <Field label="Note" style={{ marginTop: 12 }}>
            <input value={m.note} maxLength={500} onChange={(e) => cambia({ note: e.target.value })} />
          </Field>
        </fieldset>
        {ordine.configurazione && (
          <p style={{ marginBottom: 0 }} title="Scelte fatte alla creazione dell'ordine: non cambiano con la quantità">
            <span className="muted">Configurazione:</span> <strong>{ordine.configurazione}</strong>
          </p>
        )}
        {bozza && m.quantita !== ordine.quantita && (
          <p className="muted" style={{ fontSize: '0.8rem' }}>Salvando con la nuova quantità le quantità previste si ricalcolano dalla distinta.</p>
        )}
        <div className="totali" style={{ marginTop: 16 }}>
          <div title="Costo standard della distinta per 1 unità"><div className="label">Costo standard (1 unità)</div><div className="value">{euro(ordine.costoStandard)}</div></div>
          {!bozza && (
            <>
              <div><div className="label">Materiali</div><div className="value">{euro(ordine.costoMateriali)}</div></div>
              <div><div className="label">Lavorazioni</div><div className="value">{euro(ordine.costoLavorazioni)}</div></div>
              <div title="Materiali al costo medio di prelievo più lavorazioni, per 1 unità"><div className="label">Costo effettivo (1 unità)</div><div className="value">{euro(ordine.costoUnitario)}</div></div>
            </>
          )}
        </div>
      </div>

      <div className="card">
        <h2>Componenti</h2>
        {ordine.righe.length === 0 ? <Empty>Nessun componente</Empty> : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Componente</th>
                  <th className="num" title="Dalla distinta, per la quantità dell'ordine, scarto compreso">Prevista</th>
                  <th className="num" style={{ width: 150 }} title="Quantità scaricata alla conferma">Effettiva</th>
                  {bozza && <th className="num" title="Giacenza nel deposito dell'ordine">Giacenza</th>}
                  <th>Note</th>
                </tr>
              </thead>
              <tbody>
                {ordine.righe.map((r) => {
                  const mod = m.righe[r.id]
                  const effettiva = mod?.quantitaEffettiva ?? r.quantitaEffettiva
                  const scarsa = bozza && r.giacenza != null && r.giacenza < effettiva
                  return (
                    <tr key={r.id}>
                      <td>{r.articoloCodice} — {r.articoloDescrizione}</td>
                      <td className="num">{num(r.quantitaPrevista)} {r.unitaMisura}</td>
                      <td className="num">
                        {modificabile ? (
                          <CampoNumero min="0" step="0.0001" aria-label={`Quantità effettiva ${r.articoloCodice}`} value={effettiva} onChange={(v) => setRiga(r.id, { quantitaEffettiva: v })} />
                        ) : <>{num(r.quantitaEffettiva)} {r.unitaMisura}</>}
                      </td>
                      {bozza && (
                        <td className={`num ${scarsa ? 'neg' : ''}`} title={scarsa ? 'Giacenza insufficiente: la conferma verrà rifiutata' : undefined}>
                          {r.giacenza != null ? num(r.giacenza) : ''}
                        </td>
                      )}
                      <td>
                        {modificabile ? (
                          <input value={mod?.note ?? r.note ?? ''} maxLength={500} aria-label={`Note ${r.articoloCodice}`} onChange={(e) => setRiga(r.id, { note: e.target.value })} />
                        ) : <span className="muted">{r.note}</span>}
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}
        {bozza && (
          <p className="muted" style={{ fontSize: '0.8rem' }}>
            Quantità nell'unità base di ogni componente. Se in produzione usi più o meno materiale del previsto, correggi l'effettiva prima della conferma.
          </p>
        )}
      </div>

      {ordine.movimenti.length > 0 && (
        <div className="card">
          <h2>Movimenti di magazzino</h2>
          <div className="table-wrap">
            <table>
              <thead>
                <tr><th>Data</th><th>Articolo</th><th>Deposito</th><th>Causale</th><th className="num">Quantità</th><th className="num">Costo unit.</th><th>Riferimento</th></tr>
              </thead>
              <tbody>
                {ordine.movimenti.map((mv) => (
                  <tr key={mv.id}>
                    <td>{data(mv.data)}</td>
                    <td>{mv.articoloCodice} — {mv.articoloDescrizione}</td>
                    <td>{mv.depositoCodice}</td>
                    <td>{etichetta(mv.causale)} {mv.stornoDiId && <Badge>storno</Badge>}</td>
                    <td className={`num ${mv.tipo === 'CARICO' ? 'pos' : 'neg'}`}>{mv.tipo === 'CARICO' ? '+' : '−'}{num(mv.quantita)} {mv.unitaMisura}</td>
                    <td className="num">{euro(mv.costoUnitario)}</td>
                    <td className="muted">{mv.riferimento}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {storno && (
        <StornoModal
          numero={ordine.numero}
          onClose={() => setStorno(false)}
          onStornato={(o) => {
            setStorno(false)
            carica(o)
            setMessaggio('Ordine stornato: prodotto scaricato e componenti ricaricati')
          }}
          id={ordine.id}
        />
      )}
    </>
  )
}

function StornoModal({ id, numero, onClose, onStornato }: { id: number; numero: string; onClose: () => void; onStornato: (o: OrdineProduzione) => void }) {
  const [motivo, setMotivo] = useState('')
  const { occupato, errore, esegui } = useInvio()
  const storna = () => esegui(async () => onStornato(await api.post<OrdineProduzione>(`/produzione/${id}/storno`, { motivo })))

  return (
    <Modal title={`Storno dell'ordine ${numero}`} onClose={onClose}>
      {errore && <Alert>{errore}</Alert>}
      <p style={{ marginTop: 0 }}>
        Lo storno registra i movimenti opposti: il prodotto esce dal magazzino e i componenti rientrano. Serve che il prodotto sia
        ancora in giacenza. L'ordine resta nell'elenco come stornato.
      </p>
      <Field label="Motivo *">
        <textarea value={motivo} maxLength={500} placeholder="es. quantità registrata per errore" onChange={(e) => setMotivo(e.target.value)} autoFocus />
      </Field>
      <div className="form-actions">
        <button onClick={onClose}>Annulla</button>
        <button className="danger" onClick={storna} disabled={occupato || !motivo.trim()}>Storna ordine</button>
      </div>
    </Modal>
  )
}
