import type { OpzioniConfigurazione, ParametroDistinta, RichiestaConfigurazione } from '../api/types'
import { num } from './format'

/**
 * Questionario del configuratore di una distinta per opzioni: un'alternativa per ogni gruppo di varianti,
 * sì/no per ogni accessorio facoltativo, il valore di ogni parametro. Quello che l'utente non tocca vale
 * come la scelta predefinita della distinta.
 */
export interface Scelte {
  /** Alternativa scelta per gruppo (chiave distintaId:nome); assente = predefinita */
  gruppi: Record<string, number | null>
  /** Accessorio accettato (true) o rifiutato (false) per riga; assente = predefinito */
  accessori: Record<number, boolean>
  /** Valore per codice di parametro; assente = predefinito */
  parametri: Record<string, number | null>
}

export const SCELTE_VUOTE: Scelte = { gruppi: {}, accessori: {}, parametri: {} }

export const chiaveGruppo = (g: OpzioniConfigurazione['gruppi'][number]) => `${g.distintaId}:${g.nome}`

export const valoreGruppo = (g: OpzioniConfigurazione['gruppi'][number], s: Scelte) =>
  chiaveGruppo(g) in s.gruppi ? s.gruppi[chiaveGruppo(g)] : (g.alternative.find((a) => a.predefinita)?.rigaId ?? null)

export const valoreAccessorio = (f: OpzioniConfigurazione['facoltative'][number], s: Scelte) => s.accessori[f.opzione.rigaId] ?? f.opzione.predefinita

export const valoreParametro = (p: ParametroDistinta, s: Scelte) => (p.codice in s.parametri ? s.parametri[p.codice] : (p.predefinito ?? null))

/** I parametri valgono per codice su tutti i livelli: lo stesso codice si chiede una volta sola. */
export const parametriUnici = (op: OpzioniConfigurazione) => {
  const visti = new Set<string>()
  return op.parametri.filter((d) => !visti.has(d.parametro.codice) && visti.add(d.parametro.codice))
}

/** Richiesta per il backend (configuratore e ordine di produzione), con tutte le scelte esplicite. */
export function richiesta(op: OpzioniConfigurazione, s: Scelte): RichiestaConfigurazione {
  const scelte: number[] = []
  const escluse: number[] = []
  op.gruppi.forEach((g) => {
    const v = valoreGruppo(g, s)
    if (v != null) scelte.push(v)
  })
  op.facoltative.forEach((f) => (valoreAccessorio(f, s) ? scelte : escluse).push(f.opzione.rigaId))
  const parametri: Record<string, number> = {}
  parametriUnici(op).forEach((d) => {
    const v = valoreParametro(d.parametro, s)
    if (v != null) parametri[d.parametro.codice] = v
  })
  return { scelte, escluse, parametri }
}

/** Forma compatta per GET /configura: scelte=12,15 escluse=3 parametri=L:1.2,H:0.8 */
export const parametriQuery = (r: RichiestaConfigurazione) => ({
  scelte: r.scelte.join(','),
  escluse: r.escluse.join(','),
  parametri: Object.entries(r.parametri).map(([k, v]) => `${k}:${v}`).join(','),
})

export const haDomande = (op: OpzioniConfigurazione) => op.gruppi.length + op.facoltative.length + op.parametri.length > 0

export function intervallo(p: ParametroDistinta) {
  const um = p.unitaMisura ? ` ${p.unitaMisura}` : ''
  if (p.minimo != null && p.massimo != null) return `da ${num(p.minimo)} a ${num(p.massimo)}${um}`
  if (p.minimo != null) return `almeno ${num(p.minimo)}${um}`
  if (p.massimo != null) return `al massimo ${num(p.massimo)}${um}`
  return p.unitaMisura ?? ''
}
