import { useEffect, useRef, useState } from 'react'
import { api } from '../api/client'
import type { LicenzaModulo, PoliticaCosto, Tenant } from '../api/types'
import { Alert, Badge, Empty, Field, Icona, Loading, Modal, PageHeader, Tabs } from '../components/ui'
import { useAuth } from '../context/AuthContext'
import { usePuoScrivere, useTenant } from '../context/TenantContext'
import { data } from '../utils/format'
import { messaggioErrore, useApi, useInvio } from '../utils/useApi'

type Tab = 'azienda' | 'tenant'

/** Prepara i dati per il backend: nazione obbligatoria (IT se vuota), provincia vuota = null. */
const normalizza = (t: Tenant): Tenant => ({
  ...t,
  nazione: t.nazione?.trim() ? t.nazione.trim().toUpperCase() : 'IT',
  provincia: t.provincia?.trim() ? t.provincia.trim().toUpperCase() : null,
})

const POLITICHE_COSTO: { valore: PoliticaCosto; etichetta: string; spiegazione: string }[] = [
  { valore: 'ANAGRAFICA', etichetta: 'Anagrafica', spiegazione: "il costo / prezzo d'acquisto scritto nell'articolo" },
  { valore: 'ULTIMO_ACQUISTO', etichetta: 'Ultimo acquisto', spiegazione: "il costo dell'ultimo carico con causale Acquisto" },
  { valore: 'MEDIO_PONDERATO', etichetta: 'Medio ponderato', spiegazione: 'il costo medio di magazzino' },
]

const REGIMI: [string, string][] = [
  ['RF01', 'RF01 - Ordinario'],
  ['RF02', 'RF02 - Contribuenti minimi'],
  ['RF04', 'RF04 - Agricoltura e pesca'],
  ['RF19', 'RF19 - Regime forfettario'],
  ['RF18', 'RF18 - Altro'],
]

export default function Impostazioni() {
  const { profilo } = useAuth()
  const [tab, setTab] = useState<Tab>('azienda')
  // La gestione di tutte le aziende è riservata al super-amministratore
  const superAdmin = !!profilo?.superAmministratore
  return (
    <>
      <PageHeader title="Impostazioni azienda" subtitle="Dati dell'azienda, riportati come cedente nelle fatture elettroniche" />
      {superAdmin && <Tabs<Tab> value={tab} onChange={setTab} tabs={[['azienda', 'Azienda corrente'], ['tenant', 'Tutte le aziende']]} />}
      {tab === 'azienda' && <AziendaCorrente />}
      {superAdmin && tab === 'tenant' && <GestioneTenant />}
    </>
  )
}

