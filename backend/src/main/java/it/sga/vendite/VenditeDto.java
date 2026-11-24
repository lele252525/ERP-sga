package it.sga.vendite;

import it.sga.fatturazione.FatturaDto.Riepilogo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** DTO del modulo vendite: offerte, ordini clienti e DDT. */
public final class VenditeDto {

    static final String CONDIZIONI = "^TP0[1-3]$";
    static final String MODALITA = "^MP(0[1-9]|1[0-9]|2[0-3])$";

    private VenditeDto() {
    }

    /**
     * Riga di offerta, ordine o DDT. Con {@code articoloId} i campi vuoti (descrizione, unità di misura,
     * prezzo, IVA) prendono i valori dell'articolo. I campi di sola lettura sono ignorati in scrittura.
     */
    public record Riga(
            /** Righe d'ordine: rimandare l'id per modificare una riga esistente. */
            Long id,
            Integer numeroLinea,
            Long articoloId,
            @Size(max = 50) String codiceArticolo,
            @Size(max = 1000) String descrizione,
            @NotNull @Positive BigDecimal quantita,
            @Size(max = 10) String unitaMisura,
            @DecimalMin("0") BigDecimal prezzoUnitario,
            @DecimalMin("0") @DecimalMax("100") BigDecimal scontoPercentuale,
            @DecimalMin("0") @DecimalMax("100") BigDecimal aliquotaIva,
            String natura,
            /** Sola lettura. */
            BigDecimal prezzoTotale,
            /** Ordini: data di consegna della riga (se diversa da quella dell'ordine). */
            LocalDate dataConsegna,
            /** Ordini: riga chiusa a saldo (il residuo non si consegna più). */
            Boolean chiusa,
            /** Ordini, sola lettura. */
            BigDecimal quantitaEvasa,
            /** Ordini, sola lettura. */
            BigDecimal quantitaResidua,
            /** DDT: riga dell'ordine cliente consegnata. */
            Long ordineRigaId,
            /** DDT, sola lettura: es. "Ordine 12/2026". */
            String riferimentoOrdine) {
    }

    // ------------------------------------------------------------------ offerte

    public record OffertaSintesi(Long id, String numero, LocalDate data, Long clienteId, String cliente,
                                 StatoOfferta stato, LocalDate validaFino, boolean scaduta,
                                 String riferimentoCliente, BigDecimal imponibile, BigDecimal totale,
                                 Long ordineId, String ordineNumero) {
    }

    public record Offerta(
            Long id,
            Integer anno,
            Integer numero,
            String numeroCompleto,
            @NotNull LocalDate data,
            @NotNull Long clienteId,
            String cliente,
            StatoOfferta stato,
            LocalDate validaFino,
            /** Sola lettura. */
            Boolean scaduta,
            @Size(max = 100) String riferimentoCliente,
            @Pattern(regexp = CONDIZIONI, message = "condizioni di pagamento TP01, TP02 o TP03") String condizioniPagamento,
            @Pattern(regexp = MODALITA, message = "modalità di pagamento MP01..MP23") String modalitaPagamento,
            @Size(max = 200) String terminiConsegna,
            String motivoRifiuto,
            String note,
            @NotEmpty List<@Valid Riga> righe,
            List<Riepilogo> riepilogoIva,
            BigDecimal imponibileTotale,
            BigDecimal ivaTotale,
            BigDecimal totale,
            Long ordineId,
            String ordineNumero,
            Instant createdAt,
            String createdBy) {
    }

    /** Passaggio di stato manuale: INVIATA, BOZZA o RIFIUTATA (con motivo). */
    public record CambioStatoOfferta(@NotNull StatoOfferta stato, @Size(max = 500) String motivo) {
    }

    /** Dati dell'ordine generato dall'offerta accettata (tutti facoltativi). */
    public record DaOfferta(LocalDate data, @Size(max = 100) String riferimentoCliente,
                            LocalDate dataRiferimentoCliente, LocalDate dataConsegna, Long depositoId) {
    }

    // ------------------------------------------------------------------ ordini

    public record OrdineSintesi(Long id, String numero, LocalDate data, Long clienteId, String cliente,
                                StatoOrdine stato, String riferimentoCliente, LocalDate dataConsegna,
                                BigDecimal imponibile, BigDecimal totale, BigDecimal imponibileResiduo) {
    }

