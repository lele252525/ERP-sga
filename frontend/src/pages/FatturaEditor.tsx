import { useEffect, useMemo, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../api/client'
import type { Articolo, Conto, Deposito, Fattura, FatturaRiga, FatturaSintesi, Registrazione, Soggetto, StatoFattura, TipoDocumento } from '../api/types'
import { Alert, Field, Loading, Modal, PageHeader, StatoBadge, Icona, CampoNumero, PulsanteStampa } from '../components/ui'
import { usePuoScrivere } from '../context/TenantContext'
import { data, dataOra, etichetta, euro, num, oggi, perc } from '../utils/format'
import { messaggioErrore, useApi, useInvio } from '../utils/useApi'
import { ALIQUOTA_PREDEFINITA, NATURE_IVA } from '../utils/costanti'
import { CONDIZIONI_PAGAMENTO, MODALITA_PAGAMENTO, calcolaTotali, totaleRiga } from '../utils/documenti'

const TIPI_DOCUMENTO: [TipoDocumento, string][] = [
  ['TD01', 'TD01 - Fattura'],
  ['TD04', 'TD04 - Nota di credito'],
  ['TD05', 'TD05 - Nota di debito'],
  ['TD24', 'TD24 - Fattura differita (DDT)'],
  ['TD25', 'TD25 - Fattura differita'],
]

// Riga nuova senza dati precompilati: i campi vuoti mostrano un segnaposto (aliquota vuota = ALIQUOTA_PREDEFINITA)
const rigaVuota = (): FatturaRiga => ({ descrizione: '', quantita: 0, prezzoUnitario: 0, scontoPercentuale: 0, aliquotaIva: null, natura: null })

/** Corpo da inviare: l'aliquota lasciata vuota vale ALIQUOTA_PREDEFINITA (il backend la richiede sempre). */
const perInvio = (f: Fattura): Fattura => ({ ...f, righe: f.righe.map((r) => ({ ...r, aliquotaIva: r.aliquotaIva ?? ALIQUOTA_PREDEFINITA })) })

const nuova = (): Fattura => ({
  tipoDocumento: 'TD01',
  data: oggi(),
  clienteId: null,
  condizioniPagamento: 'TP02',
  modalitaPagamento: 'MP05',
  scaricaMagazzino: true,
  righe: [rigaVuota()],
})


export default function FatturaEditor() {
  const { id } = useParams()
  const isNuova = id === 'nuova'
  const navigate = useNavigate()
  const puoScrivere = usePuoScrivere('FATTURAZIONE')
  const [f, setF] = useState<Fattura | null>(isNuova ? nuova() : null)
  const [errore, setErrore] = useState<string | null>(null)
  const [messaggio, setMessaggio] = useState<string | null>(null)
  const [occupato, setOccupato] = useState(false)
  const [xml, setXml] = useState<string | null>(null)
  const [incasso, setIncasso] = useState(false)
  const [esito, setEsito] = useState(false)
  const [registrazioni, setRegistrazioni] = useState<Registrazione[] | null>(null)

  const clienti = useApi(() => api.get<Soggetto[]>('/soggetti', { ruolo: 'CLIENTE' }))
  const articoli = useApi(() => api.get<Articolo[]>('/articoli', { soloAttivi: true }))
  const depositi = useApi(() => api.get<Deposito[]>('/magazzino/depositi'))

  useEffect(() => {
    if (isNuova) return
    api.get<Fattura>(`/fatture/${id}`).then(setF).catch((e) => setErrore(messaggioErrore(e)))
  }, [id, isNuova])

  const anteprima = useMemo(() => calcolaTotali(f?.righe ?? []), [f?.righe])

  if (!f) return errore ? <Alert>{errore}</Alert> : <Loading />
  if (isNuova && !puoScrivere) return <Alert type="warning">Il tuo ruolo consente solo la consultazione delle fatture.</Alert>
  const bozza = !f.stato || f.stato === 'BOZZA'
  // Campi e righe modificabili solo in bozza e con il permesso di scrittura sulla fatturazione
  const modificabile = bozza && puoScrivere
  const stato: StatoFattura = f.stato ?? 'BOZZA'
  // Documento emesso: fanno fede i totali calcolati dal backend (arrotondamenti, bollo, ...)
  const totali =
    !bozza && f.riepilogoIva && f.totale != null
      ? {
          riepilogo: f.riepilogoIva,
          imponibile: f.imponibileTotale ?? 0,
          imposta: f.ivaTotale ?? 0,
          totale: f.totale,
        }
      : anteprima

  const set = <K extends keyof Fattura>(k: K, v: Fattura[K]) => setF({ ...f, [k]: v })
  const setRiga = (i: number, patch: Partial<FatturaRiga>) => set('righe', f.righe.map((r, j) => (j === i ? { ...r, ...patch } : r)))
  const scegliArticolo = (i: number, articoloId: string) => {
    const a = articoli.data?.find((x) => x.id === Number(articoloId))
    if (!a) return setRiga(i, { articoloId: null })
    setRiga(i, {
      articoloId: a.id,
      codiceArticolo: a.codice,
      descrizione: a.descrizione,
      unitaMisura: a.unitaMisura,
      prezzoUnitario: a.prezzoVendita,
      aliquotaIva: a.aliquotaIva,
      natura: a.naturaIva,
    })
  }

  const azione = async (fn: () => Promise<void>, ok?: string) => {
    setOccupato(true)
    setErrore(null)
    setMessaggio(null)
    try {
      await fn()
      if (ok) setMessaggio(ok)
    } catch (e) {
      setErrore(messaggioErrore(e))
    } finally {
      setOccupato(false)
    }
  }

  const salva = async (): Promise<Fattura> => {
    if (f.id) {
      const aggiornata = await api.put<Fattura>(`/fatture/${f.id}`, perInvio(f))
      setF(aggiornata)
      return aggiornata
    }
    const creata = await api.post<Fattura>('/fatture', perInvio(f))
    navigate(`/fatture/${creata.id}`, { replace: true })
    setF(creata)
    return creata
  }

  // La conferma va chiesta prima di azione(): se l'utente annulla non deve comparire il messaggio di successo
  const emetti = () => {
    if (!confirm('Emettere la fattura? Verrà assegnato il numero, generato l\'XML, scaricato il magazzino e registrata la scrittura contabile.')) return
    return azione(async () => {
      const salvata = await salva()
      setF(await api.post<Fattura>(`/fatture/${salvata.id}/emetti`))
    }, 'Fattura emessa')
  }

  const riapri = () => {
    if (!confirm('Riaprire la fattura? Verranno annullati movimenti di magazzino e scrittura contabile (il numero resta assegnato).')) return
    return azione(async () => setF(await api.post<Fattura>(`/fatture/${f.id}/riapri`)), 'Fattura riaperta in bozza')
  }

  // Se il canale SDI rifiuta la trasmissione il backend risponde 200 ma la fattura resta EMESSA (motivo in esitoSdi)
  const invia = () =>
    azione(async () => {
      const aggiornata = await api.post<Fattura>(`/fatture/${f.id}/invia`)
      setF(aggiornata)
      if (aggiornata.stato === 'EMESSA') {
        throw new Error(`Trasmissione allo SDI non accettata${aggiornata.esitoSdi ? `: ${aggiornata.esitoSdi}` : ''}`)
      }
    }, 'File XML pronto: caricalo sul portale Fatture e Corrispettivi')

  const elimina = () => {
    if (!confirm('Eliminare la bozza?')) return
    return azione(async () => {
      await api.del(`/fatture/${f.id}`)
      navigate('/fatture')
    })
  }

  const mostraXml = () => azione(async () => setXml(await api.get<string>(`/fatture/${f.id}/xml`)))
  const mostraRegistrazioni = () => azione(async () => setRegistrazioni(await api.get<Registrazione[]>(`/fatture/${f.id}/registrazioni`)))

  const titolo = f.numeroCompleto
    ? `${f.tipoDocumento === 'TD04' ? 'Nota di credito' : 'Fattura'} n. ${f.numeroCompleto}`
    : isNuova ? 'Nuova fattura' : 'Fattura in bozza'
  const residuo = (f.totale ?? 0) - (f.incassato ?? 0)

  return (
    <>
      <PageHeader title={titolo} subtitle={f.cliente}>
        <StatoBadge stato={stato} />
        <button onClick={() => navigate('/fatture')}><Icona nome="indietro" /> Elenco</button>
        {f.id && <PulsanteStampa percorso={`/fatture/${f.id}/pdf`} onErrore={setErrore} />}
        {modificabile && <button onClick={() => azione(async () => void (await salva()), 'Bozza salvata')} disabled={occupato}>Salva bozza</button>}
        {modificabile && <button className="primary" onClick={emetti} disabled={occupato}>Emetti fattura</button>}
        {modificabile && f.id && !f.numero && <button className="danger" onClick={elimina} disabled={occupato}>Elimina</button>}
        {puoScrivere && stato === 'EMESSA' && <button className="primary" onClick={invia} disabled={occupato}>Invia allo SDI</button>}
        {puoScrivere && (stato === 'INVIATA' || stato === 'NON_CONSEGNATA') && <button onClick={() => setEsito(true)}>Registra esito SDI</button>}
        {puoScrivere && (stato === 'EMESSA' || stato === 'SCARTATA') && <button onClick={riapri} disabled={occupato}>Riapri</button>}
        {!bozza && f.nomeFileXml && <button onClick={mostraXml} disabled={occupato}>Vedi XML</button>}
        {!bozza && f.nomeFileXml && <button onClick={() => azione(() => api.download(`/fatture/${f.id}/xml`, f.nomeFileXml!))} disabled={occupato}>Scarica XML</button>}
        {puoScrivere && !bozza && stato !== 'SCARTATA' && residuo > 0.001 && (
          <button className="success" onClick={() => setIncasso(true)}>{f.tipoDocumento === 'TD04' ? 'Registra rimborso' : 'Registra incasso'}</button>
        )}
        {!bozza && <button onClick={mostraRegistrazioni}>Scritture contabili</button>}
      </PageHeader>
      {errore && <Alert onClose={() => setErrore(null)}>{errore}</Alert>}
      {messaggio && <Alert type="success" onClose={() => setMessaggio(null)}>{messaggio}</Alert>}
      {stato === 'SCARTATA' && <Alert type="warning">Fattura scartata dallo SDI: {f.esitoSdi}. Riaprila, correggi e riemettila entro 5 giorni mantenendo numero e data.</Alert>}

      <div className="card">
        <div className="grid grid-4">
          <Field label="Tipo documento">
            <select value={f.tipoDocumento} disabled={!modificabile} onChange={(e) => set('tipoDocumento', e.target.value as TipoDocumento)}>
              {TIPI_DOCUMENTO.map(([k, l]) => <option key={k} value={k}>{l}</option>)}
            </select>
          </Field>
          <Field label="Data *"><input type="date" value={f.data} disabled={!modificabile} onChange={(e) => set('data', e.target.value)} /></Field>
          <div style={{ gridColumn: 'span 2' }}>
            <Field label="Cliente *">
              <select value={f.clienteId ?? ''} disabled={!modificabile} onChange={(e) => set('clienteId', e.target.value ? Number(e.target.value) : null)}>
                <option value="">Seleziona…</option>
                {/* I clienti disattivati restano visibili solo se già scelti nel documento */}
                {clienti.data?.filter((c) => c.attivo !== false || c.id === f.clienteId).map((c) => <option key={c.id} value={c.id}>{c.nomeVisualizzato} {c.partitaIva ? `(P.IVA ${c.partitaIva})` : ''}</option>)}
              </select>
            </Field>
          </div>
          <Field label="Modalità di pagamento">
            <select value={f.modalitaPagamento} disabled={!modificabile} onChange={(e) => set('modalitaPagamento', e.target.value)}>
              {MODALITA_PAGAMENTO.map(([k, l]) => <option key={k} value={k}>{k} - {l}</option>)}
            </select>
          </Field>
          <Field label="Condizioni">
            <select value={f.condizioniPagamento} disabled={!modificabile} onChange={(e) => set('condizioniPagamento', e.target.value)}>
              {CONDIZIONI_PAGAMENTO.map(([k, l]) => <option key={k} value={k}>{l}</option>)}
            </select>
          </Field>
          <Field label="Scadenza pagamento"><input type="date" value={f.dataScadenza ?? ''} disabled={!modificabile} onChange={(e) => set('dataScadenza', e.target.value || null)} /></Field>
          <Field label="Deposito per scarico">
            <select value={f.depositoId ?? ''} disabled={!modificabile || !f.scaricaMagazzino} onChange={(e) => set('depositoId', e.target.value ? Number(e.target.value) : null)}>
              <option value="">Predefinito</option>
              {depositi.data?.map((d) => <option key={d.id} value={d.id}>{d.codice}</option>)}
            </select>
          </Field>
        </div>
        {(f.tipoDocumento === 'TD04' || f.tipoDocumento === 'TD05') && (
          <FatturaRettificata f={f} modificabile={modificabile} onChange={(patch) => setF({ ...f, ...patch })} />
        )}
        <div className="grid grid-2" style={{ marginTop: 12 }}>
          <Field label="Causale (riportata in fattura)">
            <textarea value={f.causale ?? ''} disabled={!modificabile} onChange={(e) => set('causale', e.target.value)} />
          </Field>
          <div>
            <label className="check" style={{ marginTop: 22 }}>
              <input type="checkbox" checked={f.scaricaMagazzino} disabled={!modificabile} onChange={(e) => set('scaricaMagazzino', e.target.checked)} />
              {f.tipoDocumento === 'TD04' ? 'Ricarica a magazzino la merce resa' : 'Scarica il magazzino all\'emissione'}
            </label>
            <Field label="Note interne" style={{ marginTop: 10 }}>
              <input value={f.note ?? ''} disabled={!modificabile} onChange={(e) => set('note', e.target.value)} />
            </Field>
          </div>
        </div>
      </div>

      <div className="card">
        <div className="card-header">
          <h2>Righe</h2>
          {modificabile && <button onClick={() => set('righe', [...f.righe, rigaVuota()])}>+ Aggiungi riga</button>}
        </div>
        <div className="table-wrap">
          <table style={{ minWidth: 980 }}>
            <thead>
              <tr>
                <th style={{ width: 180 }}>Articolo</th>
                <th>Descrizione</th>
                <th className="num" style={{ width: 90 }}>Q.tà</th>
                <th style={{ width: 60 }}>UM</th>
                <th className="num" style={{ width: 110 }}>Prezzo</th>
                <th className="num" style={{ width: 80 }}>Sconto %</th>
                <th className="num" style={{ width: 80 }}>IVA %</th>
                <th style={{ width: 90 }}>Natura</th>
                <th className="num">Totale</th>
                {modificabile && <th></th>}
              </tr>
            </thead>
            <tbody>
              {f.righe.map((r, i) => (
                <tr key={i}>
                  <td>
                    <select value={r.articoloId ?? ''} disabled={!modificabile} onChange={(e) => scegliArticolo(i, e.target.value)}>
                      <option value="">— libera —</option>
                      {articoli.data?.map((a) => <option key={a.id} value={a.id}>{a.codice}</option>)}
                    </select>
                  </td>
                  <td>
                    <input value={r.descrizione} disabled={!modificabile} placeholder="Descrizione del bene o servizio" onChange={(e) => setRiga(i, { descrizione: e.target.value })} />
                    {r.riferimentoDdt && <div className="muted" style={{ fontSize: '0.75rem' }}>{r.riferimentoDdt}{r.dataDdt ? ` del ${data(r.dataDdt)}` : ''}</div>}
                  </td>
                  <td><CampoNumero step="0.0001" min="0" value={r.quantita} disabled={!modificabile} onChange={(v) => setRiga(i, { quantita: v })} /></td>
                  <td><input value={r.unitaMisura ?? ''} disabled={!modificabile} placeholder="PZ" maxLength={10} onChange={(e) => setRiga(i, { unitaMisura: e.target.value.toUpperCase() })} /></td>
                  <td><CampoNumero step="0.01" min="0" value={r.prezzoUnitario} disabled={!modificabile} onChange={(v) => setRiga(i, { prezzoUnitario: v })} /></td>
                  <td><CampoNumero step="0.01" min="0" max="100" value={r.scontoPercentuale} disabled={!modificabile} onChange={(v) => setRiga(i, { scontoPercentuale: v })} /></td>
                  <td><CampoNumero facoltativo placeholder={String(ALIQUOTA_PREDEFINITA)} title={`Vuoto = ${ALIQUOTA_PREDEFINITA}%`} step="0.01" min="0" max="100" value={r.aliquotaIva} disabled={!modificabile} onChange={(v) => setRiga(i, { aliquotaIva: v })} /></td>
                  <td>
                    <select value={r.natura ?? ''} disabled={!modificabile || (r.aliquotaIva ?? ALIQUOTA_PREDEFINITA) > 0} onChange={(e) => setRiga(i, { natura: e.target.value || null })}>
                      <option value="">—</option>
                      {NATURE_IVA.map((n) => <option key={n} value={n}>{n}</option>)}
                    </select>
                  </td>
                  <td className="num">
                    {euro(!bozza && r.prezzoTotale != null ? r.prezzoTotale : totaleRiga(r))}
                  </td>
                  {modificabile && (
                    <td>
                      {!r.ddtRigaId && <button className="danger small" onClick={() => set('righe', f.righe.filter((_, j) => j !== i))} aria-label="Elimina" title="Elimina"><Icona nome="elimina" /></button>}
                    </td>
                  )}
                </tr>
              ))}
            </tbody>
          </table>
        </div>

        <div className="grid grid-2" style={{ marginTop: 16, alignItems: 'start' }}>
          <table>
            <thead>
              <tr><th>Aliquota / natura</th><th className="num">Imponibile</th><th className="num">Imposta</th></tr>
            </thead>
            <tbody>
              {totali.riepilogo.map((g, i) => (
                <tr key={i}>
                  <td>{g.aliquota > 0 ? perc(g.aliquota) : `0% ${g.natura ?? ''}`}</td>
                  <td className="num">{euro(g.imponibile)}</td>
                  <td className="num">{euro(g.imposta)}</td>
                </tr>
              ))}
            </tbody>
          </table>
          <div className="totali">
            <div><div className="label">Imponibile</div><div className="value">{euro(totali.imponibile)}</div></div>
            <div><div className="label">IVA</div><div className="value">{euro(totali.imposta)}</div></div>
            <div><div className="label">Totale documento</div><div className="value">{euro(totali.totale)}</div></div>
            {!bozza && <div><div className="label">{f.tipoDocumento === 'TD04' ? 'Da rimborsare' : 'Da incassare'}</div><div className={`value ${residuo > 0 ? 'neg' : 'pos'}`}>{euro(residuo)}</div></div>}
          </div>
        </div>
      </div>

      {!bozza && (
        <div className="card">
          <h2>Fattura elettronica</h2>
          <div className="grid grid-4">
            <div><div className="muted">Nome file</div>{f.nomeFileXml}</div>
            <div><div className="muted">Progressivo invio</div>{f.progressivoInvio}</div>
            <div><div className="muted">Emessa il</div>{dataOra(f.dataEmissione)}</div>
            <div><div className="muted">Inviata il</div>{dataOra(f.dataInvio) || '—'}</div>
            <div><div className="muted">Identificativo SDI</div>{f.identificativoSdi || '—'}</div>
            <div style={{ gridColumn: 'span 3' }}><div className="muted">Esito / messaggio</div>{f.esitoSdi || '—'}</div>
          </div>
        </div>
      )}

      {xml && (
        <Modal title={f.nomeFileXml ?? 'XML'} onClose={() => setXml(null)} wide>
          <pre className="xml">{xml}</pre>
        </Modal>
      )}
      {registrazioni && (
        <Modal title="Scritture contabili collegate" onClose={() => setRegistrazioni(null)} wide>
          {registrazioni.map((r) => (
            <div key={r.id} style={{ marginBottom: 16 }}>
              <strong>Prot. {r.numero}/{r.anno} del {data(r.dataRegistrazione)}</strong> — {etichetta(r.causale)}: {r.descrizione}
              <table>
                <thead><tr><th>Conto</th><th className="num">Dare</th><th className="num">Avere</th></tr></thead>
                <tbody>
                  {r.righe.map((x) => (
                    <tr key={x.id}><td>{x.contoCodice} {x.contoDescrizione}</td><td className="num">{x.dare ? euro(x.dare) : ''}</td><td className="num">{x.avere ? euro(x.avere) : ''}</td></tr>
                  ))}
                </tbody>
              </table>
            </div>
          ))}
        </Modal>
      )}
      {incasso && f.id && (
        <IncassoModal
          fattura={f}
          residuo={residuo}
          onClose={() => setIncasso(false)}
          onSaved={async () => {
            setIncasso(false)
            setF(await api.get<Fattura>(`/fatture/${f.id}`))
            setMessaggio('Incasso registrato in prima nota')
          }}
        />
      )}
      {esito && f.id && (
        <EsitoModal
          onClose={() => setEsito(false)}
          onSave={async (body) => {
            setF(await api.post<Fattura>(`/fatture/${f.id}/esito-sdi`, body))
            setEsito(false)
            setMessaggio('Esito registrato')
          }}
        />
      )}
      <p className="muted">Quantità: {num(f.righe.reduce((s, r) => s + r.quantita, 0))} · Righe: {f.righe.length}</p>
    </>
  )
}

function IncassoModal({ fattura, residuo, onClose, onSaved }: { fattura: Fattura; residuo: number; onClose: () => void; onSaved: () => void }) {
  // Conti di cassa e banca attivi: endpoint del modulo Fatturazione, accessibile anche a chi non vede la Contabilità
  const conti = useApi(() => api.get<Conto[]>('/fatture/conti-incasso'))
  // Importo vuoto = residuo da incassare (mostrato come segnaposto)
  const residuoArrotondato = Math.round(residuo * 100) / 100
  const [body, setBody] = useState({ data: oggi(), importo: null as number | null, contoLiquiditaId: '', descrizione: '' })
  const { occupato, errore, esegui } = useInvio()
  const salva = async () => {
    const ok = await esegui(() =>
      api.post(`/fatture/${fattura.id}/incassi`, { ...body, importo: body.importo ?? residuoArrotondato, contoLiquiditaId: body.contoLiquiditaId ? Number(body.contoLiquiditaId) : null }),
    )
    if (ok) onSaved()
  }
  return (
    <Modal title={fattura.tipoDocumento === 'TD04' ? 'Rimborso nota di credito' : 'Incasso fattura'} onClose={onClose}>
      {errore && <Alert>{errore}</Alert>}
      <div className="grid grid-2">
        <Field label="Data"><input type="date" value={body.data} onChange={(e) => setBody({ ...body, data: e.target.value })} /></Field>
        <Field label="Importo (vuoto = intero residuo)"><CampoNumero facoltativo placeholder={euro(residuoArrotondato)} step="0.01" min="0" value={body.importo} onChange={(v) => setBody({ ...body, importo: v })} /></Field>
        <Field label="Conto (cassa / banca)">
          <select value={body.contoLiquiditaId} onChange={(e) => setBody({ ...body, contoLiquiditaId: e.target.value })}>
            <option value="">Banca (predefinito)</option>
            {conti.data?.map((c) => <option key={c.id} value={c.id}>{c.codice} {c.descrizione}</option>)}
          </select>
        </Field>
        <Field label="Descrizione (facoltativa)"><input value={body.descrizione} placeholder="es. Bonifico del cliente" onChange={(e) => setBody({ ...body, descrizione: e.target.value })} /></Field>
      </div>
      <div className="form-actions">
        <button onClick={onClose}>Annulla</button>
        <button className="success" onClick={salva} disabled={occupato}>Registra</button>
      </div>
    </Modal>
  )
}

type EsitoSdi = { stato: StatoFattura; identificativoSdi: string; messaggio: string }

function EsitoModal({ onClose, onSave }: { onClose: () => void; onSave: (b: EsitoSdi) => Promise<void> }) {
  const [b, setB] = useState<EsitoSdi>({ stato: 'CONSEGNATA', identificativoSdi: '', messaggio: '' })
  // L'errore resta dentro la finestra: la pagina sotto è coperta dal modale
  const { occupato, errore, esegui } = useInvio()
  return (
    <Modal title="Esito dal Sistema di Interscambio" onClose={onClose}>
      {errore && <Alert>{errore}</Alert>}
      <div className="grid grid-2">
        <Field label="Esito">
          <select value={b.stato} onChange={(e) => setB({ ...b, stato: e.target.value as StatoFattura })}>
            <option value="CONSEGNATA">RC - Ricevuta di consegna</option>
            <option value="NON_CONSEGNATA">MC - Mancata consegna</option>
            <option value="SCARTATA">NS - Notifica di scarto</option>
          </select>
        </Field>
        <Field label="Identificativo SDI"><input value={b.identificativoSdi} onChange={(e) => setB({ ...b, identificativoSdi: e.target.value })} /></Field>
      </div>
      <Field label="Messaggio / motivo" style={{ marginTop: 12 }}><textarea value={b.messaggio} onChange={(e) => setB({ ...b, messaggio: e.target.value })} /></Field>
      <div className="form-actions">
        <button onClick={onClose}>Annulla</button>
        <button className="primary" onClick={() => void esegui(() => onSave(b))} disabled={occupato}>Salva esito</button>
      </div>
    </Modal>
  )
}

const ESTERNA = 'esterna'
type Collegamento = Pick<Fattura, 'fatturaCollegataId' | 'fatturaCollegataNumero' | 'fatturaCollegataData'>

/**
 * Nota di credito o di debito: la fattura che rettifica. Si sceglie tra le fatture emesse dello stesso cliente
 * (numero e data li compila il backend) oppure, per fatture del gestionale precedente, si scrivono numero e data.
 */
function FatturaRettificata({ f, modificabile, onChange }: { f: Fattura; modificabile: boolean; onChange: (patch: Collegamento) => void }) {
  const [esterna, setEsterna] = useState(!f.fatturaCollegataId && !!(f.fatturaCollegataNumero || f.fatturaCollegataData))
  const fatture = useApi(
    () => (f.clienteId && modificabile ? api.get<FatturaSintesi[]>('/fatture', { clienteId: f.clienteId }) : Promise.resolve([])),
    [f.clienteId, modificabile],
  )
  // Rettificabili: fatture emesse (non bozze), non note, con data non successiva a quella della nota
  const scelte = (fatture.data ?? []).filter(
    (x) => x.id !== f.id && x.stato !== 'BOZZA' && x.tipoDocumento !== 'TD04' && x.tipoDocumento !== 'TD05' && x.data <= f.data,
  )

  if (!modificabile) {
    const testo = f.fatturaCollegataNumero ? `n. ${f.fatturaCollegataNumero}${f.fatturaCollegataData ? ` del ${data(f.fatturaCollegataData)}` : ''}` : 'non indicata'
    return (
      <div style={{ marginTop: 12 }}>
        <div className="muted" style={{ fontSize: '0.8rem' }}>Fattura rettificata</div>
        {f.fatturaCollegataId ? <Link to={`/fatture/${f.fatturaCollegataId}`}>Fattura {testo}</Link> : <span>{f.fatturaCollegataNumero ? `Fattura ${testo} (non presente nel programma)` : testo}</span>}
      </div>
    )
  }

  const valore = esterna ? ESTERNA : f.fatturaCollegataId ? String(f.fatturaCollegataId) : ''
  const scegli = (v: string) => {
    if (v === ESTERNA) {
      setEsterna(true)
      // Numero e data della fattura scelta prima li aveva compilati il backend: si riparte da campi vuoti
      onChange(f.fatturaCollegataId ? { fatturaCollegataId: null, fatturaCollegataNumero: null, fatturaCollegataData: null } : { fatturaCollegataId: null })
    } else {
      setEsterna(false)
      onChange({ fatturaCollegataId: v ? Number(v) : null, fatturaCollegataNumero: null, fatturaCollegataData: null })
    }
  }

  return (
    <div className="grid grid-4" style={{ marginTop: 12 }}>
      <div style={{ gridColumn: 'span 2' }}>
        <Field label="Fattura rettificata *" campo="fatturaCollegataId">
          <select value={valore} disabled={!f.clienteId} onChange={(e) => scegli(e.target.value)}>
            <option value="">{f.clienteId ? 'Seleziona…' : 'Scegli prima il cliente'}</option>
            {scelte.map((x) => <option key={x.id} value={x.id}>Fattura n. {x.numero} del {data(x.data)} – {euro(x.totale)}</option>)}
            {/* La fattura già collegata resta visibile anche se non rientra più nei criteri */}
            {f.fatturaCollegataId && !scelte.some((x) => x.id === f.fatturaCollegataId) && (
              <option value={f.fatturaCollegataId}>Fattura n. {f.fatturaCollegataNumero ?? f.fatturaCollegataId}</option>
            )}
            <option value={ESTERNA}>Fattura non presente nel programma</option>
          </select>
        </Field>
      </div>
      {esterna && (
        <>
          <Field label="Numero fattura rettificata *">
            <input value={f.fatturaCollegataNumero ?? ''} maxLength={20} placeholder="es. 125/2025" onChange={(e) => onChange({ fatturaCollegataNumero: e.target.value || null })} />
          </Field>
          <Field label="Data fattura rettificata *">
            <input type="date" value={f.fatturaCollegataData ?? ''} max={f.data} onChange={(e) => onChange({ fatturaCollegataData: e.target.value || null })} />
          </Field>
        </>
      )}
    </div>
  )
}
