import type { Id, VoceCategoria } from '../api/types'
import { rientro, SENZA_CATEGORIA } from '../utils/categorie'
import { Field } from './ui'

/**
 * Filtro per categoria degli elenchi: Tutte, Senza categoria (articoli da classificare) o una categoria di qualsiasi livello,
 * che comprende tutte le sue sottocategorie (scegliendo una macro categoria si vede tutto il ramo).
 */
export function FiltroCategoria({ value, onChange, elenco }: { value: string; onChange: (v: string) => void; elenco: VoceCategoria[] }) {
  return (
    <Field label="Categoria">
      <select value={value} onChange={(e) => onChange(e.target.value)} title="Una categoria comprende anche tutte le sue sottocategorie">
        <option value="">Tutte</option>
        <option value={SENZA_CATEGORIA}>Senza categoria</option>
        {elenco.map((c) => (
          <option key={c.id} value={c.id}>{rientro(c.livello)}{c.descrizione}{c.attiva ? '' : ' (disattivata)'}</option>
        ))}
      </select>
    </Field>
  )
}

/**
 * Scelta della categoria di un articolo: solo le categorie usabili (attive con tutte quelle sopra).
 * Se l'articolo ha già una categoria disattivata la tiene: compare in fondo, segnata.
 */
export function SceltaCategoria({ value, onChange, elenco, percorsoAttuale, disabled }: {
  value: Id | null | undefined
  onChange: (id: Id | null) => void
  elenco: VoceCategoria[]
  percorsoAttuale?: string | null
  disabled?: boolean
}) {
  const usabili = elenco.filter((c) => c.usabile)
  const fuoriElenco = value != null && !usabili.some((c) => c.id === value)
  const scelta = usabili.find((c) => c.id === value)
  return (
    <Field label="Categoria" campo="categoriaId">
      <select value={value ?? ''} disabled={disabled} onChange={(e) => onChange(e.target.value ? Number(e.target.value) : null)}
        title={scelta ? scelta.percorso : 'Macro categoria, categoria o sottocategoria: si gestiscono in Anagrafiche → Categorie articoli'}>
        <option value="">— nessuna —</option>
        {usabili.map((c) => (
          <option key={c.id} value={c.id}>{rientro(c.livello)}{c.descrizione}</option>
        ))}
        {fuoriElenco && <option value={value}>{percorsoAttuale ?? `Categoria ${value}`}{elenco.length > 0 ? ' (disattivata)' : ''}</option>}
      </select>
    </Field>
  )
}
