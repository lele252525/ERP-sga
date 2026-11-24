import { useState } from 'react'
import { api } from '../api/client'
import type { Articolo, Impiego, TipoArticolo } from '../api/types'
import { Alert, Badge, Empty, Field, Loading, Modal, PageHeader, CampoNumero } from '../components/ui'
import { usePuoScrivere, useTenant } from '../context/TenantContext'
import { etichetta, euro, num, perc } from '../utils/format'
import { messaggioErrore, useApi, useDebounce, useInvio } from '../utils/useApi'
import { ALIQUOTA_PREDEFINITA, NATURE_IVA, TIPI_ARTICOLO } from '../utils/costanti'


const coloreTipo: Record<TipoArticolo, string> = {
  // Sfumature del tramonto: dalla materia prima (arancio) al prodotto finito (viola)
  MATERIA_PRIMA: 'orange',
  SEMILAVORATO: 'magenta',
  PRODOTTO_FINITO: 'viola',
  MERCE: 'pink',
  SERVIZIO: 'yellow',
}

export function TipoArticoloBadge({ tipo }: { tipo: TipoArticolo }) {
  return <Badge color={coloreTipo[tipo]}>{etichetta(tipo)}</Badge>
}

const nuovo = (): Articolo => ({
  codice: '',
  descrizione: '',
  tipo: 'MATERIA_PRIMA',
  unitaMisura: '',
  prezzoAcquisto: 0,
  prezzoVendita: 0,
  aliquotaIva: null,
  naturaIva: null,
  scortaMinima: 0,
  gestitoAMagazzino: true,
  attivo: true,
  note: '',
})

