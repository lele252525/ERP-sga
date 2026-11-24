import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../api/client'
import type { CausaleDdt, Ddt, DdtSintesi, Fattura, Soggetto, StatoDdt } from '../api/types'
import { Alert, CampoNumero, Empty, Field, Icona, Loading, PageHeader, PulsanteStampa } from '../components/ui'
import { CreatoDa, RigheVendita, StatoDdtBadge, TotaliDocumento } from '../components/Vendite'
import { usePuoScrivere } from '../context/TenantContext'
import { useAnagraficheVendita } from '../utils/anagraficheVendita'
import { CONDIZIONI_PAGAMENTO, MODALITA_PAGAMENTO, rigaVenditaVuota, righePerInvio } from '../utils/documenti'
import { data, dataOra, etichetta, euro, num, oggi } from '../utils/format'
import { messaggioErrore, useApi, useDebounce, useInvio } from '../utils/useApi'

const STATI: StatoDdt[] = ['BOZZA', 'EMESSO', 'FATTURATO']

/** Causali di trasporto dal backend (si fattura solo la vendita). */
function useCausali() {
  const { data } = useApi(() => api.get<CausaleDdt[]>('/ddt/causali'))
  const causali = data ?? []
  const descrizione = (codice: string) => causali.find((c) => c.codice === codice)?.descrizione ?? etichetta(codice)
  const fatturabile = (codice: string) => causali.find((c) => c.codice === codice)?.fatturabile ?? codice === 'VENDITA'
  return { causali, descrizione, fatturabile }
}

/** Fattura differita (TD24) dai DDT emessi dello stesso cliente e dello stesso mese. */
function useFatturaDaDdt() {
  const navigate = useNavigate()
  const puoFatturare = usePuoScrivere('FATTURAZIONE')
  const invio = useInvio()
  const fattura = (ddtIds: number[]) =>
    invio.esegui(async () => {
      const f = await api.post<Fattura>('/fatture/da-ddt', { ddtIds })
      navigate(`/fatture/${f.id}`)
    })
  return { puoFatturare, fattura, ...invio }
}

// ---------------------------------------------------------------- elenco