function FormAzienda({ t, setT, nuovo, solaLettura }: { t: Tenant; setT: (t: Tenant) => void; nuovo?: boolean; solaLettura?: boolean }) {
  const input = (k: keyof Tenant, label: string, props: React.InputHTMLAttributes<HTMLInputElement> = {}, maiuscolo = false) => (
    <Field label={label}>
      <input
        value={(t[k] as string) ?? ''}
        onChange={(e) => setT({ ...t, [k]: maiuscolo ? e.target.value.toUpperCase() : e.target.value })}
        {...props}
      />
    </Field>
  )
  return (
    // fieldset disabled: in sola consultazione tutti i campi diventano non modificabili
    <fieldset className="senza-bordo" disabled={solaLettura}>
      <div className="grid grid-3">
        {nuovo && input('id', 'Codice azienda *', { placeholder: 'minuscole, es. rossi-srl' })}
        <div style={{ gridColumn: nuovo ? 'span 2' : 'span 3' }}>{input('ragioneSociale', 'Ragione sociale *', { placeholder: 'es. Rossi S.r.l.' })}</div>
        {input('partitaIva', 'Partita IVA', { maxLength: 11, placeholder: '11 cifre' })}
        {input('codiceFiscale', 'Codice fiscale', { maxLength: 16, placeholder: '16 caratteri o 11 cifre' })}
        <Field label="Regime fiscale">
          <select value={t.regimeFiscale ?? 'RF01'} onChange={(e) => setT({ ...t, regimeFiscale: e.target.value })}>
            {REGIMI.map(([k, l]) => <option key={k} value={k}>{l}</option>)}
          </select>
        </Field>
      </div>
      <h3 style={{ margin: '18px 0 8px' }}>Sede legale</h3>
      <div className="grid grid-4">
        <div style={{ gridColumn: 'span 2' }}>{input('indirizzo', 'Indirizzo', { placeholder: 'es. Via Roma' })}</div>
        {input('numeroCivico', 'Civico', { placeholder: 'es. 12/A' })}
        {input('cap', 'CAP', { maxLength: 5, placeholder: '5 cifre' })}
        <div style={{ gridColumn: 'span 2' }}>{input('comune', 'Comune', { placeholder: 'es. Milano' })}</div>
        {/* Il backend accetta solo sigle di 2 lettere maiuscole */}
        {input('provincia', 'Provincia', { maxLength: 2, placeholder: 'es. MI' }, true)}
        {input('nazione', 'Nazione', { maxLength: 2, placeholder: 'IT', title: 'Vuoto = IT' }, true)}
      </div>
      <h3 style={{ margin: '18px 0 8px' }}>Contatti e pagamenti</h3>
      <div className="grid grid-4">
        {input('email', 'Email', { placeholder: 'nome@azienda.it' })}
        {input('pec', 'PEC', { placeholder: 'nome@pec.it' })}
        {input('telefono', 'Telefono', { placeholder: 'es. 02 1234567' })}
        {input('iban', 'IBAN (riportato in fattura)', { placeholder: 'IT00 X000 0000 0000 0000 0000 000' })}
      </div>
      <h3 style={{ margin: '18px 0 8px' }}>Costi</h3>
      <div className="grid grid-2">
        <Field label="Politica di costo dei materiali">
          <select value={t.politicaCosto ?? 'ANAGRAFICA'} onChange={(e) => setT({ ...t, politicaCosto: e.target.value as PoliticaCosto })}>
            {POLITICHE_COSTO.map((p) => <option key={p.valore} value={p.valore}>{p.etichetta}</option>)}
          </select>
        </Field>
        <p className="muted" style={{ fontSize: '0.8rem', alignSelf: 'end', margin: '0 0 8px' }}>
          Le distinte base valorizzano i materiali con {POLITICHE_COSTO.find((p) => p.valore === (t.politicaCosto ?? 'ANAGRAFICA'))?.spiegazione}
          {t.politicaCosto && t.politicaCosto !== 'ANAGRAFICA' ? " (il prezzo d'acquisto dell'articolo se manca)" : ''}. Il magazzino si valorizza sempre al costo medio.
        </p>
      </div>
    </fieldset>
  )
}

function AziendaCorrente() {
  const [t, setT] = useState<Tenant | null>(null)
  const { occupato, errore, setErrore, esegui } = useInvio()
  const [ok, setOk] = useState(false)
  const { ricaricaTenants } = useTenant()
  const puoScrivere = usePuoScrivere('AZIENDA')

  useEffect(() => {
    api.get<Tenant>('/azienda').then(setT).catch((e) => setErrore(messaggioErrore(e)))
  }, [setErrore])

  if (!t) return errore ? <Alert>{errore}</Alert> : <Loading />

  const salva = async () => {
    setOk(false)
    const salvato = await esegui(async () => setT(await api.put<Tenant>('/azienda', normalizza(t))))
    if (salvato) {
      setOk(true)
      void ricaricaTenants()
    }
  }

  return (
    <>
    <div className="card">
      {errore && <Alert>{errore}</Alert>}
      {ok && <Alert type="success">Dati salvati</Alert>}
      <p className="muted" style={{ marginTop: 0 }}>
        Codice azienda: <strong>{t.id}</strong>. Questi dati compaiono come cedente/prestatore nelle fatture elettroniche.
        {!puoScrivere && ' Il tuo ruolo consente solo la consultazione.'}
      </p>
      <FormAzienda t={t} setT={setT} solaLettura={!puoScrivere} />
      {puoScrivere && <div className="form-actions"><button className="primary" onClick={salva} disabled={occupato}>Salva</button></div>}
    </div>
    <LogoAzienda puoScrivere={puoScrivere} />
    <ModuliAttivi />
    </>
  )
}

