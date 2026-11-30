import { useEffect, useState, type InputHTMLAttributes, type ReactNode } from 'react'
import type { StatoFattura } from '../api/types'
import { etichetta } from '../utils/format'
import { api } from '../api/client'
import { erroreCampo, useCampiErrati } from '../utils/campi'
import { messaggioErrore } from '../utils/useApi'

/**
 * Icone di interfaccia in SVG (tratto nel colore del testo). Da usare al posto di emoji o simboli Unicode,
 * che su alcuni sistemi vengono disegnati come emoji colorate.
 */
const TRACCIATI = {
  chiudi: 'M6 6l12 12M18 6L6 18',
  elimina: 'M6 6l12 12M18 6L6 18',
  indietro: 'M15 5l-7 7 7 7',
  su: 'M6 15l6-6 6 6',
  giu: 'M6 9l6 6 6-6',
  destra: 'M9 6l6 6-6 6',
  modifica: 'M4 20h4L19 9l-4-4L4 16v4zM13.5 6.5l4 4',
  occhio: 'M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12zM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z',
  occhioBarrato: 'M3 3l18 18M10.6 5.1A10.8 10.8 0 0 1 12 5c6.5 0 10 7 10 7a17.6 17.6 0 0 1-3.2 4.1M6.6 6.6C3.8 8.4 2 12 2 12s3.5 7 10 7c1.6 0 3-.4 4.3-1M9.9 9.9a3 3 0 0 0 4.2 4.2',
  utente: 'M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 21c0-4 3.6-6.5 8-6.5s8 2.5 8 6.5',
  esci: 'M15 4h3a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-3M10 17l-5-5 5-5M5 12h11',
  chiave: 'M15 7a4 4 0 1 1-3.9 4.9L4 19v2h3v-2h2v-2h2l1.1-1.1A4 4 0 0 1 15 7z',
  spunta: 'M5 12.5l4.5 4.5L19 7.5',
  punto: 'M12 11.5v1',
  stampa: 'M6 9V3h12v6M6 18H4a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-2M6 14h12v7H6z',
  carica: 'M12 16V4M7 9l5-5 5 5M4 20h16',
}

export function Icona({ nome, size = 14 }: { nome: keyof typeof TRACCIATI; size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true" focusable="false">
      <path d={TRACCIATI[nome]} />
    </svg>
  )
}

type AttributiCampo = Omit<InputHTMLAttributes<HTMLInputElement>, 'value' | 'onChange' | 'type'>
type ProprietaCampoNumero = AttributiCampo &
  (
    | { facoltativo?: false; value: number; onChange: (v: number) => void }
    | { facoltativo: true; value: number | null | undefined; onChange: (v: number | null) => void }
  )

/**
 * Campo numerico per tutto il gestionale.
 * - niente dati precompilati: 0 (o null) si mostra come campo vuoto con il segnaposto (default "0")
 * - entrando nel campo il contenuto viene selezionato: si scrive sopra il valore senza doverlo cancellare
 * - mentre si scrive il campo può restare vuoto; uscendo, vuoto = 0 (o null se `facoltativo`)
 * - la rotellina del mouse non modifica il valore per errore mentre si scorre la pagina
 */
export function CampoNumero({ value, onChange, facoltativo, onFocus, onBlur, placeholder = '0', ...props }: ProprietaCampoNumero) {
  const daValore = (v: number | null | undefined) => (v == null || v === 0 ? '' : String(v))
  const [testo, setTesto] = useState(daValore(value))
  const [ultimo, setUltimo] = useState(value)
  // Valore cambiato dall'esterno (caricamento, scelta di un articolo, ...): si riallinea il testo
  if (value !== ultimo) {
    setUltimo(value)
    const coincide = testo === '' ? value == null || value === 0 : Number(testo) === value
    if (!coincide) setTesto(daValore(value))
  }
  const emetti = (v: number | null) => (onChange as (v: number | null) => void)(v)

  return (
    <input
      {...props}
      type="number"
      inputMode="decimal"
      placeholder={placeholder}
      value={testo}
      onFocus={(e) => {
        e.target.select()
        onFocus?.(e)
      }}
      onWheel={(e) => e.currentTarget.blur()}
      onChange={(e) => {
        const t = e.target.value
        setTesto(t)
        if (t !== '' && !Number.isNaN(Number(t))) emetti(Number(t))
      }}
      onBlur={(e) => {
        if (testo === '' || Number.isNaN(Number(testo))) {
          setTesto('')
          emetti(facoltativo ? null : 0)
        }
        onBlur?.(e)
      }}
    />
  )
}

