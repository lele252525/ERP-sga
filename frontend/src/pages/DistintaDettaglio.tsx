import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../api/client'
import type { AnalisiCosti, AnalisiFabbisogni, AnalisiTempi, Articolo, ConversioneUnita, ConversioniArticolo, Lavorazione, Deposito, Distinta, DistintaFase, DistintaRiga, DistintaSintesi, EsitoProduzione, Esplosione, Fabbisogno, NodoEsplosione, PoliticaCosto, Processo, StatoDistinta, Tenant } from '../api/types'
import { Alert, Badge, Empty, Field, Loading, Modal, PageHeader, Tabs, Icona, CampoNumero } from '../components/ui'
import { dataOra, durata, euro, num, oggi } from '../utils/format'
import { unitaAmmesse } from '../utils/unita'
import { StatoDistintaBadge } from './DistinteBase'
import { messaggioErrore, useApi, useDebounce, useInvio } from '../utils/useApi'
import { TipoArticoloBadge } from './Articoli'
import { usePuoScrivere, useTenant } from '../context/TenantContext'

type Tab = 'struttura' | 'esplosione' | 'costi' | 'tempi' | 'fabbisogni'

// Una distinta nuova nasce sempre in bozza: si mette in uso con "Attiva questa versione"
const vuota = (): Distinta => ({ articoloId: null, descrizione: '', note: '', lottoStandard: null, righe: [], fasi: [] })
const rigaVuota = (): DistintaRiga => ({ componenteId: null, unitaMisura: null, quantita: 0, scartoPercentuale: 0, note: '' })
const faseVuota = (): DistintaFase => ({ processoId: null, descrizione: '', tempoAttrezzaggio: 0, tempoCiclo: 0, note: '' })

/**
 * Corpo da inviare: la posizione delle fasi segue l'ordine della lista (il backend la riassegna comunque).
 * Se `fasi` non è mai arrivato dal server resta assente, così il backend lascia invariato il ciclo invece di svuotarlo.
 */
const perInvio = (d: Distinta): Distinta => ({
  ...d,
  fasi: d.fasi?.map((f, i) => ({ ...f, posizione: (i + 1) * 10 })),
})

