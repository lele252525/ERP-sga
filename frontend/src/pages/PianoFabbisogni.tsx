import { useState } from 'react'
import { api } from '../api/client'
import type { Articolo, AzioneCodice, Deposito, PianoFabbisogni as Piano, VoceCategoria } from '../api/types'
import { FiltroCategoria } from '../components/Categorie'
import { nelFiltro } from '../utils/categorie'
import { Alert, CampoNumero, Empty, Field, Icona, PageHeader } from '../components/ui'
import { num } from '../utils/format'
import { useApi, useInvio } from '../utils/useApi'
import { TipoArticoloBadge } from './Articoli'
import { AzioneBadge } from './DistinteBase'

interface Domanda {
  articoloId: number | null
  quantita: number
}

const AZIONI: [AzioneCodice | '', string][] = [
  ['', 'Tutte'],
  ['ACQUISTARE', 'Da acquistare'],
  ['PRODURRE', 'Da produrre'],
  ['FANTASMA', 'Fantasmi'],
  ['PIANIFICAZIONE', 'Codici fittizi'],
]

/**
 * Piano dei fabbisogni di più prodotti (calcolo, non salva nulla): fabbisogno lordo per codice su tutti i livelli,
 * disponibilità (giacenza meno impegnato e scorta), fabbisogno netto e ordine suggerito arrotondato al lotto.
 */
