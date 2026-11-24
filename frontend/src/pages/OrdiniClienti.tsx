import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../api/client'
import type { Ddt, Fattura, Ordine, OrdineSintesi, RigaDaEvadere, StatoOrdine } from '../api/types'
import { Alert, CampoNumero, Empty, Field, Icona, Loading, PageHeader, Tabs, PulsanteStampa } from '../components/ui'
import { CreatoDa, RigheVendita, StatoOrdineBadge, TotaliDocumento } from '../components/Vendite'
import { usePuoScrivere } from '../context/TenantContext'
import { useAnagraficheVendita } from '../utils/anagraficheVendita'
import { CONDIZIONI_PAGAMENTO, MODALITA_PAGAMENTO, rigaVenditaVuota, righePerInvio } from '../utils/documenti'
import { data, etichetta, euro, num, oggi } from '../utils/format'
import { messaggioErrore, useApi, useDebounce, useInvio } from '../utils/useApi'

const STATI: StatoOrdine[] = ['APERTO', 'PARZIALE', 'EVASO', 'ANNULLATO']
const daEvadere = (s?: StatoOrdine) => s === 'APERTO' || s === 'PARZIALE'

/** Azioni che generano un DDT o una fattura dagli ordini (stesso cliente) e aprono il documento creato. */
function useDocumentiDaOrdini() {
  const navigate = useNavigate()
  const puoDdt = usePuoScrivere('DDT')
  const puoFatturare = usePuoScrivere('FATTURAZIONE')
  const invio = useInvio()
  const creaDdt = (ordineIds: number[]) =>
    invio.esegui(async () => {
      const ddt = await api.post<Ddt>('/ddt/da-ordini', { ordineIds })
      navigate(`/ddt/${ddt.id}`)
    })
  const fattura = (ordineIds: number[]) =>
    invio.esegui(async () => {
      const f = await api.post<Fattura>('/fatture/da-ordini', { ordineIds })
      navigate(`/fatture/${f.id}`)
    })
  return { puoDdt, puoFatturare, creaDdt, fattura, ...invio }
}

// ---------------------------------------------------------------- elenco e portafoglio

type Tab = 'ordini' | 'portafoglio'

export default function OrdiniClienti() {
  const navigate = useNavigate()
  const puoScrivere = usePuoScrivere('VENDITE')
  const [tab, setTab] = useState<Tab>('ordini')
  return (
    <>
      <PageHeader title="Ordini clienti" subtitle="Ordini ricevuti, consegne con DDT e fatturazione del residuo">
        {puoScrivere && <button className="primary" onClick={() => navigate('/ordini-clienti/nuovo')}>+ Nuovo ordine</button>}
      </PageHeader>
      <Tabs<Tab> value={tab} onChange={setTab} tabs={[['ordini', 'Ordini'], ['portafoglio', 'Da evadere']]} />
      {tab === 'ordini' ? <ElencoOrdini /> : <Portafoglio />}
    </>
  )
}

