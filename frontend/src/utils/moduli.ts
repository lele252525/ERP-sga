import type { Modulo } from '../api/types'

/** Voce del menu con il modulo che ne regola l'accesso (permesso almeno LETTURA). */
export interface VoceMenu {
  percorso: string
  etichetta: string
  modulo: Modulo
}

export const MENU: { gruppo: string; voci: VoceMenu[] }[] = [
  { gruppo: '', voci: [{ percorso: '/', etichetta: 'Dashboard', modulo: 'DASHBOARD' }] },
  {
    gruppo: 'Anagrafiche',
    voci: [
      { percorso: '/articoli', etichetta: 'Articoli', modulo: 'ARTICOLI' },
      { percorso: '/categorie-articoli', etichetta: 'Categorie articoli', modulo: 'ARTICOLI' },
      { percorso: '/unita-misura', etichetta: 'Unità di misura', modulo: 'ARTICOLI' },
      { percorso: '/soggetti', etichetta: 'Clienti e fornitori', modulo: 'CLIENTI_FORNITORI' },
    ],
  },
  {
    gruppo: 'Produzione',
    voci: [
      { percorso: '/distinte-base', etichetta: 'Distinta base', modulo: 'DISTINTA_BASE' },
      { percorso: '/produzione', etichetta: 'Ordini di produzione', modulo: 'PRODUZIONE' },
      { percorso: '/piano-fabbisogni', etichetta: 'Piano fabbisogni', modulo: 'DISTINTA_BASE' },
      { percorso: '/processi', etichetta: 'Processi', modulo: 'PROCESSI' },
    ],
  },
  { gruppo: 'Magazzino', voci: [{ percorso: '/magazzino', etichetta: 'Controllo magazzino', modulo: 'MAGAZZINO' }] },
  {
    gruppo: 'Vendite',
    voci: [
      { percorso: '/offerte', etichetta: 'Offerte', modulo: 'VENDITE' },
      { percorso: '/ordini-clienti', etichetta: 'Ordini clienti', modulo: 'VENDITE' },
      { percorso: '/ddt', etichetta: 'DDT', modulo: 'DDT' },
      { percorso: '/fatture', etichetta: 'Fatturazione elettronica', modulo: 'FATTURAZIONE' },
    ],
  },
  {
    gruppo: 'Amministrazione',
    voci: [
      { percorso: '/prima-nota', etichetta: 'Prima nota', modulo: 'CONTABILITA' },
      { percorso: '/fatture-acquisto', etichetta: "Fatture d'acquisto", modulo: 'CONTABILITA' },
      { percorso: '/contabilita', etichetta: 'Contabilità', modulo: 'CONTABILITA' },
    ],
  },
  {
    gruppo: 'Sistema',
    voci: [
      { percorso: '/impostazioni', etichetta: 'Impostazioni azienda', modulo: 'AZIENDA' },
      { percorso: '/utenti', etichetta: 'Utenti', modulo: 'UTENTI' },
      { percorso: '/registro-attivita', etichetta: 'Registro attività', modulo: 'UTENTI' },
    ],
  },
]
