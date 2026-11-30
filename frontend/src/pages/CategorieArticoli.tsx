import { useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api/client'
import type { CategoriaArticolo, CategoriaModifica, Id, VoceCategoria } from '../api/types'
import { Alert, Badge, CampoNumero, Empty, Field, Icona, Loading, Modal, PageHeader } from '../components/ui'
import { usePuoScrivere } from '../context/TenantContext'
import { idsRamo, MAX_LIVELLI, profondita, rientro, righeAlbero } from '../utils/categorie'
import { useApi, useInvio } from '../utils/useApi'

const nuova = (padreId: Id | null, fratelli: CategoriaArticolo[]): CategoriaModifica => ({
  codice: '',
  descrizione: '',
  padreId,
  // In fondo ai fratelli, a passi di 10 per poter inserire in mezzo
  ordine: Math.min(9999, Math.max(0, ...fratelli.map((f) => f.ordine)) + 10),
  attiva: true,
  note: '',
})

/** Tiene i nodi che soddisfano il filtro, con i loro antenati (per vederli al loro posto nell'albero). */
function filtraAlbero(nodi: CategoriaArticolo[], tiene: (n: CategoriaArticolo) => boolean): CategoriaArticolo[] {
  return nodi.flatMap((n) => {
    const figli = filtraAlbero(n.figli, tiene)
    return tiene(n) || figli.length > 0 ? [{ ...n, figli }] : []
  })
}

/** Albero delle categorie articoli: macro categorie, categorie e sottocategorie fino a 5 livelli. */
export default function CategorieArticoli() {
  const puoScrivere = usePuoScrivere('ARTICOLI')
  const albero = useApi(() => api.get<CategoriaArticolo[]>('/categorie-articoli'))
  const [q, setQ] = useState('')
  const [nascondiDisattivate, setNascondiDisattivate] = useState(false)
  const [chiusi, setChiusi] = useState<Set<Id>>(new Set())
  const [modifica, setModifica] = useState<CategoriaModifica | null>(null)

  const filtro = q.trim().toUpperCase()
  let nodi = albero.data ?? []
  if (nascondiDisattivate) {
    const soloAttive = (l: CategoriaArticolo[]): CategoriaArticolo[] => l.filter((n) => n.attiva).map((n) => ({ ...n, figli: soloAttive(n.figli) }))
    nodi = soloAttive(nodi)
  }
  if (filtro) nodi = filtraAlbero(nodi, (n) => n.codice.includes(filtro) || n.descrizione.toUpperCase().includes(filtro))
  // Cercando si apre tutto: le categorie trovate si vedono dentro i loro rami
  const righe = righeAlbero(nodi, filtro ? new Set() : chiusi)
  const conFigli = righeAlbero(albero.data ?? [], new Set()).filter((n) => n.figli.length > 0)

  const apriChiudi = (id: Id) => {
    const s = new Set(chiusi)
    if (s.has(id)) s.delete(id)
    else s.add(id)
    setChiusi(s)
  }

  const apriScheda = (n: CategoriaArticolo) =>
    setModifica({ id: n.id, codice: n.codice, descrizione: n.descrizione, padreId: n.padreId, ordine: n.ordine, attiva: n.attiva, note: n.note ?? '' })

  return (
    <>
      <PageHeader title="Categorie articoli" subtitle="Macro categorie, categorie e sottocategorie per classificare gli articoli (fino a 5 livelli)">
        {puoScrivere && <button className="primary" onClick={() => setModifica(nuova(null, albero.data ?? []))}>+ Nuova macro categoria</button>}
      </PageHeader>
      <div className="card">
        <div className="filters">
          <Field label="Cerca">
            <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Codice o descrizione" />
          </Field>
          <label className="check" style={{ alignSelf: 'end', paddingBottom: 8 }}>
            <input type="checkbox" checked={nascondiDisattivate} onChange={(e) => setNascondiDisattivate(e.target.checked)} />
            Nascondi le disattivate
          </label>
          {conFigli.length > 0 && !filtro && (
            <>
              <button style={{ alignSelf: 'end' }} onClick={() => setChiusi(new Set())}>Apri tutte</button>
              <button style={{ alignSelf: 'end' }} onClick={() => setChiusi(new Set(conFigli.map((n) => n.id)))}>Chiudi tutte</button>
            </>
          )}
        </div>
        {albero.error && <Alert>{albero.error}</Alert>}
        {albero.loading && !albero.data ? <Loading /> : righe.length === 0 ? (
          <Empty>{filtro ? 'Nessuna categoria trovata' : 'Nessuna categoria: crea la prima macro categoria'}</Empty>
        ) : (
          <div className="table-wrap">
            <table className="tree">
              <thead>
                <tr>
                  <th>Categoria</th>
                  <th>Livello</th>
                  <th className="num" title="Articoli assegnati proprio a questa categoria">Articoli</th>
                  <th className="num" title="Articoli di questa categoria e di tutte le sue sottocategorie">Nel ramo</th>
                  <th className="num" title="Ordine tra le categorie dello stesso livello (a parità vale il codice)">Ordine</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                {righe.map((n) => (
                  <tr key={n.id} className="clickable" onClick={() => apriScheda(n)} style={{ fontWeight: n.livello === 1 ? 600 : undefined }}>
                    <td className="indent" style={{ ['--livello' as string]: n.livello - 1 }}>
                      {n.figli.length > 0 ? (
                        <button className="link small" style={{ padding: '0 4px', verticalAlign: 'middle' }} disabled={!!filtro}
                          aria-label={chiusi.has(n.id) ? `Apri ${n.descrizione}` : `Chiudi ${n.descrizione}`}
                          onClick={(e) => { e.stopPropagation(); apriChiudi(n.id) }}>
                          <Icona nome={chiusi.has(n.id) && !filtro ? 'destra' : 'giu'} />
                        </button>
                      ) : <span style={{ display: 'inline-block', width: 22 }} />}
                      {n.descrizione} <span className="muted" style={{ fontWeight: 400 }}>{n.codice}</span>{' '}
                      {!n.attiva ? <Badge>disattivata</Badge> : !n.usabile && <span title="Una categoria sopra è disattivata: non si assegna agli articoli"><Badge>ramo disattivato</Badge></span>}
                    </td>
                    <td className="muted">{n.livello === 1 ? 'macro categoria' : `livello ${n.livello}`}</td>
                    <td className="num">{n.numeroArticoli || <span className="muted">—</span>}</td>
                    <td className="num">
                      {n.numeroArticoliTotali > 0 ? (
                        <Link to={`/articoli?categoria=${n.id}`} onClick={(e) => e.stopPropagation()} title="Apri gli articoli di questo ramo">{n.numeroArticoliTotali}</Link>
                      ) : <span className="muted">—</span>}
                    </td>
                    <td className="num muted">{n.ordine}</td>
                    <td className="center">
                      {puoScrivere && n.attiva && n.livello < MAX_LIVELLI && (
                        <button className="small" onClick={(e) => { e.stopPropagation(); setModifica(nuova(n.id, n.figli)) }}
                          title={`Nuova categoria dentro ${n.descrizione}`}>
                          + Sottocategoria
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <p className="muted" style={{ fontSize: '0.8rem' }}>
          Le macro categorie sono il primo livello; sotto si possono creare categorie e sottocategorie fino a {MAX_LIVELLI} livelli. Un
          articolo si assegna a una categoria di qualsiasi livello dalla sua scheda. Una categoria disattivata non si assegna più, ma gli
          articoli che ce l'hanno già la tengono.
        </p>
      </div>
      {modifica && (
        <CategoriaForm
          categoria={modifica}
          albero={albero.data ?? []}
          onClose={() => setModifica(null)}
          onSaved={() => {
            setModifica(null)
            albero.reload()
          }}
        />
      )}
    </>
  )
}

interface DettaglioCategoria {
  percorso: string
  numeroArticoli: number
  numeroArticoliTotali: number
  numeroSottocategorie: number
}

function CategoriaForm({ categoria, albero, onClose, onSaved }: {
  categoria: CategoriaModifica
  albero: CategoriaArticolo[]
  onClose: () => void
  onSaved: () => void
}) {
  const puoScrivere = usePuoScrivere('ARTICOLI')
  const [c, setC] = useState<CategoriaModifica>(categoria)
  const { occupato, errore, esegui } = useInvio()
  const elenco = useApi(() => api.get<VoceCategoria[]>('/categorie-articoli/elenco'))
  const dettaglio = useApi<DettaglioCategoria | null>(() => (categoria.id ? api.get<DettaglioCategoria>(`/categorie-articoli/${categoria.id}`) : Promise.resolve(null)), [categoria.id])
  const set = <K extends keyof CategoriaModifica>(k: K, v: CategoriaModifica[K]) => setC((p) => ({ ...p, [k]: v }))

  // Dove si può spostare: non sotto se stessa o un suo ramo, non oltre i 5 livelli, non sotto una categoria disattivata
  const nodo = categoria.id ? righeAlbero(albero, new Set()).find((n) => n.id === categoria.id) : undefined
  const esclusi = nodo ? idsRamo(nodo) : new Set<Id>()
  const altezza = nodo ? profondita(nodo) : 0
  const padri = (elenco.data ?? []).filter((p) => p.id === categoria.padreId || (!esclusi.has(p.id) && p.attiva && p.livello + 1 + altezza <= MAX_LIVELLI))
  const padre = elenco.data?.find((p) => p.id === c.padreId)
  const spostata = !!categoria.id && c.padreId !== categoria.padreId

  const salva = async () => {
    const corpo = { ...c, codice: c.codice.trim().toUpperCase(), note: c.note?.trim() || null }
    if (await esegui(() => (c.id ? api.put(`/categorie-articoli/${c.id}`, corpo) : api.post('/categorie-articoli', corpo)))) onSaved()
  }

  const elimina = async () => {
    if (!c.id || !confirm(`Eliminare la categoria ${categoria.descrizione}?`)) return
    if (await esegui(() => api.del(`/categorie-articoli/${c.id}`))) onSaved()
  }

  const titolo = c.id ? `Categoria ${categoria.codice}` : c.padreId == null ? 'Nuova macro categoria' : 'Nuova sottocategoria'

  return (
    <Modal title={titolo} onClose={onClose}>
      {errore && <Alert>{errore}</Alert>}
      {dettaglio.data && <p className="muted" style={{ marginTop: 0 }}>{dettaglio.data.percorso}</p>}
      <fieldset className="senza-bordo" disabled={!puoScrivere}>
        <div className="grid grid-2">
          <Field label="Codice *" campo="codice">
            <input value={c.codice} maxLength={30} placeholder="es. LEGNO" autoFocus={!c.id} onChange={(e) => set('codice', e.target.value.toUpperCase())} />
          </Field>
          <Field label="Descrizione *" campo="descrizione">
            <input value={c.descrizione} maxLength={200} placeholder="es. Legno e pannelli" onChange={(e) => set('descrizione', e.target.value)} />
          </Field>
          <Field label="Categoria superiore" campo="padreId">
            <select value={c.padreId ?? ''} onChange={(e) => set('padreId', e.target.value ? Number(e.target.value) : null)}
              title="Vuota = macro categoria. Spostandola si sposta anche tutto quello che contiene">
              <option value="">— nessuna (macro categoria) —</option>
              {padri.map((p) => <option key={p.id} value={p.id}>{rientro(p.livello)}{p.descrizione}{p.attiva ? '' : ' (disattivata)'}</option>)}
            </select>
          </Field>
          <Field label="Ordine" campo="ordine">
            <CampoNumero min="0" max="9999" step="1" value={c.ordine} onChange={(v) => set('ordine', Math.round(v))}
              title="Posizione tra le categorie dello stesso livello: prima i numeri più bassi, a parità il codice" />
          </Field>
        </div>
        <label className="check" style={{ marginTop: 12 }}>
          <input type="checkbox" checked={c.attiva} onChange={(e) => set('attiva', e.target.checked)} />
          Attiva (se disattivata non si assegna agli articoli, e nemmeno le sue sottocategorie)
        </label>
        <div className="grid" style={{ marginTop: 12 }}>
          <Field label="Note" campo="note">
            <textarea value={c.note ?? ''} onChange={(e) => set('note', e.target.value)} />
          </Field>
        </div>
      </fieldset>
      {spostata && (
        <Alert type="info">
          La categoria si sposta {padre ? `sotto ${padre.percorso}` : 'al primo livello, come macro categoria'} con tutte le sue sottocategorie;
          gli articoli restano assegnati.
        </Alert>
      )}
      {dettaglio.data && (
        <p className="muted" style={{ fontSize: '0.8rem' }}>
          Articoli assegnati: {dettaglio.data.numeroArticoli}; nel ramo: {dettaglio.data.numeroArticoliTotali}. Sottocategorie:{' '}
          {dettaglio.data.numeroSottocategorie}. Si elimina solo una categoria vuota: altrimenti disattivala.
        </p>
      )}
      <div className="form-actions">
        {c.id && puoScrivere && (
          <button className="danger" onClick={elimina} disabled={occupato} style={{ marginRight: 'auto' }} title="Si elimina solo una categoria senza sottocategorie e senza articoli">
            Elimina
          </button>
        )}
        <button onClick={onClose}>{puoScrivere ? 'Annulla' : 'Chiudi'}</button>
        {puoScrivere && <button className="primary" onClick={salva} disabled={occupato}>Salva</button>}
      </div>
    </Modal>
  )
}
