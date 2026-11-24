package it.sga.magazzino;

public enum TipoMovimento {
    CARICO,
    SCARICO;

    public int segno() {
        return this == CARICO ? 1 : -1;
    }
}
