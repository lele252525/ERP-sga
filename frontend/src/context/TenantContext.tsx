import { createContext, useCallback, useContext, useState, type ReactNode } from 'react'
import { getTenant, setTenant } from '../api/client'
import type { AziendaProfilo, LivelloPermesso, Modulo } from '../api/types'
import { useAuth } from './AuthContext'

interface TenantState {
  /** Aziende a cui l'utente ha accesso, con ruolo e permessi (dal profilo). */
  tenants: AziendaProfilo[]
  tenant: string | null
  /** Azienda corrente con ruolo e permessi. */
  azienda: AziendaProfilo | null
  cambiaTenant: (id: string) => void
  /** Rilegge il profilo (es. dopo aver cambiato i dati di un'azienda). */
  ricaricaTenants: () => Promise<void>
  /** Livello di accesso dell'utente al modulo nell'azienda corrente. */
  permesso: (modulo: Modulo) => LivelloPermesso
  errore: string | null
}

const Ctx = createContext<TenantState | null>(null)

/**
 * Azienda (tenant) su cui si sta lavorando, scelta tra quelle del profilo dell'utente.
 * L'azienda scelta viene inviata al backend nell'header X-Tenant-ID.
 */
export function TenantProvider({ children }: { children: ReactNode }) {
  const { profilo, ricaricaProfilo } = useAuth()
  const [scelto, setScelto] = useState<string | null>(getTenant())
  const tenants = profilo?.aziende ?? []

  // Azienda effettiva: quella scelta se è ancora tra le abilitate, altrimenti la prima
  const azienda = tenants.find((a) => a.id === scelto) ?? tenants[0] ?? null
  const tenant = azienda?.id ?? null
  // Il client HTTP deve conoscere l'azienda prima che le pagine carichino i dati (i loro effetti partono
  // prima di quelli dei provider): l'allineamento avviene qui, ed è idempotente.
  if (profilo && getTenant() !== tenant) setTenant(tenant)

  const cambiaTenant = useCallback((id: string) => {
    setTenant(id)
    setScelto(id)
  }, [])

  const permesso = useCallback((modulo: Modulo): LivelloPermesso => azienda?.permessi[modulo] ?? 'NESSUNO', [azienda])

  return (
    <Ctx.Provider value={{ tenants, tenant, azienda, cambiaTenant, ricaricaTenants: ricaricaProfilo, permesso, errore: null }}>
      {children}
    </Ctx.Provider>
  )
}

// eslint-disable-next-line react-refresh/only-export-components
export function useTenant() {
  const ctx = useContext(Ctx)
  if (!ctx) throw new Error('useTenant deve essere usato dentro TenantProvider')
  return ctx
}

/** true se l'utente può modificare i dati del modulo nell'azienda corrente. */
// eslint-disable-next-line react-refresh/only-export-components
export function usePuoScrivere(modulo: Modulo) {
  return useTenant().permesso(modulo) === 'SCRITTURA'
}
