package it.sga.common;

/**
 * Codice stabile presente in ogni risposta d'errore delle API (proprietà {@code codice}
 * del ProblemDetail). Qualunque client, non solo il frontend attuale, può basarsi su questi
 * valori invece che sui testi, che possono cambiare.
 */
public enum CodiceErrore {

    // Formato della richiesta
    RICHIESTA_NON_VALIDA,
    DATI_NON_VALIDI,
    METODO_NON_CONSENTITO,
    FORMATO_NON_SUPPORTATO,

    // Dati
    NON_TROVATO,
    REGOLA_VIOLATA,
    CONFLITTO,
    MODIFICA_CONCORRENTE,

    // Accesso e permessi
    NON_AUTENTICATO,
    CREDENZIALI_NON_VALIDE,
    ACCOUNT_BLOCCATO,
    ACCOUNT_DISATTIVATO,
    SESSIONE_SCADUTA,
    CAMBIO_PASSWORD_RICHIESTO,
    PERMESSO_NEGATO,

    // Azienda (tenant)
    AZIENDA_MANCANTE,
    AZIENDA_NON_VALIDA,
    AZIENDA_NON_ABILITATA,

    ERRORE_INTERNO;

    /** Nome della proprietà del ProblemDetail che contiene il codice. */
    public static final String PROPRIETA = "codice";
}
