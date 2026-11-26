package it.sga.anagrafiche;

public enum TipoArticolo {
    MATERIA_PRIMA,
    SEMILAVORATO,
    PRODOTTO_FINITO,
    MERCE,
    SERVIZIO,
    /** Codice di pianificazione (famiglia, prodotto medio, modulo, opzione): non esiste fisicamente. */
    FITTIZIO
}
