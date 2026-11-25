package it.sga.distintabase;

/**
 * Stato di una versione di distinta. Solo la bozza si modifica; una sola versione per articolo è
 * rilasciata ed è quella usata da calcoli, esplosioni e produzione. Le versioni rilasciate e
 * obsolete non cambiano più: per correggerle si crea una nuova versione.
 */
public enum StatoDistinta {
    BOZZA,
    RILASCIATA,
    OBSOLETA
}
