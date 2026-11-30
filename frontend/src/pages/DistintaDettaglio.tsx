import { Fragment, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../api/client'
import type { AnalisiCosti, AnalisiFabbisogni, AnalisiTempi, Articolo, Configurato, ConversioneUnita, CostoCategoria, ConversioniArticolo, Lavorazione, Deposito, Distinta, DistintaFase, DistintaRiga, DistintaSintesi, EsitoProduzione, Esplosione, Fabbisogno, NodoEsplosione, OpzioniConfigurazione, OrdineProduzione, ParametroDistinta, PoliticaCosto, Processo, Riepilogo, StatoDistinta, Tenant, VincoloDistinta, VistaDistinta } from '../api/types'
import { Alert, Badge, Empty, Field, Loading, Modal, PageHeader, Tabs, Icona, CampoNumero } from '../components/ui'
import { dataOra, durata, euro, num, oggi, perc } from '../utils/format'
import { unitaAmmesse } from '../utils/unita'
import { AzioneBadge, StatoDistintaBadge, TipoDistintaBadge } from './DistinteBase'
import { messaggioErrore, useApi, useDebounce, useInvio } from '../utils/useApi'
import { TipoArticoloBadge } from './Articoli'
import { usePuoScrivere, useTenant } from '../context/TenantContext'
import { Questionario } from './Configuratore'
import { parametriQuery, richiesta, SCELTE_VUOTE, type Scelte } from '../utils/configurazione'

type Tab = 'struttura' | 'esplosione' | 'riepilogo' | 'configuratore' | 'costi' | 'tempi' | 'fabbisogni'

// Una distinta nuova nasce sempre in bozza: si mette in uso con "Attiva questa versione"
const vuota = (): Distinta => ({ articoloId: null, descrizione: '', note: '', lottoStandard: null, righe: [], fasi: [] })
const rigaVuota = (): DistintaRiga => ({ componenteId: null, unitaMisura: null, quantita: 0, scartoPercentuale: 0, note: '' })
const faseVuota = (): DistintaFase => ({ processoId: null, descrizione: '', tempoAttrezzaggio: 0, tempoCiclo: 0, note: '', attrezzature: '' })
const parametroVuoto = (): ParametroDistinta => ({ codice: '', descrizione: '', unitaMisura: '', minimo: null, massimo: null, predefinito: null })
const vincoloVuoto = (): VincoloDistinta => ({ tipo: 'ESCLUDE', seComponenteId: null, alloraComponenteId: null, note: '' })

const VISTE: [VistaDistinta, string][] = [
  ['TUTTE', 'Entrambe'],
  ['TECNICA', 'Tecnica'],
  ['PRODUZIONE', 'Produzione'],
]

/** La distinta usa le funzioni avanzate: distinta combinata (viste), varianti, accessori, parametri o vincoli. */
const usaAvanzate = (d: Distinta) =>
  (d.parametri?.length ?? 0) > 0 ||
  (d.vincoli?.length ?? 0) > 0 ||
  d.righe.some((r) => (r.vista && r.vista !== 'TUTTE') || r.variante || r.opzionale || r.parametro)

/** Riga che dipende da una scelta del configuratore: alternativa di un gruppo o accessorio facoltativo. */
const condizionata = (r: DistintaRiga) => !!r.variante || !!r.opzionale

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
            ['riepilogo', 'Riepilogo e lead time'],
            ...(distinta.configurabile ? [['configuratore', 'Configuratore'] as [Tab, string]] : []),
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
      {tab === 'esplosione' && distinta.id && <EsplosioneView id={distinta.id} configurabile={!!distinta.configurabile} />}
      {tab === 'riepilogo' && distinta.id && <RiepilogoView id={distinta.id} />}
      {tab === 'configuratore' && distinta.id && distinta.configurabile && (
        <ConfiguratoreView id={distinta.id} codice={distinta.articoloCodice ?? ''} attiva={stato === 'RILASCIATA'} />
      )}
      {tab === 'costi' && distinta.id && <CostiView id={distinta.id} lotto={distinta.lottoStandard ?? 1} />}
      {tab === 'tempi' && distinta.id && <TempiView id={distinta.id} lotto={distinta.lottoStandard ?? 1} />}
      {tab === 'fabbisogni' && distinta.id && (
        <FabbisogniView id={distinta.id} attiva={stato === 'RILASCIATA'} configurabile={!!distinta.configurabile} pianificazione={!!distinta.pianificazione} />
      )}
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
  // Hanno una distinta i prodotti, i semilavorati e i codici fittizi (distinta di pianificazione)
  const producibili = articoli.filter((a) => a.tipo === 'PRODOTTO_FINITO' || a.tipo === 'SEMILAVORATO' || a.tipo === 'FITTIZIO')
  const componenti = articoli.filter((a) => a.tipo !== 'SERVIZIO' && a.id !== distinta.articoloId)
  const prodotto = articoli.find((a) => a.id === distinta.articoloId)
  // Un codice fittizio non si lavora: la sua distinta non ha ciclo
  const pianificazione = prodotto ? prodotto.tipo === 'FITTIZIO' : !!distinta.pianificazione
  const [avanzateScelte, setAvanzate] = useState(false)
  // Le colonne avanzate restano visibili finché la distinta le usa
  const avanzateInUso = usaAvanzate(distinta)
  const avanzate = avanzateScelte || avanzateInUso
  const parametri = distinta.parametri ?? []
  const vincoli = distinta.vincoli ?? []
  const setParametri = (p: ParametroDistinta[]) => setDistinta({ ...distinta, parametri: p })
  const setVincoli = (v: VincoloDistinta[]) => setDistinta({ ...distinta, vincoli: v })
  const gruppi = [...new Set(distinta.righe.map((r) => r.variante).filter((v): v is string => !!v))]
  /** Assegna la predefinita: in un gruppo di varianti ce n'è al massimo una */
  const setPredefinita = (i: number, valore: boolean) => {
    const gruppo = distinta.righe[i].variante
    setDistinta({
      ...distinta,
      righe: distinta.righe.map((r, j) => (j === i ? { ...r, predefinita: valore } : valore && gruppo && r.variante === gruppo ? { ...r, predefinita: false } : r)),
    })
  }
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
            <StatoDistintaBadge stato={stato ?? 'BOZZA'} /> <TipoDistintaBadge d={distinta} />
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
        <h2>{pianificazione ? 'Componenti e coefficienti del mix (per 1 unità)' : 'Componenti (per 1 unità)'}</h2>
        <div style={{ display: 'flex', gap: 12, alignItems: 'center' }}>
          <label className="check" title={avanzateInUso ? 'La distinta usa già queste funzioni: le colonne restano visibili' : undefined}>
            <input type="checkbox" checked={avanzate} disabled={avanzateInUso} onChange={(e) => setAvanzate(e.target.checked)} />
            Viste, varianti e parametri
          </label>
          {!solaLettura && <button onClick={() => setDistinta({ ...distinta, righe: [...distinta.righe, rigaVuota()] })}>+ Aggiungi componente</button>}
        </div>
      </div>
      {gruppi.length > 0 && (
        <datalist id="gruppi-varianti">
          {gruppi.map((g) => <option key={g} value={g} />)}
        </datalist>
      )}
      <div className="table-wrap">
        {/* Con le colonne avanzate la tabella scorre in orizzontale invece di stringere i campi */}
        <table style={avanzate ? { minWidth: 1500 } : undefined}>
          <thead>
            <tr>
              <th style={{ width: avanzate ? 300 : '36%' }}>Componente</th>
              <th className="num">Quantità</th>
              <th style={{ width: 90 }} title="Vuota = unità base del componente. Un'altra unità si converte con le conversioni generali o dell'articolo">Unità</th>
              <th className="num">Scarto %</th>
              {avanzate && (
                <>
                  <th style={{ width: 130 }} title="Distinta combinata: la riga vale per la distinta tecnica (progettazione), per quella di produzione o per entrambe">Vista</th>
                  <th style={{ width: 140 }} title="Gruppo di alternative (es. COLORE): nel configuratore se ne sceglie una sola">Variante</th>
                  <th className="center" title="Accessorio facoltativo: nel configuratore si accetta o si rifiuta">Accessorio</th>
                  <th className="center" title="Alternativa proposta del gruppo, o accessorio incluso se nessuno sceglie">Predefinita</th>
                  <th style={{ width: 100 }} title="Parametro che moltiplica la quantità (es. L = lunghezza)">Parametro</th>
                </>
              )}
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
              // Fantasma: non va a magazzino e ha una distinta attiva (in produzione si prelevano i suoi componenti)
              const tipoComponente = articolo?.tipo ?? r.componenteTipo
              const fantasma = articolo && distinte.data ? !articolo.gestitoAMagazzino && !!sotto : !!r.fantasma
              return (
              <tr key={i}>
                <td>
                  <select value={r.componenteId ?? ''} aria-label="Componente" onChange={(e) => setRiga(i, { componenteId: e.target.value ? Number(e.target.value) : null, unitaMisura: null, fantasma: undefined })}>
                    <option value="">Seleziona…</option>
                    {componenti.map((a) => (
                      <option key={a.id} value={a.id}>{a.codice} — {a.descrizione} ({a.unitaMisura})</option>
                    ))}
                    {r.componenteId != null && !componenti.some((a) => a.id === r.componenteId) && (
                      <option value={r.componenteId}>{r.componenteCodice} — {r.componenteDescrizione}</option>
                    )}
                  </select>
                  {tipoComponente === 'FITTIZIO' ? (
                    <span title="Codice di pianificazione: si esplode nei suoi componenti con i coefficienti d'uso"><Badge>fittizio</Badge></span>
                  ) : fantasma && (
                    <span title="Non è gestito a magazzino e ha una distinta attiva: in produzione si prelevano i suoi componenti e si aggiungono le sue lavorazioni"><Badge color="magenta">fantasma</Badge></span>
                  )}
                  {r.componenteId != null && (articolo ? articolo.categoriaPercorso : r.componenteCategoria) && (
                    <div className="muted" style={{ fontSize: '0.75rem' }}>{articolo ? articolo.categoriaPercorso : r.componenteCategoria}</div>
                  )}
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
                {avanzate && (
                  <>
                    <td>
                      <select value={r.vista ?? 'TUTTE'} aria-label="Vista della riga" onChange={(e) => setRiga(i, { vista: e.target.value as VistaDistinta })}>
                        {VISTE.map(([v, testo]) => <option key={v} value={v}>{testo}</option>)}
                      </select>
                    </td>
                    <td>
                      <input value={r.variante ?? ''} maxLength={50} list="gruppi-varianti" aria-label="Gruppo di varianti" placeholder="—"
                        onChange={(e) => {
                          const variante = e.target.value.toUpperCase()
                          // Una riga è un'alternativa di un gruppo o un accessorio, non entrambe
                          setRiga(i, { variante: variante || null, opzionale: variante ? false : r.opzionale, predefinita: variante || r.opzionale ? r.predefinita : false })
                        }} />
                    </td>
                    <td className="center">
                      <input type="checkbox" checked={!!r.opzionale} disabled={!!r.variante} aria-label="Accessorio facoltativo"
                        onChange={(e) => setRiga(i, { opzionale: e.target.checked, predefinita: e.target.checked ? r.predefinita : false })} />
                    </td>
                    <td className="center">
                      <input type="checkbox" checked={!!r.predefinita} disabled={!condizionata(r)} aria-label="Predefinita"
                        title={r.variante ? `Alternativa proposta per ${r.variante}` : r.opzionale ? 'Accessorio incluso se nessuno sceglie' : 'Solo per alternative e accessori'}
                        onChange={(e) => setPredefinita(i, e.target.checked)} />
                    </td>
                    <td>
                      <select value={r.parametro ?? ''} aria-label="Parametro della riga" onChange={(e) => setRiga(i, { parametro: e.target.value || null })}>
                        <option value="">—</option>
                        {parametri.filter((p) => p.codice).map((p) => <option key={p.codice} value={p.codice.toUpperCase()}>{p.codice.toUpperCase()}</option>)}
                        {r.parametro && !parametri.some((p) => p.codice.toUpperCase() === r.parametro) && <option value={r.parametro}>{r.parametro}</option>}
                      </select>
                    </td>
                  </>
                )}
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
          {pianificazione && ' Distinta di pianificazione: le quantità sono i coefficienti del mix (0,45 = 45% della famiglia).'}
        </p>
      )}
      {avanzate && (
        <p className="muted" style={{ fontSize: '0.8rem' }}>
          Vista: produzione, costi, fabbisogni e impegni usano la distinta di produzione (righe «Entrambe» e «Produzione»).
          Lo stesso componente può ripetersi se le viste non si sovrappongono o se la riga è un'alternativa o un accessorio.
          Nel configuratore si sceglie un'alternativa per ogni variante e si accettano o rifiutano gli accessori; senza scelte valgono le predefinite.
        </p>
      )}

      {avanzate && (
        <ParametriView parametri={parametri} onChange={setParametri} solaLettura={solaLettura} />
      )}
      {avanzate && (
        <VincoliView vincoli={vincoli} righe={distinta.righe} articoli={articoli} onChange={setVincoli} solaLettura={solaLettura} />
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
        {!solaLettura && !pianificazione && <button onClick={() => setFasi([...fasi, faseVuota()])}>+ Aggiungi fase</button>}
      </div>
      {processi.error && <Alert type="warning">Elenco dei processi non disponibile: {processi.error}</Alert>}
      {pianificazione && fasi.length === 0 ? (
        <Empty>Un codice fittizio non si lavora: la sua distinta non ha ciclo di lavorazione</Empty>
      ) : fasi.length > 0 ? (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th style={{ width: 50 }}>Pos.</th>
                <th style={{ width: '28%' }}>Processo</th>
                <th>Descrizione fase</th>
                <th className="num" style={{ width: 130 }} title="Minuti per lotto">Attrezzaggio (min/lotto)</th>
                <th className="num" style={{ width: 130 }} title="Minuti per pezzo">Ciclo (min/pz)</th>
                <th title="Materiali accessori che servono alla fase: utensili, maschere, stampi. Non entrano nei costi">Attrezzature</th>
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
                  <td><input value={f.attrezzature ?? ''} maxLength={500} aria-label="Attrezzature" placeholder="es. stampo S12" onChange={(e) => setFase(i, { attrezzature: e.target.value })} /></td>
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

/** Parametri numerici del configuratore (es. L = lunghezza in M): moltiplicano la quantità delle righe che li indicano. */
function ParametriView({ parametri, onChange, solaLettura }: { parametri: ParametroDistinta[]; onChange: (p: ParametroDistinta[]) => void; solaLettura: boolean }) {
  const set = (i: number, patch: Partial<ParametroDistinta>) => onChange(parametri.map((p, j) => (j === i ? { ...p, ...patch } : p)))
  return (
    <>
      <div className="card-header" style={{ marginTop: 24 }}>
        <h2>Parametri</h2>
        {!solaLettura && <button onClick={() => onChange([...parametri, parametroVuoto()])}>+ Aggiungi parametro</button>}
      </div>
      {parametri.length === 0 ? (
        <p className="muted" style={{ fontSize: '0.8rem' }}>
          Nessun parametro. Un parametro è un valore numerico chiesto dal configuratore (per esempio L, la lunghezza in metri):
          la quantità delle righe che lo indicano viene moltiplicata per il suo valore.
        </p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th style={{ width: 110 }}>Codice *</th>
                <th>Descrizione</th>
                <th style={{ width: 90 }}>Unità</th>
                <th className="num" style={{ width: 110 }}>Minimo</th>
                <th className="num" style={{ width: 110 }}>Massimo</th>
                <th className="num" style={{ width: 110 }} title="Valore usato quando nessuno lo indica">Predefinito</th>
                {!solaLettura && <th></th>}
              </tr>
            </thead>
            <tbody>
              {parametri.map((p, i) => (
                <tr key={p.id ?? `nuovo-${i}`}>
                  <td><input value={p.codice} maxLength={20} aria-label="Codice del parametro" placeholder="es. L" onChange={(e) => set(i, { codice: e.target.value.toUpperCase().replace(/[^A-Z0-9_]/g, '') })} /></td>
                  <td><input value={p.descrizione ?? ''} maxLength={200} aria-label="Descrizione del parametro" placeholder="es. Lunghezza" onChange={(e) => set(i, { descrizione: e.target.value })} /></td>
                  <td><input value={p.unitaMisura ?? ''} maxLength={10} aria-label="Unità del parametro" placeholder="es. M" onChange={(e) => set(i, { unitaMisura: e.target.value.toUpperCase() })} /></td>
                  <td><CampoNumero facoltativo step="0.0001" placeholder="" aria-label="Minimo" value={p.minimo} onChange={(v) => set(i, { minimo: v })} /></td>
                  <td><CampoNumero facoltativo step="0.0001" placeholder="" aria-label="Massimo" value={p.massimo} onChange={(v) => set(i, { massimo: v })} /></td>
                  <td><CampoNumero facoltativo step="0.0001" placeholder="" aria-label="Predefinito" value={p.predefinito} onChange={(v) => set(i, { predefinito: v })} /></td>
                  {!solaLettura && (
                    <td><button className="danger small" onClick={() => onChange(parametri.filter((_, j) => j !== i))} aria-label="Elimina parametro" title="Elimina"><Icona nome="elimina" /></button></td>
                  )}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}

/** Vincoli tra componenti condizionati (alternative o accessori): ESCLUDE = non insieme, RICHIEDE = il primo porta il secondo. */
function VincoliView({ vincoli, righe, articoli, onChange, solaLettura }: {
  vincoli: VincoloDistinta[]
  righe: DistintaRiga[]
  articoli: Articolo[]
  onChange: (v: VincoloDistinta[]) => void
  solaLettura: boolean
}) {
  const set = (i: number, patch: Partial<VincoloDistinta>) => onChange(vincoli.map((v, j) => (j === i ? { ...v, ...patch } : v)))
  // Si collegano solo componenti condizionati di questa distinta
  const scelte = new Map<number, string>()
  righe.filter(condizionata).forEach((r) => {
    if (r.componenteId != null && !scelte.has(r.componenteId)) {
      const codice = articoli.find((a) => a.id === r.componenteId)?.codice ?? r.componenteCodice ?? r.componenteId
      scelte.set(r.componenteId, `${codice} (${r.variante ? r.variante : 'accessorio'})`)
    }
  })
  const opzioni = (attuale: number | null, codice?: string) => (
    <>
      <option value="">Seleziona…</option>
      {[...scelte].map(([id, testo]) => <option key={id} value={id}>{testo}</option>)}
      {attuale != null && !scelte.has(attuale) && <option value={attuale}>{codice ?? attuale}</option>}
    </>
  )
  return (
    <>
      <div className="card-header" style={{ marginTop: 24 }}>
        <h2>Vincoli tra le scelte</h2>
        {!solaLettura && <button onClick={() => onChange([...vincoli, vincoloVuoto()])} disabled={scelte.size < 2}
          title={scelte.size < 2 ? 'Servono almeno due alternative o accessori' : undefined}>+ Aggiungi vincolo</button>}
      </div>
      {vincoli.length === 0 ? (
        <p className="muted" style={{ fontSize: '0.8rem' }}>
          Nessun vincolo. Un vincolo dice quali scelte non possono stare insieme (<em>esclude</em>) o quale accessorio una scelta porta con
          sé (<em>richiede</em>). Collega solo alternative di varianti o accessori facoltativi di questa distinta.
        </p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Se si sceglie *</th>
                <th style={{ width: 130 }}>allora *</th>
                <th>Componente *</th>
                <th>Note</th>
                {!solaLettura && <th></th>}
              </tr>
            </thead>
            <tbody>
              {vincoli.map((v, i) => (
                <tr key={v.id ?? `nuovo-${i}`}>
                  <td>
                    <select value={v.seComponenteId ?? ''} aria-label="Se si sceglie" onChange={(e) => set(i, { seComponenteId: e.target.value ? Number(e.target.value) : null })}>
                      {opzioni(v.seComponenteId, v.seCodice)}
                    </select>
                  </td>
                  <td>
                    <select value={v.tipo} aria-label="Tipo di vincolo" onChange={(e) => set(i, { tipo: e.target.value as VincoloDistinta['tipo'] })}>
                      <option value="ESCLUDE">esclude</option>
                      <option value="RICHIEDE">richiede</option>
                    </select>
                  </td>
                  <td>
                    <select value={v.alloraComponenteId ?? ''} aria-label="Componente collegato" onChange={(e) => set(i, { alloraComponenteId: e.target.value ? Number(e.target.value) : null })}>
                      {opzioni(v.alloraComponenteId, v.alloraCodice)}
                    </select>
                  </td>
                  <td><input value={v.note ?? ''} maxLength={500} aria-label="Note del vincolo" onChange={(e) => set(i, { note: e.target.value })} /></td>
                  {!solaLettura && (
                    <td><button className="danger small" onClick={() => onChange(vincoli.filter((_, j) => j !== i))} aria-label="Elimina vincolo" title="Elimina"><Icona nome="elimina" /></button></td>
                  )}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}

// ------------------------------------------------------------------ esplosione

function appiattisci(nodo: NodoEsplosione, out: NodoEsplosione[] = []) {
  out.push(nodo)
  nodo.componenti.forEach((c) => appiattisci(c, out))
  return out
}

/** Giorni prima della consegna: 0 = alla consegna */
const giorniAvvio = (g?: number) => (g == null ? '' : g === 0 ? '0' : `-${g} gg`)

/** Albero dell'esplosione: usato dalla tab Esplosione e dal configuratore. */
function AlberoEsplosione({ radice }: { radice: NodoEsplosione }) {
  const righe = appiattisci(radice)
  return (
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
            <th className="num" title="Giorni per comprare o produrre il codice (anagrafica articolo)">Lead time</th>
            <th className="num" title="Giorni prima della consegna del prodotto in cui il codice va avviato o ordinato">Avvio</th>
          </tr>
        </thead>
        <tbody>
          {righe.map((n, i) => (
            <tr key={i} style={{ fontWeight: n.livello === 0 ? 700 : undefined }}>
              <td className="indent" style={{ ['--livello' as string]: n.livello }} title={n.categoria ? `Categoria: ${n.categoria}` : undefined}>
                <span className="liv">{n.livello > 0 ? `${n.livello}.` : ''}</span> {n.codice} — {n.descrizione}{' '}
                {n.fantasma && <Badge color="magenta">fantasma</Badge>}{' '}
                {n.variante ? <Badge color="orange">{n.variante}</Badge> : n.condizionata && <Badge color="orange">accessorio</Badge>}{' '}
                {n.vista && n.vista !== 'TUTTE' && <Badge>{n.vista === 'TECNICA' ? 'solo tecnica' : 'solo produzione'}</Badge>}
              </td>
              <td><TipoArticoloBadge tipo={n.tipo} /></td>
              <td className="num">{n.livello === 0 ? '' : `${num(n.quantitaPerPadre)} ${n.unitaMisura}`}</td>
              <td className="num">{num(n.quantitaTotale)} {n.unitaMisura}</td>
              <td className="num">{euro(n.costoUnitario)}</td>
              <td className="num">{euro(n.costoTotale)}</td>
              <td className="num muted">{n.costoLavorazioni ? euro(n.costoLavorazioni) : ''}</td>
              <td className="num muted">{n.tempoLavorazioni ? durata(n.tempoLavorazioni) : ''}</td>
              <td className="num muted">{n.leadTimeGiorni ? `${n.leadTimeGiorni} gg` : ''}</td>
              <td className="num muted">{giorniAvvio(n.inizioGiorni)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

/** Scelta della vista: produzione (quella usata da produzione, costi e fabbisogni) o tecnica. */
function CampoVista({ vista, setVista }: { vista: VistaDistinta; setVista: (v: VistaDistinta) => void }) {
  return (
    <Field label="Distinta">
      <select value={vista} onChange={(e) => setVista(e.target.value as VistaDistinta)}>
        <option value="PRODUZIONE">di produzione</option>
        <option value="TECNICA">tecnica (progettazione)</option>
      </select>
    </Field>
  )
}

function EsplosioneView({ id, configurabile }: { id: number; configurabile: boolean }) {
  const [quantita, setQuantita] = useState(1)
  const [vista, setVista] = useState<VistaDistinta>('PRODUZIONE')
  const [completa, setCompleta] = useState(false)
  const qtaFiltro = useDebounce(quantita)
  const { data, error, loading } = useApi(
    () => api.get<Esplosione>(`/distinte-base/${id}/esplosione`, { quantita: qtaFiltro, vista, completa: completa || null }),
    [id, qtaFiltro, vista, completa],
  )

  return (
    <div className="card">
      <div className="filters">
        <Field label="Quantità da produrre">
          <CampoNumero min="1" step="1" value={quantita} onChange={(v) => setQuantita(Math.max(1, v))} />
        </Field>
        <CampoVista vista={vista} setVista={setVista} />
        {configurabile && (
          <label className="check" style={{ alignSelf: 'end', paddingBottom: 8 }} title="Mostra tutte le alternative e tutti gli accessori: solo consultazione, non è un prodotto reale">
            <input type="checkbox" checked={completa} onChange={(e) => setCompleta(e.target.checked)} />
            Con tutte le opzioni
          </label>
        )}
      </div>
      {error && <Alert>{error}</Alert>}
      {data && (
        <div className="totali">
          <div title="Percorso più lungo dal primo ordine alla consegna"><div className="label">Lead time cumulativo</div><div className="value">{data.leadTimeCumulativo ?? 0} gg</div></div>
          {data.configurazione && !data.completa && <div><div className="label">Scelte (predefinite)</div><div className="value" style={{ fontSize: '0.95rem' }}>{data.configurazione}</div></div>}
        </div>
      )}
      {data?.completa && <Alert type="info">Struttura con tutte le alternative e tutti gli accessori: serve a consultarla, quantità e costi non corrispondono a un prodotto reale.</Alert>}
      {loading && !data ? <Loading /> : data && <AlberoEsplosione radice={data.radice} />}
      <p className="muted">
        Le quantità includono la percentuale di scarto. Il costo unitario comprende materiali e lavorazioni dei livelli sottostanti;
        le colonne Lavorazioni e Tempo riguardano solo le fasi del singolo articolo. Avvio: quanti giorni prima della consegna il codice
        va ordinato o messo in produzione.
      </p>
    </div>
  )
}

// ------------------------------------------------------------------ riepilogo

function RiepilogoView({ id }: { id: number }) {
  const [quantita, setQuantita] = useState(1)
  const [vista, setVista] = useState<VistaDistinta>('PRODUZIONE')
  const qtaFiltro = useDebounce(quantita)
  const { data, error, loading } = useApi(() => api.get<Riepilogo>(`/distinte-base/${id}/riepilogo`, { quantita: qtaFiltro, vista }), [id, qtaFiltro, vista])
  const massimo = Math.max(1, ...(data?.profilo ?? []).map((p) => p.numeroCodici))

  return (
    <>
      <div className="card">
        <div className="filters">
          <Field label="Quantità da produrre">
            <CampoNumero min="1" step="1" value={quantita} onChange={(v) => setQuantita(Math.max(1, v))} />
          </Field>
          <CampoVista vista={vista} setVista={setVista} />
        </div>
        {error && <Alert>{error}</Alert>}
        {loading && !data ? <Loading /> : data && (
          <div className="totali">
            <div title="A pettine: un solo livello. Complessa: più livelli"><div className="label">Struttura</div><div className="value">{data.struttura === 'A_PETTINE' ? 'A pettine' : 'Complessa'}</div></div>
            <div><div className="label">Profondità</div><div className="value">{data.profondita} {data.profondita === 1 ? 'livello' : 'livelli'}</div></div>
            <div><div className="label">Codici diversi</div><div className="value">{data.codici.length}</div></div>
            <div title="Percorso più lungo dal primo ordine alla consegna"><div className="label">Lead time cumulativo</div><div className="value">{data.leadTimeCumulativo} gg</div></div>
          </div>
        )}
      </div>
      {data && (
        <div className="grid grid-2" style={{ gridTemplateColumns: 'minmax(0, 1fr) minmax(0, 3fr)' }}>
          <div className="card">
            <h2>Profilo di numerosità</h2>
            <table>
              <thead><tr><th className="num">Livello</th><th>Codici</th></tr></thead>
              <tbody>
                {data.profilo.map((p) => (
                  <tr key={p.livello}>
                    <td className="num">{p.livello}</td>
                    <td>
                      <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                        <div style={{ height: 10, borderRadius: 3, background: 'var(--c-primary)', width: `${(p.numeroCodici / massimo) * 100}%`, minWidth: 4 }} />
                        <span>{p.numeroCodici}</span>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            <p className="muted" style={{ fontSize: '0.8rem' }}>Quanti codici diversi a ogni livello: la forma (a clessidra, a piramide) dice dove si concentra la varietà.</p>
          </div>
          <div className="card">
            <h2>Codici (esplosione riepilogativa)</h2>
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th className="num" title="Livello più basso a cui il codice compare in questa distinta">Liv.</th>
                    <th>Codice</th>
                    <th>Tipo</th>
                    <th>Categoria</th>
                    <th className="num" title="Quantità totale su tutti i livelli, scarto compreso">Quantità</th>
                    <th>Azione</th>
                    <th className="num">Lead time</th>
                    <th className="num" title="Giorni prima della consegna in cui avviarlo o ordinarlo">Avvio</th>
                  </tr>
                </thead>
                <tbody>
                  {data.codici.map((c) => (
                    <tr key={c.articoloId}>
                      <td className="num">{c.livello}</td>
                      <td>{c.codice} — {c.descrizione}</td>
                      <td><TipoArticoloBadge tipo={c.tipo} /></td>
                      <td className="muted">{c.categoria ?? '—'}</td>
                      <td className="num">{num(c.quantita)} {c.unitaMisura}</td>
                      <td><AzioneBadge azione={c.azione} /></td>
                      <td className="num muted">{c.leadTimeGiorni ? `${c.leadTimeGiorni} gg` : ''}</td>
                      <td className="num">{giorniAvvio(c.inizioGiorni)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <p className="muted" style={{ fontSize: '0.8rem' }}>
              Ogni codice compare una volta con la quantità totale di tutti i livelli. Il lead time si indica nella scheda dell'articolo.
            </p>
          </div>
        </div>
      )}
    </>
  )
}

// ------------------------------------------------------------------ configuratore

function ConfiguratoreView({ id, codice, attiva }: { id: number; codice: string; attiva: boolean }) {
  const navigate = useNavigate()
  const puoCreareOrdini = usePuoScrivere('PRODUZIONE') && attiva
  const opzioni = useApi(() => api.get<OpzioniConfigurazione>(`/distinte-base/${id}/opzioni`), [id])
  const [scelte, setScelte] = useState<Scelte>(SCELTE_VUOTE)
  const [quantita, setQuantita] = useState(1)
  const { occupato, errore, esegui } = useInvio()
  const req = opzioni.data ? richiesta(opzioni.data, scelte) : null
  // Il calcolo parte quando le scelte restano ferme per un attimo
  const chiave = useDebounce(req ? JSON.stringify({ quantita, ...parametriQuery(req) }) : '')
  const calcolo = useApi<Configurato | null>(
    () => (chiave ? api.get<Configurato>(`/distinte-base/${id}/configura`, JSON.parse(chiave)) : Promise.resolve(null)),
    [id, chiave],
  )
  const c = calcolo.error ? null : calcolo.data

  const creaOrdine = () =>
    esegui(async () => {
      if (!req) return
      const ordine = await api.post<OrdineProduzione>('/produzione', { distintaId: id, quantita, configurazione: req })
      navigate(`/produzione/${ordine.id}`)
    })

  if (opzioni.error) return <Alert>{opzioni.error}</Alert>
  if (!opzioni.data) return <Loading />

  return (
    <>
      <div className="card">
        <h2>Scelte</h2>
        <Questionario opzioni={opzioni.data} scelte={scelte} onChange={setScelte} codiceRadice={codice} />
        <div className="filters" style={{ marginTop: 16 }}>
          <Field label="Quantità">
            <CampoNumero min="1" step="1" value={quantita} onChange={(v) => setQuantita(Math.max(1, v))} />
          </Field>
          <button onClick={() => setScelte(SCELTE_VUOTE)} style={{ alignSelf: 'end' }}>Torna alle predefinite</button>
          {puoCreareOrdini && (
            <button className="primary" style={{ alignSelf: 'end' }} onClick={creaOrdine} disabled={occupato || !c || calcolo.loading}
              title="Crea un ordine di produzione in bozza con queste scelte">
              Crea ordine di produzione
            </button>
          )}
        </div>
        {errore && <Alert>{errore}</Alert>}
        {calcolo.error && <Alert type="warning">Configurazione non ammessa: {calcolo.error}</Alert>}
        {!attiva && <Alert type="info">Il configuratore usa questa versione, ma l'ordine di produzione si crea solo dalla versione attiva.</Alert>}
      </div>
      {c && (
        <div className="card">
          <p style={{ marginTop: 0 }}><strong>{c.descrizione || 'Configurazione predefinita'}</strong></p>
          <div className="totali">
            <div><div className="label">Materiali</div><div className="value">{euro(c.costoMateriali)}</div></div>
            <div><div className="label">Lavorazioni</div><div className="value">{euro(c.costoLavorazioni)}</div></div>
            <div><div className="label">Costo unitario</div><div className="value">{euro(c.costoUnitario)}</div></div>
            <div><div className="label">Costo totale ({num(c.quantita)} pz)</div><div className="value">{euro(c.costoTotale)}</div></div>
            <div><div className="label">Lead time cumulativo</div><div className="value">{c.leadTimeCumulativo} gg</div></div>
          </div>
          <AlberoEsplosione radice={c.radice} />
        </div>
      )}
    </>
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
      {c?.categorie && c.categorie.length > 0 && <CostiPerCategoria categorie={c.categorie} totale={c.costoMateriali} />}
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
                        <td>
                          {m.codice} — {m.descrizione}
                          {m.categoria && <div className="muted" style={{ fontSize: '0.75rem' }}>{m.categoria}</div>}
                        </td>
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

/** Costo dei materiali per macro categoria, con le categorie assegnate dentro ognuna. */
function CostiPerCategoria({ categorie, totale }: { categorie: CostoCategoria[]; totale: number }) {
  const barra = (percentuale: number, colore: string) => (
    <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
      <div style={{ height: 10, borderRadius: 3, background: colore, width: `${Math.min(100, percentuale)}%`, minWidth: 4 }} />
      <span>{perc(percentuale)}</span>
    </div>
  )
  return (
    <div className="card">
      <h2>Materiali per categoria</h2>
      <div className="table-wrap">
        <table className="tree">
          <thead>
            <tr>
              <th>Categoria</th>
              <th className="num" title="Materiali d'acquisto diversi">Materiali</th>
              <th className="num">Costo</th>
              <th style={{ width: '35%' }} title="Quota sul costo dei materiali">Quota</th>
            </tr>
          </thead>
          <tbody>
            {categorie.map((m) => (
              <Fragment key={m.categoriaId ?? 'senza'}>
                <tr style={{ fontWeight: 600 }}>
                  <td>{m.categoriaId == null ? <span className="muted">{m.descrizione}</span> : m.descrizione}</td>
                  <td className="num">{m.numeroMateriali}</td>
                  <td className="num">{euro(m.costo)}</td>
                  <td>{barra(m.percentuale, 'var(--c-primary)')}</td>
                </tr>
                {m.dettaglio.filter((d) => d.categoriaId !== m.categoriaId || m.dettaglio.length > 1).map((d) => (
                  <tr key={`${m.categoriaId}-${d.categoriaId}`}>
                    <td className="indent" style={{ ['--livello' as string]: 1 }}>{d.categoriaId === m.categoriaId ? <span className="muted">direttamente in {m.descrizione}</span> : d.descrizione.split(' › ').slice(1).join(' › ')}</td>
                    <td className="num muted">{d.numeroMateriali}</td>
                    <td className="num muted">{euro(d.costo)}</td>
                    <td className="muted">{barra(d.percentuale, 'var(--c-muted)')}</td>
                  </tr>
                ))}
              </Fragment>
            ))}
          </tbody>
          <tfoot><tr><td colSpan={2}>Totale materiali</td><td className="num">{euro(totale)}</td><td></td></tr></tfoot>
        </table>
      </div>
      <p className="muted" style={{ fontSize: '0.8rem' }}>
        Costo dei materiali d'acquisto di tutti i livelli raggruppato per macro categoria e, sotto, per la categoria assegnata
        all'articolo. Le quote sono sul costo dei materiali. La categoria si assegna nella scheda dell'articolo.
      </p>
    </div>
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

function FabbisogniView({ id, attiva, configurabile, pianificazione }: { id: number; attiva: boolean; configurabile: boolean; pianificazione: boolean }) {
  // Si produce solo dalla versione attiva (rilasciata); un codice fittizio non si produce
  const puoProdurre = usePuoScrivere('DISTINTA_BASE') && attiva && !pianificazione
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
        {pianificazione ? (
          <Alert type="info">
            Distinta di pianificazione: un codice fittizio non si produce. Per passare da una previsione ai fabbisogni dei prodotti e dei
            componenti usa il <Link to="/piano-fabbisogni">Piano fabbisogni</Link>.
          </Alert>
        ) : !attiva && (
          <Alert type="info">Si produce solo dalla versione attiva della distinta: questa è in bozza o obsoleta. Qui puoi solo verificare i fabbisogni.</Alert>
        )}
        {configurabile && !pianificazione && (
          <Alert type="info">Distinta configurabile: qui si usano le scelte predefinite. Per produrre altre varianti usa la scheda Configuratore.</Alert>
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
