import { useState } from 'react'
import { api } from '../api/client'
import type { Soggetto, TipoSoggetto } from '../api/types'
import { Alert, Badge, Empty, Field, Loading, Modal, PageHeader } from '../components/ui'
import { usePuoScrivere } from '../context/TenantContext'
import { etichetta } from '../utils/format'
import { useApi, useDebounce, useInvio } from '../utils/useApi'

const nuovo = (): Soggetto => ({
  tipo: 'CLIENTE',
  denominazione: '',
  attivo: true,
})

export default function Soggetti() {
  const puoScrivere = usePuoScrivere('CLIENTI_FORNITORI')
  const [q, setQ] = useState('')
  const [ruolo, setRuolo] = useState('')
  const qFiltro = useDebounce(q)
  const { data, error, loading, reload } = useApi(() => api.get<Soggetto[]>('/soggetti', { q: qFiltro, ruolo }), [qFiltro, ruolo])
  const [modifica, setModifica] = useState<Soggetto | null>(null)

  return (
    <>
      <PageHeader title="Clienti e fornitori" subtitle="Anagrafiche con i dati richiesti dalla fattura elettronica">
        {puoScrivere && (
        <button className="primary" onClick={() => setModifica(nuovo())}>
          + Nuovo soggetto
        </button>
        )}
      </PageHeader>
      <div className="card">
        <div className="filters">
          <Field label="Cerca">
            <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Nome, P.IVA, codice fiscale" />
          </Field>
          <Field label="Ruolo">
            <select value={ruolo} onChange={(e) => setRuolo(e.target.value)}>
              <option value="">Tutti</option>
              <option value="CLIENTE">Clienti</option>
              <option value="FORNITORE">Fornitori</option>
            </select>
          </Field>
        </div>
        {error && <Alert>{error}</Alert>}
        {loading && !data ? (
          <Loading />
        ) : data && data.length > 0 ? (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Nome / ragione sociale</th>
                  <th>Tipo</th>
                  <th>P.IVA</th>
                  <th>Codice fiscale</th>
                  <th>Comune</th>
                  <th>Cod. destinatario / PEC</th>
                </tr>
              </thead>
              <tbody>
                {data.map((s) => (
                  <tr key={s.id} className="clickable" onClick={() => setModifica(s)}>
                    <td><strong>{s.nomeVisualizzato}</strong> {s.attivo === false && <Badge>disattivo</Badge>}</td>
                    <td><Badge color={s.tipo === 'FORNITORE' ? 'orange' : 'blue'}>{etichetta(s.tipo)}</Badge></td>
                    <td>{s.partitaIva}</td>
                    <td>{s.codiceFiscale}</td>
                    <td>{s.comune} {s.provincia && `(${s.provincia})`}</td>
                    <td>{s.codiceDestinatario !== '0000000' ? s.codiceDestinatario : s.pec || <span className="muted">0000000</span>}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <Empty>Nessun soggetto trovato</Empty>
        )}
      </div>
      {modifica && (
        <SoggettoForm
          soggetto={modifica}
          onClose={() => setModifica(null)}
          onSaved={() => {
            setModifica(null)
            reload()
          }}
        />
      )}
    </>
  )
}

function SoggettoForm({ soggetto, onClose, onSaved }: { soggetto: Soggetto; onClose: () => void; onSaved: () => void }) {
  const puoScrivere = usePuoScrivere('CLIENTI_FORNITORI')
  const [s, setS] = useState<Soggetto>(soggetto)
  const [personaFisica, setPersonaFisica] = useState(!soggetto.denominazione && !!soggetto.cognome)
  const { occupato, errore, esegui } = useInvio()
  const set = <K extends keyof Soggetto>(k: K, v: Soggetto[K]) => setS((prev) => ({ ...prev, [k]: v }))
  const input = (k: keyof Soggetto, label: string, props: React.InputHTMLAttributes<HTMLInputElement> = {}) => (
    <Field label={label}>
      <input value={(s[k] as string) ?? ''} onChange={(e) => set(k, e.target.value as never)} {...props} />
    </Field>
  )

  const salva = async () => {
    const body = personaFisica ? { ...s, denominazione: null } : { ...s, nome: null, cognome: null }
    const ok = await esegui(() => (s.id ? api.put(`/soggetti/${s.id}`, body) : api.post('/soggetti', body)))
    if (ok) onSaved()
  }

  const elimina = async () => {
    if (!s.id || !confirm(`Eliminare ${s.nomeVisualizzato}?`)) return
    if (await esegui(() => api.del(`/soggetti/${s.id}`))) onSaved()
  }

  return (
    <Modal title={s.id ? soggetto.nomeVisualizzato ?? 'Soggetto' : 'Nuovo cliente / fornitore'} onClose={onClose} wide>
      {errore && <Alert>{errore}</Alert>}
      <fieldset className="senza-bordo" disabled={!puoScrivere}>
      <div className="grid grid-3">
        <Field label="Tipo *">
          <select value={s.tipo} onChange={(e) => set('tipo', e.target.value as TipoSoggetto)}>
            <option value="CLIENTE">Cliente</option>
            <option value="FORNITORE">Fornitore</option>
            <option value="CLIENTE_FORNITORE">Cliente e fornitore</option>
          </select>
        </Field>
        <label className="check" style={{ alignSelf: 'end' }}>
          <input type="checkbox" checked={personaFisica} onChange={(e) => setPersonaFisica(e.target.checked)} />
          Persona fisica / privato
        </label>
        <label className="check" style={{ alignSelf: 'end' }}>
          <input type="checkbox" checked={s.attivo !== false} onChange={(e) => set('attivo', e.target.checked)} />
          Attivo
        </label>
      </div>
      <div className="grid grid-3" style={{ marginTop: 12 }}>
        {personaFisica ? (
          <>
            {input('nome', 'Nome *', { placeholder: 'es. Mario' })}
            {input('cognome', 'Cognome *', { placeholder: 'es. Rossi' })}
          </>
        ) : (
          <div style={{ gridColumn: 'span 2' }}>{input('denominazione', 'Ragione sociale *', { placeholder: 'es. Rossi S.r.l.' })}</div>
        )}
        {input('nazione', 'Nazione (ISO)', { maxLength: 2, placeholder: 'IT', title: 'Vuoto = IT' })}
      </div>
      <div className="grid grid-3" style={{ marginTop: 12 }}>
        {input('partitaIva', 'Partita IVA', { placeholder: '11 cifre', maxLength: 28 })}
        {input('codiceFiscale', 'Codice fiscale', { placeholder: '16 caratteri o 11 cifre', maxLength: 16 })}
        {input('iban', 'IBAN', { placeholder: 'IT00 X000 0000 0000 0000 0000 000' })}
      </div>
      <h3 style={{ margin: '18px 0 8px' }}>Sede</h3>
      <div className="grid grid-4">
        <div style={{ gridColumn: 'span 2' }}>{input('indirizzo', 'Indirizzo', { placeholder: 'es. Via Roma' })}</div>
        {input('numeroCivico', 'Civico', { placeholder: 'es. 12/A' })}
        {input('cap', 'CAP', { maxLength: 5, placeholder: '5 cifre' })}
        <div style={{ gridColumn: 'span 2' }}>{input('comune', 'Comune', { placeholder: 'es. Milano' })}</div>
        {input('provincia', 'Provincia', { maxLength: 2, placeholder: 'es. MI' })}
      </div>
      <h3 style={{ margin: '18px 0 8px' }}>Fatturazione elettronica e contatti</h3>
      <div className="grid grid-3">
        {input('codiceDestinatario', 'Codice destinatario SDI', { maxLength: 7, placeholder: '0000000', title: 'Vuoto = 0000000 (privati o clienti senza codice)' })}
        {input('pec', 'PEC', { placeholder: 'nome@pec.it' })}
        {input('email', 'Email', { placeholder: 'nome@azienda.it' })}
        {input('telefono', 'Telefono', { placeholder: 'es. 02 1234567' })}
      </div>
      <p className="muted" style={{ fontSize: '0.8rem' }}>
        Usa il codice destinatario a 7 caratteri comunicato dal cliente; per privati o clienti senza codice lascia il campo vuoto (vale 0000000) e, se disponibile, indica la PEC.
      </p>
      <Field label="Note">
        <textarea value={s.note ?? ''} onChange={(e) => set('note', e.target.value)} />
      </Field>
      </fieldset>
      <div className="form-actions">
        {s.id && puoScrivere && (
          <button className="danger" onClick={elimina} disabled={occupato} style={{ marginRight: 'auto' }}>
            Elimina
          </button>
        )}
        <button onClick={onClose}>{puoScrivere ? 'Annulla' : 'Chiudi'}</button>
        {puoScrivere && (<button className="primary" onClick={salva} disabled={occupato}>Salva</button>)}
      </div>
    </Modal>
  )
}
