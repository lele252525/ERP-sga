package it.sga.fatturazione;

/** Tipi documento FatturaPA supportati. */
public enum TipoDocumento {
    TD01("Fattura"),
    TD04("Nota di credito"),
    TD05("Nota di debito"),
    TD24("Fattura differita (beni con DDT)"),
    TD25("Fattura differita (art. 21 c.4 lett. b)");

    private final String descrizione;

    TipoDocumento(String descrizione) {
        this.descrizione = descrizione;
    }

    public String getDescrizione() {
        return descrizione;
    }

    public boolean isNotaCredito() {
        return this == TD04;
    }

    /** Note di credito e di debito: rettificano una fattura precedente (DatiFattureCollegate). */
    public boolean isRettifica() {
        return this == TD04 || this == TD05;
    }
}
