package it.sga.vendite;

/**
 * Ciclo di vita dell'offerta.
 * <pre>
 * BOZZA -> INVIATA -> ACCETTATA (genera l'ordine cliente)
 *                  \-> RIFIUTATA
 * </pre>
 */
public enum StatoOfferta {
    BOZZA,
    INVIATA,
    ACCETTATA,
    RIFIUTATA;

    public boolean isModificabile() {
        return this == BOZZA || this == INVIATA;
    }
}
