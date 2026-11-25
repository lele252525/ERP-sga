package it.sga.produzione;

/**
 * Stato dell'ordine di produzione. La bozza impegna i materiali e si modifica; la conferma scarica
 * i materiali e carica il prodotto in un'unica transazione; lo storno annulla i movimenti con
 * movimenti opposti. Confermati e stornati non si modificano né si eliminano.
 */
public enum StatoOrdineProduzione {
    BOZZA,
    CONFERMATO,
    STORNATO
}
