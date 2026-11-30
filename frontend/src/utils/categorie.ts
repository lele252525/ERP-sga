import type { CategoriaArticolo, Id, VoceCategoria } from '../api/types'

/** Valore dei filtri per categoria: '' = tutte, 'senza' = articoli senza categoria, altrimenti l'id (con tutto il ramo). */
export const SENZA_CATEGORIA = 'senza'

/** Parametri di query dei filtri per categoria (articoli e distinte base). */
export const parametriCategoria = (filtro: string) => ({
  categoriaId: filtro && filtro !== SENZA_CATEGORIA ? Number(filtro) : null,
  senzaCategoria: filtro === SENZA_CATEGORIA ? true : null,
})

/** Rientro delle voci nelle tendine, per mostrare l'albero (spazi non separabili). */
export const rientro = (livello: number) => '   '.repeat(Math.max(0, livello - 1))

/** La categoria e tutte le sue sottocategorie, dall'elenco piatto. */
export function ramo(elenco: VoceCategoria[], id: Id): Set<Id> {
  const ids = new Set<Id>([id])
  // L'elenco è in ordine di albero: i figli vengono sempre dopo il padre
  for (const v of elenco) if (v.padreId != null && ids.has(v.padreId)) ids.add(v.id)
  return ids
}

/** Filtro per categoria lato client (righe che portano solo categoriaId). */
export function nelFiltro(filtro: string, categoriaId: Id | null | undefined, elenco: VoceCategoria[]) {
  if (!filtro) return true
  if (filtro === SENZA_CATEGORIA) return categoriaId == null
  return categoriaId != null && ramo(elenco, Number(filtro)).has(categoriaId)
}

/** Albero in righe, in ordine di visualizzazione, saltando i figli dei nodi chiusi. */
export function righeAlbero(nodi: CategoriaArticolo[], chiusi: Set<Id>, out: CategoriaArticolo[] = []) {
  for (const n of nodi) {
    out.push(n)
    if (!chiusi.has(n.id)) righeAlbero(n.figli, chiusi, out)
  }
  return out
}

/** Ids della categoria e delle sue sottocategorie (dall'albero), per non spostarla sotto se stessa. */
export function idsRamo(nodo: CategoriaArticolo, out = new Set<Id>()) {
  out.add(nodo.id)
  nodo.figli.forEach((f) => idsRamo(f, out))
  return out
}

/** Profondità del ramo sotto una categoria (0 = nessuna sottocategoria). */
export const profondita = (nodo: CategoriaArticolo): number => (nodo.figli.length ? 1 + Math.max(...nodo.figli.map(profondita)) : 0)

export const MAX_LIVELLI = 5
