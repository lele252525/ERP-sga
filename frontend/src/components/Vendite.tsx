import type { Articolo, Riepilogo, RigaVendita, StatoDdt, StatoOfferta, StatoOrdine } from '../api/types'
import { ALIQUOTA_PREDEFINITA, NATURE_IVA } from '../utils/costanti'
import { calcolaTotali, totaleRiga } from '../utils/documenti'
import { data, etichetta, euro, num, perc } from '../utils/format'
import { Badge, CampoNumero, Icona } from './ui'

// ---------------------------------------------------------------- stati

const COLORI_OFFERTA: Record<StatoOfferta, string> = { BOZZA: '', INVIATA: 'viola', ACCETTATA: 'green', RIFIUTATA: 'red' }
const COLORI_ORDINE: Record<StatoOrdine, string> = { APERTO: 'viola', PARZIALE: 'orange', EVASO: 'green', ANNULLATO: '' }
const COLORI_DDT: Record<StatoDdt, string> = { BOZZA: '', EMESSO: 'viola', FATTURATO: 'green' }

export function StatoOffertaBadge({ stato, scaduta }: { stato: StatoOfferta; scaduta?: boolean }) {
  return (
    <>
      <Badge color={COLORI_OFFERTA[stato]}>{etichetta(stato)}</Badge>
      {scaduta && <> <Badge color="orange">scaduta</Badge></>}
    </>
  )
}
export const StatoOrdineBadge = ({ stato }: { stato: StatoOrdine }) => <Badge color={COLORI_ORDINE[stato]}>{etichetta(stato)}</Badge>
export const StatoDdtBadge = ({ stato }: { stato: StatoDdt }) => <Badge color={COLORI_DDT[stato]}>{etichetta(stato)}</Badge>

// ---------------------------------------------------------------- righe

export type VarianteRighe = 'offerta' | 'ordine' | 'ddt'

/**
 * Editor delle righe di offerte, ordini e DDT.
 * - ordini: consegna prevista ed evaso; le righe già consegnate non si tolgono e non cambiano articolo
 * - DDT: le righe che evadono un ordine riportano il riferimento e si modifica solo la quantità
 */
