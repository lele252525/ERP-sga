package it.sga.vendite;

import it.sga.magazzino.CausaleMovimento;

/** Causale del trasporto riportata sul DDT. Solo i DDT di vendita si fatturano. */
public enum CausaleTrasporto {
    VENDITA("Vendita", true, CausaleMovimento.VENDITA),
    CONTO_VISIONE("Conto visione", false, CausaleMovimento.ALTRO),
    RIPARAZIONE("Riparazione", false, CausaleMovimento.ALTRO),
    OMAGGIO("Omaggio", false, CausaleMovimento.ALTRO),
    RESO_A_FORNITORE("Reso a fornitore", false, CausaleMovimento.RESO_FORNITORE),
    ALTRO("Altro", false, CausaleMovimento.ALTRO);

    private final String descrizione;
    private final boolean fatturabile;
    private final CausaleMovimento causaleMagazzino;

    CausaleTrasporto(String descrizione, boolean fatturabile, CausaleMovimento causaleMagazzino) {
        this.descrizione = descrizione;
        this.fatturabile = fatturabile;
        this.causaleMagazzino = causaleMagazzino;
    }

    public String getDescrizione() {
        return descrizione;
    }

    public boolean isFatturabile() {
        return fatturabile;
    }

    public CausaleMovimento getCausaleMagazzino() {
        return causaleMagazzino;
    }
}
