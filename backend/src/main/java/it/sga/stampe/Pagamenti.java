package it.sga.stampe;

import java.util.Map;

/** Descrizioni in chiaro dei codici di pagamento FatturaPA, per le stampe. */
final class Pagamenti {

    private static final Map<String, String> MODALITA = Map.ofEntries(
            Map.entry("MP01", "Contanti"),
            Map.entry("MP02", "Assegno"),
            Map.entry("MP03", "Assegno circolare"),
            Map.entry("MP04", "Contanti presso Tesoreria"),
            Map.entry("MP05", "Bonifico bancario"),
            Map.entry("MP06", "Vaglia cambiario"),
            Map.entry("MP07", "Bollettino bancario"),
            Map.entry("MP08", "Carta di pagamento"),
            Map.entry("MP09", "RID"),
            Map.entry("MP10", "RID utenze"),
            Map.entry("MP11", "RID veloce"),
            Map.entry("MP12", "Ricevuta bancaria (RiBa)"),
            Map.entry("MP13", "MAV"),
            Map.entry("MP14", "Quietanza erario"),
            Map.entry("MP15", "Giroconto su conti di contabilità speciale"),
            Map.entry("MP16", "Domiciliazione bancaria"),
            Map.entry("MP17", "Domiciliazione postale"),
            Map.entry("MP18", "Bollettino di c/c postale"),
            Map.entry("MP19", "SEPA Direct Debit"),
            Map.entry("MP20", "SEPA Direct Debit CORE"),
            Map.entry("MP21", "SEPA Direct Debit B2B"),
            Map.entry("MP22", "Trattenuta su somme già riscosse"),
            Map.entry("MP23", "PagoPA"));

    private static final Map<String, String> CONDIZIONI = Map.of(
            "TP01", "a rate",
            "TP02", "pagamento completo",
            "TP03", "anticipo");

    private Pagamenti() {
    }

    static String modalita(String codice) {
        return codice == null ? null : MODALITA.getOrDefault(codice, codice);
    }

    static String condizioni(String codice) {
        return codice == null ? null : CONDIZIONI.getOrDefault(codice, codice);
    }

    /** Es. "Bonifico bancario", "Ricevuta bancaria (RiBa) - a rate". */
    static String descrizione(String modalita, String condizioni) {
        String m = modalita(modalita);
        return "TP02".equals(condizioni) || condizioni == null ? m : m + " - " + condizioni(condizioni);
    }
}
