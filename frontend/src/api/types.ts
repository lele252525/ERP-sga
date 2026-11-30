// Tipi che rispecchiano i DTO del backend (it.sga.*Dto)

export type Id = number

// ---------------------------------------------------------------- tenant
export interface Tenant {
  id: string
  ragioneSociale: string
  partitaIva?: string | null
  codiceFiscale?: string | null
  regimeFiscale?: string | null
  indirizzo?: string | null
  numeroCivico?: string | null
  cap?: string | null
  comune?: string | null
  provincia?: string | null
  nazione?: string | null
  email?: string | null
  pec?: string | null
  telefono?: string | null
  iban?: string | null
  attivo?: boolean
  /** Costo dei materiali nei calcoli delle distinte; null in PUT = invariata */
  politicaCosto?: PoliticaCosto | null
}

export type PoliticaCosto = 'ANAGRAFICA' | 'ULTIMO_ACQUISTO' | 'MEDIO_PONDERATO'

/** Licenza di un modulo per l'azienda (GET /azienda/moduli). */
export interface LicenzaModulo {
  modulo: Modulo
  descrizione: string
  licenziabile: boolean
  attivo: boolean
  attivoDal?: string | null
  scadenza?: string | null
  note?: string | null
  utilizzabile: boolean
}

// ---------------------------------------------------------------- anagrafiche

export type DimensioneUnita = 'PEZZI' | 'MASSA' | 'LUNGHEZZA' | 'AREA' | 'VOLUME' | 'TEMPO' | 'ALTRO'

export interface UnitaMisura {
  id?: Id
  codice: string
  descrizione: string
  dimensione: DimensioneUnita
  /** Decimali ammessi nelle quantità (0-4) */
  decimali: number
  attivo: boolean
}

/** Conversione generale: 1 da = fattore a (es. KG -> G = 1000). */
export interface ConversioneUnita {
  da: string
  a: string
  fattore: number
}

/** Conversione propria dell'articolo: 1 unita = fattore unità base (es. 1 CF = 12 PZ). */
export interface ConversioneArticolo {
  unita: string
  fattore: number
  note?: string | null
}

export interface ConversioniArticolo {
  articoloId: Id
  unitaBase: string
  conversioni: ConversioneArticolo[]
}

/** Lavorazione: interna (costo orario) o esterna presso terzisti (costo per pezzo). ProcessoDto. */
export interface Processo {
  id?: Id
  codice: string
  descrizione: string
  reparto?: string | null
  esterno: boolean
  costoOrario: number
  costoPezzo: number
  attivo: boolean
  note?: string | null
}

/** FITTIZIO: codice di pianificazione (famiglia, prodotto medio, modulo); mai gestito a magazzino */
export type TipoArticolo = 'MATERIA_PRIMA' | 'SEMILAVORATO' | 'PRODOTTO_FINITO' | 'MERCE' | 'SERVIZIO' | 'FITTIZIO'

export interface Articolo {
  id?: Id
  codice: string
  descrizione: string
  tipo: TipoArticolo
  unitaMisura: string
  prezzoAcquisto: number
  prezzoVendita: number
  aliquotaIva: number | null
  naturaIva?: string | null
  scortaMinima: number
  gestitoAMagazzino: boolean
  attivo: boolean
  note?: string | null
  /** Salvata maiuscola. Attenzione: null nel PUT la azzera, rimandare sempre il valore letto */
  famiglia?: string | null
  leadTimeGiorni?: number | null
  /** 0 = nessun arrotondamento degli ordini suggeriti */
  lottoRiordino?: number | null
  /** Fornitore abituale (FORNITORE o CLIENTE_FORNITORE). null nel PUT lo azzera */
  fornitoreId?: Id | null
  /** Sola lettura */
  fornitoreNome?: string | null
  /** Categoria di qualsiasi livello; null = senza categoria (anche nel PUT: rimandare sempre il valore letto) */
  categoriaId?: Id | null
  /** Sola lettura: "Materie prime › Legno" */
  categoriaPercorso?: string | null
  macroCategoriaId?: Id | null
  macroCategoria?: string | null
}

/** Nodo dell'albero delle categorie articoli: livello 1 = macro categoria, fino a 5 livelli */
export interface CategoriaArticolo {
  id: Id
  codice: string
  descrizione: string
  padreId: Id | null
  livello: number
  ordine: number
  attiva: boolean
  /** Attiva lei e tutte quelle sopra: si può assegnare agli articoli */
  usabile: boolean
  note?: string | null
  /** Articoli assegnati direttamente / in tutto il ramo */
  numeroArticoli: number
  numeroArticoliTotali: number
  figli: CategoriaArticolo[]
}

/** Voce dell'elenco piatto (in ordine di albero) per le tendine */
export interface VoceCategoria {
  id: Id
  codice: string
  descrizione: string
  padreId: Id | null
  livello: number
  percorso: string
  macroCategoriaId: Id
  attiva: boolean
  usabile: boolean
}

