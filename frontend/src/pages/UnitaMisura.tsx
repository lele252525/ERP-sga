import { useState } from 'react'
import { api } from '../api/client'
import type { ConversioneUnita, UnitaMisura as Unita } from '../api/types'
import { Alert, Badge, CampoNumero, Empty, Field, Icona, Loading, Modal, PageHeader } from '../components/ui'
import { usePuoScrivere } from '../context/TenantContext'
import { num } from '../utils/format'
import { DIMENSIONI, etichettaDimensione } from '../utils/unita'
import { useApi, useInvio } from '../utils/useApi'

const nuova = (): Unita => ({ codice: '', descrizione: '', dimensione: 'PEZZI', decimali: 0, attivo: true })

export default function UnitaMisura() {
  const puoScrivere = usePuoScrivere('ARTICOLI')
  const unita = useApi(() => api.get<Unita[]>('/unita-misura'))
  const [modifica, setModifica] = useState<Unita | null>(null)

  return (
    <>
      <PageHeader title="Unità di misura" subtitle="Unità degli articoli e conversioni valide per tutti gli articoli">
        {puoScrivere && <button className="primary" onClick={() => setModifica(nuova())}>+ Nuova unità</button>}
      </PageHeader>
      <div className="grid grid-2" style={{ alignItems: 'start' }}>
        <div className="card">
          <h2>Unità</h2>
          {unita.error && <Alert>{unita.error}</Alert>}
          {unita.loading && !unita.data ? <Loading /> : unita.data && unita.data.length > 0 ? (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Codice</th>
                    <th>Descrizione</th>
                    <th>Grandezza</th>
                    <th className="num" title="Cifre decimali ammesse nelle quantità">Decimali</th>
                  </tr>
                </thead>
                <tbody>
                  {unita.data.map((u) => (
                    <tr key={u.id} className="clickable" onClick={() => setModifica(u)}>
                      <td><strong>{u.codice}</strong></td>
                      <td>{u.descrizione} {!u.attivo && <Badge>disattivata</Badge>}</td>
                      <td>{etichettaDimensione(u.dimensione)}</td>
                      <td className="num">{u.decimali}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : <Empty>Nessuna unità di misura</Empty>}
        </div>
        <Conversioni unita={unita.data ?? []} puoScrivere={puoScrivere} />
      </div>
      {modifica && (
        <UnitaForm
          unita={modifica}
          onClose={() => setModifica(null)}
          onSaved={() => {
            setModifica(null)
            unita.reload()
          }}
        />
      )}
    </>
  )
}

function UnitaForm({ unita, onClose, onSaved }: { unita: Unita; onClose: () => void; onSaved: () => void }) {
  const puoScrivere = usePuoScrivere('ARTICOLI')
  const [u, setU] = useState<Unita>(unita)
  const { occupato, errore, esegui } = useInvio()

  const salva = async () => {
    const corpo = { ...u, codice: u.codice.trim().toUpperCase() }
    if (await esegui(() => (u.id ? api.put(`/unita-misura/${u.id}`, corpo) : api.post('/unita-misura', corpo)))) onSaved()
  }

  const elimina = async () => {
    if (!u.id || !confirm(`Eliminare l'unità di misura ${u.codice}?`)) return
    if (await esegui(() => api.del(`/unita-misura/${u.id}`))) onSaved()
  }

  return (
    <Modal title={u.id ? `Unità di misura ${unita.codice}` : 'Nuova unità di misura'} onClose={onClose}>
      {errore && <Alert>{errore}</Alert>}
      <fieldset className="senza-bordo" disabled={!puoScrivere}>
        <div className="grid grid-2">
          <Field label="Codice *">
            <input value={u.codice} maxLength={10} placeholder="es. RT" disabled={!!u.id} autoFocus={!u.id}
              title={u.id ? 'Il codice non si cambia: è scritto negli articoli' : 'Da 1 a 10 caratteri: lettere, numeri, punto, trattino, barra'}
              onChange={(e) => setU({ ...u, codice: e.target.value.toUpperCase() })} />
          </Field>
          <Field label="Descrizione *">
            <input value={u.descrizione} maxLength={100} placeholder="es. Rotoli" onChange={(e) => setU({ ...u, descrizione: e.target.value })} />
          </Field>
          <Field label="Grandezza">
            <select value={u.dimensione} onChange={(e) => setU({ ...u, dimensione: e.target.value as Unita['dimensione'] })}>
              {DIMENSIONI.map((d) => <option key={d.valore} value={d.valore}>{d.etichetta}</option>)}
            </select>
          </Field>
          <Field label="Decimali">
            <CampoNumero min="0" max="4" step="1" value={u.decimali} title="Cifre decimali ammesse nelle quantità (da 0 a 4)" onChange={(v) => setU({ ...u, decimali: v })} />
          </Field>
        </div>
        <label className="check" style={{ marginTop: 12 }}>
          <input type="checkbox" checked={u.attivo} onChange={(e) => setU({ ...u, attivo: e.target.checked })} />
          Attiva (se disattivata non si propone per gli articoli nuovi)
        </label>
      </fieldset>
      <p className="muted" style={{ fontSize: '0.8rem' }}>
        Le conversioni generali valgono solo tra unità della stessa grandezza (per esempio KG e G). Tra grandezze diverse
        (per esempio una confezione e i pezzi) la conversione si indica nel singolo articolo.
      </p>
      <div className="form-actions">
        {u.id && puoScrivere && (
          <button className="danger" onClick={elimina} disabled={occupato} style={{ marginRight: 'auto' }} title="Si elimina solo un'unità mai usata: altrimenti disattivala">
            Elimina
          </button>
        )}
        <button onClick={onClose}>{puoScrivere ? 'Annulla' : 'Chiudi'}</button>
        {puoScrivere && <button className="primary" onClick={salva} disabled={occupato}>Salva</button>}
      </div>
    </Modal>
  )
}

/** Conversioni generali: si modificano nella tabella e si salvano tutte insieme. */
function Conversioni({ unita, puoScrivere }: { unita: Unita[]; puoScrivere: boolean }) {
  const caricate = useApi(() => api.get<ConversioneUnita[]>('/unita-misura/conversioni'))
  const [righe, setRighe] = useState<(Omit<ConversioneUnita, 'fattore'> & { fattore: number | null })[]>([])
  const [modificate, setModificate] = useState(false)
  const [messaggio, setMessaggio] = useState<string | null>(null)
  const { occupato, errore, esegui } = useInvio()

  // Elenco arrivato dal server: diventa la tabella da modificare
  const [origine, setOrigine] = useState(caricate.data)
  if (caricate.data !== origine) {
    setOrigine(caricate.data)
    if (caricate.data) {
      setRighe(caricate.data)
      setModificate(false)
    }
  }

  const cambia = (nuove: typeof righe) => {
    setRighe(nuove)
    setModificate(true)
    setMessaggio(null)
  }
  const setRiga = (i: number, patch: Partial<(typeof righe)[number]>) => cambia(righe.map((r, j) => (j === i ? { ...r, ...patch } : r)))
  const dimensione = (codice: string) => unita.find((u) => u.codice === codice)?.dimensione

  const salva = async () => {
    setMessaggio(null)
    const ok = await esegui(async () => {
      const salvate = await api.put<ConversioneUnita[]>('/unita-misura/conversioni', righe.filter((r) => r.da || r.a || r.fattore))
      setRighe(salvate)
      setModificate(false)
    })
    if (ok) setMessaggio('Conversioni salvate')
  }

  const opzioni = (attuale: string, altra: string) => {
    const dim = dimensione(altra)
    return unita.filter((u) => u.codice === attuale || (u.attivo && u.codice !== altra && (!dim || u.dimensione === dim)))
  }

  return (
    <div className="card">
      <div className="card-header">
        <h2>Conversioni generali</h2>
        {puoScrivere && <button onClick={() => cambia([...righe, { da: '', a: '', fattore: null }])}>+ Aggiungi conversione</button>}
      </div>
      {caricate.error && <Alert>{caricate.error}</Alert>}
      {errore && <Alert>{errore}</Alert>}
      {messaggio && <Alert type="success" onClose={() => setMessaggio(null)}>{messaggio}</Alert>}
      {caricate.loading && !caricate.data ? <Loading /> : righe.length === 0 ? <Empty>Nessuna conversione generale</Empty> : (
        <fieldset className="senza-bordo" disabled={!puoScrivere}>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th className="num" style={{ width: 40 }}></th>
                  <th>Da</th>
                  <th className="num">Vale</th>
                  <th>Unità</th>
                  {puoScrivere && <th></th>}
                </tr>
              </thead>
              <tbody>
                {righe.map((r, i) => (
                  <tr key={i}>
                    <td className="num muted">1</td>
                    <td>
                      <select value={r.da} aria-label="Da" onChange={(e) => setRiga(i, { da: e.target.value })}>
                        <option value="">Seleziona…</option>
                        {opzioni(r.da, r.a).map((u) => <option key={u.codice} value={u.codice}>{u.codice} — {u.descrizione}</option>)}
                      </select>
                    </td>
                    <td>
                      <CampoNumero facoltativo min="0" step="0.000001" value={r.fattore} aria-label="Fattore" placeholder="es. 1000" onChange={(v) => setRiga(i, { fattore: v })} />
                    </td>
                    <td>
                      <select value={r.a} aria-label="A" onChange={(e) => setRiga(i, { a: e.target.value })}>
                        <option value="">Seleziona…</option>
                        {opzioni(r.a, r.da).map((u) => <option key={u.codice} value={u.codice}>{u.codice} — {u.descrizione}</option>)}
                      </select>
                    </td>
                    {puoScrivere && (
                      <td>
                        <button className="danger small" onClick={() => cambia(righe.filter((_, j) => j !== i))} aria-label="Elimina conversione" title="Elimina"><Icona nome="elimina" /></button>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </fieldset>
      )}
      <p className="muted" style={{ fontSize: '0.8rem' }}>
        Ogni riga si legge «1 {righe[0]?.da || 'KG'} vale {righe[0]?.fattore != null ? num(righe[0].fattore) : '1.000'} {righe[0]?.a || 'G'}» e vale anche al contrario: basta indicarla una volta.
        Le conversioni proprie di un articolo (per esempio 1 CF = 12 PZ) si indicano nell'articolo.
      </p>
      {puoScrivere && (
        <div className="form-actions">
          <button className="primary" onClick={salva} disabled={occupato || !modificate}>Salva conversioni</button>
        </div>
      )}
    </div>
  )
}
