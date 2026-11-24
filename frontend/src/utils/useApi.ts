import { useCallback, useEffect, useRef, useState } from 'react'
import { ApiError } from '../api/client'
import { etichettaCampo, segnalaCampi } from './campi'

/**
 * Esegue una chiamata asincrona al montaggio e ogni volta che cambiano le dipendenze.
 * Restituisce dati, errore, stato di caricamento e una funzione per ricaricare.
 */
export function useApi<T>(fn: () => Promise<T>, deps: unknown[] = []) {
  const [data, setData] = useState<T | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)
  const [versione, setVersione] = useState(0)

  // eslint-disable-next-line react-hooks/exhaustive-deps
  const chiamata = useCallback(fn, deps)

  useEffect(() => {
    let annullato = false
    setLoading(true)
    chiamata()
      .then((d) => {
        if (!annullato) {
          setData(d)
          setError(null)
        }
      })
      .catch((e: unknown) => {
        if (!annullato) setError(messaggioErrore(e))
      })
      .finally(() => {
        if (!annullato) setLoading(false)
      })
    return () => {
      annullato = true
    }
  }, [chiamata, versione])

  const reload = useCallback(() => setVersione((v) => v + 1), [])
  return { data, error, loading, reload, setData }
}

/**
 * Restituisce il valore solo dopo che è rimasto invariato per `ms` millisecondi.
 * Da usare per i filtri digitati, così non parte una richiesta a ogni tasto.
 */
export function useDebounce<T>(value: T, ms = 300): T {
  const [ritardato, setRitardato] = useState(value)
  useEffect(() => {
    const t = setTimeout(() => setRitardato(value), ms)
    return () => clearTimeout(t)
  }, [value, ms])
  return ritardato
}

/**
 * Gestisce l'invio di un form o di un'azione: impedisce il doppio invio,
 * espone lo stato "occupato" per disabilitare i pulsanti e raccoglie l'errore.
 * `esegui` restituisce true se l'azione è andata a buon fine.
 * Se il backend rifiuta i dati, i campi errati vengono evidenziati nei Field (vedi utils/campi.ts).
 */
export function useInvio() {
  const [occupato, setOccupato] = useState(false)
  const [errore, setErrore] = useState<string | null>(null)
  const inCorso = useRef(false)
  const [proprietario] = useState(() => ({}))

  // Chiudendo il form spariscono anche i suoi campi evidenziati
  useEffect(() => () => segnalaCampi(proprietario, undefined), [proprietario])

  const esegui = useCallback(async (fn: () => Promise<unknown>) => {
    if (inCorso.current) return false
    inCorso.current = true
    setOccupato(true)
    setErrore(null)
    segnalaCampi(proprietario, undefined)
    try {
      await fn()
      return true
    } catch (e) {
      setErrore(messaggioErrore(e))
      if (e instanceof ApiError) segnalaCampi(proprietario, e.errori)
      return false
    } finally {
      inCorso.current = false
      setOccupato(false)
    }
  }, [proprietario])

  return { occupato, errore, setErrore, esegui }
}

export function messaggioErrore(e: unknown): string {
  if (e instanceof ApiError) {
    if (e.errori && Object.keys(e.errori).length > 0) {
      // Il testo del backend elenca i nomi interni dei campi: qui si usano le etichette delle schermate
      return `Controlla i campi evidenziati:\n${Object.entries(e.errori)
        .map(([campo, msg]) => `• ${etichettaCampo(campo)}: ${msg}`)
        .join('\n')}`
    }
    return e.message
  }
  return e instanceof Error ? e.message : String(e)
}