/** Scrittura di una categoria: padreId null = macro categoria; cambiando padreId si sposta tutto il ramo */
export interface CategoriaModifica {
  id?: Id
  codice: string
  descrizione: string
  padreId: Id | null
  /** 0-9999, ordine tra fratelli (a parità vale il codice) */
  ordine: number
  attiva: boolean
  note?: string | null
}

/** Voce dei costi per categoria: macro categorie (dettaglio = categorie assegnate, descrizione = percorso) */
export interface CostoCategoria {
  /** null = "Senza categoria" */
  categoriaId: Id | null
  codice?: string | null
  descrizione: string
  numeroMateriali: number
  costo: number
  /** Sul costo dei materiali */
  percentuale: number
  dettaglio: CostoCategoria[]
}

export type TipoSoggetto = 'CLIENTE' | 'FORNITORE' | 'CLIENTE_FORNITORE'

export interface Soggetto {
  id?: Id
  tipo: TipoSoggetto
  denominazione?: string | null
  nome?: string | null
  cognome?: string | null
  partitaIva?: string | null
  codiceFiscale?: string | null
  indirizzo?: string | null
  numeroCivico?: string | null
  cap?: string | null
  comune?: string | null
  provincia?: string | null
  nazione?: string | null
  codiceDestinatario?: string | null
  pec?: string | null
  email?: string | null
  telefono?: string | null
  iban?: string | null
  attivo?: boolean
  note?: string | null
  nomeVisualizzato?: string
}

// ---------------------------------------------------------------- distinta base
export interface DistintaSintesi {
  id: Id
  articoloId: Id
  articoloCodice: string
  articoloDescrizione: string
  articoloTipo: TipoArticolo
  versione: number
  descrizione?: string | null
  attiva: boolean
  numeroComponenti: number
  numeroFasi: number
  stato: StatoDistinta
  /** Distinta di un codice fittizio */
  pianificazione?: boolean
  /** Ha varianti, accessori facoltativi o parametri */
  configurabile?: boolean
  /** Categoria dell'articolo (percorso) */
  categoriaId?: Id | null
  categoria?: string | null
  macroCategoriaId?: Id | null
}

/** Distinta combinata: la riga vale per entrambe le viste, solo per la tecnica o solo per la produzione */
export type VistaDistinta = 'TUTTE' | 'TECNICA' | 'PRODUZIONE'
export type TipoVincolo = 'ESCLUDE' | 'RICHIEDE'

/** Parametro numerico del configuratore: moltiplica la quantità delle righe che lo indicano */
export interface ParametroDistinta {
  id?: Id
  codice: string
  descrizione?: string | null
  unitaMisura?: string | null
  minimo?: number | null
  massimo?: number | null
  predefinito?: number | null
}

/** Vincolo tra due componenti condizionati (alternative di varianti o accessori) della stessa distinta */
export interface VincoloDistinta {
  id?: Id
  tipo: TipoVincolo
  seComponenteId: Id | null
  seCodice?: string
  alloraComponenteId: Id | null
  alloraCodice?: string
  note?: string | null
}

/** Solo la bozza si modifica; una sola versione per articolo è rilasciata (in uso). */
export type StatoDistinta = 'BOZZA' | 'RILASCIATA' | 'OBSOLETA'

export interface DistintaRiga {
  id?: Id
  componenteId: Id | null
  componenteCodice?: string
  componenteDescrizione?: string
  componenteTipo?: TipoArticolo
  /** Unità della quantità della riga: vuota = unità base del componente */
  unitaMisura?: string | null
  posizione?: number | null
  quantita: number
  scartoPercentuale: number
  note?: string | null
  costoUnitario?: number
  haDistinta?: boolean
  /** Sola lettura: unità base per 1 unità della riga, quantità in unità base (senza scarto), unità base */
  fattoreConversione?: number
  quantitaBase?: number
  unitaBase?: string
  /** Default TUTTE */
  vista?: VistaDistinta | null
  /** Gruppo di alternative (es. COLORE), salvato maiuscolo: si sceglie una sola riga del gruppo */
  variante?: string | null
  /** Accessorio facoltativo (non insieme a variante) */
  opzionale?: boolean | null
  /** Alternativa proposta del gruppo, o accessorio incluso di default */
  predefinita?: boolean | null
  /** Codice del parametro che moltiplica la quantità */
  parametro?: string | null
  /** Sola lettura: componente non gestito a magazzino con distinta attiva */
  fantasma?: boolean
  /** Sola lettura: categoria del componente (percorso) */
  componenteCategoriaId?: Id | null
  componenteCategoria?: string | null
}

/** Fase del ciclo di lavorazione. Tempi in minuti: attrezzaggio per lotto, ciclo per pezzo. DistintaBaseDto.Fase */
export interface DistintaFase {
  id?: Id
  posizione?: number | null
  processoId: Id | null
  processoCodice?: string
  processoDescrizione?: string
  reparto?: string | null
  esterno?: boolean
  descrizione?: string | null
  tempoAttrezzaggio: number
  tempoCiclo: number
  note?: string | null
  /** Materiali accessori: utensili, maschere, stampi */
  attrezzature?: string | null
}

