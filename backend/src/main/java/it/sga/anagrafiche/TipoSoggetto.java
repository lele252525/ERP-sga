package it.sga.anagrafiche;

public enum TipoSoggetto {
    CLIENTE,
    FORNITORE,
    CLIENTE_FORNITORE;

    public boolean isCliente() {
        return this != FORNITORE;
    }

    public boolean isFornitore() {
        return this != CLIENTE;
    }
}