export function PageHeader({ title, subtitle, children }: { title: string; subtitle?: string; children?: ReactNode }) {
  return (
    <div className="page-header">
      <div>
        <h1>{title}</h1>
        {subtitle && <p>{subtitle}</p>}
      </div>
      {children && <div className="actions">{children}</div>}
    </div>
  )
}

export function Alert({ type = 'error', children, onClose }: { type?: 'error' | 'success' | 'info' | 'warning'; children: ReactNode; onClose?: () => void }) {
  if (!children) return null
  return (
    <div className={`alert ${type}`}>
      {children}
      {onClose && (
        <button className="link small" style={{ float: 'right' }} onClick={onClose}>
          chiudi
        </button>
      )}
    </div>
  )
}

export function Loading() {
  return <div className="empty">Caricamento…</div>
}

export function Empty({ children }: { children: ReactNode }) {
  return <div className="empty">{children}</div>
}

export function Modal({ title, onClose, children, wide }: { title: string; onClose: () => void; children: ReactNode; wide?: boolean }) {
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && onClose()
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [onClose])
  return (
    <div className="modal-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div className={`modal${wide ? ' wide' : ''}`} role="dialog" aria-modal="true">
        <div className="modal-header">
          <h2>{title}</h2>
          <button onClick={onClose} aria-label="Chiudi" title="Chiudi">
            <Icona nome="chiudi" size={18} />
          </button>
        </div>
        <div className="modal-body">{children}</div>
      </div>
    </div>
  )
}

export function Tabs<T extends string>({ value, onChange, tabs }: { value: T; onChange: (v: T) => void; tabs: [T, string][] }) {
  return (
    <div className="tabs">
      {tabs.map(([key, label]) => (
        <button key={key} className={value === key ? 'active' : ''} onClick={() => onChange(key)}>
          {label}
        </button>
      ))}
    </div>
  )
}

/**
 * Campo di un form con la sua etichetta. Se il backend ha rifiutato il campo, si evidenzia e mostra il motivo:
 * il campo si riconosce dal nome interno (`campo`) o, in mancanza, dall'etichetta.
 */
export function Field({ label, children, style, campo }: { label: string; children: ReactNode; style?: React.CSSProperties; campo?: string }) {
  const errore = erroreCampo(useCampiErrati(), campo, label)
  return (
    <label className={errore ? 'field errato' : 'field'} style={style}>
      {label}
      {children}
      {errore && <span className="msg-campo">{errore}</span>}
    </label>
  )
}

const coloriStato: Record<StatoFattura, string> = {
  BOZZA: '',
  EMESSA: 'viola',
  INVIATA: 'magenta',
  CONSEGNATA: 'green',
  NON_CONSEGNATA: 'orange',
  SCARTATA: 'red',
}

export function StatoBadge({ stato }: { stato: StatoFattura }) {
  return <span className={`badge ${coloriStato[stato]}`}>{etichetta(stato)}</span>
}

export function Badge({ children, color = '' }: { children: ReactNode; color?: string }) {
  return <span className={`badge ${color}`}>{children}</span>
}

/**
 * Stampa di un documento: apre il PDF del backend in una nuova scheda (da lì si stampa o si salva).
 * Disponibile anche per chi ha solo la consultazione.
 */
export function PulsanteStampa({ percorso, onErrore }: { percorso: string; onErrore: (messaggio: string) => void }) {
  const [apertura, setApertura] = useState(false)
  const stampa = async () => {
    setApertura(true)
    try {
      await api.apriPdf(percorso)
    } catch (e) {
      onErrore(messaggioErrore(e))
    } finally {
      setApertura(false)
    }
  }
  return (
    <button onClick={stampa} disabled={apertura} title="Apre il PDF in una nuova scheda">
      <Icona nome="stampa" /> Stampa
    </button>
  )
}
