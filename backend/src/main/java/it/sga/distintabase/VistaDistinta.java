package it.sga.distintabase;

/**
 * Distinta combinata: in un'unica distinta convivono la struttura di progettazione (ufficio tecnico)
 * e quella di produzione (sequenza di montaggio). Ogni riga dice a quale vista appartiene.
 */
public enum VistaDistinta {
    /** Riga valida per entrambe le viste. */
    TUTTE,
    /** Solo distinta tecnica (progettazione). */
    TECNICA,
    /** Solo distinta di produzione: è quella usata da produzione, costi, fabbisogni e impegni. */
    PRODUZIONE;

    /** La riga con questa vista compare nella vista richiesta. */
    public boolean compareIn(VistaDistinta richiesta) {
        return this == TUTTE || richiesta == TUTTE || this == richiesta;
    }
}