export default function PianoFabbisogni() {
  const articoli = useApi(() => api.get<Articolo[]>('/articoli', { soloAttivi: true }))
  const depositi = useApi(() => api.get<Deposito[]>('/magazzino/depositi'))
  const [domande, setDomande] = useState<Domanda[]>([{ articoloId: null, quantita: 0 }])
  const [depositoId, setDepositoId] = useState('')
  const [netto, setNetto] = useState(true)
  const [impegni, setImpegni] = useState(true)
  const [scorta, setScorta] = useState(true)
  const [piano, setPiano] = useState<Piano | null>(null)
  const [azione, setAzione] = useState<AzioneCodice | ''>('')
  const [q, setQ] = useState('')
  const [categoria, setCategoria] = useState('')
  const categorie = useApi(() => api.get<VoceCategoria[]>('/categorie-articoli/elenco'))
  const { occupato, errore, esegui } = useInvio()
  const pianificabili = (articoli.data ?? []).filter((a) => a.tipo !== 'SERVIZIO')
  const valide = domande.filter((d) => d.articoloId != null && d.quantita > 0)

  const setDomanda = (i: number, patch: Partial<Domanda>) => setDomande(domande.map((d, j) => (j === i ? { ...d, ...patch } : d)))

  const calcola = () =>
    esegui(async () => {
      setPiano(
        await api.get<Piano>('/distinte-base/piano-fabbisogni', {
          righe: valide.map((d) => `${d.articoloId}:${d.quantita}`).join(','),
          depositoId: depositoId || null,
          netto,
          impegni: netto ? impegni : null,
          scorta: netto ? scorta : null,
        }),
      )
    })

  const filtro = q.trim().toUpperCase()
  const righe = (piano?.righe ?? []).filter(
    (r) =>
      (!azione || r.azione === azione) &&
      nelFiltro(categoria, r.categoriaId, categorie.data ?? []) &&
      (!filtro || r.codice.toUpperCase().includes(filtro) || r.descrizione.toUpperCase().includes(filtro) || (r.famiglia ?? '').includes(filtro)),
  )
  const daOrdinare = (piano?.righe ?? []).filter((r) => (r.ordineSuggerito ?? 0) > 0)

  return (
    <>
      <PageHeader title="Piano fabbisogni" subtitle="Fabbisogni lordi e netti di più prodotti, codice per codice, con gli ordini suggeriti" />
      <div className="card">
        <div className="card-header">
          <h2>Cosa produrre o vendere</h2>
          <button onClick={() => setDomande([...domande, { articoloId: null, quantita: 0 }])}>+ Aggiungi articolo</button>
        </div>
        {articoli.error && <Alert>{articoli.error}</Alert>}
        <table>
          <thead>
            <tr>
              <th>Articolo</th>
              <th className="num" style={{ width: 160 }}>Quantità</th>
              <th style={{ width: 50 }}></th>
            </tr>
          </thead>
          <tbody>
            {domande.map((d, i) => {
              const a = pianificabili.find((x) => x.id === d.articoloId)
              return (
                <tr key={i}>
                  <td>
                    <select value={d.articoloId ?? ''} aria-label="Articolo da pianificare" onChange={(e) => setDomanda(i, { articoloId: e.target.value ? Number(e.target.value) : null })}>
                      <option value="">Seleziona…</option>
                      {pianificabili.map((x) => (
                        <option key={x.id} value={x.id}>{x.codice} — {x.descrizione}{x.tipo === 'FITTIZIO' ? ' (fittizio)' : ''}</option>
                      ))}
                    </select>
                  </td>
                  <td>
                    <CampoNumero min="0" step="1" value={d.quantita} aria-label="Quantità da pianificare" onChange={(v) => setDomanda(i, { quantita: v })} />
                    {a && <div className="muted" style={{ fontSize: '0.75rem' }}>{a.unitaMisura}</div>}
                  </td>
                  <td>
                    <button className="danger small" onClick={() => setDomande(domande.filter((_, j) => j !== i))} disabled={domande.length === 1}
                      aria-label="Togli articolo" title="Togli"><Icona nome="elimina" /></button>
                  </td>
                </tr>
              )
            })}
          </tbody>
        </table>
        <div className="filters" style={{ marginTop: 16 }}>
          <Field label="Deposito">
            <select value={depositoId} onChange={(e) => setDepositoId(e.target.value)}>
              <option value="">Tutti i depositi</option>
              {depositi.data?.filter((d) => d.attivo !== false).map((d) => <option key={d.id} value={d.id}>{d.codice} — {d.descrizione}</option>)}
            </select>
          </Field>
          <label className="check" style={{ alignSelf: 'end', paddingBottom: 8 }} title="Toglie dal fabbisogno quello che è già disponibile a magazzino, a ogni livello">
            <input type="checkbox" checked={netto} onChange={(e) => setNetto(e.target.checked)} />
            Fabbisogno netto
          </label>
          <label className="check" style={{ alignSelf: 'end', paddingBottom: 8 }} title="La merce impegnata da ordini clienti e ordini di produzione non è disponibile">
            <input type="checkbox" checked={impegni} disabled={!netto} onChange={(e) => setImpegni(e.target.checked)} />
            Togli gli impegni
          </label>
          <label className="check" style={{ alignSelf: 'end', paddingBottom: 8 }} title="La scorta minima dell'articolo non si usa">
            <input type="checkbox" checked={scorta} disabled={!netto} onChange={(e) => setScorta(e.target.checked)} />
            Togli la scorta minima
          </label>
          <button className="primary" style={{ alignSelf: 'end' }} onClick={calcola} disabled={occupato || valide.length === 0}>Calcola piano</button>
        </div>
        {errore && <Alert>{errore}</Alert>}
        <p className="muted" style={{ fontSize: '0.8rem', marginBottom: 0 }}>
          Indica i prodotti (o i codici fittizi di una famiglia, con la previsione) e le quantità. Il calcolo non salva nulla. Le distinte
          configurabili usano le scelte predefinite.
        </p>
      </div>

      {piano && (
        <div className="card">
          <div className="filters">
            <Field label="Azione">
              <select value={azione} onChange={(e) => setAzione(e.target.value as AzioneCodice | '')}>
                {AZIONI.map(([v, t]) => <option key={v} value={v}>{t}</option>)}
              </select>
            </Field>
            <FiltroCategoria value={categoria} onChange={setCategoria} elenco={categorie.data ?? []} />
            <Field label="Cerca">
              <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Codice, descrizione o famiglia" />
            </Field>
            {piano.netto && (
              <div className="muted" style={{ alignSelf: 'end', paddingBottom: 8 }}>
                {daOrdinare.length === 0 ? 'Niente da ordinare o produrre' : `${daOrdinare.length} ${daOrdinare.length === 1 ? 'codice' : 'codici'} da ordinare o produrre`}
              </div>
            )}
          </div>
          {righe.length === 0 ? <Empty>Nessun codice</Empty> : (
            <div className="table-wrap">
              <table style={piano.netto ? { minWidth: 1350 } : undefined}>
                <thead>
                  <tr>
                    <th className="num" title="Livello del codice: si calcola dopo tutti i suoi padri">Liv.</th>
                    <th style={{ minWidth: 220 }}>Codice</th>
                    <th>Tipo</th>
                    <th>Azione</th>
                    <th className="num" title="Quanto serve, sommando tutti i prodotti e tutti i livelli">Lordo</th>
                    {piano.netto && (
                      <>
                        <th className="num">Giacenza</th>
                        <th className="num">Impegnato</th>
                        <th className="num">Scorta</th>
                        <th className="num" title="Giacenza meno impegnato e scorta">Disponibile</th>
                        <th className="num" title="Lordo meno disponibile">Netto</th>
                        <th className="num" title="Lotto di riordino dell'articolo">Lotto</th>
                        <th className="num" title="Netto arrotondato al lotto di riordino">Ordine suggerito</th>
                      </>
                    )}
                    <th className="num">Lead time</th>
                    <th>Fornitore abituale</th>
                  </tr>
                </thead>
                <tbody>
                  {righe.map((r) => (
                    <tr key={r.articoloId}>
                      <td className="num">{r.livello}</td>
                      <td>
                        <strong>{r.codice}</strong>
                        <div className="muted" style={{ fontSize: '0.75rem' }}>{[r.descrizione, r.categoria, r.famiglia && `famiglia ${r.famiglia}`].filter(Boolean).join(' · ')}</div>
                      </td>
                      <td><TipoArticoloBadge tipo={r.tipo} /></td>
                      <td><AzioneBadge azione={r.azione} /></td>
                      <td className="num">{num(r.lordo)} {r.unitaMisura}</td>
                      {piano.netto && (
                        <>
                          <td className="num">{r.giacenza != null ? num(r.giacenza) : ''}</td>
                          <td className="num muted">{r.impegnato ? num(r.impegnato) : ''}</td>
                          <td className="num muted">{r.scorta ? num(r.scorta) : ''}</td>
                          <td className="num">{r.disponibile != null ? num(r.disponibile) : ''}</td>
                          <td className={`num ${r.netto > 0 ? 'neg' : ''}`}>{num(r.netto)}</td>
                          <td className="num muted">{r.lotto ? num(r.lotto) : ''}</td>
                          <td className="num"><strong>{r.ordineSuggerito ? `${num(r.ordineSuggerito)} ${r.unitaMisura}` : ''}</strong></td>
                        </>
                      )}
                      <td className="num muted">{r.leadTimeGiorni ? `${r.leadTimeGiorni} gg` : ''}</td>
                      <td>{r.fornitoreNome ?? ''}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          <p className="muted" style={{ fontSize: '0.8rem' }}>
            {piano.netto
              ? 'I semilavorati già disponibili si usano prima di esplodere: i loro materiali si calcolano solo per la parte da produrre. Fantasmi e codici fittizi non hanno giacenza e si esplodono nei componenti.'
              : 'Fabbisogni lordi: le giacenze non sono considerate.'}
          </p>
        </div>
      )}
    </>
  )
}