export function RigheVendita({ righe, onChange, articoli, modificabile, variante }: {
  righe: RigaVendita[]
  onChange: (righe: RigaVendita[]) => void
  articoli: Articolo[]
  modificabile: boolean
  variante: VarianteRighe
}) {
  const setRiga = (i: number, patch: Partial<RigaVendita>) => onChange(righe.map((r, j) => (j === i ? { ...r, ...patch } : r)))
  const scegliArticolo = (i: number, id: string) => {
    const a = articoli.find((x) => x.id === Number(id))
    if (!a) return setRiga(i, { articoloId: null, codiceArticolo: null })
    setRiga(i, {
      articoloId: a.id,
      codiceArticolo: a.codice,
      descrizione: a.descrizione,
      unitaMisura: a.unitaMisura,
      prezzoUnitario: a.prezzoVendita,
      aliquotaIva: a.aliquotaIva,
      natura: a.naturaIva,
    })
  }
  const ordine = variante === 'ordine'

  return (
    <div className="table-wrap">
      <table style={{ minWidth: ordine ? 1180 : 1000 }}>
        <thead>
          <tr>
            <th style={{ width: 150 }}>Articolo</th>
            <th>Descrizione</th>
            <th className="num" style={{ width: 90 }}>Q.tà</th>
            <th style={{ width: 60 }}>UM</th>
            <th className="num" style={{ width: 105 }}>Prezzo</th>
            <th className="num" style={{ width: 75 }}>Sconto %</th>
            <th className="num" style={{ width: 75 }}>IVA %</th>
            <th style={{ width: 85 }}>Natura</th>
            {ordine && <th style={{ width: 140 }}>Consegna</th>}
            {ordine && <th className="num" style={{ width: 110 }}>Evaso</th>}
            <th className="num">Totale</th>
            {modificabile && <th style={{ width: 44 }}></th>}
          </tr>
        </thead>
        <tbody>
          {righe.map((r, i) => {
            const daOrdine = variante === 'ddt' && !!r.ordineRigaId
            const consegnata = ordine && (r.quantitaEvasa ?? 0) > 0
            const bloccata = !modificabile || daOrdine
            const aliquota = r.aliquotaIva ?? ALIQUOTA_PREDEFINITA
            return (
              <tr key={r.id ?? `nuova-${i}`}>
                <td>
                  <select value={r.articoloId ?? ''} disabled={bloccata || consegnata} onChange={(e) => scegliArticolo(i, e.target.value)}>
                    <option value="">— libera —</option>
                    {articoli.map((a) => <option key={a.id} value={a.id}>{a.codice}</option>)}
                    {r.articoloId != null && !articoli.some((a) => a.id === r.articoloId) && <option value={r.articoloId}>{r.codiceArticolo ?? r.articoloId}</option>}
                  </select>
                </td>
                <td>
                  <input value={r.descrizione ?? ''} disabled={bloccata} placeholder={r.articoloId ? "Come da articolo" : 'Descrizione del bene o servizio'} onChange={(e) => setRiga(i, { descrizione: e.target.value })} />
                  {r.riferimentoOrdine && <div className="muted" style={{ fontSize: '0.75rem' }}>{r.riferimentoOrdine}</div>}
                  {r.chiusa && <Badge>chiusa a saldo</Badge>}
                </td>
                <td>
                  <CampoNumero step="0.0001" min="0" value={r.quantita} disabled={!modificabile} onChange={(v) => setRiga(i, { quantita: v })}
                    title={consegnata ? `Non può scendere sotto l'evaso (${num(r.quantitaEvasa)})` : undefined} />
                </td>
                <td><input value={r.unitaMisura ?? ''} disabled={bloccata} placeholder={r.articoloId ? '' : 'PZ'} maxLength={10} onChange={(e) => setRiga(i, { unitaMisura: e.target.value.toUpperCase() })} /></td>
                <td><CampoNumero facoltativo step="0.01" min="0" value={r.prezzoUnitario} disabled={bloccata} placeholder={r.articoloId ? 'da articolo' : '0'} onChange={(v) => setRiga(i, { prezzoUnitario: v })} /></td>
                <td><CampoNumero facoltativo step="0.01" min="0" max="100" value={r.scontoPercentuale} disabled={bloccata} onChange={(v) => setRiga(i, { scontoPercentuale: v })} /></td>
                <td>
                  <CampoNumero facoltativo step="0.01" min="0" max="100" value={r.aliquotaIva} disabled={bloccata}
                    placeholder={r.articoloId ? 'da art.' : String(ALIQUOTA_PREDEFINITA)} onChange={(v) => setRiga(i, { aliquotaIva: v })} />
                </td>
                <td>
                  <select value={r.natura ?? ''} disabled={bloccata || aliquota > 0} onChange={(e) => setRiga(i, { natura: e.target.value || null })}>
                    <option value="">—</option>
                    {NATURE_IVA.map((n) => <option key={n} value={n}>{n}</option>)}
                  </select>
                </td>
                {ordine && (
                  <td><input type="date" value={r.dataConsegna ?? ''} disabled={!modificabile} onChange={(e) => setRiga(i, { dataConsegna: e.target.value || null })} /></td>
                )}
                {ordine && (
                  <td className="num">
                    {r.quantitaEvasa != null ? num(r.quantitaEvasa) : ''}
                    {r.quantitaResidua != null && r.quantitaResidua > 0 && <div className="muted" style={{ fontSize: '0.75rem' }}>residuo {num(r.quantitaResidua)}</div>}
                  </td>
                )}
                <td className="num">{euro(!modificabile && r.prezzoTotale != null ? r.prezzoTotale : totaleRiga(r))}</td>
                {modificabile && (
                  <td>
                    {!consegnata && (
                      <button className="danger small" onClick={() => onChange(righe.filter((_, j) => j !== i))} aria-label="Elimina riga" title="Elimina riga">
                        <Icona nome="elimina" />
                      </button>
                    )}
                  </td>
                )}
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}

// ---------------------------------------------------------------- totali

/** Riepilogo IVA e totali: quelli del backend quando il documento non è modificabile, altrimenti l'anteprima. */
export function TotaliDocumento({ righe, server, usaServer, extra }: {
  righe: RigaVendita[]
  server?: { riepilogoIva?: Riepilogo[]; imponibileTotale?: number; ivaTotale?: number; totale?: number }
  usaServer: boolean
  extra?: { etichetta: string; valore: number }
}) {
  const anteprima = calcolaTotali(righe)
  const t =
    usaServer && server?.riepilogoIva && server.totale != null
      ? { riepilogo: server.riepilogoIva, imponibile: server.imponibileTotale ?? 0, imposta: server.ivaTotale ?? 0, totale: server.totale }
      : anteprima
  return (
    <div className="grid grid-2" style={{ marginTop: 16, alignItems: 'start' }}>
      <table>
        <thead>
          <tr><th>Aliquota / natura</th><th className="num">Imponibile</th><th className="num">Imposta</th></tr>
        </thead>
        <tbody>
          {t.riepilogo.map((g, i) => (
            <tr key={i}>
              <td>{g.aliquota > 0 ? perc(g.aliquota) : `0% ${g.natura ?? ''}`}</td>
              <td className="num">{euro(g.imponibile)}</td>
              <td className="num">{euro(g.imposta)}</td>
            </tr>
          ))}
        </tbody>
      </table>
      <div className="totali">
        <div><div className="label">Imponibile</div><div className="value">{euro(t.imponibile)}</div></div>
        <div><div className="label">IVA</div><div className="value">{euro(t.imposta)}</div></div>
        <div><div className="label">Totale documento</div><div className="value">{euro(t.totale)}</div></div>
        {extra && <div><div className="label">{extra.etichetta}</div><div className="value">{euro(extra.valore)}</div></div>}
      </div>
    </div>
  )
}

/** Riga "Creato il ... da ..." in fondo ai documenti. */
export function CreatoDa({ il, da }: { il?: string | null; da?: string | null }) {
  if (!il && !da) return null
  return <p className="muted" style={{ fontSize: '0.8rem' }}>Creato{il ? ` il ${data(il)}` : ''}{da ? ` da ${da}` : ''}</p>
}
