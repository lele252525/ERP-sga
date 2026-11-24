package it.sga.stampe;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Contenuto di un documento da stampare, indipendente dal tipo (offerta, ordine, DDT, fattura).
 * {@link PdfDocumento} lo impagina sempre allo stesso modo: intestazione dell'azienda, estremi,
 * righe, riepilogo IVA e totali, sezioni aggiuntive, note, firme e avvertenze.
 *
 * @param titolo        es. "Offerta", "Documento di trasporto"
 * @param sottotitolo   riga sotto il titolo (es. "Copia di cortesia"), facoltativa
 * @param numero        numero completo ("12/2026"); {@code null} per le bozze non numerate
 * @param filigrana     scritta in trasparenza su ogni pagina (es. "BOZZA"), facoltativa
 * @param destinazione  luogo di consegna diverso dall'intestatario, facoltativo
 * @param conPrezzi     {@code false} per i DDT: niente prezzi, IVA e totali
 */
public record Stampa(
        String titolo,
        String sottotitolo,
        String numero,
        LocalDate data,
        String filigrana,
        Indirizzo intestatario,
        Indirizzo destinazione,
        List<Campo> estremi,
        boolean conPrezzi,
        List<Riga> righe,
        List<RigaIva> riepilogoIva,
        Totali totali,
        List<Sezione> sezioni,
        String note,
        List<String> firme,
        List<String> avvertenze) {

    /** Blocco indirizzo: etichetta ("Spett.le", "Destinatario"), nome in evidenza e righe successive. */
    public record Indirizzo(String etichetta, String nome, List<String> righe) {
    }

    public record Campo(String etichetta, String valore) {
    }

    /**
     * Riga del documento. {@code riferimento} è una nota sotto la descrizione (es. "DDT 7/2026 del 03/11/2026");
     * {@code iva} è l'aliquota ("22") o la natura ("N2.2").
     */
    public record Riga(String codice, String descrizione, String riferimento, String unitaMisura,
                       BigDecimal quantita, BigDecimal prezzo, BigDecimal sconto, BigDecimal importo, String iva) {
    }

    public record RigaIva(String descrizione, BigDecimal imponibile, BigDecimal imposta) {
    }

    public record Totali(BigDecimal imponibile, BigDecimal iva, BigDecimal totale, String etichettaTotale) {
    }

    public record Sezione(String titolo, List<Campo> campi) {
    }

    /** Dati dell'azienda che emette il documento, stampati in testa e a piè di pagina. */
    public record Intestazione(String ragioneSociale, List<String> righe, String piede, byte[] logo) {
    }
}
