package it.sga.magazzino;

/**
 * Causali di magazzino. Alcune hanno un verso obbligato, altre (rettifiche,
 * trasferimenti, altro) possono essere sia di carico che di scarico.
 */
public enum CausaleMovimento {
    ACQUISTO(TipoMovimento.CARICO, true),
    VENDITA(TipoMovimento.SCARICO, false),
    PRODUZIONE_CARICO(TipoMovimento.CARICO, false),
    PRODUZIONE_SCARICO(TipoMovimento.SCARICO, false),
    RETTIFICA_INVENTARIALE(null, true),
    RESO_CLIENTE(TipoMovimento.CARICO, true),
    RESO_FORNITORE(TipoMovimento.SCARICO, true),
    TRASFERIMENTO(null, true),
    GIACENZA_INIZIALE(TipoMovimento.CARICO, true),
    ALTRO(null, true);

    private final TipoMovimento versoObbligato;
    private final boolean manuale;

    CausaleMovimento(TipoMovimento versoObbligato, boolean manuale) {
        this.versoObbligato = versoObbligato;
        this.manuale = manuale;
    }

    public boolean compatibileCon(TipoMovimento tipo) {
        return versoObbligato == null || versoObbligato == tipo;
    }

    /** Causali utilizzabili per movimenti inseriti a mano dall'utente. */
    public boolean isManuale() {
        return manuale;
    }
}