function ElencoOrdini() {
  const navigate = useNavigate()
  const [anno, setAnno] = useState(() => new Date().getFullYear())
  const [stato, setStato] = useState('')
  const [q, setQ] = useState('')
  const [soloDaEvadere, setSoloDaEvadere] = useState(false)
  const [scelti, setScelti] = useState<OrdineSintesi[]>([])
  const annoFiltro = useDebounce(anno, 500)
  const qFiltro = useDebounce(q)
  const { data: ordini, error, loading } = useApi(
    () => api.get<OrdineSintesi[]>('/ordini-clienti', { anno: annoFiltro || null, stato, q: qFiltro, daEvadere: soloDaEvadere || null }),
    [annoFiltro, stato, qFiltro, soloDaEvadere],
  )
  const doc = useDocumentiDaOrdini()
  // DDT e fatture si generano da ordini dello stesso cliente
  const cliente = scelti[0]?.clienteId
  const seleziona = (o: OrdineSintesi, si: boolean) => setScelti(si ? [...scelti, o] : scelti.filter((x) => x.id !== o.id))

  return (
    <div className="card">
      <div className="filters">
        <Field label="Anno"><CampoNumero value={anno} onChange={setAnno} placeholder="Tutti" style={{ width: 100 }} /></Field>
        <Field label="Stato">
          <select value={stato} onChange={(e) => setStato(e.target.value)}>
            <option value="">Tutti</option>
            {STATI.map((s) => <option key={s} value={s}>{etichetta(s)}</option>)}
          </select>
        </Field>
        <Field label="Cerca"><input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Numero, cliente o n. ordine del cliente" /></Field>
        <label className="check"><input type="checkbox" checked={soloDaEvadere} onChange={(e) => setSoloDaEvadere(e.target.checked)} /> Solo da evadere</label>
      </div>
      {(doc.puoDdt || doc.puoFatturare) && scelti.length > 0 && (
        <div className="barra-selezione">
          <span>{scelti.length} {scelti.length === 1 ? 'ordine selezionato' : 'ordini selezionati'} di {scelti[0].cliente}</span>
          {doc.puoDdt && <button onClick={() => doc.creaDdt(scelti.map((o) => o.id))} disabled={doc.occupato}>Crea DDT da ordini</button>}
          {doc.puoFatturare && <button onClick={() => doc.fattura(scelti.map((o) => o.id))} disabled={doc.occupato}>Fattura ordini</button>}
          <button className="link" onClick={() => setScelti([])}>Annulla selezione</button>
        </div>
      )}
      {doc.errore && <Alert onClose={() => doc.setErrore(null)}>{doc.errore}</Alert>}
      {error && <Alert>{error}</Alert>}
      {loading && !ordini ? <Loading /> : ordini && ordini.length > 0 ? (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                {(doc.puoDdt || doc.puoFatturare) && <th style={{ width: 32 }}></th>}
                <th>Numero</th>
                <th>Data</th>
                <th>Cliente</th>
                <th>Consegna</th>
                <th className="num">Totale</th>
                <th className="num">Da evadere</th>
                <th>Stato</th>
              </tr>
            </thead>
            <tbody>
              {ordini.map((o) => {
                const selezionabile = daEvadere(o.stato) && (cliente == null || cliente === o.clienteId)
                return (
                  <tr key={o.id} className="clickable" onClick={() => navigate(`/ordini-clienti/${o.id}`)}>
                    {(doc.puoDdt || doc.puoFatturare) && (
                      <td onClick={(e) => e.stopPropagation()}>
                        <input type="checkbox" checked={scelti.some((x) => x.id === o.id)} disabled={!selezionabile}
                          title={daEvadere(o.stato) ? (selezionabile ? 'Seleziona per DDT o fattura' : 'Si possono unire solo ordini dello stesso cliente') : 'Ordine non da evadere'}
                          onChange={(e) => seleziona(o, e.target.checked)} aria-label={`Seleziona ordine ${o.numero}`} />
                      </td>
                    )}
                    <td><strong>{o.numero}</strong></td>
                    <td>{data(o.data)}</td>
                    <td>{o.cliente}{o.riferimentoCliente && <div className="muted" style={{ fontSize: '0.8rem' }}>Rif. cliente {o.riferimentoCliente}</div>}</td>
                    <td>{data(o.dataConsegna)}</td>
                    <td className="num">{euro(o.totale)}</td>
                    <td className="num">{o.imponibileResiduo > 0 ? euro(o.imponibileResiduo) : ''}</td>
                    <td><StatoOrdineBadge stato={o.stato} /></td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      ) : <Empty>Nessun ordine</Empty>}
    </div>
  )
}

/** Portafoglio ordini: righe con quantità ancora da consegnare, confrontate con la giacenza. */
function Portafoglio() {
  const { clienti } = useAnagraficheVendita()
  const [clienteId, setClienteId] = useState('')
  const [scelti, setScelti] = useState<RigaDaEvadere[]>([])
  const { data: righe, error, loading } = useApi(() => api.get<RigaDaEvadere[]>('/ordini-clienti/righe-da-evadere', { clienteId }), [clienteId])
  const doc = useDocumentiDaOrdini()
  const oggiIso = oggi()
  const cliente = scelti[0]?.clienteId
  const ordiniScelti = [...new Set(scelti.map((r) => r.ordineId))]
  const seleziona = (r: RigaDaEvadere, si: boolean) => setScelti(si ? [...scelti, r] : scelti.filter((x) => x.ordineRigaId !== r.ordineRigaId))

  return (
    <div className="card">
      <div className="filters">
        <Field label="Cliente">
          <select value={clienteId} onChange={(e) => { setClienteId(e.target.value); setScelti([]) }}>
            <option value="">Tutti</option>
            {clienti.map((c) => <option key={c.id} value={c.id}>{c.nomeVisualizzato}</option>)}
          </select>
        </Field>
      </div>
      {doc.puoDdt && scelti.length > 0 && (
        <div className="barra-selezione">
          <span>
            {ordiniScelti.length === 1 ? '1 ordine' : `${ordiniScelti.length} ordini`} di {scelti[0].cliente}: il DDT riporta tutto il residuo, poi puoi correggere le quantità.
          </span>
          <button onClick={() => doc.creaDdt(ordiniScelti)} disabled={doc.occupato}>Crea DDT</button>
          <button className="link" onClick={() => setScelti([])}>Annulla selezione</button>
        </div>
      )}
      {doc.errore && <Alert onClose={() => doc.setErrore(null)}>{doc.errore}</Alert>}
      {error && <Alert>{error}</Alert>}
      {loading && !righe ? <Loading /> : righe && righe.length > 0 ? (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                {doc.puoDdt && <th style={{ width: 32 }}></th>}
                <th>Ordine</th>
                <th>Cliente</th>
                <th>Articolo</th>
                <th className="num">Ordinata</th>
                <th className="num">Evasa</th>
                <th className="num">Da consegnare</th>
                <th>Consegna</th>
                <th className="num">Giacenza</th>
              </tr>
            </thead>
            <tbody>
              {righe.map((r) => {
                const inRitardo = !!r.dataConsegna && r.dataConsegna < oggiIso
                const scoperta = r.giacenza != null && r.giacenza < r.quantitaResidua
                return (
                  <tr key={r.ordineRigaId}>
                    {doc.puoDdt && (
                      <td>
                        <input type="checkbox" checked={scelti.some((x) => x.ordineRigaId === r.ordineRigaId)} disabled={cliente != null && cliente !== r.clienteId}
                          onChange={(e) => seleziona(r, e.target.checked)} aria-label={`Seleziona riga dell'ordine ${r.ordineNumero}`} />
                      </td>
                    )}
                    <td>
                      <Link to={`/ordini-clienti/${r.ordineId}`}>{r.ordineNumero}</Link>
                      <div className="muted" style={{ fontSize: '0.8rem' }}>{data(r.dataOrdine)}</div>
                    </td>
                    <td>{r.cliente}{r.riferimentoCliente && <div className="muted" style={{ fontSize: '0.8rem' }}>Rif. {r.riferimentoCliente}</div>}</td>
                    <td>{r.codiceArticolo && <strong>{r.codiceArticolo} </strong>}{r.descrizione}</td>
                    <td className="num">{num(r.quantita)} {r.unitaMisura}</td>
                    <td className="num">{num(r.quantitaEvasa)}</td>
                    <td className="num"><strong>{num(r.quantitaResidua)}</strong></td>
                    <td className={inRitardo ? 'neg' : ''} title={inRitardo ? 'Consegna in ritardo' : undefined}>{data(r.dataConsegna)}</td>
                    <td className={`num ${scoperta ? 'neg' : ''}`} title={scoperta ? 'Giacenza insufficiente per il residuo' : undefined}>{r.giacenza != null ? num(r.giacenza) : ''}</td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      ) : <Empty>Nessuna riga da evadere</Empty>}
    </div>
  )
}

// ---------------------------------------------------------------- scheda

const nuovo = (): Ordine => ({ data: oggi(), clienteId: null, condizioniPagamento: 'TP02', modalitaPagamento: 'MP05', righe: [rigaVenditaVuota()] })

export function OrdineEditor() {
  const { id } = useParams()
  const isNuovo = id === 'nuovo'
  const navigate = useNavigate()
  const puoScrivere = usePuoScrivere('VENDITE')
  const [o, setO] = useState<Ordine | null>(isNuovo ? nuovo() : null)
  const [messaggio, setMessaggio] = useState<string | null>(null)
  const { occupato, errore, setErrore, esegui } = useInvio()
  const doc = useDocumentiDaOrdini()
  const { clienti, articoli, depositi } = useAnagraficheVendita()

  useEffect(() => {
    if (isNuovo) return
    api.get<Ordine>(`/ordini-clienti/${id}`).then(setO).catch((e) => setErrore(messaggioErrore(e)))
  }, [id, isNuovo, setErrore])

  if (!o) return errore ? <Alert>{errore}</Alert> : <Loading />
  if (isNuovo && !puoScrivere) return <Alert type="warning">Il tuo ruolo consente solo la consultazione degli ordini.</Alert>

  const stato = o.stato ?? 'APERTO'
  const modificabile = puoScrivere && (isNuovo || daEvadere(stato))
  const set = <K extends keyof Ordine>(k: K, v: Ordine[K]) => setO({ ...o, [k]: v })
  const clientiScelta = clienti.filter((c) => c.attivo !== false || c.id === o.clienteId)

  const azione = async (fn: () => Promise<void>, ok?: string) => {
    setMessaggio(null)
    if (await esegui(fn) && ok) setMessaggio(ok)
  }
  // Nella PUT le righe esistenti mantengono il loro id: senza id sono nuove, quelle assenti vengono tolte
  const salva = async () => {
    const corpo = { ...o, righe: righePerInvio(o.righe) }
    if (o.id) setO(await api.put<Ordine>(`/ordini-clienti/${o.id}`, corpo))
    else {
      const creato = await api.post<Ordine>('/ordini-clienti', corpo)
      navigate(`/ordini-clienti/${creato.id}`, { replace: true })
      setO(creato)
    }
  }
  const operazione = (percorso: string, domanda: string, ok: string) => {
    if (!confirm(domanda)) return
    void azione(async () => setO(await api.post<Ordine>(`/ordini-clienti/${o.id}/${percorso}`)), ok)
  }
  const elimina = () => {
    if (!confirm(`Eliminare l'ordine ${o.numeroCompleto}? È possibile solo se non è mai stato consegnato né fatturato.`)) return
    void azione(async () => {
      await api.del(`/ordini-clienti/${o.id}`)
      navigate('/ordini-clienti')
    })
  }
  const residuo = o.imponibileResiduo ?? 0

  return (
    <>
      <PageHeader title={isNuovo ? 'Nuovo ordine cliente' : `Ordine n. ${o.numeroCompleto}`} subtitle={o.cliente}>
        {!isNuovo && <StatoOrdineBadge stato={stato} />}
        <button onClick={() => navigate('/ordini-clienti')}><Icona nome="indietro" /> Elenco</button>
        {o.id && <PulsanteStampa percorso={`/ordini-clienti/${o.id}/pdf`} onErrore={setErrore} />}
        {modificabile && <button onClick={() => azione(salva, 'Ordine salvato')} disabled={occupato}>Salva</button>}
        {!isNuovo && daEvadere(stato) && doc.puoDdt && <button className="primary" onClick={() => doc.creaDdt([o.id!])} disabled={doc.occupato}>Crea DDT</button>}
        {!isNuovo && daEvadere(stato) && doc.puoFatturare && <button onClick={() => doc.fattura([o.id!])} disabled={doc.occupato}>Fattura ordine</button>}
        {puoScrivere && !isNuovo && daEvadere(stato) && (
          <button onClick={() => operazione('chiudi', 'Chiudere l\'ordine a saldo? Il residuo non consegnato non verrà più evaso.', 'Ordine chiuso a saldo')} disabled={occupato}>Chiudi a saldo</button>
        )}
        {puoScrivere && !isNuovo && stato === 'APERTO' && (
          <button onClick={() => operazione('annulla', 'Annullare l\'ordine?', 'Ordine annullato')} disabled={occupato}>Annulla ordine</button>
        )}
        {puoScrivere && !isNuovo && (stato === 'ANNULLATO' || o.righe.some((r) => r.chiusa)) && (
          <button onClick={() => operazione('riattiva', 'Riattivare l\'ordine (annulla l\'annullamento o la chiusura a saldo)?', 'Ordine riattivato')} disabled={occupato}>Riattiva</button>
        )}
        {puoScrivere && !isNuovo && stato === 'APERTO' && <button className="danger" onClick={elimina} disabled={occupato}>Elimina</button>}
      </PageHeader>
      {errore && <Alert onClose={() => setErrore(null)}>{errore}</Alert>}
      {doc.errore && <Alert onClose={() => doc.setErrore(null)}>{doc.errore}</Alert>}
      {messaggio && <Alert type="success" onClose={() => setMessaggio(null)}>{messaggio}</Alert>}
      {o.offertaId && <Alert type="info">Ordine generato dall'offerta <Link to={`/offerte/${o.offertaId}`}>{o.offertaNumero}</Link>.</Alert>}

      <div className="card">
        <fieldset className="senza-bordo" disabled={!modificabile}>
          <div className="grid grid-4">
            <div style={{ gridColumn: 'span 2' }}>
              <Field label="Cliente *">
                <select value={o.clienteId ?? ''} disabled={!isNuovo && (o.righe.some((r) => (r.quantitaEvasa ?? 0) > 0))} onChange={(e) => set('clienteId', e.target.value ? Number(e.target.value) : null)}>
                  <option value="">Seleziona…</option>
                  {clientiScelta.map((c) => <option key={c.id} value={c.id}>{c.nomeVisualizzato}</option>)}
                </select>
              </Field>
            </div>
            <Field label="Data *"><input type="date" value={o.data} onChange={(e) => set('data', e.target.value)} /></Field>
            <Field label="Consegna prevista"><input type="date" value={o.dataConsegna ?? ''} onChange={(e) => set('dataConsegna', e.target.value || null)} /></Field>
            <Field label="N. ordine del cliente"><input value={o.riferimentoCliente ?? ''} placeholder="es. OA-2026/45" onChange={(e) => set('riferimentoCliente', e.target.value)} /></Field>
            <Field label="Data ordine del cliente"><input type="date" value={o.dataRiferimentoCliente ?? ''} onChange={(e) => set('dataRiferimentoCliente', e.target.value || null)} /></Field>
            <Field label="Deposito di spedizione">
              <select value={o.depositoId ?? ''} onChange={(e) => set('depositoId', e.target.value ? Number(e.target.value) : null)}>
                <option value="">Predefinito</option>
                {depositi.map((d) => <option key={d.id} value={d.id}>{d.codice} — {d.descrizione}</option>)}
              </select>
            </Field>
            <Field label="Modalità di pagamento">
              <select value={o.modalitaPagamento ?? ''} onChange={(e) => set('modalitaPagamento', e.target.value || null)}>
                <option value="">—</option>
                {MODALITA_PAGAMENTO.map(([k, l]) => <option key={k} value={k}>{k} - {l}</option>)}
              </select>
            </Field>
            <Field label="Condizioni">
              <select value={o.condizioniPagamento ?? ''} onChange={(e) => set('condizioniPagamento', e.target.value || null)}>
                <option value="">—</option>
                {CONDIZIONI_PAGAMENTO.map(([k, l]) => <option key={k} value={k}>{l}</option>)}
              </select>
            </Field>
          </div>
          <Field label="Note" style={{ marginTop: 12 }}><textarea value={o.note ?? ''} onChange={(e) => set('note', e.target.value)} /></Field>
        </fieldset>
      </div>

      <div className="card">
        <div className="card-header">
          <h2>Righe</h2>
          {modificabile && <button onClick={() => set('righe', [...o.righe, rigaVenditaVuota()])}>+ Aggiungi riga</button>}
        </div>
        <RigheVendita righe={o.righe} onChange={(righe) => set('righe', righe)} articoli={articoli} modificabile={modificabile} variante="ordine" />
        {modificabile && o.righe.some((r) => (r.quantitaEvasa ?? 0) > 0) && (
          <p className="muted" style={{ fontSize: '0.8rem' }}>Le righe già consegnate non si possono togliere né cambiare articolo, e la quantità non può scendere sotto l'evaso.</p>
        )}
        <TotaliDocumento righe={o.righe} server={o} usaServer={!modificabile} extra={!isNuovo && residuo > 0 ? { etichetta: 'Imponibile da evadere', valore: residuo } : undefined} />
        <CreatoDa il={o.createdAt} da={o.createdBy} />
      </div>
    </>
  )
}
