package it.sga.contabilita;

/** Enumerazioni del modulo contabilità. */
public final class Enums {

    private Enums() {
    }

    public enum TipoConto {
        ATTIVITA, PASSIVITA, PATRIMONIO_NETTO, COSTO, RICAVO
    }

    /** Conti "di sistema" usati dalle registrazioni automatiche. */
    public enum RuoloConto {
        CASSA, BANCA, CREDITI_CLIENTI, DEBITI_FORNITORI, IVA_DEBITO, IVA_CREDITO, ERARIO_IVA,
        RICAVI_VENDITE, COSTI_ACQUISTI
    }

    public enum CausaleContabile {
        FATTURA_VENDITA, NOTA_CREDITO_VENDITA, FATTURA_ACQUISTO, INCASSO, PAGAMENTO, GIROCONTO, GENERICA;

        /** Registrazioni generate dalla fatturazione: si annullano solo riaprendo la fattura. */
        public boolean isDaFatturazione() {
            return this == FATTURA_VENDITA || this == NOTA_CREDITO_VENDITA;
        }
    }

    public enum RegistroIva {
        VENDITE, ACQUISTI
    }

    public enum Periodicita {
        MENSILE, TRIMESTRALE
    }
}