/**
 * Dettaglio della distinta. In scrittura `fasi` assente/null lascia invariato il ciclo, `[]` lo svuota.
 * I costi (sola lettura) sono per 1 unità, calcolati sul lotto standard.
 */
export interface Distinta {
  id?: Id
  articoloId: Id | null
  articoloCodice?: string
  articoloDescrizione?: string
  versione?: number
  descrizione?: string | null
  attiva?: boolean
  note?: string | null
  lottoStandard: number | null
  righe: DistintaRiga[]
  fasi?: DistintaFase[]
  costoMateriali?: number
  costoLavorazioni?: number
  costoStandard?: number
  /** minuti per pezzo */
  tempoPerPezzo?: number
  /** Sola lettura: si cambia con rilascio e nuova versione */
  stato?: StatoDistinta
  rilasciataIl?: string | null
  rilasciataDa?: string | null
  /** In scrittura assente/null lascia invariati parametri e vincoli */
  parametri?: ParametroDistinta[]
  vincoli?: VincoloDistinta[]
  /** Sola lettura */
  pianificazione?: boolean
  configurabile?: boolean
}

/**
 * Nodo dell'esplosione. costoUnitario comprende materiali e lavorazioni dei livelli sottostanti;
 * costoLavorazioni e tempoLavorazioni (minuti) riguardano solo le fasi di questo nodo, per la sua quantità totale.
 */
export interface NodoEsplosione {
  articoloId: Id
  codice: string
  descrizione: string
  tipo: TipoArticolo
  unitaMisura: string
  livello: number
  quantitaPerPadre: number
  quantitaTotale: number
  costoUnitario: number
  costoTotale: number
  costoLavorazioni: number
  tempoLavorazioni: number
  componenti: NodoEsplosione[]
  /** Riga di distinta da cui deriva (null per la radice) */
  rigaId?: Id | null
  fantasma?: boolean
  /** Dipende da una scelta di configurazione */
  condizionata?: boolean
  variante?: string | null
  vista?: VistaDistinta | null
  leadTimeGiorni?: number
  /** Giorni prima della consegna in cui avviare o ordinare il codice */
  inizioGiorni?: number
  categoriaId?: Id | null
  categoria?: string | null
}

/** Fase calcolata per una quantità (righe delle tab Costi e Tempi). Tempi in minuti, costi in euro. */
export interface Lavorazione {
  /** 0 = articolo della distinta, 1+ = semilavorati dei livelli inferiori */
  livello: number
  articoloId: Id
  articoloCodice: string
  articoloDescrizione: string
  faseId: Id
  posizione: number
  processoId: Id
  processoCodice: string
  processoDescrizione: string
  reparto?: string | null
  esterno: boolean
  descrizione?: string | null
  quantita: number
  tempoAttrezzaggio: number
  tempoCiclo: number
  tempoTotale: number
  costoOrario: number
  costoPezzo: number
  costo: number
}

/** Materiale d'acquisto (foglia dell'esplosione), aggregato su tutti i livelli. */
export interface VoceMateriale {
  articoloId: Id
  codice: string
  descrizione: string
  unitaMisura: string
  quantita: number
  costoUnitario: number
  costoTotale: number
  categoriaId?: Id | null
  categoria?: string | null
  macroCategoriaId?: Id | null
  macroCategoria?: string | null
}

export interface AnalisiCosti {
  distintaId: Id
  quantita: number
  lottoStandard: number
  costoMateriali: number
  costoLavorazioniInterne: number
  costoLavorazioniEsterne: number
  costoLavorazioni: number
  costoTotale: number
  costoUnitario: number
  materiali: VoceMateriale[]
  lavorazioni: Lavorazione[]
  /** Costo dei materiali per macro categoria, ordinate per costo; "Senza categoria" in fondo */
  categorie?: CostoCategoria[]
}

/** Tempi per reparto (reparto null = processi senza reparto). Minuti. */
export interface TempoReparto {
  reparto?: string | null
  tempoAttrezzaggio: number
  tempoCiclo: number
  tempoTotale: number
}

/** Contenuto di lavoro (minuti), somma di tutte le fasi di tutti i livelli: non è il tempo di attraversamento. */
export interface AnalisiTempi {
  distintaId: Id
  quantita: number
  lottoStandard: number
  tempoAttrezzaggio: number
  tempoCiclo: number
  tempoTotale: number
  tempoPerPezzo: number
  reparti: TempoReparto[]
  lavorazioni: Lavorazione[]
}

export interface Esplosione {
  distintaId: Id
  quantita: number
  radice: NodoEsplosione
  vista?: VistaDistinta
  /** Scelte applicate (vuota se la distinta non è configurabile) */
  configurazione?: string | null
  leadTimeCumulativo?: number
  /** Struttura con tutte le alternative (solo consultazione) */
  completa?: boolean
}

/** Cosa fare di un codice nella pianificazione */
export type AzioneCodice = 'PRODURRE' | 'ACQUISTARE' | 'FANTASMA' | 'PIANIFICAZIONE'

