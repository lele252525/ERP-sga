package it.sga.tenant;

/**
 * Costo dei materiali acquistati usato dai calcoli di costo delle distinte e come costo di
 * partenza dei movimenti senza costo. Se il dato richiesto manca si usa il prezzo d'acquisto
 * dell'anagrafica.
 */
public enum PoliticaCosto {
    /** Prezzo d'acquisto indicato nell'anagrafica dell'articolo. */
    ANAGRAFICA,
    /** Costo dell'ultimo carico d'acquisto. */
    ULTIMO_ACQUISTO,
    /** Costo medio ponderato di magazzino (tutti i depositi dell'azienda). */
    MEDIO_PONDERATO
}