export default function DistintaDettaglio() {
  const { id } = useParams()
  const nuova = id === 'nuova'
  const navigate = useNavigate()
  const puoScrivere = usePuoScrivere('DISTINTA_BASE')
  const [tab, setTab] = useState<Tab>('struttura')
  const [distinta, setDistinta] = useState<Distinta | null>(nuova ? vuota() : null)
  // true quando l'utente ha modifiche non ancora salvate (non vanno perse ricaricando dal server)
  const [modificata, setModificata] = useState(false)
  const [messaggio, setMessaggio] = useState<string | null>(null)
  const invio = useInvio()
  const { errore, setErrore, occupato } = invio
  const articoli = useApi(() => api.get<Articolo[]>('/articoli', { soloAttivi: true }))

  useEffect(() => {
    if (nuova) return
    api
      .get<Distinta>(`/distinte-base/${id}`)
      .then((d) => {
        setDistinta(d)
        setModificata(false)
      })
      .catch((e) => setErrore(messaggioErrore(e)))
  }, [id, nuova, setErrore])

  if (!distinta) return errore ? <Alert>{errore}</Alert> : <Loading />
  if (nuova && !puoScrivere) return <Alert type="warning">Il tuo ruolo consente solo la consultazione delle distinte base.</Alert>

  const titolo = nuova ? 'Nuova distinta base' : `Distinta ${distinta.articoloCodice} v${distinta.versione}`
  // Solo la bozza si modifica e si elimina; la versione attiva (rilasciata) e le obsolete restano come sono
  const stato = distinta.stato ?? (distinta.attiva ? 'RILASCIATA' : 'BOZZA')
  const bozza = nuova || stato === 'BOZZA'

  const esegui = async (azione: () => Promise<unknown>, ok: string) => {
    setMessaggio(null)
    if (await invio.esegui(azione)) setMessaggio(ok)
  }

  const salva = () =>
    esegui(async () => {
      if (nuova) {
        const creata = await api.post<Distinta>('/distinte-base', perInvio(distinta))
        setModificata(false)
        navigate(`/distinte-base/${creata.id}`, { replace: true })
      } else {
        setDistinta(await api.put<Distinta>(`/distinte-base/${distinta.id}`, perInvio(distinta)))
        setModificata(false)
      }
    }, 'Distinta salvata')

  const modifica = (d: Distinta) => {
    setDistinta(d)
    setModificata(true)
  }

  /** Dopo la modifica del costo d'acquisto di un componente: aggiorna i costi senza perdere modifiche non salvate. */
  const costoAggiornato = async (articoloId: number, costo: number) => {
    articoli.reload()
    if (!modificata && distinta.id) {
      setDistinta(await api.get<Distinta>(`/distinte-base/${distinta.id}`))
      setMessaggio('Costo aggiornato: costo standard ricalcolato')
    } else {
      setDistinta({ ...distinta, righe: distinta.righe.map((r) => (r.componenteId === articoloId ? { ...r, costoUnitario: costo } : r)) })
      setMessaggio('Costo aggiornato nell\'anagrafica: salva la distinta per ricalcolare il costo standard')
    }
  }

  // La nuova versione copia componenti e ciclo, senza gli id delle righe della versione di partenza
  // La copia la fa il server (componenti e ciclo della versione salvata): nasce in bozza
  const nuovaVersione = async () => {
    if (modificata && !confirm('La nuova versione copia la distinta salvata: le modifiche non salvate non vengono riportate. Continuare?')) return
    await esegui(async () => {
      const creata = await api.post<Distinta>(`/distinte-base/${distinta.id}/nuova-versione`)
      navigate(`/distinte-base/${creata.id}`)
    }, 'Creata una nuova versione in bozza: modificala e poi premi Attiva questa versione')
  }

  const attiva = async () => {
    if (modificata && !confirm('Ci sono modifiche non salvate: si attiva la versione salvata. Continuare?')) return
    await esegui(async () => {
      setDistinta(await api.post<Distinta>(`/distinte-base/${distinta.id}/rilascia`))
      setModificata(false)
    }, 'Versione attivata: è quella usata da costi e produzione')
  }

  const togliDallUso = async () => {
    if (!confirm(`Togliere dall'uso la versione ${distinta.versione}? Diventa obsoleta e ${distinta.articoloCodice} resta senza distinta attiva: non si potrà produrre finché non attivi una versione.`)) return
    await esegui(async () => setDistinta(await api.post<Distinta>(`/distinte-base/${distinta.id}/obsoleta`)), 'Versione tolta dall\'uso (obsoleta)')
  }

  const elimina = async () => {
    if (!confirm('Eliminare questa bozza della distinta base?')) return
    await esegui(async () => {
      await api.del(`/distinte-base/${distinta.id}`)
      navigate('/distinte-base')
    }, 'Distinta eliminata')
  }

  return (
    <>
      <PageHeader title={titolo} subtitle={distinta.articoloDescrizione ?? 'Definisci i componenti necessari per produrre 1 unità'}>
        <button onClick={() => navigate('/distinte-base')}><Icona nome="indietro" /> Elenco</button>
        {puoScrivere && !nuova && stato !== 'RILASCIATA' && <button onClick={attiva} disabled={occupato}>Attiva questa versione</button>}
        {puoScrivere && !nuova && stato === 'RILASCIATA' && <button onClick={togliDallUso} disabled={occupato}>Togli dall'uso</button>}
        {puoScrivere && !nuova && <button onClick={nuovaVersione} disabled={occupato}>Salva come nuova versione</button>}
        {puoScrivere && bozza && !nuova && <button className="danger" onClick={elimina} disabled={occupato}>Elimina</button>}
      </PageHeader>
      {errore && <Alert onClose={() => setErrore(null)}>{errore}</Alert>}
      {messaggio && <Alert type="success" onClose={() => setMessaggio(null)}>{messaggio}</Alert>}
      {!nuova && !bozza && (
        <Alert type="info">
          {stato === 'RILASCIATA'
            ? <>Versione attiva{distinta.rilasciataIl ? ` dal ${dataOra(distinta.rilasciataIl)}` : ''}{distinta.rilasciataDa ? ` (${distinta.rilasciataDa})` : ''}: è quella usata da costi e produzione e non si modifica.</>
            : <>Versione obsoleta: resta nello storico e non si modifica.</>}
          {puoScrivere && ' Per cambiarla premi Salva come nuova versione: la copia nasce in bozza.'}
        </Alert>
      )}

      {!nuova && (
        <Tabs<Tab>
          value={tab}
          onChange={setTab}
          tabs={[
            ['struttura', 'Struttura e ciclo'],
            ['esplosione', 'Esplosione'],
            ['costi', 'Costi'],
            ['tempi', 'Tempi'],
            ['fabbisogni', 'Fabbisogni e produzione'],
          ]}
        />
      )}

      {tab === 'struttura' && (
        <Struttura
          distinta={distinta}
          setDistinta={modifica}
          articoli={articoli.data ?? []}
          nuova={nuova}
          onSalva={salva}
          occupato={occupato}
          onCostoAggiornato={costoAggiornato}
          solaLettura={!puoScrivere || !bozza}
          stato={nuova ? null : stato}
        />
      )}
      {tab === 'esplosione' && distinta.id && <EsplosioneView id={distinta.id} />}
      {tab === 'costi' && distinta.id && <CostiView id={distinta.id} lotto={distinta.lottoStandard ?? 1} />}
      {tab === 'tempi' && distinta.id && <TempiView id={distinta.id} lotto={distinta.lottoStandard ?? 1} />}
      {tab === 'fabbisogni' && distinta.id && <FabbisogniView id={distinta.id} attiva={stato === 'RILASCIATA'} />}
    </>
  )
}

// ------------------------------------------------------------------ struttura

const POLITICHE: Record<PoliticaCosto, string> = {
  ANAGRAFICA: "il prezzo d'acquisto dell'articolo",
  ULTIMO_ACQUISTO: "il costo dell'ultimo acquisto (o il prezzo d'acquisto dell'articolo, se manca)",
  MEDIO_PONDERATO: "il costo medio di magazzino (o il prezzo d'acquisto dell'articolo, se manca)",
}

/** Conversioni proprie dei componenti usati nelle righe, lette una volta per articolo. */
function useConversioniComponenti(ids: (number | null)[]) {
  const [mappa, setMappa] = useState<Record<number, ConversioniArticolo['conversioni']>>({})
  const mancanti = [...new Set(ids.filter((id): id is number => id != null && !(id in mappa)))]
  const chiave = mancanti.join(',')
  useEffect(() => {
    if (!chiave) return
    let annullato = false
    Promise.all(
      chiave.split(',').map((id) =>
        api.get<ConversioniArticolo>(`/articoli/${id}/conversioni`).then((c) => [Number(id), c.conversioni] as const).catch(() => [Number(id), []] as const),
      ),
    ).then((lette) => {
      if (!annullato) setMappa((m) => ({ ...m, ...Object.fromEntries(lette) }))
    })
    return () => {
      annullato = true
    }
  }, [chiave])
  return mappa
}

function Struttura({ distinta, setDistinta, articoli, nuova, onSalva, occupato, onCostoAggiornato, solaLettura, stato }: {
  distinta: Distinta
  setDistinta: (d: Distinta) => void
  articoli: Articolo[]
  nuova: boolean
  onSalva: () => void
  occupato: boolean
  onCostoAggiornato: (articoloId: number, costo: number) => Promise<void>
  solaLettura: boolean
  stato: StatoDistinta | null
}) {
  // Il costo dei materiali segue la politica di costo dell'azienda (Impostazioni azienda)
  const politica = useApi(() => api.get<Tenant>('/azienda')).data?.politicaCosto ?? null
  // Il costo d'acquisto si modifica nell'anagrafica articoli: serve anche quel permesso, e conta solo con la politica "anagrafica"
  const puoModificareCosti = usePuoScrivere('ARTICOLI') && !solaLettura && politica === 'ANAGRAFICA'
  const generali = useApi(() => api.get<ConversioneUnita[]>('/unita-misura/conversioni')).data ?? []
  const proprie = useConversioniComponenti(solaLettura ? [] : distinta.righe.map((r) => r.componenteId))
  const producibili = articoli.filter((a) => a.tipo === 'PRODOTTO_FINITO' || a.tipo === 'SEMILAVORATO')
  const componenti = articoli.filter((a) => a.tipo !== 'SERVIZIO' && a.id !== distinta.articoloId)
  const prodotto = articoli.find((a) => a.id === distinta.articoloId)
  // Distinte attive per articolo: un componente che ne ha una è un semilavorato con costo calcolato
  const distinte = useApi(() => api.get<DistintaSintesi[]>('/distinte-base'))
  const distintaAttivaDi = (articoloId: number | null) => distinte.data?.find((d) => d.articoloId === articoloId && d.attiva)
  const [costoDa, setCostoDa] = useState<Articolo | null>(null)
  const margine = prodotto && prodotto.prezzoVendita > 0 && distinta.costoStandard != null ? prodotto.prezzoVendita - distinta.costoStandard : null
  const setRiga = (i: number, patch: Partial<DistintaRiga>) =>
    setDistinta({ ...distinta, righe: distinta.righe.map((r, j) => (j === i ? { ...r, ...patch } : r)) })
  const fasi = distinta.fasi ?? []
  const setFasi = (nuove: DistintaFase[]) => setDistinta({ ...distinta, fasi: nuove })
  const processi = useApi(() => api.get<Processo[]>('/processi'))
  const setFase = (i: number, patch: Partial<DistintaFase>) => setFasi(fasi.map((f, j) => (j === i ? { ...f, ...patch } : f)))
  const sposta = (i: number, delta: -1 | 1) => {
    const j = i + delta
    if (j < 0 || j >= fasi.length) return
    const copia = [...fasi]
    ;[copia[i], copia[j]] = [copia[j], copia[i]]
    setFasi(copia)
  }
  const scegliProcesso = (i: number, id: string) => {
    const p = processi.data?.find((x) => x.id === Number(id))
    setFase(i, { processoId: p?.id ?? null, processoCodice: p?.codice, processoDescrizione: p?.descrizione, reparto: p?.reparto, esterno: p?.esterno })
  }
  // Processi proponibili: gli attivi, più quelli già usati nel ciclo anche se nel frattempo disattivati
  const processiScelta = (processi.data ?? []).filter((p) => p.attivo || fasi.some((f) => f.processoId === p.id))

  return (
    <div className="card">
      <fieldset className="senza-bordo" disabled={solaLettura}>
      <div className="grid grid-3">
        <Field label="Articolo prodotto *">
          <select
            value={distinta.articoloId ?? ''}
            disabled={!nuova}
            onChange={(e) => setDistinta({ ...distinta, articoloId: e.target.value ? Number(e.target.value) : null })}
          >
            <option value="">Seleziona…</option>
            {producibili.map((a) => (
              <option key={a.id} value={a.id}>{a.codice} — {a.descrizione}</option>
            ))}
            {!nuova && !producibili.some((a) => a.id === distinta.articoloId) && (
              <option value={distinta.articoloId ?? ''}>{distinta.articoloCodice}</option>
            )}
          </select>
        </Field>
        <Field label="Descrizione">
          <input value={distinta.descrizione ?? ''} onChange={(e) => setDistinta({ ...distinta, descrizione: e.target.value })} />
        </Field>
        <div className="grid grid-2" style={{ alignItems: 'end' }}>
          <Field label="Lotto standard">
            <CampoNumero
              step="1"
              min="0"
              facoltativo
              placeholder={nuova ? '1' : 'invariato'}
              value={distinta.lottoStandard}
              title="Quantità su cui si ripartisce il tempo di attrezzaggio nel calcolo del costo standard"
              onChange={(v) => setDistinta({ ...distinta, lottoStandard: v })}
            />
          </Field>
          <div style={{ paddingBottom: 8 }}>
            <StatoDistintaBadge stato={stato ?? 'BOZZA'} />
          </div>
        </div>
      </div>

      {distinta.costoStandard != null && (
        <div className="totali" style={{ marginTop: 16 }}>
          <div><div className="label">Materiali</div><div className="value">{euro(distinta.costoMateriali)}</div></div>
          <div><div className="label">Lavorazioni</div><div className="value">{euro(distinta.costoLavorazioni)}</div></div>
          <div><div className="label">Costo standard (1 unità)</div><div className="value">{euro(distinta.costoStandard)}</div></div>
          <div><div className="label">Tempo per pezzo</div><div className="value">{durata(distinta.tempoPerPezzo)}</div></div>
          {margine != null && prodotto && (
            <>
              <div title="Prezzo di vendita dell'articolo (anagrafica Articoli)"><div className="label">Prezzo di vendita</div><div className="value">{euro(prodotto.prezzoVendita)}</div></div>
              <div>
                <div className="label">Margine</div>
                <div className={`value ${margine >= 0 ? 'pos' : 'neg'}`}>
                  {euro(margine)} <span className="muted" style={{ fontSize: '0.8rem', fontWeight: 500 }}>({num(Math.round((margine / prodotto.prezzoVendita) * 1000) / 10)}%)</span>
                </div>
              </div>
            </>
          )}
        </div>
      )}

      <div className="card-header" style={{ marginTop: 20 }}>
        <h2>Componenti (per 1 unità)</h2>
        {!solaLettura && <button onClick={() => setDistinta({ ...distinta, righe: [...distinta.righe, rigaVuota()] })}>+ Aggiungi componente</button>}
      </div>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th style={{ width: '36%' }}>Componente</th>
              <th className="num">Quantità</th>
              <th style={{ width: 90 }} title="Vuota = unità base del componente. Un'altra unità si converte con le conversioni generali o dell'articolo">Unità</th>
              <th className="num">Scarto %</th>
              <th>Note</th>
              <th className="num" title="Per unità base del componente. Materiali: secondo la politica di costo dell'azienda. Semilavorati: calcolato dalla loro distinta.">Costo unitario</th>
              {!solaLettura && <th></th>}
            </tr>
          </thead>
          <tbody>
            {distinta.righe.map((r, i) => {
              const articolo = articoli.find((a) => a.id === r.componenteId)
              const sotto = distintaAttivaDi(r.componenteId)
              const costo = r.costoUnitario ?? (sotto ? null : articolo?.prezzoAcquisto)
              // Unità della riga: vuota (o uguale alla base) = unità base del componente
              const base = articolo?.unitaMisura ?? r.unitaBase ?? ''
              const unitaRiga = r.unitaMisura && r.unitaMisura !== base ? r.unitaMisura : ''
              const ammesse = base ? unitaAmmesse(base, generali, r.componenteId != null ? proprie[r.componenteId] : []) : []
              const fattore = unitaRiga ? (ammesse.find((u) => u.unita === unitaRiga)?.fattore ?? r.fattoreConversione) : 1
              return (
              <tr key={i}>
                <td>
                  <select value={r.componenteId ?? ''} aria-label="Componente" onChange={(e) => setRiga(i, { componenteId: e.target.value ? Number(e.target.value) : null, unitaMisura: null })}>
                    <option value="">Seleziona…</option>
                    {componenti.map((a) => (
                      <option key={a.id} value={a.id}>{a.codice} — {a.descrizione} ({a.unitaMisura})</option>
                    ))}
                    {r.componenteId != null && !componenti.some((a) => a.id === r.componenteId) && (
                      <option value={r.componenteId}>{r.componenteCodice} — {r.componenteDescrizione}</option>
                    )}
                  </select>
                </td>
                <td>
                  <CampoNumero step="0.0001" min="0" value={r.quantita} aria-label="Quantità" onChange={(v) => setRiga(i, { quantita: v })} />
                  {unitaRiga && fattore != null && r.quantita > 0 && (
                    <div className="muted" style={{ fontSize: '0.75rem' }} title="Quantità nell'unità base del componente, senza scarto">= {num(r.quantita * fattore)} {base}</div>
                  )}
                </td>
                <td>
                  <select value={unitaRiga} aria-label="Unità della riga" disabled={r.componenteId == null} onChange={(e) => setRiga(i, { unitaMisura: e.target.value || null })}>
                    <option value="">{base || '—'}</option>
                    {ammesse.map((u) => <option key={u.unita} value={u.unita}>{u.unita}</option>)}
                    {unitaRiga && !ammesse.some((u) => u.unita === unitaRiga) && <option value={unitaRiga}>{unitaRiga}</option>}
                  </select>
                </td>
                <td><CampoNumero step="0.01" min="0" max="99.99" value={r.scartoPercentuale} onChange={(v) => setRiga(i, { scartoPercentuale: v })} /></td>
                <td><input value={r.note ?? ''} onChange={(e) => setRiga(i, { note: e.target.value })} /></td>
                <td className="num">
                  {r.componenteId == null ? null : sotto ? (
                    // Semilavorato: il costo deriva dalla sua distinta (materiali + lavorazioni)
                    <>
                      {costo != null ? euro(costo) : <span className="muted">da calcolare</span>}
                      <div style={{ fontSize: '0.75rem' }}>
                        <Link to={`/distinte-base/${sotto.id}`}>dalla sua distinta</Link>
                      </div>
                    </>
                  ) : articolo && puoModificareCosti ? (
                    <button
                      className="small"
                      onClick={() => setCostoDa(articolo)}
                      title="Modifica il prezzo d'acquisto nell'anagrafica dell'articolo"
                    >
                      {euro(costo ?? 0)} <Icona nome="modifica" size={12} />
                    </button>
                  ) : (
                    <span className="muted">{costo != null ? euro(costo) : ''}</span>
                  )}
                  {unitaRiga && r.componenteId != null && <div className="muted" style={{ fontSize: '0.75rem' }}>per {base}</div>}
                </td>
                {!solaLettura && (
                  <td>
                    <button className="danger small" onClick={() => setDistinta({ ...distinta, righe: distinta.righe.filter((_, j) => j !== i) })} aria-label="Elimina" title="Elimina"><Icona nome="elimina" /></button>
                  </td>
                )}
              </tr>
              )
            })}
          </tbody>
        </table>
      </div>
      {distinta.righe.length === 0 ? (
        <Empty>Aggiungi almeno un componente</Empty>
      ) : (
        <p className="muted" style={{ fontSize: '0.8rem' }}>
          Il costo dei materiali è {politica ? POLITICHE[politica] : "quello indicato dalla politica di costo dell'azienda"}
          {puoModificareCosti ? ': fai clic sul costo per modificarlo' : ''} (politica di costo in Impostazioni azienda). Il costo dei semilavorati
          è calcolato dalla loro distinta. Il prezzo di vendita si imposta nell'anagrafica <Link to="/articoli">Articoli</Link>.
        </p>
      )}
      {costoDa && (
        <CostoAcquistoModal
          articolo={costoDa}
          onClose={() => setCostoDa(null)}
          onSaved={async (costo) => {
            setCostoDa(null)
            await onCostoAggiornato(costoDa.id!, costo)
          }}
        />
      )}

      <div className="card-header" style={{ marginTop: 24 }}>
        <h2>Ciclo di lavorazione</h2>
        {!solaLettura && <button onClick={() => setFasi([...fasi, faseVuota()])}>+ Aggiungi fase</button>}
      </div>
      {processi.error && <Alert type="warning">Elenco dei processi non disponibile: {processi.error}</Alert>}
      {fasi.length > 0 ? (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th style={{ width: 50 }}>Pos.</th>
                <th style={{ width: '28%' }}>Processo</th>
                <th>Descrizione fase</th>
                <th className="num" style={{ width: 130 }} title="Minuti per lotto">Attrezzaggio (min/lotto)</th>
                <th className="num" style={{ width: 130 }} title="Minuti per pezzo">Ciclo (min/pz)</th>
                <th>Note</th>
                <th style={{ width: 110 }}></th>
              </tr>
            </thead>
            <tbody>
              {fasi.map((f, i) => (
                <tr key={f.id ?? `nuova-${i}`}>
                  <td className="muted">{(i + 1) * 10}</td>
                  <td>
                    <select value={f.processoId ?? ''} onChange={(e) => scegliProcesso(i, e.target.value)}>
                      <option value="">Seleziona…</option>
                      {processiScelta.map((p) => (
                        <option key={p.id} value={p.id}>
                          {p.codice} — {p.descrizione}{p.esterno ? ' (esterno)' : ''}
                        </option>
                      ))}
                      {/* Processo del ciclo non presente nell'elenco (es. elenco non ancora caricato) */}
                      {f.processoId != null && !processiScelta.some((p) => p.id === f.processoId) && (
                        <option value={f.processoId}>{f.processoCodice ?? f.processoId}</option>
                      )}
                    </select>
                    {(f.reparto || f.esterno) && (
                      <div className="muted" style={{ fontSize: '0.75rem' }}>
                        {f.esterno ? 'lavorazione esterna' : `reparto ${f.reparto}`}
                      </div>
                    )}
                  </td>
                  <td><input value={f.descrizione ?? ''} placeholder="Come da processo" onChange={(e) => setFase(i, { descrizione: e.target.value })} /></td>
                  <td>
                    <CampoNumero step="0.01" min="0" value={f.tempoAttrezzaggio} onChange={(v) => setFase(i, { tempoAttrezzaggio: v })} />
                  </td>
                  <td>
                    <CampoNumero step="0.0001" min="0" value={f.tempoCiclo} onChange={(v) => setFase(i, { tempoCiclo: v })} />
                  </td>
                  <td><input value={f.note ?? ''} onChange={(e) => setFase(i, { note: e.target.value })} /></td>
                  <td style={{ whiteSpace: 'nowrap' }}>
                    <button className="small" onClick={() => sposta(i, -1)} disabled={i === 0} aria-label="Sposta su" title="Sposta su"><Icona nome="su" /></button>{' '}
                    <button className="small" onClick={() => sposta(i, 1)} disabled={i === fasi.length - 1} aria-label="Sposta giù" title="Sposta giù"><Icona nome="giu" /></button>{' '}
                    <button className="danger small" onClick={() => setFasi(fasi.filter((_, j) => j !== i))} aria-label="Elimina fase" title="Elimina"><Icona nome="elimina" /></button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : (
        <Empty>Nessuna fase: il costo standard comprende solo i materiali</Empty>
      )}
      <p className="muted" style={{ fontSize: '0.8rem' }}>
        Tempi in minuti. L'attrezzaggio si ripartisce sul lotto standard; le lavorazioni esterne si valorizzano al costo per pezzo del processo.
      </p>

      <Field label="Note" style={{ marginTop: 12 }}>
        <textarea value={distinta.note ?? ''} onChange={(e) => setDistinta({ ...distinta, note: e.target.value })} />
      </Field>
      </fieldset>
      {!solaLettura && (
        <div className="form-actions">
          <button className="primary" onClick={onSalva} disabled={occupato}>Salva distinta</button>
        </div>
      )}
    </div>
  )
}

/** Modifica del prezzo d'acquisto di un componente: si salva nell'anagrafica dell'articolo. */
function CostoAcquistoModal({ articolo, onClose, onSaved }: { articolo: Articolo; onClose: () => void; onSaved: (costo: number) => Promise<void> }) {
  const [costo, setCosto] = useState(articolo.prezzoAcquisto)
  const { occupato, errore, esegui } = useInvio()

  const salva = async () => {
    const ok = await esegui(async () => {
      // Si rilegge l'articolo per non sovrascrivere modifiche fatte nel frattempo da altri
      const attuale = await api.get<Articolo>(`/articoli/${articolo.id}`)
      await api.put(`/articoli/${articolo.id}`, { ...attuale, prezzoAcquisto: costo })
    })
    if (ok) await onSaved(costo)
  }

  return (
    <Modal title={`Costo d'acquisto ${articolo.codice}`} onClose={onClose}>
      {errore && <Alert>{errore}</Alert>}
      <p style={{ marginTop: 0 }}>{articolo.descrizione}</p>
      <Field label={`Prezzo d'acquisto (€ per ${articolo.unitaMisura})`}>
        <CampoNumero step="0.0001" min="0" value={costo} onChange={setCosto} autoFocus />
      </Field>
      <p className="muted" style={{ fontSize: '0.8rem' }}>
        Il valore viene salvato nell'anagrafica dell'articolo e vale per tutte le distinte base che lo usano.
      </p>
      <div className="form-actions">
        <button onClick={onClose}>Annulla</button>
        <button className="primary" onClick={salva} disabled={occupato}>Salva costo</button>
      </div>
    </Modal>
  )
}

// ------------------------------------------------------------------ esplosione

function appiattisci(nodo: NodoEsplosione, out: NodoEsplosione[] = []) {
  out.push(nodo)
  nodo.componenti.forEach((c) => appiattisci(c, out))
  return out
}

function EsplosioneView({ id }: { id: number }) {
  const [quantita, setQuantita] = useState(1)
  const qtaFiltro = useDebounce(quantita)
  const { data, error, loading } = useApi(() => api.get<Esplosione>(`/distinte-base/${id}/esplosione`, { quantita: qtaFiltro }), [id, qtaFiltro])
  const righe = data ? appiattisci(data.radice) : []

  return (
    <div className="card">
      <div className="filters">
        <Field label="Quantità da produrre">
          <CampoNumero min="1" step="1" value={quantita} onChange={(v) => setQuantita(Math.max(1, v))} />
        </Field>
      </div>
      {error && <Alert>{error}</Alert>}
      {loading && !data ? <Loading /> : (
        <div className="table-wrap">
          <table className="tree">
            <thead>
              <tr>
                <th>Articolo</th>
                <th>Tipo</th>
                <th className="num">Q.tà per padre</th>
                <th className="num">Q.tà totale</th>
                <th className="num">Costo unitario</th>
                <th className="num">Costo totale</th>
                <th className="num" title="Solo le fasi di questo articolo, per la sua quantità totale">Lavorazioni</th>
                <th className="num" title="Solo le fasi di questo articolo, per la sua quantità totale">Tempo</th>
              </tr>
            </thead>
            <tbody>
              {righe.map((n, i) => (
                <tr key={i} style={{ fontWeight: n.livello === 0 ? 700 : undefined }}>
                  <td className="indent" style={{ ['--livello' as string]: n.livello }}>
                    <span className="liv">{n.livello > 0 ? `${n.livello}.` : ''}</span> {n.codice} — {n.descrizione}
                  </td>
                  <td><TipoArticoloBadge tipo={n.tipo} /></td>
                  <td className="num">{n.livello === 0 ? '' : `${num(n.quantitaPerPadre)} ${n.unitaMisura}`}</td>
                  <td className="num">{num(n.quantitaTotale)} {n.unitaMisura}</td>
                  <td className="num">{euro(n.costoUnitario)}</td>
                  <td className="num">{euro(n.costoTotale)}</td>
                  <td className="num muted">{n.costoLavorazioni ? euro(n.costoLavorazioni) : ''}</td>
                  <td className="num muted">{n.tempoLavorazioni ? durata(n.tempoLavorazioni) : ''}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <p className="muted">
        Le quantità includono la percentuale di scarto. Il costo unitario comprende materiali e lavorazioni dei livelli sottostanti;
        le colonne Lavorazioni e Tempo riguardano solo le fasi del singolo articolo.
      </p>
    </div>
  )
}

// ------------------------------------------------------------------ costi e tempi

/** Campo quantità delle analisi: vuoto = lotto standard (default del backend). */
function useQuantitaAnalisi() {
  const [quantita, setQuantita] = useState('')
  const qtaFiltro = useDebounce(quantita)
  const valida = qtaFiltro === '' || Number(qtaFiltro) > 0
  return { quantita, setQuantita, param: valida && qtaFiltro !== '' ? Number(qtaFiltro) : null, valida }
}

function CampoQuantita({ quantita, setQuantita, lotto }: { quantita: string; setQuantita: (v: string) => void; lotto: number }) {
  return (
    <Field label="Quantità">
      <input type="number" min="0" step="1" value={quantita} placeholder={`${num(lotto)} (lotto standard)`} onChange={(e) => setQuantita(e.target.value)} />
    </Field>
  )
}

/** Riferimento dell'articolo di una lavorazione: i semilavorati dei livelli inferiori vengono indicati. */
function ArticoloLavorazione({ l }: { l: Lavorazione }) {
  return l.livello === 0 ? null : <div className="muted" style={{ fontSize: '0.75rem' }}>liv. {l.livello} · {l.articoloCodice}</div>
}

function CostiView({ id, lotto }: { id: number; lotto: number }) {
  const q = useQuantitaAnalisi()
  const { data: c, error, loading } = useApi(() => api.get<AnalisiCosti>(`/distinte-base/${id}/costi`, { quantita: q.param }), [id, q.param])

  return (
    <>
      <div className="card">
        <div className="filters">
          <CampoQuantita quantita={q.quantita} setQuantita={q.setQuantita} lotto={lotto} />
        </div>
        {!q.valida && <Alert type="warning">La quantità deve essere maggiore di zero</Alert>}
        {error && <Alert>{error}</Alert>}
        {loading && !c ? <Loading /> : c && (
          <div className="totali">
            <div><div className="label">Materiali</div><div className="value">{euro(c.costoMateriali)}</div></div>
            <div><div className="label">Lavorazioni interne</div><div className="value">{euro(c.costoLavorazioniInterne)}</div></div>
            <div><div className="label">Lavorazioni esterne</div><div className="value">{euro(c.costoLavorazioniEsterne)}</div></div>
            <div><div className="label">Costo totale ({num(c.quantita)} pz)</div><div className="value">{euro(c.costoTotale)}</div></div>
            <div><div className="label">Costo unitario</div><div className="value">{euro(c.costoUnitario)}</div></div>
          </div>
        )}
      </div>
      {c && (
        <div className="grid grid-2">
          <div className="card">
            <h2>Materiali d'acquisto</h2>
            {c.materiali.length === 0 ? <Empty>Nessun materiale</Empty> : (
              <div className="table-wrap">
                <table>
                  <thead><tr><th>Articolo</th><th className="num">Quantità</th><th className="num">Costo unit.</th><th className="num">Totale</th></tr></thead>
                  <tbody>
                    {c.materiali.map((m) => (
                      <tr key={m.articoloId}>
                        <td>{m.codice} — {m.descrizione}</td>
                        <td className="num">{num(m.quantita)} {m.unitaMisura}</td>
                        <td className="num">{euro(m.costoUnitario)}</td>
                        <td className="num">{euro(m.costoTotale)}</td>
                      </tr>
                    ))}
                  </tbody>
                  <tfoot><tr><td colSpan={3}>Totale materiali</td><td className="num">{euro(c.costoMateriali)}</td></tr></tfoot>
                </table>
              </div>
            )}
          </div>
          <div className="card">
            <h2>Lavorazioni</h2>
            {c.lavorazioni.length === 0 ? <Empty>Nessuna fase di lavorazione</Empty> : (
              <div className="table-wrap">
                <table>
                  <thead><tr><th>Processo</th><th className="num">Tempo</th><th className="num">Tariffa</th><th className="num">Costo</th></tr></thead>
                  <tbody>
                    {c.lavorazioni.map((l, i) => (
                      <tr key={i}>
                        <td>
                          {l.processoCodice} — {l.descrizione || l.processoDescrizione} {l.esterno && <Badge color="orange">esterno</Badge>}
                          <ArticoloLavorazione l={l} />
                        </td>
                        <td className="num">{l.esterno ? '' : durata(l.tempoTotale)}</td>
                        <td className="num muted">{l.esterno ? `${euro(l.costoPezzo)} / pz` : `${euro(l.costoOrario)} / h`}</td>
                        <td className="num">{euro(l.costo)}</td>
                      </tr>
                    ))}
                  </tbody>
                  <tfoot><tr><td colSpan={3}>Totale lavorazioni</td><td className="num">{euro(c.costoLavorazioni)}</td></tr></tfoot>
                </table>
              </div>
            )}
          </div>
        </div>
      )}
    </>
  )
}

function TempiView({ id, lotto }: { id: number; lotto: number }) {
  const q = useQuantitaAnalisi()
  const { data: t, error, loading } = useApi(() => api.get<AnalisiTempi>(`/distinte-base/${id}/tempi`, { quantita: q.param }), [id, q.param])

  return (
    <>
      <div className="card">
        <div className="filters">
          <CampoQuantita quantita={q.quantita} setQuantita={q.setQuantita} lotto={lotto} />
        </div>
        {!q.valida && <Alert type="warning">La quantità deve essere maggiore di zero</Alert>}
        {error && <Alert>{error}</Alert>}
        {loading && !t ? <Loading /> : t && (
          <div className="totali">
            <div><div className="label">Attrezzaggio</div><div className="value">{durata(t.tempoAttrezzaggio)}</div></div>
            <div><div className="label">Lavorazione</div><div className="value">{durata(t.tempoCiclo)}</div></div>
            <div><div className="label">Totale ({num(t.quantita)} pz)</div><div className="value">{durata(t.tempoTotale)}</div></div>
            <div><div className="label">Per pezzo</div><div className="value">{durata(t.tempoPerPezzo)}</div></div>
          </div>
        )}
        <p className="muted" style={{ marginBottom: 0 }}>
          Contenuto di lavoro: somma dei tempi di tutte le fasi di tutti i livelli. Non è il tempo di attraversamento.
        </p>
      </div>
      {t && (
        <div className="grid grid-2">
          <div className="card">
            <h2>Per reparto</h2>
            {t.reparti.length === 0 ? <Empty>Nessuna fase di lavorazione</Empty> : (
              <table>
                <thead><tr><th>Reparto</th><th className="num">Attrezzaggio</th><th className="num">Lavorazione</th><th className="num">Totale</th></tr></thead>
                <tbody>
                  {t.reparti.map((r) => (
                    <tr key={r.reparto ?? '—'}>
                      <td>{r.reparto ?? <span className="muted">senza reparto</span>}</td>
                      <td className="num">{durata(r.tempoAttrezzaggio)}</td>
                      <td className="num">{durata(r.tempoCiclo)}</td>
                      <td className="num"><strong>{durata(r.tempoTotale)}</strong></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
          <div className="card">
            <h2>Fasi</h2>
            {t.lavorazioni.length === 0 ? <Empty>Nessuna fase di lavorazione</Empty> : (
              <div className="table-wrap">
                <table>
                  <thead><tr><th>Processo</th><th className="num">Attr.</th><th className="num">Ciclo/pz</th><th className="num">Totale</th></tr></thead>
                  <tbody>
                    {t.lavorazioni.map((l, i) => (
                      <tr key={i}>
                        <td>
                          {l.processoCodice} — {l.descrizione || l.processoDescrizione} {l.esterno && <Badge color="orange">esterno</Badge>}
                          <ArticoloLavorazione l={l} />
                        </td>
                        <td className="num">{durata(l.tempoAttrezzaggio)}</td>
                        <td className="num">{durata(l.tempoCiclo)}</td>
                        <td className="num">{durata(l.tempoTotale)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      )}
    </>
  )
}

// ------------------------------------------------------------------ fabbisogni e produzione

function TabellaFabbisogni({ righe }: { righe: Fabbisogno[] }) {
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>Articolo</th>
            <th className="num">Fabbisogno</th>
            <th className="num">Giacenza</th>
            <th className="num" title="Già impegnato da ordini clienti aperti e ordini di produzione in bozza">Impegnato</th>
            <th className="num">Mancante</th>
          </tr>
        </thead>
        <tbody>
          {righe.map((f) => (
            <tr key={f.articoloId}>
              <td>{f.codice} — {f.descrizione}</td>
              <td className="num">{num(f.fabbisogno)} {f.unitaMisura}</td>
              <td className="num">{num(f.giacenza)}</td>
              <td className="num muted">{f.impegnato ? num(f.impegnato) : ''}</td>
              <td className={`num ${f.mancante > 0 ? 'neg' : 'pos'}`}>{f.mancante > 0 ? num(f.mancante) : 'OK'}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

function FabbisogniView({ id, attiva }: { id: number; attiva: boolean }) {
  // Si produce solo dalla versione attiva (rilasciata)
  const puoProdurre = usePuoScrivere('DISTINTA_BASE') && attiva
  const vedeOrdini = useTenant().permesso('PRODUZIONE') !== 'NESSUNO'
  const [quantita, setQuantita] = useState(1)
  // null = non ancora scelto: vale il deposito predefinito, lo stesso da cui scarica la produzione
  const [depositoScelto, setDepositoId] = useState<string | null>(null)
  const [dataProd, setDataProd] = useState(oggi())
  const [noteProd, setNoteProd] = useState('')
  const [esito, setEsito] = useState<EsitoProduzione | null>(null)
  const { occupato, errore, esegui } = useInvio()
  const depositi = useApi(() => api.get<Deposito[]>('/magazzino/depositi'))
  const predefinito = depositi.data?.find((d) => d.predefinito && d.attivo !== false)
  const depositoId = depositoScelto ?? (predefinito?.id != null ? String(predefinito.id) : '')
  // Con tutti i depositi le giacenze si sommano, ma la produzione scarica da un deposito solo: si può solo verificare
  const soloVerifica = depositoId === ''
  const qtaFiltro = useDebounce(quantita)
  const { data, error, loading, reload } = useApi(
    () => api.get<AnalisiFabbisogni>(`/distinte-base/${id}/fabbisogni`, { quantita: qtaFiltro, depositoId }),
    [id, qtaFiltro, depositoId],
  )
  // "producibile" vale per la quantità analizzata: finché l'analisi non è allineata al campo, niente produzione
  const analisiAggiornata = qtaFiltro === quantita && !loading

  const produci = async () => {
    if (!confirm(`Registrare la produzione di ${qtaFiltro} unità? Il programma crea e conferma un ordine di produzione: scarica i componenti e carica il prodotto.`)) return
    setEsito(null)
    await esegui(async () => {
      setEsito(await api.post<EsitoProduzione>(`/distinte-base/${id}/produzione`, { quantita: qtaFiltro, depositoId: depositoId ? Number(depositoId) : null, data: dataProd, note: noteProd || null }))
      setNoteProd('')
      reload()
    })
  }

  return (
    <>
      <div className="card">
        <div className="filters">
          <Field label="Quantità da produrre">
            <CampoNumero min="1" step="1" value={quantita} onChange={(v) => setQuantita(Math.max(1, v))} />
          </Field>
          <Field label="Deposito">
            <select value={depositoId} onChange={(e) => setDepositoId(e.target.value)}>
              <option value="">Tutti i depositi (solo verifica)</option>
              {depositi.data?.filter((d) => d.attivo !== false || String(d.id) === depositoId).map((d) => (
                <option key={d.id} value={d.id}>{d.codice} — {d.descrizione}{d.predefinito ? ' (predefinito)' : ''}</option>
              ))}
            </select>
          </Field>
          <Field label="Data produzione">
            <input type="date" value={dataProd} onChange={(e) => setDataProd(e.target.value)} />
          </Field>
          <Field label="Note">
            <input value={noteProd} maxLength={500} onChange={(e) => setNoteProd(e.target.value)} />
          </Field>
          {puoProdurre && (
            <button className="success" onClick={produci} disabled={!data?.producibile || !analisiAggiornata || soloVerifica || occupato}
              title={soloVerifica ? 'Scegli il deposito da cui scaricare i componenti' : undefined}>
              Registra produzione
            </button>
          )}
        </div>
        {error && <Alert>{error}</Alert>}
        {errore && <Alert>{errore}</Alert>}
        {esito && (
          <Alert type="success">
            Prodotte {num(esito.quantitaProdotta)} unità di {esito.articoloCodice} al costo unitario di {euro(esito.costoUnitario)} ({esito.movimentiGenerati} movimenti di magazzino).
            {esito.numeroOrdine && (
              <> Ordine di produzione{' '}
                {vedeOrdini && esito.ordineProduzioneId ? <Link to={`/produzione/${esito.ordineProduzioneId}`}>n. {esito.numeroOrdine}</Link> : <>n. {esito.numeroOrdine}</>}.
              </>
            )}
          </Alert>
        )}
        {!attiva && (
          <Alert type="info">Si produce solo dalla versione attiva della distinta: questa è in bozza o obsoleta. Qui puoi solo verificare i fabbisogni.</Alert>
        )}
        {puoProdurre && soloVerifica && (
          <Alert type="info">Con «Tutti i depositi» le giacenze vengono sommate: per registrare la produzione scegli in Deposito quello da cui scaricare i componenti.</Alert>
        )}
        {data && !data.producibile && <Alert type="warning">Giacenza insufficiente di alcuni componenti diretti: non è possibile produrre la quantità richiesta.</Alert>}
      </div>
      {loading && !data ? <Loading /> : data && (
        <div className="grid grid-2">
          <div className="card">
            <h2>Componenti diretti (scaricati dalla produzione)</h2>
            <TabellaFabbisogni righe={data.componentiDiretti} />
          </div>
          <div className="card">
            <h2>Materie prime (esplosione completa)</h2>
            <TabellaFabbisogni righe={data.materiePrime} />
          </div>
        </div>
      )}
    </>
  )
}
