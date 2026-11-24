import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../api/client'
import type { Deposito, Offerta, OffertaSintesi, Ordine, StatoOfferta } from '../api/types'
import { Alert, CampoNumero, Empty, Field, Icona, Loading, Modal, PageHeader, PulsanteStampa } from '../components/ui'
import { CreatoDa, RigheVendita, StatoOffertaBadge, TotaliDocumento } from '../components/Vendite'
import { usePuoScrivere } from '../context/TenantContext'
import { CONDIZIONI_PAGAMENTO, MODALITA_PAGAMENTO, rigaVenditaVuota, righePerInvio } from '../utils/documenti'
import { data, etichetta, euro, oggi } from '../utils/format'
import { useAnagraficheVendita } from '../utils/anagraficheVendita'
import { messaggioErrore, useApi, useDebounce, useInvio } from '../utils/useApi'

const STATI: StatoOfferta[] = ['BOZZA', 'INVIATA', 'ACCETTATA', 'RIFIUTATA']

// ---------------------------------------------------------------- elenco

export default function Offerte() {
  const navigate = useNavigate()
  const puoScrivere = usePuoScrivere('VENDITE')
  const [anno, setAnno] = useState(() => new Date().getFullYear())
  const [stato, setStato] = useState('')
  const [q, setQ] = useState('')
  const [scadute, setScadute] = useState(false)
  const annoFiltro = useDebounce(anno, 500)
  const qFiltro = useDebounce(q)
  const { data: offerte, error, loading } = useApi(
    () => api.get<OffertaSintesi[]>('/offerte', { anno: annoFiltro || null, stato, q: qFiltro, scadute: scadute || null }),
    [annoFiltro, stato, qFiltro, scadute],
  )

  return (
    <>
      <PageHeader title="Offerte" subtitle="Preventivi ai clienti: dall'offerta accettata si genera l'ordine">
        {puoScrivere && <button className="primary" onClick={() => navigate('/offerte/nuova')}>+ Nuova offerta</button>}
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
          <Field label="Cerca"><input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Numero, cliente o riferimento" /></Field>
          <label className="check"><input type="checkbox" checked={scadute} onChange={(e) => setScadute(e.target.checked)} /> Solo scadute</label>
        </div>
        {error && <Alert>{error}</Alert>}
        {loading && !offerte ? <Loading /> : offerte && offerte.length > 0 ? (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Numero</th>
                  <th>Data</th>
                  <th>Cliente</th>
                  <th>Valida fino al</th>
                  <th className="num">Imponibile</th>
                  <th className="num">Totale</th>
                  <th>Stato</th>
                  <th>Ordine</th>
                </tr>
              </thead>
              <tbody>
                {offerte.map((o) => (
                  <tr key={o.id} className="clickable" onClick={() => navigate(`/offerte/${o.id}`)}>
                    <td><strong>{o.numero}</strong></td>
                    <td>{data(o.data)}</td>
                    <td>{o.cliente}{o.riferimentoCliente && <div className="muted" style={{ fontSize: '0.8rem' }}>Rif. {o.riferimentoCliente}</div>}</td>
                    <td className={o.scaduta ? 'neg' : ''}>{data(o.validaFino)}</td>
                    <td className="num">{euro(o.imponibile)}</td>
                    <td className="num">{euro(o.totale)}</td>
                    <td><StatoOffertaBadge stato={o.stato} scaduta={o.scaduta} /></td>
                    <td onClick={(e) => e.stopPropagation()}>{o.ordineId && <Link to={`/ordini-clienti/${o.ordineId}`}>{o.ordineNumero}</Link>}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : <Empty>Nessuna offerta</Empty>}
      </div>
    </>
  )
}

// ---------------------------------------------------------------- scheda

const nuova = (): Offerta => ({ data: oggi(), clienteId: null, condizioniPagamento: 'TP02', modalitaPagamento: 'MP05', righe: [rigaVenditaVuota()] })

export function OffertaEditor() {
  const { id } = useParams()
  const isNuova = id === 'nuova'
  const navigate = useNavigate()
  const puoScrivere = usePuoScrivere('VENDITE')
  const [o, setO] = useState<Offerta | null>(isNuova ? nuova() : null)
  const [messaggio, setMessaggio] = useState<string | null>(null)
  const [rifiuto, setRifiuto] = useState(false)
  const [generaOrdine, setGeneraOrdine] = useState(false)
  const { occupato, errore, setErrore, esegui } = useInvio()
  const { clienti, articoli, depositi } = useAnagraficheVendita()

  useEffect(() => {
    if (isNuova) return
    api.get<Offerta>(`/offerte/${id}`).then(setO).catch((e) => setErrore(messaggioErrore(e)))
  }, [id, isNuova, setErrore])

  if (!o) return errore ? <Alert>{errore}</Alert> : <Loading />
  if (isNuova && !puoScrivere) return <Alert type="warning">Il tuo ruolo consente solo la consultazione delle offerte.</Alert>

  const stato = o.stato ?? 'BOZZA'
  const modificabile = puoScrivere && (stato === 'BOZZA' || stato === 'INVIATA')
  const set = <K extends keyof Offerta>(k: K, v: Offerta[K]) => setO({ ...o, [k]: v })
  const clientiScelta = clienti.filter((c) => c.attivo !== false || c.id === o.clienteId)

  const azione = async (fn: () => Promise<void>, ok?: string) => {
    setMessaggio(null)
    if (await esegui(fn) && ok) setMessaggio(ok)
  }
  const salva = async (): Promise<Offerta> => {
    const corpo = { ...o, righe: righePerInvio(o.righe) }
    if (o.id) {
      const aggiornata = await api.put<Offerta>(`/offerte/${o.id}`, corpo)
      setO(aggiornata)
      return aggiornata
    }
    const creata = await api.post<Offerta>('/offerte', corpo)
    navigate(`/offerte/${creata.id}`, { replace: true })
    setO(creata)
    return creata
  }
  const cambiaStato = (nuovo: StatoOfferta, motivo?: string) =>
    azione(async () => {
      const salvata = await salva()
      setO(await api.post<Offerta>(`/offerte/${salvata.id}/stato`, { stato: nuovo, motivo: motivo ?? null }))
    }, nuovo === 'INVIATA' ? 'Offerta segnata come inviata al cliente' : nuovo === 'RIFIUTATA' ? 'Offerta segnata come rifiutata' : 'Offerta riportata in bozza')
  // Un'offerta rifiutata non è modificabile: si cambia solo lo stato, senza salvare prima
  const riapri = () =>
    azione(async () => setO(await api.post<Offerta>(`/offerte/${o.id}/stato`, { stato: 'BOZZA', motivo: null })), 'Offerta riportata in bozza')
  const elimina = () => {
    if (!confirm(`Eliminare l'offerta ${o.numeroCompleto ?? ''}?`)) return
    void azione(async () => {
      await api.del(`/offerte/${o.id}`)
      navigate('/offerte')
    })
  }

  return (
    <>
      <PageHeader title={isNuova ? 'Nuova offerta' : `Offerta n. ${o.numeroCompleto}`} subtitle={o.cliente}>
        {!isNuova && <StatoOffertaBadge stato={stato} scaduta={o.scaduta} />}
        <button onClick={() => navigate('/offerte')}><Icona nome="indietro" /> Elenco</button>
        {o.id && <PulsanteStampa percorso={`/offerte/${o.id}/pdf`} onErrore={setErrore} />}
        {modificabile && <button onClick={() => azione(async () => void (await salva()), 'Offerta salvata')} disabled={occupato}>Salva</button>}
        {modificabile && stato === 'BOZZA' && <button onClick={() => cambiaStato('INVIATA')} disabled={occupato}>Segna come inviata</button>}
        {modificabile && stato === 'INVIATA' && <button onClick={() => cambiaStato('BOZZA')} disabled={occupato}>Riporta in bozza</button>}
        {modificabile && !isNuova && <button onClick={() => setRifiuto(true)} disabled={occupato}>Rifiutata</button>}
        {puoScrivere && stato === 'RIFIUTATA' && <button onClick={riapri} disabled={occupato}>Riapri in bozza</button>}
        {modificabile && !isNuova && <button className="primary" onClick={() => setGeneraOrdine(true)} disabled={occupato}>Genera ordine</button>}
        {puoScrivere && !isNuova && stato !== 'ACCETTATA' && <button className="danger" onClick={elimina} disabled={occupato}>Elimina</button>}
      </PageHeader>
      {errore && <Alert onClose={() => setErrore(null)}>{errore}</Alert>}
      {messaggio && <Alert type="success" onClose={() => setMessaggio(null)}>{messaggio}</Alert>}
      {o.ordineId && <Alert type="info">Offerta accettata: ha generato l'ordine <Link to={`/ordini-clienti/${o.ordineId}`}>{o.ordineNumero}</Link>.</Alert>}
      {stato === 'RIFIUTATA' && <Alert type="warning">Offerta rifiutata{o.motivoRifiuto ? `: ${o.motivoRifiuto}` : ''}.</Alert>}

      <div className="card">
        <fieldset className="senza-bordo" disabled={!modificabile}>
          <div className="grid grid-4">
            <div style={{ gridColumn: 'span 2' }}>
              <Field label="Cliente *">
                <select value={o.clienteId ?? ''} onChange={(e) => set('clienteId', e.target.value ? Number(e.target.value) : null)}>
                  <option value="">Seleziona…</option>
                  {clientiScelta.map((c) => <option key={c.id} value={c.id}>{c.nomeVisualizzato}</option>)}
                </select>
              </Field>
            </div>
            <Field label="Data *"><input type="date" value={o.data} onChange={(e) => set('data', e.target.value)} /></Field>
            <Field label="Valida fino al"><input type="date" value={o.validaFino ?? ''} onChange={(e) => set('validaFino', e.target.value || null)} /></Field>
            <Field label="Riferimento del cliente"><input value={o.riferimentoCliente ?? ''} placeholder="es. richiesta del 10/11" onChange={(e) => set('riferimentoCliente', e.target.value)} /></Field>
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
            <Field label="Termini di consegna"><input value={o.terminiConsegna ?? ''} placeholder="es. 30 giorni dall'ordine" onChange={(e) => set('terminiConsegna', e.target.value)} /></Field>
          </div>
          <Field label="Note" style={{ marginTop: 12 }}><textarea value={o.note ?? ''} onChange={(e) => set('note', e.target.value)} /></Field>
        </fieldset>
      </div>

      <div className="card">
        <div className="card-header">
          <h2>Righe</h2>
          {modificabile && <button onClick={() => set('righe', [...o.righe, rigaVenditaVuota()])}>+ Aggiungi riga</button>}
        </div>
        <RigheVendita righe={o.righe} onChange={(righe) => set('righe', righe)} articoli={articoli} modificabile={modificabile} variante="offerta" />
        <TotaliDocumento righe={o.righe} server={o} usaServer={!modificabile} />
        <CreatoDa il={o.createdAt} da={o.createdBy} />
      </div>

      {rifiuto && (
        <MotivoRifiuto
          onClose={() => setRifiuto(false)}
          onConferma={(motivo) => {
            setRifiuto(false)
            void cambiaStato('RIFIUTATA', motivo)
          }}
        />
      )}
      {generaOrdine && o.id && (
        <GeneraOrdine
          offerta={o}
          depositi={depositi}
          salvaPrima={salva}
          onClose={() => setGeneraOrdine(false)}
          onCreato={(ordine) => navigate(`/ordini-clienti/${ordine.id}`)}
        />
      )}
    </>
  )
}

function MotivoRifiuto({ onClose, onConferma }: { onClose: () => void; onConferma: (motivo: string) => void }) {
  const [motivo, setMotivo] = useState('')
  return (
    <Modal title="Offerta rifiutata" onClose={onClose}>
      <Field label="Motivo (facoltativo)">
        <textarea value={motivo} onChange={(e) => setMotivo(e.target.value)} placeholder="es. prezzo troppo alto, tempi di consegna" autoFocus />
      </Field>
      <div className="form-actions">
        <button onClick={onClose}>Annulla</button>
        <button className="danger" onClick={() => onConferma(motivo.trim())}>Segna come rifiutata</button>
      </div>
    </Modal>
  )
}

/** Accettazione dell'offerta: crea l'ordine cliente con i dati del cliente (numero e data del suo ordine). */
function GeneraOrdine({ offerta, depositi, salvaPrima, onClose, onCreato }: {
  offerta: Offerta
  depositi: Deposito[]
  salvaPrima: () => Promise<Offerta>
  onClose: () => void
  onCreato: (o: Ordine) => void
}) {
  const [d, setD] = useState({ data: oggi(), riferimentoCliente: offerta.riferimentoCliente ?? '', dataRiferimentoCliente: '', dataConsegna: '', depositoId: '' })
  const { occupato, errore, esegui } = useInvio()
  const conferma = async () => {
    let ordine: Ordine | null = null
    const ok = await esegui(async () => {
      const salvata = await salvaPrima()
      ordine = await api.post<Ordine>(`/offerte/${salvata.id}/ordine`, {
        data: d.data || null,
        riferimentoCliente: d.riferimentoCliente || null,
        dataRiferimentoCliente: d.dataRiferimentoCliente || null,
        dataConsegna: d.dataConsegna || null,
        depositoId: d.depositoId ? Number(d.depositoId) : null,
      })
    })
    if (ok && ordine) onCreato(ordine)
  }
  return (
    <Modal title="Genera ordine dall'offerta" onClose={onClose}>
      {errore && <Alert>{errore}</Alert>}
      <p style={{ marginTop: 0 }}>L'offerta diventa <strong>accettata</strong> e le sue righe passano in un nuovo ordine cliente.</p>
      <div className="grid grid-2">
        <Field label="Data ordine"><input type="date" value={d.data} onChange={(e) => setD({ ...d, data: e.target.value })} /></Field>
        <Field label="Consegna prevista"><input type="date" value={d.dataConsegna} onChange={(e) => setD({ ...d, dataConsegna: e.target.value })} /></Field>
        <Field label="N. ordine del cliente"><input value={d.riferimentoCliente} placeholder="es. OA-2026/45" onChange={(e) => setD({ ...d, riferimentoCliente: e.target.value })} /></Field>
        <Field label="Data ordine del cliente"><input type="date" value={d.dataRiferimentoCliente} onChange={(e) => setD({ ...d, dataRiferimentoCliente: e.target.value })} /></Field>
        <Field label="Deposito di spedizione">
          <select value={d.depositoId} onChange={(e) => setD({ ...d, depositoId: e.target.value })}>
            <option value="">Predefinito</option>
            {depositi.map((x) => <option key={x.id} value={x.id}>{x.codice} — {x.descrizione}</option>)}
          </select>
        </Field>
      </div>
      <div className="form-actions">
        <button onClick={onClose}>Annulla</button>
        <button className="primary" onClick={conferma} disabled={occupato}>Genera ordine</button>
      </div>
    </Modal>
  )
}
