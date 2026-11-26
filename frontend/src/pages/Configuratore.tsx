import type { OpzioniConfigurazione } from '../api/types'
import { CampoNumero, Empty, Field } from '../components/ui'
import { num } from '../utils/format'
import { chiaveGruppo, haDomande, intervallo, parametriUnici, valoreAccessorio, valoreGruppo, valoreParametro, type Scelte } from '../utils/configurazione'

/** Questionario del configuratore (le regole delle scelte sono in utils/configurazione). */
export function Questionario({ opzioni, scelte, onChange, codiceRadice }: {
  opzioni: OpzioniConfigurazione
  scelte: Scelte
  onChange: (s: Scelte) => void
  /** Codice del prodotto della distinta: per le domande dei livelli inferiori si indica il semilavorato */
  codiceRadice?: string
}) {
  if (!haDomande(opzioni)) return <Empty>La distinta non ha varianti, accessori o parametri da scegliere</Empty>
  const dove = (codice: string) => (codice !== codiceRadice ? ` (in ${codice})` : '')
  const codici = new Map<number, string>()
  opzioni.gruppi.forEach((g) => g.alternative.forEach((a) => codici.set(a.componenteId, a.codice)))
  opzioni.facoltative.forEach((f) => codici.set(f.opzione.componenteId, f.opzione.codice))
  return (
    <div className="questionario">
      {opzioni.gruppi.length > 0 && (
        <div className="grid grid-3">
          {opzioni.gruppi.map((g) => {
            const valore = valoreGruppo(g, scelte)
            return (
              <Field key={chiaveGruppo(g)} label={`${g.nome}${dove(g.articoloCodice)}`}>
                <select value={valore ?? ''} aria-label={`Variante ${g.nome}`}
                  onChange={(e) => onChange({ ...scelte, gruppi: { ...scelte.gruppi, [chiaveGruppo(g)]: e.target.value ? Number(e.target.value) : null } })}>
                  {valore == null && <option value="">Seleziona…</option>}
                  {g.alternative.map((a) => (
                    <option key={a.rigaId} value={a.rigaId}>{a.codice} — {a.descrizione}{a.predefinita ? ' (predefinita)' : ''}</option>
                  ))}
                </select>
              </Field>
            )
          })}
        </div>
      )}
      {parametriUnici(opzioni).length > 0 && (
        <div className="grid grid-3" style={{ marginTop: 12 }}>
          {parametriUnici(opzioni).map((d) => {
            const p = d.parametro
            return (
              <Field key={p.codice} label={`${p.descrizione || p.codice} (${p.codice})${dove(d.articoloCodice)}`}>
                <CampoNumero facoltativo step="0.0001" min={p.minimo ?? undefined} max={p.massimo ?? undefined}
                  placeholder={p.predefinito != null ? num(p.predefinito) : ''} aria-label={`Parametro ${p.codice}`}
                  value={valoreParametro(p, scelte)} onChange={(v) => onChange({ ...scelte, parametri: { ...scelte.parametri, [p.codice]: v } })} />
                <span className="muted" style={{ fontSize: '0.75rem' }}>{intervallo(p)}</span>
              </Field>
            )
          })}
        </div>
      )}
      {opzioni.facoltative.length > 0 && (
        <div style={{ marginTop: 12 }}>
          <div className="muted" style={{ fontSize: '0.8rem', fontWeight: 600, marginBottom: 4 }}>Accessori facoltativi</div>
          {opzioni.facoltative.map((f) => (
            <label key={f.opzione.rigaId} className="check">
              <input type="checkbox" checked={valoreAccessorio(f, scelte)}
                onChange={(e) => onChange({ ...scelte, accessori: { ...scelte.accessori, [f.opzione.rigaId]: e.target.checked } })} />
              {f.opzione.codice} — {f.opzione.descrizione} <span className="muted">({num(f.opzione.quantita)} {f.opzione.unitaMisura}{dove(f.articoloCodice)})</span>
            </label>
          ))}
        </div>
      )}
      {opzioni.vincoli.length > 0 && (
        <ul className="muted" style={{ fontSize: '0.8rem', margin: '12px 0 0', paddingLeft: 18 }}>
          {opzioni.vincoli.map((v, i) => {
            const se = v.seCodice ?? codici.get(v.seComponenteId ?? -1) ?? '?'
            const allora = v.alloraCodice ?? codici.get(v.alloraComponenteId ?? -1) ?? '?'
            return (
              <li key={v.id ?? i}>
                {v.tipo === 'ESCLUDE' ? `${se} non si può avere insieme a ${allora}` : `${se} richiede ${allora} (lo aggiunge da solo)`}
                {v.note ? ` — ${v.note}` : ''}
              </li>
            )
          })}
        </ul>
      )}
    </div>
  )
}
