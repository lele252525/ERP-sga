import { api } from '../api/client'
import type { Articolo, Deposito, Soggetto } from '../api/types'
import { useApi } from './useApi'

/** Anagrafiche usate dai documenti di vendita: clienti, articoli attivi, depositi. */
export function useAnagraficheVendita() {
  const clienti = useApi(() => api.get<Soggetto[]>('/soggetti', { ruolo: 'CLIENTE' }))
  const articoli = useApi(() => api.get<Articolo[]>('/articoli', { soloAttivi: true }))
  const depositi = useApi(() => api.get<Deposito[]>('/magazzino/depositi'))
  return { clienti: clienti.data ?? [], articoli: articoli.data ?? [], depositi: depositi.data ?? [] }
}