export interface VoceRiepilogo {
  articoloId: Id
  codice: string
  descrizione: string
  tipo: TipoArticolo
  unitaMisura: string
  livello: number
  quantita: number
  azione: AzioneCodice
  leadTimeGiorni: number
  inizioGiorni: number
  categoriaId?: Id | null
  categoria?: string | null
}

/** Esplosione riepilogativa: ogni codice una volta, con quantità totale e livello più basso */
export interface Riepilogo {
  distintaId: Id
  articoloId: Id
  articoloCodice: string
  quantita: number
  vista: VistaDistinta
  profondita: number
  struttura: 'A_PETTINE' | 'COMPLESSA'
  leadTimeCumulativo: number
  codici: VoceRiepilogo[]
  profilo: { livello: number; numeroCodici: number }[]
}

/** Alternativa di un gruppo o accessorio proposto dal configuratore */
export interface Opzione {
  rigaId: Id
  componenteId: Id
  codice: string
  descrizione: string
  quantita: number
  unitaMisura: string
  predefinita: boolean
}

/** Questionario del configuratore su tutti i livelli */
export interface OpzioniConfigurazione {
  distintaId: Id
  gruppi: { distintaId: Id; articoloCodice: string; nome: string; alternative: Opzione[] }[]
  facoltative: { distintaId: Id; articoloCodice: string; opzione: Opzione }[]
  parametri: { distintaId: Id; articoloCodice: string; parametro: ParametroDistinta }[]
  vincoli: VincoloDistinta[]
}

/** Scelte di configurazione: righe scelte, accessori rifiutati, valori dei parametri. Quello che manca è predefinito */
export interface RichiestaConfigurazione {
  scelte: Id[]
  escluse: Id[]
  parametri: Record<string, number>
}

export interface Configurato {
  distintaId: Id
  quantita: number
  descrizione: string
  radice: NodoEsplosione
  costoMateriali: number
  costoLavorazioni: number
  costoUnitario: number
  costoTotale: number
  leadTimeCumulativo: number
}

/** Livello di un codice (low-level code): il più basso tra tutti i suoi impieghi */
export interface LivelloArticolo {
  articoloId: Id
  codice: string
  descrizione: string
  tipo: TipoArticolo
  livello: number
  haDistinta: boolean
  fantasma: boolean
  numeroPadri: number
}

/** Implosione multilivello: quanto del componente c'è in 1 unità di ogni padre */
export interface Implosione {
  articoloId: Id
  codice: string
  descrizione: string
  livello: number
  impieghi: {
    articoloId: Id
    codice: string
    descrizione: string
    tipo: TipoArticolo
    livello: number
    quantita: number
    diretto: boolean
    condizionata: boolean
    distintaId: Id
    versione: number
  }[]
}

/** Prima di eliminare un codice: dove è usato e componenti usati solo da lui */
export interface AnalisiEliminazione {
  articoloId: Id
  codice: string
  descrizione: string
  impieghi: Impiego[]
  esclusivi: {
    articoloId: Id
    codice: string
    descrizione: string
    tipo: TipoArticolo
    unitaMisura: string
    livello: number
    quantita: number
    giacenza: number
    haDistinta: boolean
  }[]
}

/** Distinte in uso con gli stessi componenti e le stesse quantità */
export interface GruppoDuplicati {
  numeroComponenti: number
  distinte: { distintaId: Id; articoloId: Id; codice: string; descrizione: string; versione: number }[]
}

export interface FabbisognoPiano {
  articoloId: Id
  codice: string
  descrizione: string
  tipo: TipoArticolo
  unitaMisura: string
  famiglia?: string | null
  livello: number
  lordo: number
  /** null per fantasmi e fittizi */
  giacenza?: number | null
  impegnato?: number | null
  scorta?: number | null
  disponibile?: number | null
  netto: number
  lotto?: number | null
  ordineSuggerito?: number | null
  azione: AzioneCodice
  leadTimeGiorni: number
  fornitoreId?: Id | null
  fornitoreNome?: string | null
  categoriaId?: Id | null
  categoria?: string | null
}

export interface PianoFabbisogni {
  depositoId?: Id | null
  netto: boolean
  righe: FabbisognoPiano[]
}

export interface Fabbisogno {
  articoloId: Id
  codice: string
  descrizione: string
  unitaMisura: string
  fabbisogno: number
  giacenza: number
  mancante: number
  /** Già impegnato da ordini clienti e di produzione nello stesso ambito */
  impegnato?: number
}

export interface AnalisiFabbisogni {
  quantita: number
  depositoId?: Id | null
  producibile: boolean
  componentiDiretti: Fabbisogno[]
  materiePrime: Fabbisogno[]
}

export interface EsitoProduzione {
  articoloId: Id
  articoloCodice: string
  quantitaProdotta: number
  costoUnitario: number
  movimentiGenerati: number
  ordineProduzioneId?: Id | null
  /** es. "3/2026" */
  numeroOrdine?: string | null
}

export interface Impiego {
  distintaId: Id
  articoloId: Id
  articoloCodice: string
  articoloDescrizione: string
  versione: number
  attiva: boolean
  quantita: number
  stato?: StatoDistinta
}

