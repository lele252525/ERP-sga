import type { ReactNode } from 'react'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router'
import type { Modulo } from './api/types'
import Layout from './components/Layout'
import { Alert, Empty } from './components/ui'
import { AuthProvider, useAuth } from './context/AuthContext'
import { TenantProvider, useTenant } from './context/TenantContext'
import Articoli from './pages/Articoli'
import CambioPasswordObbligatorio from './pages/CambioPassword'
import Contabilita from './pages/Contabilita'
import ElencoDdt, { DdtEditor } from './pages/Ddt'
import Dashboard from './pages/Dashboard'
import DistintaDettaglio from './pages/DistintaDettaglio'
import OrdiniProduzione, { OrdineProduzioneDettaglio } from './pages/OrdiniProduzione'
import PianoFabbisogni from './pages/PianoFabbisogni'
import UnitaMisura from './pages/UnitaMisura'
import CategorieArticoli from './pages/CategorieArticoli'
import DistinteBase from './pages/DistinteBase'
import FatturaEditor from './pages/FatturaEditor'
import Fatture from './pages/Fatture'
import FattureAcquisto from './pages/FattureAcquisto'
import Impostazioni from './pages/Impostazioni'
import Login from './pages/Login'
import Magazzino from './pages/Magazzino'
import Offerte, { OffertaEditor } from './pages/Offerte'
import OrdiniClienti, { OrdineEditor } from './pages/OrdiniClienti'
import PrimaNota from './pages/PrimaNota'
import Processi from './pages/Processi'
import RegistroAttivita from './pages/RegistroAttivita'
import Soggetti from './pages/Soggetti'
import Utenti from './pages/Utenti'
import { MENU } from './utils/moduli'

/** Pagina accessibile solo se il ruolo può almeno consultare il modulo. */
function Protetta({ modulo, children }: { modulo: Modulo; children: ReactNode }) {
  const { permesso } = useTenant()
  if (permesso(modulo) !== 'NESSUNO') return children
  // Dashboard non consentita: si apre il primo modulo disponibile
  if (modulo === 'DASHBOARD') {
    const prima = MENU.flatMap((g) => g.voci).find((v) => v.modulo !== 'DASHBOARD' && permesso(v.modulo) !== 'NESSUNO')
    if (prima) return <Navigate to={prima.percorso} replace />
  }
  return <Alert type="warning">Il tuo ruolo non consente l'accesso a questa sezione. Se ti serve, chiedi all'amministratore.</Alert>
}

function Gestionale() {
  return (
    <TenantProvider>
      <BrowserRouter>
        <Routes>
          <Route element={<Layout />}>
            <Route index element={<Protetta modulo="DASHBOARD"><Dashboard /></Protetta>} />
            <Route path="articoli" element={<Protetta modulo="ARTICOLI"><Articoli /></Protetta>} />
            <Route path="categorie-articoli" element={<Protetta modulo="ARTICOLI"><CategorieArticoli /></Protetta>} />
            <Route path="unita-misura" element={<Protetta modulo="ARTICOLI"><UnitaMisura /></Protetta>} />
            <Route path="soggetti" element={<Protetta modulo="CLIENTI_FORNITORI"><Soggetti /></Protetta>} />
            <Route path="distinte-base" element={<Protetta modulo="DISTINTA_BASE"><DistinteBase /></Protetta>} />
            <Route path="distinte-base/:id" element={<Protetta modulo="DISTINTA_BASE"><DistintaDettaglio /></Protetta>} />
            <Route path="piano-fabbisogni" element={<Protetta modulo="DISTINTA_BASE"><PianoFabbisogni /></Protetta>} />
            <Route path="produzione" element={<Protetta modulo="PRODUZIONE"><OrdiniProduzione /></Protetta>} />
            <Route path="produzione/:id" element={<Protetta modulo="PRODUZIONE"><OrdineProduzioneDettaglio /></Protetta>} />
            <Route path="processi" element={<Protetta modulo="PROCESSI"><Processi /></Protetta>} />
            <Route path="magazzino" element={<Protetta modulo="MAGAZZINO"><Magazzino /></Protetta>} />
            <Route path="offerte" element={<Protetta modulo="VENDITE"><Offerte /></Protetta>} />
            <Route path="offerte/:id" element={<Protetta modulo="VENDITE"><OffertaEditor /></Protetta>} />
            <Route path="ordini-clienti" element={<Protetta modulo="VENDITE"><OrdiniClienti /></Protetta>} />
            <Route path="ordini-clienti/:id" element={<Protetta modulo="VENDITE"><OrdineEditor /></Protetta>} />
            <Route path="ddt" element={<Protetta modulo="DDT"><ElencoDdt /></Protetta>} />
            <Route path="ddt/:id" element={<Protetta modulo="DDT"><DdtEditor /></Protetta>} />
            <Route path="fatture" element={<Protetta modulo="FATTURAZIONE"><Fatture /></Protetta>} />
            <Route path="fatture/:id" element={<Protetta modulo="FATTURAZIONE"><FatturaEditor /></Protetta>} />
            <Route path="prima-nota" element={<Protetta modulo="CONTABILITA"><PrimaNota /></Protetta>} />
            <Route path="fatture-acquisto" element={<Protetta modulo="CONTABILITA"><FattureAcquisto /></Protetta>} />
            <Route path="contabilita" element={<Protetta modulo="CONTABILITA"><Contabilita /></Protetta>} />
            <Route path="impostazioni" element={<Protetta modulo="AZIENDA"><Impostazioni /></Protetta>} />
            <Route path="utenti" element={<Protetta modulo="UTENTI"><Utenti /></Protetta>} />
            <Route path="registro-attivita" element={<Protetta modulo="UTENTI"><RegistroAttivita /></Protetta>} />
            <Route path="*" element={<Empty>Pagina non trovata</Empty>} />
          </Route>
        </Routes>
      </BrowserRouter>
    </TenantProvider>
  )
}

/** Accesso: login, cambio password obbligatorio oppure gestionale. */
function Ingresso() {
  const { stato, cambioPasswordObbligatorio } = useAuth()
  if (stato === 'verifica') return <div className="schermata-centrale">Caricamento…</div>
  if (stato === 'anonimo') return <Login />
  if (cambioPasswordObbligatorio) return <CambioPasswordObbligatorio />
  return <Gestionale />
}

export default function App() {
  return (
    <AuthProvider>
      <Ingresso />
    </AuthProvider>
  )
}
