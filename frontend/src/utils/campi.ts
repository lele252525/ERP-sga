import { useSyncExternalStore } from 'react'

/**
 * Errori di validazione per campo (mappa `errori` della risposta ProblemDetail del backend).
 * Le chiavi sono i nomi interni dei campi dei DTO, anche annidati (`righe[0].quantita`):
 * qui si traducono nelle etichette delle schermate e si tengono i campi da evidenziare.
 */

const ETICHETTE: Record<string, string> = {
  a: 'A',
  accessi: 'Accessi',
  aliquota: 'Aliquota IVA %',
  aliquotaIva: 'Aliquota IVA %',
  alloraComponenteId: 'Componente collegato',
  articoloId: 'Articolo',
  aspettoBeni: 'Aspetto dei beni',
  attiva: 'Attiva',
  attivo: 'Attivo',
  attivoDal: 'Attivo dal',
  attrezzature: 'Attrezzature',
  avere: 'Avere',
  aziendaId: 'Azienda',
  cap: 'CAP',
  categoriaId: 'Categoria',
  causale: 'Causale',
  causaleTrasporto: 'Causale del trasporto',
  clienteId: 'Cliente',
  codice: 'Codice',
  codiceArticolo: 'Codice articolo',
  codiceFiscale: 'Codice fiscale',
  cognome: 'Cognome',
  componenteId: 'Componente',
  comune: 'Comune',
  condizioniPagamento: 'Condizioni',
  configurazione: 'Configurazione',
  contoId: 'Conto',
  contoLiquiditaId: 'Cassa / banca',
  contropartitaId: 'Contropartita (conto)',
  costoOrario: 'Costo orario',
  costoPezzo: 'Costo per pezzo',
  costoUnitario: 'Costo unitario',
  da: 'Da',
  dare: 'Dare',
  data: 'Data',
  dataConsegna: 'Consegna prevista',
  dataDocumento: 'Data documento',
  dataScadenza: 'Scadenza pagamento',
  decimali: 'Decimali',
  denominazione: 'Denominazione',
  depositoId: 'Deposito',
  descrizione: 'Descrizione',
  destinatarioId: 'Destinatario',
  destinazioneCap: 'CAP di destinazione',
  destinazioneComune: 'Comune di destinazione',
  destinazioneDenominazione: 'Destinatario della merce',
  destinazioneIndirizzo: 'Indirizzo di destinazione',
  destinazioneNazione: 'Nazione di destinazione',
  destinazioneProvincia: 'Provincia di destinazione',
  dimensione: 'Grandezza',
  distintaId: 'Distinta base',
  email: 'Email',
  escluse: 'Accessori rifiutati',
  esito: 'Esito',
  famiglia: 'Famiglia',
  fasi: 'Fasi',
  fattore: 'Fattore',
  fatturaCollegataData: 'Data fattura rettificata',
  fatturaCollegataId: 'Fattura rettificata',
  fatturaCollegataNumero: 'Numero fattura rettificata',
  fornitoreId: 'Fornitore',
  iban: 'IBAN',
  imponibile: 'Imponibile',
  importo: 'Importo',
  indirizzo: 'Indirizzo',
  leadTimeGiorni: 'Lead time (giorni)',
  lottoRiordino: 'Lotto di riordino',
  lottoStandard: 'Lotto standard',
  massimo: 'Massimo',
  messaggio: 'Messaggio / motivo',
  minimo: 'Minimo',
  modalitaPagamento: 'Modalità di pagamento',
  modulo: 'Modulo',
  motivo: 'Motivo',
  nazione: 'Nazione',
  nome: 'Nome',
  note: 'Note',
  numeroCivico: 'Numero civico',
  numeroColli: 'N. colli',
  numeroDocumento: 'Numero documento',
  nuovaPassword: 'Nuova password',
  opzionale: 'Accessorio',
  ordine: 'Ordine',
  padreId: 'Categoria superiore',
  parametri: 'Parametri',
  parametro: 'Parametro',
  partitaIva: 'Partita IVA',
  password: 'Password',
  passwordAttuale: 'Password attuale',
  pec: 'PEC',
  pesoLordo: 'Peso lordo',
  pesoNetto: 'Peso netto',
  politicaCosto: 'Politica di costo dei materiali',
  predefinita: 'Predefinita',
  predefinito: 'Predefinito',
  prezzoAcquisto: "Prezzo d'acquisto",
  prezzoUnitario: 'Prezzo unitario',
  prezzoVendita: 'Prezzo di vendita',
  processoId: 'Processo',
  provincia: 'Provincia',
  quantita: 'Quantità',
  quantitaEffettiva: 'Quantità effettiva',
  quantitaRilevata: 'Quantità rilevata',
  ragioneSociale: 'Ragione sociale',
  regimeFiscale: 'Regime fiscale',
  reparto: 'Reparto',
  riferimento: 'Riferimento',
  riferimentoCliente: 'Riferimento del cliente',
  righe: 'Righe',
  ruolo: 'Ruolo',
  scadenza: 'Scadenza',
  scartoPercentuale: 'Scarto %',
  scelte: 'Scelte',
  scontoPercentuale: 'Sconto %',
  scortaMinima: 'Scorta minima',
  seComponenteId: 'Se si sceglie',
  stato: 'Stato',
  telefono: 'Telefono',
  tempoAttrezzaggio: 'Tempo di attrezzaggio',
  tempoCiclo: 'Tempo ciclo',
  terminiConsegna: 'Termini di consegna',
  tipo: 'Tipo',
  unita: 'Unità',
  unitaMisura: 'Unità di misura',
  username: 'Nome utente',
  validaFino: 'Valida fino al',
  variante: 'Variante',
  verso: 'Verso',
  vettore: 'Vettore',
  vincoli: 'Vincoli',
  vista: 'Vista',
}

