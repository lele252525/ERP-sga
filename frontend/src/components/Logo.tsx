import { useId } from 'react'

/**
 * Logo SGA "Sole a righe" (palette tramonto), ricostruito in SVG da public/A · Sole a righe.png.
 * Coordinate: centro del sole sull'orizzonte in (0,0), raggio 102.
 * - "scuro": per fondi scuri (sole che parte dal porpora, arco e stella oro, orizzonte bianco)
 * - "chiaro": per fondi chiari (sole che parte dal viola, arco viola-rosa, stella viola, orizzonte scuro)
 */
type Variante = 'scuro' | 'chiaro'

const COLORI = {
  scuro: { cielo: '#9327e3', arco: ['#3a1a50', '#ce58b9', '#ffbc24'], stella: '#ffbf1f', orizzonte: '#ffffff' },
  chiaro: { cielo: '#6a1bd9', arco: ['#f3e6fb', '#a233db', '#ed6eba'], stella: '#6a1bd9', orizzonte: '#140a10' },
}

// Fasce del sole (dall'alto): [y inizio, y fine, colore alto, colore basso]
const FASCE: [number, number, string | null, string][] = [
  [-102, -54.5, null, '#d958c9'], // il colore alto dipende dalla variante (viola o porpora)
  [-51, -38, '#e060c4', '#f373a0'],
  [-32, -24.5, '#f87883', '#fe7e62'],
  [-19, -14.5, '#ff9447', '#ffa03d'],
  [-9, -6.5, '#ffb924', '#ffbf1f'],
]

export function MarchioSole({ variante = 'scuro', width = 120, title = 'SGA' }: { variante?: Variante; width?: number; title?: string }) {
  const id = useId().replace(/:/g, '')
  const c = COLORI[variante]
  return (
    <svg viewBox="-130 -125 260 170" width={width} height={(width * 170) / 260} role="img" aria-label={title}>
      <defs>
        <clipPath id={`${id}-sole`}>
          <circle cx="0" cy="0" r="102" />
        </clipPath>
        {FASCE.map(([y1, y2, alto, basso], i) => (
          <linearGradient key={i} id={`${id}-f${i}`} x1="0" y1={y1} x2="0" y2={y2} gradientUnits="userSpaceOnUse">
            <stop offset="0" stopColor={alto ?? c.cielo} />
            <stop offset="1" stopColor={basso} />
          </linearGradient>
        ))}
        <linearGradient id={`${id}-arco`} x1="-115" y1="0" x2="115" y2="0" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor={c.arco[0]} stopOpacity="0.2" />
          <stop offset="0.5" stopColor={c.arco[1]} />
          <stop offset="1" stopColor={c.arco[2]} />
        </linearGradient>
        {variante === 'scuro' && (
          <radialGradient id={`${id}-alone`} cx="0" cy="0" r="120" gradientUnits="userSpaceOnUse">
            <stop offset="0" stopColor="#ff7f5c" stopOpacity="0.28" />
            <stop offset="1" stopColor="#ff7f5c" stopOpacity="0" />
          </radialGradient>
        )}
      </defs>

      {/* Alone del sole sotto l'orizzonte (solo su fondo scuro) */}
      {variante === 'scuro' && <ellipse cx="0" cy="18" rx="120" ry="40" fill={`url(#${id}-alone)`} />}

      {/* Arco attorno al sole, interrotto dove c'è la stella */}
      <g fill="none" stroke={`url(#${id}-arco)`} strokeWidth="2.4" strokeLinecap="round">
        <path d="M -113.9 -16 A 115 115 0 0 1 50.4 -103.4" />
        <path d="M 82.7 -79.9 A 115 115 0 0 1 114.4 -12" />
      </g>

      {/* Stella a quattro punte */}
      <path
        transform="translate(70.5 -90)"
        fill={c.stella}
        d="M0 -11 C1 -3 3 -1 9 0 C3 1 1 3 0 11 C-1 3 -3 1 -9 0 C-3 -1 -1 -3 0 -11 Z"
      />

      {/* Sole a righe */}
      <g clipPath={`url(#${id}-sole)`}>
        {FASCE.map(([y1, y2], i) => (
          <rect key={i} x="-102" y={y1} width="204" height={y2 - y1} fill={`url(#${id}-f${i})`} />
        ))}
      </g>

      {/* Orizzonte: linea affusolata */}
      <path d="M -125 0.5 Q 0 -2.5 125 0.5 Q 0 3.5 -125 0.5 Z" fill={c.orizzonte} />

      {/* Riflessi sull'acqua */}
      <g strokeLinecap="round" strokeWidth="3">
        <line x1="-40" y1="11.5" x2="40" y2="11.5" stroke="#ffbf1f" />
        <line x1="-27" y1="20.5" x2="-4" y2="20.5" stroke="#ff9447" />
        <line x1="4" y1="20.5" x2="27" y2="20.5" stroke="#ff9447" />
        <line x1="-13" y1="29.5" x2="13" y2="29.5" stroke="#fe7e62" strokeOpacity={variante === 'scuro' ? 0.75 : 0.6} />
        <line x1="-3.5" y1="38" x2="3.5" y2="38" stroke="#fe7e62" strokeOpacity={variante === 'scuro' ? 0.45 : 0.35} />
      </g>
    </svg>
  )
}

/** Logo completo: marchio, scritta SGA e sottotitolo con le iniziali evidenziate. */
export default function Logo({ variante = 'scuro', width = 132 }: { variante?: Variante; width?: number }) {
  return (
    <div className={`logo logo-${variante}`}>
      <MarchioSole variante={variante} width={width} title="" />
      <div className="logo-sga">SGA</div>
      {/* Il testo sta in un unico elemento: dentro il flex gli spazi tra più nodi verrebbero eliminati */}
      <div className="logo-tagline">
        <span>
          <b>S</b>istema <b>G</b>estione <b>A</b>ziendale
        </span>
      </div>
    </div>
  )
}
