import type { RigaVendita } from '../api/types'
import { ALIQUOTA_PREDEFINITA } from './costanti'

/** Riga minima per i calcoli di anteprima (fatture, offerte, ordini, DDT). */
export interface RigaCalcolo {
  quantita: number
  prezzoUnitario?: number | null
  scontoPercentuale?: number | null
  aliquotaIva?: number | null
  natura?: string | null
}

export const MODALITA_PAGAMENTO: [string, string][] = [
  ['MP01', 'Contanti'],
  ['MP02', 'Assegno'],
  ['MP05', 'Bonifico'],
  ['MP08', 'Carta di pagamento'],
  ['MP12', 'RIBA'],
  ['MP19', 'SEPA Direct Debit'],
  ['MP23', 'PagoPA'],
]

export const CONDIZIONI_PAGAMENTO: [string, string][] = [
  ['TP02', 'TP02 - Pagamento completo'],
  ['TP01', 'TP01 - A rate'],
  ['TP03', 'TP03 - Anticipo'],
]

/** Totale di riga arrotondato al centesimo (quantità × prezzo, meno lo sconto). */
export function totaleRiga(r: RigaCalcolo) {
  return Math.round(r.quantita * (r.prezzoUnitario ?? 0) * (1 - (r.scontoPercentuale || 0) / 100) * 100) / 100
}

/** Calcolo lato client (solo anteprima): il backend ricalcola sempre i totali. */
export function calcolaTotali(righe: RigaCalcolo[]) {
  const gruppi = new Map<string, { aliquota: number; natura?: string | null; imponibile: number }>()
  for (const r of righe) {
    const aliquota = r.aliquotaIva ?? ALIQUOTA_PREDEFINITA
    const key = `${aliquota}|${aliquota > 0 ? '' : r.natura ?? ''}`
    const g = gruppi.get(key) ?? { aliquota, natura: aliquota > 0 ? null : r.natura, imponibile: 0 }
    g.imponibile += totaleRiga(r)
    gruppi.set(key, g)
  }
  const riepilogo = [...gruppi.values()].map((g) => ({ ...g, imposta: Math.round(g.imponibile * g.aliquota) / 100 }))
  const imponibile = riepilogo.reduce((s, g) => s + g.imponibile, 0)
  const imposta = riepilogo.reduce((s, g) => s + g.imposta, 0)
  return { riepilogo, imponibile, imposta, totale: imponibile + imposta }
}

// ---------------------------------------------------------------- righe di offerte, ordini e DDT

export const rigaVenditaVuota = (): RigaVendita => ({ articoloId: null, descrizione: '', quantita: 0, prezzoUnitario: null, scontoPercentuale: null, aliquotaIva: null, natura: null })

/**
 * Righe da inviare: con un articolo i campi vuoti li completa il backend (prezzo di vendita, IVA, ...);
 * nelle righe libere l'aliquota vuota vale ALIQUOTA_PREDEFINITA, come indicato dal segnaposto.
 */
export const righePerInvio = (righe: RigaVendita[]) =>
  righe.map((r) => (r.articoloId || r.aliquotaIva != null ? r : { ...r, aliquotaIva: ALIQUOTA_PREDEFINITA }))
