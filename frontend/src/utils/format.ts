// useGrouping 'always': in italiano Intl non separa le migliaia dei numeri a 4 cifre ("9230,00 €"),
// in un gestionale gli importi devono essere sempre raggruppati ("9.230,00 €")
const euroFmt = new Intl.NumberFormat('it-IT', { style: 'currency', currency: 'EUR', useGrouping: 'always' })
const numFmt = new Intl.NumberFormat('it-IT', { maximumFractionDigits: 4, useGrouping: 'always' })
const dateFmt = new Intl.DateTimeFormat('it-IT')
const dateTimeFmt = new Intl.DateTimeFormat('it-IT', { dateStyle: 'short', timeStyle: 'short' })

export const euro = (v: number | null | undefined) => (v == null ? '' : euroFmt.format(v))
export const num = (v: number | null | undefined) => (v == null ? '' : numFmt.format(v))
export const perc = (v: number | null | undefined) => (v == null ? '' : `${numFmt.format(v)}%`)

export function data(v: string | null | undefined) {
  if (!v) return ''
  // Le date ISO "yyyy-mm-dd" vanno interpretate come locali, non UTC
  const [y, m, d] = v.substring(0, 10).split('-').map(Number)
  return dateFmt.format(new Date(y, m - 1, d))
}

export const dataOra = (v: string | null | undefined) => (v ? dateTimeFmt.format(new Date(v)) : '')

export function oggi() {
  const d = new Date()
  return isoDate(d)
}

export function isoDate(d: Date) {
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

export function inizioMese() {
  const d = new Date()
  return isoDate(new Date(d.getFullYear(), d.getMonth(), 1))
}

export function inizioAnno() {
  return `${new Date().getFullYear()}-01-01`
}

/** Etichetta leggibile da un valore enum (es. PRODOTTO_FINITO -> Prodotto finito). */
/** Parole dei codici del backend che a schermo vogliono l'accento (i codici sono in ASCII: ATTIVITA, QUANTITA…). */
const ACCENTATE: Record<string, string> = {
  attivita: 'attività',
  passivita: 'passività',
  quantita: 'quantità',
  unita: 'unità',
  modalita: 'modalità',
  liquidita: 'liquidità',
  identita: 'identità',
  validita: 'validità',
  piu: 'più',
}

export function etichetta(v: string | null | undefined) {
  if (!v) return ''
  const s = v
    .replace(/_/g, ' ')
    .toLowerCase()
    .replace(/[a-z]+/g, (parola) => ACCENTATE[parola] ?? parola)
  return s.charAt(0).toUpperCase() + s.slice(1)
}

/** Durata leggibile da minuti (es. 95 -> "1 h 35 min", 2.5 -> "2,5 min"). */
export function durata(minuti: number | null | undefined) {
  if (minuti == null) return ''
  if (minuti < 60) return `${numFmt.format(Math.round(minuti * 100) / 100)} min`
  const ore = Math.floor(minuti / 60)
  const resto = Math.round(minuti - ore * 60)
  return resto === 0 ? `${numFmt.format(ore)} h` : `${numFmt.format(ore)} h ${resto} min`
}

/** Converte il valore di un input numerico (vuoto = 0). */
export const toNum = (v: string) => (v === '' ? 0 : Number(v))
