package it.sga.vendite;

/**
 * Ciclo di vita del DDT.
 * <pre>
 * BOZZA -> EMESSO (numero, scarico magazzino, evasione ordini) -> FATTURATO (incluso in una fattura)
 *            \-> (riapertura) BOZZA, mantenendo il numero
 * </pre>
 */
public enum StatoDdt {
    BOZZA,
    EMESSO,
    FATTURATO
}