// ---------------------------------------------------------------- magazzino
export type TipoMovimento = 'CARICO' | 'SCARICO'
export type CausaleMovimento =
  | 'ACQUISTO'
  | 'VENDITA'
  | 'PRODUZIONE_CARICO'
  | 'PRODUZIONE_SCARICO'
  | 'RETTIFICA_INVENTARIALE'
  | 'RESO_CLIENTE'
  | 'RESO_FORNITORE'
  | 'TRASFERIMENTO'
  | 'GIACENZA_INIZIALE'
  | 'ALTRO'

export interface Deposito {
  id?: Id
  codice: string
  descrizione: string
  predefinito?: boolean
  attivo?: boolean
}

export interface Movimento {
  id: Id
  data: string
  articoloId: Id
  articoloCodice: string
  articoloDescrizione: string
  unitaMisura: string
  depositoId: Id
  depositoCodice: string
  tipo: TipoMovimento
  causale: CausaleMovimento
  quantita: number
  costoUnitario?: number | null
  riferimento?: string | null
  fatturaId?: Id | null
  note?: string | null
  /** Movimento generato da un DDT: non si storna a mano */
  ddtId?: Id | null
  ordineProduzioneId?: Id | null
  /** Movimento annullato da questo storno */
  stornoDiId?: Id | null
  /** Storno che annulla questo movimento */
  stornatoDaId?: Id | null
  /** Costo medio ponderato dell'articolo dopo il movimento */
  costoMedioDopo?: number | null
}

export interface Giacenza {
  articoloId: Id
  codice: string
  descrizione: string
  tipo: TipoArticolo
  unitaMisura: string
  giacenza: number
  scortaMinima: number
  sottoScorta: boolean
  /** Impegnato nel deposito (o in tutti): ordini clienti aperti e ordini di produzione in bozza */
  impegnato?: number
  /** Giacenza meno impegnato */
  disponibile?: number
  /** Costo di valorizzazione: costo medio ponderato, o prezzo d'acquisto se manca */
  costoUnitario: number
  valore: number
  costoMedio?: number | null
  ultimoCostoAcquisto?: number | null
}

export type FonteImpegno = 'ORDINE_CLIENTE' | 'ORDINE_PRODUZIONE'

/** Merce impegnata in un deposito da un documento. */
export interface Impegno {
  id: Id
  articoloId: Id
  articoloCodice: string
  articoloDescrizione: string
  unitaMisura: string
  depositoId: Id
  depositoCodice: string
  quantita: number
  fonteTipo: FonteImpegno
  fonteId: Id
  fonteRigaId?: Id | null
  dataPrevista?: string | null
  riferimento?: string | null
}

/** Dato derivato che non coincide con i movimenti (depositoId null = tutti i depositi). Lista vuota = tutto coerente. */
export interface DifferenzaMagazzino {
  articoloId: Id
  codice: string
  depositoId?: Id | null
  registrato: number
  calcolato: number
}

// ---------------------------------------------------------------- ordini di produzione
export type StatoOrdineProduzione = 'BOZZA' | 'CONFERMATO' | 'STORNATO'

export interface OrdineProduzioneSintesi {
  id: Id
  numero: string
  data: string
  articoloId: Id
  articoloCodice: string
  articoloDescrizione: string
  unitaMisura: string
  distintaId: Id
  distintaVersione: number
  quantita: number
  depositoId: Id
  depositoCodice: string
  stato: StatoOrdineProduzione
  costoStandard?: number | null
  costoUnitario?: number | null
  /** Scelte di configurazione leggibili (null se la distinta non è configurabile) */
  configurazione?: string | null
}

/** Materiale dell'ordine (unità base). giacenza: del deposito dell'ordine, solo in bozza. */
export interface RigaOrdineProduzione {
  id: Id
  posizione: number
  distintaRigaId?: Id | null
  articoloId: Id
  articoloCodice: string
  articoloDescrizione: string
  unitaMisura: string
  quantitaPrevista: number
  quantitaEffettiva: number
  note?: string | null
  giacenza?: number | null
}

export interface OrdineProduzione extends OrdineProduzioneSintesi {
  note?: string | null
  costoMateriali?: number | null
  costoLavorazioni?: number | null
  confermatoIl?: string | null
  confermatoDa?: string | null
  stornatoIl?: string | null
  stornatoDa?: string | null
  motivoStorno?: string | null
  righe: RigaOrdineProduzione[]
  movimenti: Movimento[]
}

// ---------------------------------------------------------------- fatturazione
export type TipoDocumento = 'TD01' | 'TD04' | 'TD05' | 'TD24' | 'TD25'
export type StatoFattura = 'BOZZA' | 'EMESSA' | 'INVIATA' | 'CONSEGNATA' | 'NON_CONSEGNATA' | 'SCARTATA'

export interface FatturaSintesi {
  id: Id
  tipoDocumento: TipoDocumento
  numero?: string | null
  data: string
  clienteId: Id
  cliente: string
  stato: StatoFattura
  imponibile: number
  iva: number
  totale: number
  incassato: number
  residuo: number
  dataScadenza?: string | null
}

