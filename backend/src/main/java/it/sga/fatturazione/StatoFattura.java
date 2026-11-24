package it.sga.fatturazione;

/**
 * Ciclo di vita della fattura elettronica.
 * <pre>
 * BOZZA -> EMESSA -> INVIATA -> CONSEGNATA / NON_CONSEGNATA
 *                          \-> SCARTATA -> (riapertura) BOZZA
 * </pre>
 */
public enum StatoFattura {
    BOZZA,
    EMESSA,
    INVIATA,
    CONSEGNATA,
    NON_CONSEGNATA,
    SCARTATA;

    public boolean isModificabile() {
        return this == BOZZA;
    }

    /** Una fattura emessa non ancora accettata dallo SDI può essere riaperta e corretta. */
    public boolean isRiapribile() {
        return this == EMESSA || this == SCARTATA;
    }
}
