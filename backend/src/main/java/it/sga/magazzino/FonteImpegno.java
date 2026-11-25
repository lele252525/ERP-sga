package it.sga.magazzino;

/** Documento che impegna la merce in un deposito. */
public enum FonteImpegno {
    /** Residuo da consegnare di una riga d'ordine cliente. */
    ORDINE_CLIENTE,
    /** Materiale di un ordine di produzione in bozza. */
    ORDINE_PRODUZIONE
}