export default function ElencoDdt() {
  const navigate = useNavigate()
  const puoScrivere = usePuoScrivere('DDT')
  const { descrizione, fatturabile } = useCausali()
  const [anno, setAnno] = useState(() => new Date().getFullYear())
  const [stato, setStato] = useState('')
  const [q, setQ] = useState('')
  const [daFatturare, setDaFatturare] = useState(false)
  const [scelti, setScelti] = useState<DdtSintesi[]>([])
  const annoFiltro = useDebounce(anno, 500)
  const qFiltro = useDebounce(q)
  const { data: elenco, error, loading } = useApi(
    () => api.get<DdtSintesi[]>('/ddt', { anno: annoFiltro || null, stato, q: qFiltro, daFatturare: daFatturare || null }),
    [annoFiltro, stato, qFiltro, daFatturare],
  )
  const fat = useFatturaDaDdt()
  const destinatario = scelti[0]?.destinatarioId
  const seleziona = (d: DdtSintesi, si: boolean) => setScelti(si ? [...scelti, d] : scelti.filter((x) => x.id !== d.id))

  return (
    <>
      <PageHeader title="Documenti di trasporto" subtitle="DDT di consegna: emettendoli si scarica il magazzino e si evadono gli ordini">
        {puoScrivere && <button className="primary" onClick={() => navigate('/ddt/nuovo')}>+ Nuovo DDT</button>}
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
          <Field label="Cerca"><input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Numero o destinatario" /></Field>
          <label className="check"><input type="checkbox" checked={daFatturare} onChange={(e) => setDaFatturare(e.target.checked)} /> Solo da fatturare</label>
        </div>
        {fat.puoFatturare && scelti.length > 0 && (
          <div className="barra-selezione">
            <span>{scelti.length === 1 ? '1 DDT selezionato' : `${scelti.length} DDT selezionati`} di {scelti[0].destinatario}</span>
            <button onClick={() => fat.fattura(scelti.map((d) => d.id))} disabled={fat.occupato}>Fattura DDT</button>
            <button className="link" onClick={() => setScelti([])}>Annulla selezione</button>
          </div>
        )}
        {fat.errore && <Alert onClose={() => fat.setErrore(null)}>{fat.errore}</Alert>}
        {error && <Alert>{error}</Alert>}
        {loading && !elenco ? <Loading /> : elenco && elenco.length > 0 ? (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  {fat.puoFatturare && <th style={{ width: 32 }}></th>}
                  <th>Numero</th>
                  <th>Data</th>
                  <th>Destinatario</th>
                  <th>Causale</th>
                  <th className="num">Colli</th>
                  <th className="num">Imponibile</th>
                  <th>Stato</th>
                </tr>
              </thead>
              <tbody>
                {elenco.map((d) => {
                  const fatturabileOra = d.stato === 'EMESSO' && !d.fatturaId && fatturabile(d.causaleTrasporto)
                  const selezionabile = fatturabileOra && (destinatario == null || destinatario === d.destinatarioId)
                  return (
                    <tr key={d.id} className="clickable" onClick={() => navigate(`/ddt/${d.id}`)}>
                      {fat.puoFatturare && (
                        <td onClick={(e) => e.stopPropagation()}>
                          {fatturabileOra && (
                            <input type="checkbox" checked={scelti.some((x) => x.id === d.id)} disabled={!selezionabile}
                              title={selezionabile ? 'Seleziona per la fattura differita' : 'Si fatturano insieme solo DDT dello stesso cliente'}
                              onChange={(e) => seleziona(d, e.target.checked)} aria-label={`Seleziona DDT ${d.numero ?? ''}`} />
                          )}
                        </td>
                      )}
                      <td><strong>{d.numero ?? <span className="muted">bozza</span>}</strong></td>
                      <td>{data(d.data)}</td>
                      <td>{d.destinatario}</td>
                      <td>{descrizione(d.causaleTrasporto)}</td>
                      <td className="num">{d.numeroColli ?? ''}</td>
                      <td className="num">{euro(d.imponibile)}</td>
                      <td>
                        <StatoDdtBadge stato={d.stato} />
                        {d.fatturaId && <span onClick={(e) => e.stopPropagation()}> <Link to={`/fatture/${d.fatturaId}`}>fattura</Link></span>}
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        ) : <Empty>Nessun DDT</Empty>}
      </div>
    </>
  )
}

// ---------------------------------------------------------------- scheda

const nuovo = (): Ddt => ({ data: oggi(), destinatarioId: null, causaleTrasporto: 'VENDITA', righe: [rigaVenditaVuota()] })

/** Il backend usa date e ora locali "AAAA-MM-GGTHH:MM(:SS)": il campo datetime-local vuole i primi 16 caratteri. */
const perCampoDataOra = (v?: string | null) => (v ? v.substring(0, 16) : '')

export function DdtEditor() {
  const { id } = useParams()
  const isNuovo = id === 'nuovo'
  const navigate = useNavigate()
  const puoScrivere = usePuoScrivere('DDT')
  const [d, setD] = useState<Ddt | null>(isNuovo ? nuovo() : null)
  const [destinazioneDiversa, setDestinazioneDiversa] = useState(false)
  const [messaggio, setMessaggio] = useState<string | null>(null)
  const { occupato, errore, setErrore, esegui } = useInvio()
  const { articoli, depositi } = useAnagraficheVendita()
  // Destinatari: clienti e fornitori (anche i resi a fornitore viaggiano con DDT)
  const soggetti = useApi(() => api.get<Soggetto[]>('/soggetti'))
  const { causali, fatturabile } = useCausali()
  const fat = useFatturaDaDdt()

  useEffect(() => {
    if (isNuovo) return
    api
      .get<Ddt>(`/ddt/${id}`)
      .then((x) => {
        setD(x)
        setDestinazioneDiversa(!!(x.destinazioneIndirizzo || x.destinazioneComune || x.destinazioneDenominazione))
      })
      .catch((e) => setErrore(messaggioErrore(e)))
  }, [id, isNuovo, setErrore])

  if (!d) return errore ? <Alert>{errore}</Alert> : <Loading />
  if (isNuovo && !puoScrivere) return <Alert type="warning">Il tuo ruolo consente solo la consultazione dei DDT.</Alert>

  const stato = d.stato ?? 'BOZZA'
  const modificabile = puoScrivere && stato === 'BOZZA'
  const set = <K extends keyof Ddt>(k: K, v: Ddt[K]) => setD({ ...d, [k]: v })
  const destinatari = (soggetti.data ?? []).filter((s) => s.attivo !== false || s.id === d.destinatarioId)

  const azione = async (fn: () => Promise<void>, ok?: string) => {
    setMessaggio(null)
    if (await esegui(fn) && ok) setMessaggio(ok)
  }
  const salva = async (): Promise<Ddt> => {
    const corpo: Ddt = {
      ...d,
      righe: righePerInvio(d.righe),
      // Senza destinazione diversa si consegna alla sede del destinatario
      ...(destinazioneDiversa ? {} : { destinazioneDenominazione: null, destinazioneIndirizzo: null, destinazioneCap: null, destinazioneComune: null, destinazioneProvincia: null, destinazioneNazione: null }),
      vettore: d.trasportoACura === 'VETTORE' ? d.vettore : null,
    }
    if (d.id) {
      const aggiornato = await api.put<Ddt>(`/ddt/${d.id}`, corpo)
      setD(aggiornato)
      return aggiornato
    }
    const creato = await api.post<Ddt>('/ddt', corpo)
    navigate(`/ddt/${creato.id}`, { replace: true })
    setD(creato)
    return creato
  }
  const emetti = () => {
    if (!confirm('Emettere il DDT? Verrà assegnato il numero, scaricato il magazzino ed evaso l\'eventuale ordine.')) return
    void azione(async () => {
      const salvato = await salva()
      setD(await api.post<Ddt>(`/ddt/${salvato.id}/emetti`))
    }, 'DDT emesso')
  }
  const riapri = () => {
    if (!confirm('Riaprire il DDT in bozza? Il numero resta assegnato; magazzino e ordini tornano come prima dell\'emissione.')) return
    void azione(async () => setD(await api.post<Ddt>(`/ddt/${d.id}/riapri`)), 'DDT riaperto in bozza')
  }
  const elimina = () => {
    if (!confirm('Eliminare la bozza del DDT?')) return
    void azione(async () => {
      await api.del(`/ddt/${d.id}`)
      navigate('/ddt')
    })
  }
  const puoFatturareQuesto = fat.puoFatturare && stato === 'EMESSO' && !d.fatturaId && fatturabile(d.causaleTrasporto)

  return (
    <>
      <PageHeader title={d.numeroCompleto ? `DDT n. ${d.numeroCompleto}` : isNuovo ? 'Nuovo DDT' : 'DDT in bozza'} subtitle={d.destinatario}>
        {!isNuovo && <StatoDdtBadge stato={stato} />}
        <button onClick={() => navigate('/ddt')}><Icona nome="indietro" /> Elenco</button>
        {d.id && <PulsanteStampa percorso={`/ddt/${d.id}/pdf`} onErrore={setErrore} />}
        {modificabile && <button onClick={() => azione(async () => void (await salva()), 'Bozza salvata')} disabled={occupato}>Salva bozza</button>}
        {modificabile && <button className="primary" onClick={emetti} disabled={occupato}>Emetti DDT</button>}
        {puoFatturareQuesto && <button className="primary" onClick={() => fat.fattura([d.id!])} disabled={fat.occupato}>Fattura DDT</button>}
        {puoScrivere && stato === 'EMESSO' && !d.fatturaId && <button onClick={riapri} disabled={occupato}>Riapri</button>}
        {modificabile && d.id && !d.numero && <button className="danger" onClick={elimina} disabled={occupato}>Elimina</button>}
      </PageHeader>
      {errore && <Alert onClose={() => setErrore(null)}>{errore}</Alert>}
      {fat.errore && <Alert onClose={() => fat.setErrore(null)}>{fat.errore}</Alert>}
      {messaggio && <Alert type="success" onClose={() => setMessaggio(null)}>{messaggio}</Alert>}
      {d.fatturaId && <Alert type="info">DDT fatturato: vedi la <Link to={`/fatture/${d.fatturaId}`}>fattura differita</Link>.</Alert>}

      <div className="card">
        <fieldset className="senza-bordo" disabled={!modificabile}>
          <div className="grid grid-4">
            <div style={{ gridColumn: 'span 2' }}>
              <Field label="Destinatario *">
                <select value={d.destinatarioId ?? ''} onChange={(e) => set('destinatarioId', e.target.value ? Number(e.target.value) : null)}>
                  <option value="">Seleziona…</option>
                  {destinatari.map((s) => <option key={s.id} value={s.id}>{s.nomeVisualizzato}</option>)}
                </select>
              </Field>
            </div>
            <Field label="Data *"><input type="date" value={d.data} onChange={(e) => set('data', e.target.value)} /></Field>
            <Field label="Causale del trasporto *">
              <select value={d.causaleTrasporto} onChange={(e) => set('causaleTrasporto', e.target.value as Ddt['causaleTrasporto'])}>
                {(causali.length ? causali : [{ codice: 'VENDITA', descrizione: 'Vendita', fatturabile: true } as CausaleDdt]).map((c) => (
                  <option key={c.codice} value={c.codice}>{c.descrizione}</option>
                ))}
              </select>
            </Field>
            <Field label="Deposito di uscita">
              <select value={d.depositoId ?? ''} onChange={(e) => set('depositoId', e.target.value ? Number(e.target.value) : null)}>
                <option value="">Predefinito</option>
                {depositi.map((x) => <option key={x.id} value={x.id}>{x.codice} — {x.descrizione}</option>)}
              </select>
            </Field>
            <Field label="Modalità di pagamento">
              <select value={d.modalitaPagamento ?? ''} onChange={(e) => set('modalitaPagamento', e.target.value || null)}>
                <option value="">—</option>
                {MODALITA_PAGAMENTO.map(([k, l]) => <option key={k} value={k}>{k} - {l}</option>)}
              </select>
            </Field>
            <Field label="Condizioni">
              <select value={d.condizioniPagamento ?? ''} onChange={(e) => set('condizioniPagamento', e.target.value || null)}>
                <option value="">—</option>
                {CONDIZIONI_PAGAMENTO.map(([k, l]) => <option key={k} value={k}>{l}</option>)}
              </select>
            </Field>
          </div>

          <label className="check" style={{ marginTop: 14 }}>
            <input type="checkbox" checked={destinazioneDiversa} onChange={(e) => setDestinazioneDiversa(e.target.checked)} />
            Luogo di consegna diverso dalla sede del destinatario
          </label>
          {destinazioneDiversa && (
            <div className="grid grid-4" style={{ marginTop: 10 }}>
              <div style={{ gridColumn: 'span 2' }}><Field label="Presso"><input value={d.destinazioneDenominazione ?? ''} placeholder="es. Cantiere Via Verdi" onChange={(e) => set('destinazioneDenominazione', e.target.value)} /></Field></div>
              <div style={{ gridColumn: 'span 2' }}><Field label="Indirizzo"><input value={d.destinazioneIndirizzo ?? ''} placeholder="es. Via Verdi 12" onChange={(e) => set('destinazioneIndirizzo', e.target.value)} /></Field></div>
              <Field label="CAP"><input value={d.destinazioneCap ?? ''} maxLength={5} placeholder="5 cifre" onChange={(e) => set('destinazioneCap', e.target.value)} /></Field>
              <Field label="Comune"><input value={d.destinazioneComune ?? ''} placeholder="es. Milano" onChange={(e) => set('destinazioneComune', e.target.value)} /></Field>
              <Field label="Provincia"><input value={d.destinazioneProvincia ?? ''} maxLength={2} placeholder="es. MI" onChange={(e) => set('destinazioneProvincia', e.target.value.toUpperCase())} /></Field>
              <Field label="Nazione"><input value={d.destinazioneNazione ?? ''} maxLength={2} placeholder="IT" onChange={(e) => set('destinazioneNazione', e.target.value.toUpperCase())} /></Field>
            </div>
          )}

          <h3 style={{ margin: '18px 0 8px' }}>Trasporto</h3>
          <div className="grid grid-4">
            <Field label="Trasporto a cura del">
              <select value={d.trasportoACura ?? ''} onChange={(e) => set('trasportoACura', (e.target.value || null) as Ddt['trasportoACura'])}>
                <option value="">—</option>
                <option value="MITTENTE">Mittente</option>
                <option value="DESTINATARIO">Destinatario</option>
                <option value="VETTORE">Vettore</option>
              </select>
            </Field>
            {d.trasportoACura === 'VETTORE' && (
              <Field label="Vettore"><input value={d.vettore ?? ''} placeholder="es. Trasporti Bianchi S.r.l." onChange={(e) => set('vettore', e.target.value)} /></Field>
            )}
            <Field label="Porto">
              <select value={d.porto ?? ''} onChange={(e) => set('porto', (e.target.value || null) as Ddt['porto'])}>
                <option value="">—</option>
                <option value="FRANCO">Franco</option>
                <option value="ASSEGNATO">Assegnato</option>
              </select>
            </Field>
            <Field label="Aspetto dei beni"><input value={d.aspettoBeni ?? ''} placeholder="es. Scatole, bancali" onChange={(e) => set('aspettoBeni', e.target.value)} /></Field>
            <Field label="N. colli"><CampoNumero facoltativo step="1" min="0" value={d.numeroColli} onChange={(v) => set('numeroColli', v)} /></Field>
            <Field label="Peso lordo (kg)"><CampoNumero facoltativo step="0.01" min="0" value={d.pesoLordo} onChange={(v) => set('pesoLordo', v)} /></Field>
            <Field label="Peso netto (kg)"><CampoNumero facoltativo step="0.01" min="0" value={d.pesoNetto} onChange={(v) => set('pesoNetto', v)} /></Field>
            <Field label="Inizio trasporto"><input type="datetime-local" value={perCampoDataOra(d.dataOraTrasporto)} onChange={(e) => set('dataOraTrasporto', e.target.value || null)} /></Field>
          </div>
          <Field label="Note" style={{ marginTop: 12 }}><textarea value={d.note ?? ''} onChange={(e) => set('note', e.target.value)} /></Field>
        </fieldset>
      </div>

      <div className="card">
        <div className="card-header">
          <h2>Merce consegnata</h2>
          {modificabile && <button onClick={() => set('righe', [...d.righe, rigaVenditaVuota()])}>+ Aggiungi riga</button>}
        </div>
        <RigheVendita righe={d.righe} onChange={(righe) => set('righe', righe)} articoli={articoli} modificabile={modificabile} variante="ddt" />
        {modificabile && d.righe.some((r) => r.ordineRigaId) && (
          <p className="muted" style={{ fontSize: '0.8rem' }}>
            Le righe che evadono un ordine prendono articolo e prezzo dall'ordine: per una consegna parziale riduci la quantità. All'emissione non si può superare il residuo.
          </p>
        )}
        <TotaliDocumento righe={d.righe} server={d} usaServer={!modificabile} />
        {d.dataEmissione && <p className="muted" style={{ fontSize: '0.8rem' }}>Emesso il {dataOra(d.dataEmissione)} · {num(d.righe.length)} righe</p>}
        <CreatoDa il={d.createdAt} da={d.createdBy} />
      </div>
    </>
  )
}
