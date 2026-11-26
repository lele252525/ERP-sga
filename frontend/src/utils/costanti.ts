import type { TipoArticolo } from '../api/types'

/** Aliquota IVA applicata quando il campo resta vuoto (la stessa del backend per gli articoli). */
export const ALIQUOTA_PREDEFINITA = 22

export const TIPI_ARTICOLO: TipoArticolo[] = ['MATERIA_PRIMA', 'SEMILAVORATO', 'PRODOTTO_FINITO', 'MERCE', 'SERVIZIO', 'FITTIZIO']

export const NATURE_IVA = ['N1', 'N2.1', 'N2.2', 'N3.1', 'N3.2', 'N3.3', 'N3.4', 'N3.5', 'N3.6', 'N4', 'N5', 'N6.1', 'N6.2', 'N6.3', 'N6.4', 'N6.5', 'N6.6', 'N6.7', 'N6.8', 'N6.9', 'N7']
