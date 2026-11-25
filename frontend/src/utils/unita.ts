import type { ConversioneArticolo, ConversioneUnita, DimensioneUnita } from '../api/types'

export const DIMENSIONI: { valore: DimensioneUnita; etichetta: string }[] = [
  { valore: 'PEZZI', etichetta: 'Pezzi' },
  { valore: 'MASSA', etichetta: 'Massa (peso)' },
  { valore: 'LUNGHEZZA', etichetta: 'Lunghezza' },
  { valore: 'AREA', etichetta: 'Superficie' },
  { valore: 'VOLUME', etichetta: 'Volume' },
  { valore: 'TEMPO', etichetta: 'Tempo' },
  { valore: 'ALTRO', etichetta: 'Altro' },
]

export const etichettaDimensione = (d: DimensioneUnita) => DIMENSIONI.find((x) => x.valore === d)?.etichetta ?? d

/**
 * Unità in cui si può scrivere la quantità di un articolo con unità base `base`, con il fattore
 * (quante unità base vale 1 unità indicata). Stesso ordine di ricerca del backend: conversione
 * dell'articolo, poi conversione generale diretta, poi quella inversa.
 */
export function unitaAmmesse(base: string, generali: ConversioneUnita[], proprie: ConversioneArticolo[] = []): { unita: string; fattore: number }[] {
  const out = new Map<string, number>()
  for (const c of proprie) out.set(c.unita, c.fattore)
  for (const c of generali) {
    if (c.a === base && !out.has(c.da)) out.set(c.da, c.fattore)
    if (c.da === base && !out.has(c.a)) out.set(c.a, 1 / c.fattore)
  }
  out.delete(base)
  return [...out].map(([unita, fattore]) => ({ unita, fattore })).sort((x, y) => x.unita.localeCompare(y.unita))
}