export interface FatturaRiga {
  id?: Id
  numeroLinea?: number
  articoloId?: Id | null
  codiceArticolo?: string | null
  descrizione: string
  quantita: number
  unitaMisura?: string | null
  prezzoUnitario: number
  scontoPercentuale: number
  aliquotaIva: number | null
  natura?: string | null
  prezzoTotale?: number
  /** Riga generata da un ordine o da un DDT: da rimandare così com'è nella PUT */
  ordineRigaId?: Id | null
  ddtRigaId?: Id | null
  /** Sola lettura, es. "DDT 5/2026" */
  riferimentoDdt?: string | null
  dataDdt?: string | null
}

export interface Riepilogo {
  aliquota: number
  natura?: string | null
  imponibile: number
  imposta: number
}

export interface Fattura {
  id?: Id
  tipoDocumento: TipoDocumento
  anno?: number | null
  numero?: number | null
  numeroCompleto?: string | null
  data: string
  clienteId: Id | null
  cliente?: string
  stato?: StatoFattura
  causale?: string | null
  /** Note di credito e di debito (TD04/TD05): fattura rettificata del gestionale... */
  fatturaCollegataId?: Id | null
  /** ...oppure numero e data di una fattura non presente nel programma (con l'id si compilano da soli) */
  fatturaCollegataNumero?: string | null
  fatturaCollegataData?: string | null
  condizioniPagamento: string
  modalitaPagamento: string
  dataScadenza?: string | null
  scaricaMagazzino: boolean
  depositoId?: Id | null
  note?: string | null
  righe: FatturaRiga[]
  riepilogoIva?: Riepilogo[]
  imponibileTotale?: number
  ivaTotale?: number
  totale?: number
  incassato?: number
  progressivoInvio?: string | null
  nomeFileXml?: string | null
  dataEmissione?: string | null
  dataInvio?: string | null
  identificativoSdi?: string | null
  esitoSdi?: string | null
}

// ---------------------------------------------------------------- contabilità
export type TipoConto = 'ATTIVITA' | 'PASSIVITA' | 'PATRIMONIO_NETTO' | 'COSTO' | 'RICAVO'
export type CausaleContabile =
  | 'FATTURA_VENDITA'
  | 'NOTA_CREDITO_VENDITA'
  | 'FATTURA_ACQUISTO'
  | 'INCASSO'
  | 'PAGAMENTO'
  | 'GIROCONTO'
  | 'GENERICA'

export interface Conto {
  id?: Id
  codice: string
  descrizione: string
  tipo: TipoConto
  liquidita?: boolean
  ruoloSistema?: string | null
  attivo?: boolean
}

export interface RigaRegistrazione {
  id?: Id
  contoId: Id | null
  contoCodice?: string
  contoDescrizione?: string
  dare: number
  avere: number
  descrizione?: string | null
}

export interface RigaIva {
  registro: 'VENDITE' | 'ACQUISTI'
  aliquota: number
  natura?: string | null
  imponibile: number
  imposta: number
}

export interface Registrazione {
  id: Id
  anno: number
  numero: number
  dataRegistrazione: string
  causale: CausaleContabile
  descrizione: string
  numeroDocumento?: string | null
  dataDocumento?: string | null
  soggettoId?: Id | null
  soggettoNome?: string | null
  fatturaId?: Id | null
  riferimentoRegistrazioneId?: Id | null
  totaleDocumento?: number | null
  totaleDare: number
  totaleAvere: number
  righe: RigaRegistrazione[]
  righeIva: RigaIva[]
}

export interface MovimentoPrimaNota {
  registrazioneId: Id
  numero: number
  data: string
  causale: CausaleContabile
  descrizione: string
  contoId: Id
  contoDescrizione: string
  contropartita: string
  soggetto?: string | null
  entrata: number
  uscita: number
  saldoProgressivo: number
}

export interface PrimaNota {
  dal: string
  al: string
  contoId?: Id | null
  saldoIniziale: number
  totaleEntrate: number
  totaleUscite: number
  saldoFinale: number
  movimenti: MovimentoPrimaNota[]
}

export interface SaldoLiquidita {
  contoId: Id
  codice: string
  descrizione: string
  saldo: number
}

export interface FatturaAcquisto {
  registrazioneId: Id
  numeroProtocollo: number
  dataRegistrazione: string
  numeroDocumento: string
  dataDocumento: string
  fornitoreId: Id
  fornitore: string
  descrizione: string
  imponibile: number
  imposta: number
  totale: number
  pagato: number
  residuo: number
}

export interface SaldoConto {
  contoId: Id
  codice: string
  descrizione: string
  tipo: TipoConto
  totaleDare: number
  totaleAvere: number
  saldoDare: number
  saldoAvere: number
}

export interface BilancioVerifica {
  dal: string
  al: string
  conti: SaldoConto[]
  totaleDare: number
  totaleAvere: number
  totaleCosti: number
  totaleRicavi: number
  risultato: number
}