/** Moduli dell'azienda e loro licenza: in sola lettura (li attiva il super-amministratore). */
function ModuliAttivi() {
  const { data: moduli, error, loading } = useApi(() => api.get<LicenzaModulo[]>('/azienda/moduli'))
  return (
    <div className="card">
      <h2>Moduli attivi</h2>
      {error && <Alert>{error}</Alert>}
      {loading && !moduli ? <Loading /> : moduli && (
        <div className="table-wrap">
          <table>
            <thead><tr><th>Modulo</th><th>Stato</th><th>Attivo dal</th><th>Scadenza</th><th>Note</th></tr></thead>
            <tbody>
              {moduli.map((m) => (
                <tr key={m.modulo}>
                  <td>{m.descrizione}</td>
                  <td>
                    {!m.licenziabile ? <Badge>sempre incluso</Badge> : m.utilizzabile ? <Badge color="green">attivo</Badge> : m.attivo ? <Badge color="red">scaduto</Badge> : <Badge>non attivo</Badge>}
                  </td>
                  <td>{data(m.attivoDal)}</td>
                  <td>{data(m.scadenza)}</td>
                  <td className="muted">{m.note}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <p className="muted" style={{ fontSize: '0.8rem', marginBottom: 0 }}>
        Un modulo non attivo non compare nel menu e non si usa con nessun ruolo. Per attivarlo rivolgiti a chi amministra il programma.
      </p>
    </div>
  )
}

/** Licenze dei moduli di un'azienda (super-amministratore): si salvano a parte rispetto ai dati dell'azienda. */
function LicenzeTenant({ id }: { id: string }) {
  const { ricaricaTenants } = useTenant()
  const caricate = useApi(() => api.get<LicenzaModulo[]>(`/admin/tenants/${id}/moduli`), [id])
  const [righe, setRighe] = useState<LicenzaModulo[] | null>(null)
  const [origine, setOrigine] = useState(caricate.data)
  const [messaggio, setMessaggio] = useState<string | null>(null)
  const { occupato, errore, esegui } = useInvio()
  if (caricate.data !== origine) {
    setOrigine(caricate.data)
    setRighe(caricate.data)
  }
  const set = (modulo: string, patch: Partial<LicenzaModulo>) => {
    setMessaggio(null)
    setRighe((r) => r && r.map((x) => (x.modulo === modulo ? { ...x, ...patch } : x)))
  }

  const salva = async () => {
    if (!righe) return
    setMessaggio(null)
    const ok = await esegui(async () => {
      const salvate = await api.put<LicenzaModulo[]>(`/admin/tenants/${id}/moduli`, righe.filter((r) => r.licenziabile).map((r) => ({
        modulo: r.modulo, attivo: r.attivo, attivoDal: r.attivoDal || null, scadenza: r.scadenza || null, note: r.note || null,
      })))
      setRighe(salvate)
      // Il menu dipende dai permessi del profilo, che tengono conto dei moduli attivi
      await ricaricaTenants()
    })
    if (ok) setMessaggio('Moduli salvati')
  }

  return (
    <div style={{ marginTop: 18 }}>
      <h3 style={{ margin: '0 0 8px' }}>Moduli</h3>
      {caricate.error && <Alert>{caricate.error}</Alert>}
      {errore && <Alert>{errore}</Alert>}
      {messaggio && <Alert type="success" onClose={() => setMessaggio(null)}>{messaggio}</Alert>}
      {!righe ? <Loading /> : (
        <table>
          <thead><tr><th>Modulo</th><th>Attivo</th><th>Dal</th><th>Scadenza</th><th>Note</th></tr></thead>
          <tbody>
            {righe.filter((r) => r.licenziabile).map((r) => (
              <tr key={r.modulo}>
                <td>{r.descrizione} {r.attivo && !r.utilizzabile && <Badge color="red">scaduto</Badge>}</td>
                <td><input type="checkbox" aria-label={`Attivo ${r.descrizione}`} checked={r.attivo} onChange={(e) => set(r.modulo, { attivo: e.target.checked })} /></td>
                <td><input type="date" aria-label={`Attivo dal ${r.descrizione}`} value={r.attivoDal ?? ''} onChange={(e) => set(r.modulo, { attivoDal: e.target.value || null })} /></td>
                <td><input type="date" aria-label={`Scadenza ${r.descrizione}`} value={r.scadenza ?? ''} onChange={(e) => set(r.modulo, { scadenza: e.target.value || null })} /></td>
                <td><input value={r.note ?? ''} maxLength={200} aria-label={`Note ${r.descrizione}`} onChange={(e) => set(r.modulo, { note: e.target.value })} /></td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
      <p className="muted" style={{ fontSize: '0.8rem' }}>
        Articoli, clienti e fornitori, Dashboard, Impostazioni azienda e Utenti fanno parte della base e sono sempre attivi.
        Scadenza vuota = senza scadenza.
      </p>
      <div className="form-actions" style={{ marginTop: 0 }}>
        <button onClick={salva} disabled={occupato || !righe}>Salva moduli</button>
      </div>
    </div>
  )
}

const TIPI_LOGO = ['image/png', 'image/jpeg']
const MAX_LOGO = 1024 * 1024

/** Logo dell'azienda: compare in testa alle stampe PDF di offerte, conferme d'ordine, DDT e fatture. */
function LogoAzienda({ puoScrivere }: { puoScrivere: boolean }) {
  const [url, setUrl] = useState<string | null>(null)
  const [caricato, setCaricato] = useState(false)
  const [versione, setVersione] = useState(0)
  const [messaggio, setMessaggio] = useState<string | null>(null)
  const { occupato, errore, setErrore, esegui } = useInvio()
  const scelta = useRef<HTMLInputElement>(null)

  useEffect(() => {
    let annullato = false
    let creato: string | null = null
    api
      .leggiFile('/azienda/logo')
      .then((blob) => {
        if (annullato) return
        creato = blob ? URL.createObjectURL(blob) : null
        setUrl(creato)
        setCaricato(true)
      })
      .catch((e) => {
        if (!annullato) setErrore(messaggioErrore(e))
      })
    return () => {
      annullato = true
      if (creato) URL.revokeObjectURL(creato)
    }
  }, [versione, setErrore])

  const carica = async (file: File | undefined) => {
    if (scelta.current) scelta.current.value = ''
    if (!file) return
    setMessaggio(null)
    // Gli stessi controlli li fa il backend: qui si evita di inviare un file che verrebbe rifiutato
    if (!TIPI_LOGO.includes(file.type)) return setErrore('Il logo deve essere un\'immagine PNG o JPEG.')
    if (file.size > MAX_LOGO) return setErrore('Il logo non può superare 1 MB.')
    let info: { larghezza: number; altezza: number } | null = null
    const ok = await esegui(async () => {
      info = await api.inviaFile<{ larghezza: number; altezza: number }>('/azienda/logo', file)
    })
    if (ok) {
      const i = info as { larghezza: number; altezza: number } | null
      setMessaggio(i ? `Logo caricato (${i.larghezza} × ${i.altezza} pixel)` : 'Logo caricato')
      setVersione((v) => v + 1)
    }
  }

  const elimina = async () => {
    if (!confirm('Eliminare il logo? Le stampe usciranno senza logo.')) return
    setMessaggio(null)
    if (await esegui(() => api.del('/azienda/logo'))) {
      setMessaggio('Logo eliminato')
      setVersione((v) => v + 1)
    }
  }

  return (
    <div className="card">
      <h2>Logo</h2>
      {errore && <Alert onClose={() => setErrore(null)}>{errore}</Alert>}
      {messaggio && <Alert type="success" onClose={() => setMessaggio(null)}>{messaggio}</Alert>}
      <div className="logo-azienda">
        <div className="logo-anteprima">
          {url ? <img src={url} alt="Logo dell'azienda" /> : <span className="muted">{caricato ? 'Nessun logo' : 'Caricamento…'}</span>}
        </div>
        <div>
          <p className="muted" style={{ marginTop: 0 }}>
            Compare in testa alle stampe di offerte, conferme d'ordine, DDT e fatture. Immagine PNG o JPEG, al massimo 1 MB.
          </p>
          {puoScrivere && (
            <div className="form-actions" style={{ justifyContent: 'flex-start', marginTop: 0 }}>
              <input ref={scelta} type="file" accept=".png,.jpg,.jpeg" hidden onChange={(e) => void carica(e.target.files?.[0])} />
              <button className="primary" onClick={() => scelta.current?.click()} disabled={occupato}>
                <Icona nome="carica" /> {url ? 'Sostituisci logo' : 'Carica logo'}
              </button>
              {url && <button className="danger" onClick={elimina} disabled={occupato}>Elimina logo</button>}
            </div>
          )}
        </div>
      </div>
    </div>
  )
}


/** Tutte le aziende (solo super-amministratore): creazione, modifica e disattivazione. */
function GestioneTenant() {
  const { tenants: abilitate, ricaricaTenants, cambiaTenant, tenant } = useTenant()
  const { data: aziende, error, loading, reload } = useApi(() => api.get<Tenant[]>('/admin/tenants'))
  const [modifica, setModifica] = useState<{ t: Tenant; nuovo: boolean } | null>(null)
  const { occupato, errore, setErrore, esegui } = useInvio()
  const apri = (m: { t: Tenant; nuovo: boolean } | null) => {
    setErrore(null)
    setModifica(m)
  }

  const salva = async () => {
    if (!modifica) return
    let creata: Tenant | null = null
    const ok = await esegui(async () => {
      if (modifica.nuovo) creata = await api.post<Tenant>('/admin/tenants', normalizza(modifica.t))
      else await api.put(`/admin/tenants/${modifica.t.id}`, normalizza(modifica.t))
      // Il selettore delle aziende viene dal profilo: va riletto
      await ricaricaTenants()
    })
    if (ok) {
      apri(null)
      reload()
      if (creata) cambiaTenant((creata as Tenant).id)
    }
  }

  return (
    <div className="card">
      <div className="card-header">
        <h2>Tutte le aziende</h2>
        <button className="primary" onClick={() => apri({ t: { id: '', ragioneSociale: '', regimeFiscale: 'RF01', attivo: true }, nuovo: true })}>+ Nuova azienda</button>
      </div>
      <Alert type="info">
        Ogni azienda ha dati completamente separati: anagrafiche, magazzino, fatture e contabilità. Alla creazione vengono predisposti il deposito principale e il piano dei conti.
      </Alert>
      {error && <Alert>{error}</Alert>}
      {loading && !aziende ? <Loading /> : aziende && aziende.length > 0 ? (
        <table>
          <thead><tr><th>Codice</th><th>Ragione sociale</th><th>P.IVA</th><th>Comune</th><th></th></tr></thead>
          <tbody>
            {aziende.map((t) => (
              <tr key={t.id} className="clickable" onClick={() => apri({ t, nuovo: false })}>
                <td><strong>{t.id}</strong></td>
                <td>{t.ragioneSociale}</td>
                <td>{t.partitaIva}</td>
                <td>{t.comune}</td>
                <td onClick={(e) => e.stopPropagation()}>
                  {t.attivo === false ? (
                    <Badge>disattivata</Badge>
                  ) : t.id === tenant ? (
                    <Badge color="green">in uso</Badge>
                  ) : (
                    abilitate.some((a) => a.id === t.id) && <button className="small" onClick={() => cambiaTenant(t.id)}>Passa a questa</button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      ) : <Empty>Nessuna azienda</Empty>}
      {modifica && (
        <Modal title={modifica.nuovo ? 'Nuova azienda' : `Azienda ${modifica.t.id}`} onClose={() => apri(null)} wide>
          {errore && <Alert>{errore}</Alert>}
          <FormAzienda t={modifica.t} setT={(t) => setModifica({ ...modifica, t })} nuovo={modifica.nuovo} />
          {!modifica.nuovo && (
            <label className="check" style={{ marginTop: 14 }}>
              <input type="checkbox" checked={modifica.t.attivo !== false} onChange={(e) => setModifica({ ...modifica, t: { ...modifica.t, attivo: e.target.checked } })} />
              Attiva (se disattivata nessun utente può lavorarci)
            </label>
          )}
          {!modifica.nuovo && <LicenzeTenant id={modifica.t.id} />}
          <div className="form-actions">
            <button onClick={() => apri(null)}>Annulla</button>
            <button className="primary" onClick={salva} disabled={occupato}>{modifica.nuovo ? 'Crea azienda' : 'Salva'}</button>
          </div>
        </Modal>
      )}
    </div>
  )
}