export default function Articoli() {
  const puoScrivere = usePuoScrivere('ARTICOLI')
  // Il 'dove usato' legge le distinte base: solo se il ruolo può consultarle
  const vedeDistinte = useTenant().permesso('DISTINTA_BASE') !== 'NESSUNO'
  const [q, setQ] = useState('')
  const [tipo, setTipo] = useState('')
  const qFiltro = useDebounce(q)
  const { data, error, loading, reload } = useApi(() => api.get<Articolo[]>('/articoli', { q: qFiltro, tipo }), [qFiltro, tipo])
  const [modifica, setModifica] = useState<Articolo | null>(null)
  const [doveUsato, setDoveUsato] = useState<{ articolo: Articolo; impieghi: Impiego[] } | null>(null)
  const [erroreDoveUsato, setErroreDoveUsato] = useState<string | null>(null)

  const apriDoveUsato = async (a: Articolo) => {
    setErroreDoveUsato(null)
    try {
      const impieghi = await api.get<Impiego[]>(`/distinte-base/dove-usato/${a.id}`)
      setDoveUsato({ articolo: a, impieghi })
    } catch (e) {
      setErroreDoveUsato(messaggioErrore(e))
    }
  }

  return (
    <>
      <PageHeader title="Articoli" subtitle="Materie prime, semilavorati, prodotti finiti, merci e servizi">
        {puoScrivere && (
        <button className="primary" onClick={() => setModifica(nuovo())}>
          + Nuovo articolo
        </button>
        )}
      </PageHeader>

      <div className="card">
        <div className="filters">
          <Field label="Cerca">
            <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Codice o descrizione" />
          </Field>
          <Field label="Tipo">
            <select value={tipo} onChange={(e) => setTipo(e.target.value)}>
              <option value="">Tutti</option>
              {TIPI_ARTICOLO.map((t) => (
                <option key={t} value={t}>{etichetta(t)}</option>
              ))}
            </select>
          </Field>
        </div>
        {error && <Alert>{error}</Alert>}
        {erroreDoveUsato && <Alert onClose={() => setErroreDoveUsato(null)}>{erroreDoveUsato}</Alert>}
        {loading && !data ? (
          <Loading />
        ) : data && data.length > 0 ? (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Codice</th>
                  <th>Descrizione</th>
                  <th>Tipo</th>
                  <th>UM</th>
                  <th className="num">Costo</th>
                  <th className="num">Prezzo vendita</th>
                  <th className="num">IVA</th>
                  <th className="num">Scorta min.</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                {data.map((a) => (
                  <tr key={a.id} className="clickable" onClick={() => setModifica(a)}>
                    <td><strong>{a.codice}</strong></td>
                    <td>
                      {a.descrizione} {!a.attivo && <Badge>disattivo</Badge>}
                    </td>
                    <td><TipoArticoloBadge tipo={a.tipo} /></td>
                    <td>{a.unitaMisura}</td>
                    <td className="num">{euro(a.prezzoAcquisto)}</td>
                    <td className="num">{euro(a.prezzoVendita)}</td>
                    <td className="num">{(a.aliquotaIva ?? ALIQUOTA_PREDEFINITA) > 0 ? perc(a.aliquotaIva ?? ALIQUOTA_PREDEFINITA) : a.naturaIva ?? perc(0)}</td>
                    <td className="num">{a.gestitoAMagazzino ? num(a.scortaMinima) : '—'}</td>
                    <td className="center">
                      {vedeDistinte && (
                        <button className="link small" onClick={(e) => { e.stopPropagation(); void apriDoveUsato(a) }}>
                          dove usato
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <Empty>Nessun articolo trovato</Empty>
        )}
      </div>

      {modifica && (
        <ArticoloForm
          articolo={modifica}
          onClose={() => setModifica(null)}
          onSaved={() => {
            setModifica(null)
            reload()
          }}
        />
      )}

      {doveUsato && (
        <Modal title={`Dove è usato ${doveUsato.articolo.codice}`} onClose={() => setDoveUsato(null)}>
          {doveUsato.impieghi.length === 0 ? (
            <Empty>L'articolo non è componente di nessuna distinta base</Empty>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Articolo padre</th>
                  <th>Versione</th>
                  <th className="num">Quantità</th>
                </tr>
              </thead>
              <tbody>
                {doveUsato.impieghi.map((i) => (
                  <tr key={i.distintaId}>
                    <td>{i.articoloCodice} — {i.articoloDescrizione}</td>
                    <td>v{i.versione} {i.attiva && <Badge color="green">attiva</Badge>}</td>
                    <td className="num">{num(i.quantita)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </Modal>
      )}
    </>
  )
}

function ArticoloForm({ articolo, onClose, onSaved }: { articolo: Articolo; onClose: () => void; onSaved: () => void }) {
  const puoScrivere = usePuoScrivere('ARTICOLI')
  const [a, setA] = useState<Articolo>(articolo)
  const { occupato, errore, esegui } = useInvio()
  const set = <K extends keyof Articolo>(k: K, v: Articolo[K]) => setA((prev) => ({ ...prev, [k]: v }))

  const salva = async () => {
    // Ripulisce anche gli articoli salvati in passato con natura e aliquota > 0
    const body = (a.aliquotaIva ?? ALIQUOTA_PREDEFINITA) > 0 ? { ...a, naturaIva: null } : a
    const ok = await esegui(() => (a.id ? api.put(`/articoli/${a.id}`, body) : api.post('/articoli', body)))
    if (ok) onSaved()
  }

  const elimina = async () => {
    if (!a.id || !confirm(`Eliminare l'articolo ${a.codice}?`)) return
    if (await esegui(() => api.del(`/articoli/${a.id}`))) onSaved()
  }

  return (
    <Modal title={a.id ? `Articolo ${articolo.codice}` : 'Nuovo articolo'} onClose={onClose}>
      {errore && <Alert>{errore}</Alert>}
      <fieldset className="senza-bordo" disabled={!puoScrivere}>
      <div className="grid grid-3">
        <Field label="Codice *">
          <input value={a.codice} onChange={(e) => set('codice', e.target.value)} placeholder="es. MP-LEGNO" autoFocus />
        </Field>
        <Field label="Tipo *">
          <select
            value={a.tipo}
            onChange={(e) => {
              const tipo = e.target.value as TipoArticolo
              setA((p) => ({ ...p, tipo, gestitoAMagazzino: tipo === 'SERVIZIO' ? false : p.gestitoAMagazzino }))
            }}
          >
            {TIPI_ARTICOLO.map((t) => (
              <option key={t} value={t}>{etichetta(t)}</option>
            ))}
          </select>
        </Field>
        <Field label="Unità di misura">
          <input value={a.unitaMisura} onChange={(e) => set('unitaMisura', e.target.value.toUpperCase())} placeholder="PZ" maxLength={10} title="Vuoto = PZ" />
        </Field>
      </div>
      <div className="grid" style={{ marginTop: 12 }}>
        <Field label="Descrizione *">
          <input value={a.descrizione} onChange={(e) => set('descrizione', e.target.value)} placeholder="Descrizione riportata in distinta e in fattura" />
        </Field>
      </div>
      <div className="grid grid-4" style={{ marginTop: 12 }}>
        <Field label="Costo / prezzo d'acquisto">
          <CampoNumero step="0.0001" min="0" value={a.prezzoAcquisto} onChange={(v) => set('prezzoAcquisto', v)} />
        </Field>
        <Field label="Prezzo di vendita">
          <CampoNumero step="0.0001" min="0" value={a.prezzoVendita} onChange={(v) => set('prezzoVendita', v)} />
        </Field>
        <Field label="Aliquota IVA %">
          <CampoNumero facoltativo placeholder={String(ALIQUOTA_PREDEFINITA)} title={`Vuoto = ${ALIQUOTA_PREDEFINITA}%`} step="0.01" min="0" max="100" value={a.aliquotaIva} onChange={(aliquotaIva) =>
              // La natura IVA ha senso solo con aliquota 0: con aliquota positiva va azzerata
              setA((p) => ({ ...p, aliquotaIva, naturaIva: (aliquotaIva ?? ALIQUOTA_PREDEFINITA) > 0 ? null : p.naturaIva }))
            } />
        </Field>
        <Field label="Natura IVA (se 0%)">
          <select value={a.naturaIva ?? ''} onChange={(e) => set('naturaIva', e.target.value || null)} disabled={(a.aliquotaIva ?? ALIQUOTA_PREDEFINITA) > 0}>
            <option value="">—</option>
            {NATURE_IVA.map((n) => (
              <option key={n} value={n}>{n}</option>
            ))}
          </select>
        </Field>
      </div>
      <div className="grid grid-3" style={{ marginTop: 12, alignItems: 'end' }}>
        <label className="check">
          <input type="checkbox" checked={a.gestitoAMagazzino} disabled={a.tipo === 'SERVIZIO'} onChange={(e) => set('gestitoAMagazzino', e.target.checked)} />
          Gestito a magazzino
        </label>
        <Field label="Scorta minima">
          <CampoNumero step="0.0001" min="0" value={a.scortaMinima} disabled={!a.gestitoAMagazzino} onChange={(v) => set('scortaMinima', v)} />
        </Field>
        <label className="check">
          <input type="checkbox" checked={a.attivo} onChange={(e) => set('attivo', e.target.checked)} />
          Attivo
        </label>
      </div>
      <div className="grid" style={{ marginTop: 12 }}>
        <Field label="Note">
          <textarea value={a.note ?? ''} onChange={(e) => set('note', e.target.value)} />
        </Field>
      </div>
      </fieldset>
      <div className="form-actions">
        {a.id && puoScrivere && (
          <button className="danger" onClick={elimina} disabled={occupato} style={{ marginRight: 'auto' }}>
            Elimina
          </button>
        )}
        <button onClick={onClose}>{puoScrivere ? 'Annulla' : 'Chiudi'}</button>
        {puoScrivere && (<button className="primary" onClick={salva} disabled={occupato}>
          Salva
        </button>)}
      </div>
    </Modal>
  )
}