    public record Ordine(
            Long id,
            Integer anno,
            Integer numero,
            String numeroCompleto,
            @NotNull LocalDate data,
            @NotNull Long clienteId,
            String cliente,
            StatoOrdine stato,
            @Size(max = 100) String riferimentoCliente,
            LocalDate dataRiferimentoCliente,
            LocalDate dataConsegna,
            Long depositoId,
            Long offertaId,
            String offertaNumero,
            @Pattern(regexp = CONDIZIONI, message = "condizioni di pagamento TP01, TP02 o TP03") String condizioniPagamento,
            @Pattern(regexp = MODALITA, message = "modalità di pagamento MP01..MP23") String modalitaPagamento,
            String note,
            @NotEmpty List<@Valid Riga> righe,
            List<Riepilogo> riepilogoIva,
            BigDecimal imponibileTotale,
            BigDecimal ivaTotale,
            BigDecimal totale,
            BigDecimal imponibileResiduo,
            Instant createdAt,
            String createdBy) {
    }

    /** Riga d'ordine con residuo da consegnare: base per comporre DDT e fatture. */
    public record RigaDaEvadere(Long ordineRigaId, Long ordineId, String ordineNumero, LocalDate dataOrdine,
                                Long clienteId, String cliente, String riferimentoCliente, Long articoloId,
                                String codiceArticolo, String descrizione, String unitaMisura,
                                BigDecimal quantita, BigDecimal quantitaEvasa, BigDecimal quantitaResidua,
                                LocalDate dataConsegna, BigDecimal prezzoUnitario, BigDecimal scontoPercentuale,
                                BigDecimal giacenza) {
    }

    /** Ordini dello stesso cliente da consegnare (DDT) o fatturare (fattura immediata). */
    public record DaOrdini(@NotEmpty List<@NotNull Long> ordineIds, LocalDate data, Long depositoId) {
    }

    // ------------------------------------------------------------------ DDT

    public record DdtSintesi(Long id, String numero, LocalDate data, Long destinatarioId, String destinatario,
                             CausaleTrasporto causaleTrasporto, StatoDdt stato, Integer numeroColli,
                             BigDecimal imponibile, Long fatturaId) {
    }

    public record Ddt(
            Long id,
            Integer anno,
            Integer numero,
            String numeroCompleto,
            @NotNull LocalDate data,
            @NotNull Long destinatarioId,
            String destinatario,
            CausaleTrasporto causaleTrasporto,
            StatoDdt stato,
            @Size(max = 200) String destinazioneDenominazione,
            @Size(max = 200) String destinazioneIndirizzo,
            @Size(max = 10) String destinazioneCap,
            @Size(max = 100) String destinazioneComune,
            @Size(max = 2) String destinazioneProvincia,
            @Size(max = 2) String destinazioneNazione,
            TrasportoACura trasportoACura,
            @Size(max = 200) String vettore,
            Porto porto,
            @Size(max = 100) String aspettoBeni,
            @Min(0) Integer numeroColli,
            @DecimalMin("0") BigDecimal pesoLordo,
            @DecimalMin("0") BigDecimal pesoNetto,
            Instant dataOraTrasporto,
            Long depositoId,
            @Pattern(regexp = CONDIZIONI, message = "condizioni di pagamento TP01, TP02 o TP03") String condizioniPagamento,
            @Pattern(regexp = MODALITA, message = "modalità di pagamento MP01..MP23") String modalitaPagamento,
            String note,
            @NotEmpty List<@Valid Riga> righe,
            List<Riepilogo> riepilogoIva,
            BigDecimal imponibileTotale,
            BigDecimal ivaTotale,
            BigDecimal totale,
            Long fatturaId,
            Instant dataEmissione,
            Instant createdAt,
            String createdBy) {
    }

    public record Causale(CausaleTrasporto codice, String descrizione, boolean fatturabile) {
    }

    /** DDT emessi dello stesso cliente e dello stesso mese da raccogliere in una fattura differita (TD24). */
    public record DaDdt(@NotEmpty List<@NotNull Long> ddtIds, LocalDate data) {
    }
}
