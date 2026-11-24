package it.sga.vendite;

/**
 * Stato dell'ordine cliente, calcolato dall'evasione delle righe
 * (tranne ANNULLATO, che è una scelta dell'utente).
 */
public enum StatoOrdine {
    /** Nessuna quantità ancora consegnata o fatturata. */
    APERTO,
    /** Evaso in parte. */
    PARZIALE,
    /** Tutte le righe evase o chiuse a saldo. */
    EVASO,
    ANNULLATO;

    public boolean isEvadibile() {
        return this == APERTO || this == PARZIALE;
    }
}