export interface RigaRegistroIva {
  registrazioneId: Id
  protocollo: number
  dataRegistrazione: string
  numeroDocumento?: string | null
  dataDocumento?: string | null
  soggetto?: string | null
  aliquota: number
  natura?: string | null
  imponibile: number
  imposta: number
}

export interface RegistroIva {
  registro: 'VENDITE' | 'ACQUISTI'
  dal: string
  al: string
  righe: RigaRegistroIva[]
  totaleImponibile: number
  totaleImposta: number
}

export interface PeriodoIva {
  periodo: number
  descrizione: string
  dal: string
  al: string
  ivaVendite: number
  ivaAcquisti: number
  riportoPrecedente: number
  saldo: number
  interessi: number
  daVersare: number
  esito: string
}

export interface LiquidazioneIva {
  anno: number
  periodicita: 'MENSILE' | 'TRIMESTRALE'
  periodi: PeriodoIva[]
  totaleIvaVendite: number
  totaleIvaAcquisti: number
}

// ---------------------------------------------------------------- dashboard
/** Le sezioni arrivano null se il ruolo non può leggere il modulo corrispondente. */
export interface Dashboard {
  anno: number
  // FATTURAZIONE
  fatturatoAnno: number | null
  fattureEmesse: number | null
  fattureInBozza: number | null
  creditiDaIncassare: number | null
  ultimeFatture: FatturaSintesi[] | null
  // CONTABILITA
  debitiDaPagare: number | null
  liquidita: number | null
  saldiLiquidita: SaldoLiquidita[] | null
  // MAGAZZINO
  sottoScorta: Giacenza[] | null
}

// ---------------------------------------------------------------- accesso, utenti e permessi

export type Modulo =
  | 'DASHBOARD'
  | 'ARTICOLI'
  | 'CLIENTI_FORNITORI'
  | 'PROCESSI'
  | 'DISTINTA_BASE'
  | 'PRODUZIONE'
  | 'MAGAZZINO'
  | 'FATTURAZIONE'
  | 'CONTABILITA'
  | 'AZIENDA'
  | 'UTENTI'
  | 'VENDITE'
  | 'DDT'

export type LivelloPermesso = 'NESSUNO' | 'LETTURA' | 'SCRITTURA'

export type Ruolo = 'AMMINISTRATORE' | 'AMMINISTRAZIONE' | 'COMMERCIALE' | 'PRODUZIONE' | 'LETTURA'

export interface AziendaProfilo {
  id: string
  ragioneSociale: string
  ruolo: Ruolo
  ruoloDescrizione: string
  permessi: Partial<Record<Modulo, LivelloPermesso>>
}

export interface Profilo {
  id: Id
  username: string
  nome?: string | null
  cognome?: string | null
  email?: string | null
  superAmministratore: boolean
  deveCambiarePassword: boolean
  aziende: AziendaProfilo[]
}

export interface RispostaLogin {
  token: string
  tipoToken: 'Bearer'
  scadeIl: string
  utente: Profilo
}

export interface DefinizioneRuolo {
  ruolo: Ruolo
  descrizione: string
  permessi: Partial<Record<Modulo, LivelloPermesso>>
}

export interface CatalogoRuoli {
  ruoli: DefinizioneRuolo[]
  moduli: { modulo: Modulo; descrizione: string }[]
}

/** Utente visto dall'amministratore dell'azienda corrente. */
export interface UtenteAziendale {
  id?: Id
  username: string
  nome?: string | null
  cognome?: string | null
  email?: string | null
  ruolo: Ruolo
  attivo: boolean
  bloccato?: boolean
  deveCambiarePassword?: boolean
  superAmministratore?: boolean
  ultimoAccesso?: string | null
  altreAziende?: unknown
  /** false: si può cambiare solo il ruolo (l'account appartiene anche ad altre aziende o è un super-amministratore) */
  accountGestibile?: boolean
}

/** Creazione e reset restituiscono la password provvisoria da mostrare una sola volta (null se scelta dall'amministratore). */
export interface UtenteConPassword {
  utente: UtenteAziendale
  passwordProvvisoria: string | null
}

export type AzioneRegistro = 'ACCESSO' | 'ACCESSO_FALLITO' | 'USCITA' | 'CAMBIO_PASSWORD' | 'OPERAZIONE'

export interface VoceRegistro {
  id: Id
  dataOra: string
  aziendaId?: string | null
  utenteId?: Id | null
  username?: string | null
  azione: AzioneRegistro
  metodo?: string | null
  percorso?: string | null
  /** codice della risposta HTTP (200, 403…) */
  esito?: number | string | null
  dettaglio?: string | null
  indirizzoIp?: string | null
}

export interface Pagina<T> {
  contenuto: T[]
  pagina: number
  dimensione: number
  totaleElementi: number
  totalePagine: number
}

// ---------------------------------------------------------------- vendite (offerte, ordini clienti, DDT)

