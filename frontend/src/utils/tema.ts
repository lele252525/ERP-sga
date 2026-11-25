import { useSyncExternalStore } from 'react'

/**
 * Tema dell'interfaccia: chiaro, scuro o come il sistema operativo.
 * La scelta resta nel browser (localStorage) e si applica con data-tema sull'elemento html: i colori sono in index.css.
 */
export type SceltaTema = 'chiaro' | 'scuro' | 'sistema'

const CHIAVE = 'sga-tema'
const sistemaScuro = () => typeof matchMedia === 'function' && matchMedia('(prefers-color-scheme: dark)').matches

function leggiScelta(): SceltaTema {
  try {
    const v = localStorage.getItem(CHIAVE)
    return v === 'scuro' || v === 'sistema' ? v : 'chiaro'
  } catch {
    return 'chiaro'
  }
}

let scelta: SceltaTema = leggiScelta()
const ascoltatori = new Set<() => void>()

function applica() {
  const scuro = scelta === 'scuro' || (scelta === 'sistema' && sistemaScuro())
  document.documentElement.dataset.tema = scuro ? 'scuro' : 'chiaro'
}

/** Da chiamare all'avvio, prima del primo disegno, per non mostrare un lampo del tema sbagliato. */
export function avviaTema() {
  applica()
  // Con "Come il sistema" il tema segue i cambi del sistema operativo anche a pagina aperta
  if (typeof matchMedia === 'function') matchMedia('(prefers-color-scheme: dark)').addEventListener('change', () => scelta === 'sistema' && applica())
  // Scelta cambiata in un'altra scheda del gestionale
  window.addEventListener('storage', (e) => {
    if (e.key !== CHIAVE) return
    scelta = leggiScelta()
    applica()
    ascoltatori.forEach((a) => a())
  })
}

export function impostaTema(nuova: SceltaTema) {
  scelta = nuova
  try {
    localStorage.setItem(CHIAVE, nuova)
  } catch {
    // Archivio del browser non disponibile: il tema vale fino alla chiusura della pagina
  }
  applica()
  ascoltatori.forEach((a) => a())
}

const iscrivi = (a: () => void) => {
  ascoltatori.add(a)
  return () => void ascoltatori.delete(a)
}

export const useTema = () => useSyncExternalStore(iscrivi, () => scelta)