/** Singolare degli elenchi annidati: righe[2] -> "Riga 3". */
const ELEMENTI: Record<string, string> = { righe: 'Riga', conversioni: 'Conversione', fasi: 'Fase', parametri: 'Parametro', vincoli: 'Vincolo', componenti: 'Componente', voci: 'Voce', ruoli: 'Ruolo' }

/** "dataOraTrasporto" -> "Data ora trasporto", per i campi non presenti nel dizionario. */
const umanizza = (nome: string) => {
  const parole = nome.replace(/([a-z0-9])([A-Z])/g, '$1 $2').toLowerCase()
  return parole.charAt(0).toUpperCase() + parole.slice(1)
}

/** Etichetta leggibile di una chiave d'errore del backend, anche annidata ("righe[0].quantita" -> "Riga 1 · Quantità"). */
export function etichettaCampo(chiave: string): string {
  return chiave
    .split('.')
    .map((parte) => {
      const m = /^(\w+)\[(\d+)\]$/.exec(parte)
      if (m) return `${ELEMENTI[m[1]] ?? ETICHETTE[m[1]] ?? umanizza(m[1])} ${Number(m[2]) + 1}`
      return ETICHETTE[parte] ?? umanizza(parte)
    })
    .join(' · ')
}

/** Confronto tra etichette senza asterisco, testo tra parentesi, maiuscole e spazi. */
const normalizza = (s: string) => s.replace(/\(.*?\)/g, '').replace(/\*/g, '').trim().toLowerCase().replace(/\s+/g, ' ')

/** Messaggio d'errore per il campo: per nome interno (`campo`) oppure per etichetta del Field. */
export function erroreCampo(errori: Record<string, string> | null, campo?: string, etichetta?: string): string | undefined {
  if (!errori) return undefined
  if (campo && errori[campo]) return errori[campo]
  if (!etichetta) return undefined
  const cercata = normalizza(etichetta)
  for (const [chiave, messaggio] of Object.entries(errori)) {
    if (normalizza(etichettaCampo(chiave)) === cercata) return messaggio
  }
  return undefined
}

// ---------------------------------------------------------------- campi errati dell'ultimo invio
// Store minimo (senza provider): lo scrive useInvio quando il backend rifiuta i dati, lo legge Field.
// Ogni invio ha un proprietario: quando il suo form si chiude o va a buon fine, i suoi errori spariscono.

let corrente: { proprietario: object; errori: Record<string, string> } | null = null
const ascoltatori = new Set<() => void>()
const avvisa = () => ascoltatori.forEach((a) => a())

export function segnalaCampi(proprietario: object, errori: Record<string, string> | undefined) {
  if (errori && Object.keys(errori).length > 0) corrente = { proprietario, errori }
  else if (corrente?.proprietario === proprietario) corrente = null
  else return
  avvisa()
}

const iscrivi = (a: () => void) => {
  ascoltatori.add(a)
  return () => void ascoltatori.delete(a)
}
const leggi = () => corrente?.errori ?? null

export const useCampiErrati = () => useSyncExternalStore(iscrivi, leggi)