/** Riga comune di offerta, ordine e DDT (VenditeDto.Riga). Con articoloId i campi vuoti li completa il backend dall'articolo. */
export interface RigaVendita {
  id?: Id
  numeroLinea?: number
  articoloId?: Id | null
  codiceArticolo?: string | null
  descrizione?: string | null
  quantita: number
  unitaMisura?: string | null
  prezzoUnitario?: number | null
  scontoPercentuale?: number | null
  aliquotaIva?: number | null
  natura?: string | null
  /** sola lettura */
  prezzoTotale?: number
  /** ordini: consegna prevista della riga */
  dataConsegna?: string | null
  /** ordini: riga chiusa a saldo */
  chiusa?: boolean
  /** ordini, sola lettura */
  quantitaEvasa?: number
  quantitaResidua?: number
  /** DDT: riga d'ordine evasa */
  ordineRigaId?: Id | null
  /** DDT, sola lettura (es. "Ordine 3/2026") */
  riferimentoOrdine?: string | null
}

interface DocumentoVendita {
  id?: Id
  anno?: number | null
  numero?: number | null
  numeroCompleto?: string | null
  data: string
  condizioniPagamento?: string | null
  modalitaPagamento?: string | null
  note?: string | null
  righe: RigaVendita[]
  riepilogoIva?: Riepilogo[]
  imponibileTotale?: number
  ivaTotale?: number
  totale?: number
  createdAt?: string | null
  createdBy?: string | null
}

export type StatoOfferta = 'BOZZA' | 'INVIATA' | 'ACCETTATA' | 'RIFIUTATA'

export interface Offerta extends DocumentoVendita {
  clienteId: Id | null
  cliente?: string
  stato?: StatoOfferta
  validaFino?: string | null
  scaduta?: boolean
  riferimentoCliente?: string | null
  terminiConsegna?: string | null
  motivoRifiuto?: string | null
  ordineId?: Id | null
  ordineNumero?: string | null
}

export interface OffertaSintesi {
  id: Id
  numero: string
  data: string
  clienteId: Id
  cliente: string
  stato: StatoOfferta
  validaFino?: string | null
  scaduta: boolean
  riferimentoCliente?: string | null
  imponibile: number
  totale: number
  ordineId?: Id | null
  ordineNumero?: string | null
}

export type StatoOrdine = 'APERTO' | 'PARZIALE' | 'EVASO' | 'ANNULLATO'

export interface Ordine extends DocumentoVendita {
  clienteId: Id | null
  cliente?: string
  stato?: StatoOrdine
  /** numero d'ordine del cliente */
  riferimentoCliente?: string | null
  dataRiferimentoCliente?: string | null
  dataConsegna?: string | null
  depositoId?: Id | null
  offertaId?: Id | null
  offertaNumero?: string | null
  imponibileResiduo?: number
}

export interface OrdineSintesi {
  id: Id
  numero: string
  data: string
  clienteId: Id
  cliente: string
  stato: StatoOrdine
  riferimentoCliente?: string | null
  dataConsegna?: string | null
  imponibile: number
  totale: number
  imponibileResiduo: number
}

/** Portafoglio ordini: riga d'ordine con quantità ancora da consegnare. */
export interface RigaDaEvadere {
  ordineRigaId: Id
  ordineId: Id
  ordineNumero: string
  dataOrdine: string
  clienteId: Id
  cliente: string
  riferimentoCliente?: string | null
  articoloId?: Id | null
  codiceArticolo?: string | null
  descrizione: string
  unitaMisura?: string | null
  quantita: number
  quantitaEvasa: number
  quantitaResidua: number
  dataConsegna?: string | null
  prezzoUnitario: number
  scontoPercentuale: number
  giacenza?: number | null
}

export type StatoDdt = 'BOZZA' | 'EMESSO' | 'FATTURATO'
export type CausaleTrasporto = 'VENDITA' | 'CONTO_VISIONE' | 'RIPARAZIONE' | 'OMAGGIO' | 'RESO_A_FORNITORE' | 'ALTRO'

export interface CausaleDdt {
  codice: CausaleTrasporto
  descrizione: string
  /** si fattura solo VENDITA */
  fatturabile: boolean
}

export interface Ddt extends DocumentoVendita {
  destinatarioId: Id | null
  destinatario?: string
  causaleTrasporto: CausaleTrasporto
  stato?: StatoDdt
  destinazioneDenominazione?: string | null
  destinazioneIndirizzo?: string | null
  destinazioneCap?: string | null
  destinazioneComune?: string | null
  destinazioneProvincia?: string | null
  destinazioneNazione?: string | null
  trasportoACura?: 'MITTENTE' | 'DESTINATARIO' | 'VETTORE' | null
  vettore?: string | null
  porto?: 'FRANCO' | 'ASSEGNATO' | null
  aspettoBeni?: string | null
  numeroColli?: number | null
  pesoLordo?: number | null
  pesoNetto?: number | null
  dataOraTrasporto?: string | null
  depositoId?: Id | null
  fatturaId?: Id | null
  dataEmissione?: string | null
}

export interface DdtSintesi {
  id: Id
  numero?: string | null
  data: string
  destinatarioId: Id
  destinatario: string
  causaleTrasporto: CausaleTrasporto
  stato: StatoDdt
  numeroColli?: number | null
  imponibile: number
  fatturaId?: Id | null
}
