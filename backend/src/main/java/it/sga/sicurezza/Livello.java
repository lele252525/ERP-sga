package it.sga.sicurezza;

/** Livello di accesso a un modulo. L'ordine conta: ogni livello comprende i precedenti. */
public enum Livello {

    NESSUNO,
    /** Solo consultazione (richieste GET). */
    LETTURA,
    /** Consultazione e modifica (anche POST, PUT, PATCH, DELETE). */
    SCRITTURA;

    public boolean comprende(Livello richiesto) {
        return compareTo(richiesto) >= 0;
    }
}
