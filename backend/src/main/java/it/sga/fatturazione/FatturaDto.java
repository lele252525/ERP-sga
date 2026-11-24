package it.sga.fatturazione;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** DTO del modulo fatturazione. */
public final class FatturaDto {

    private FatturaDto() {
    }

    public record Sintesi(Long id, TipoDocumento tipoDocumento, String numero, LocalDate data,
                          Long clienteId, String cliente, StatoFattura stato, BigDecimal imponibile,
                          BigDecimal iva, BigDecimal totale, BigDecimal incassato, BigDecimal residuo,
                          LocalDate dataScadenza) {
    }

    public record Riga(
            Long id,
            Integer numeroLinea,
            Long articoloId,
            @Size(max = 50) String codiceArticolo,
            @NotBlank @Size(max = 1000) String descrizione,
            @NotNull @Positive BigDecimal quantita,
            @Size(max = 10) String unitaMisura,
            @NotNull @DecimalMin("0") BigDecimal prezzoUnitario,
            @DecimalMin("0") @DecimalMax("100") BigDecimal scontoPercentuale,
            @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal aliquotaIva,
            String natura,
            BigDecimal prezzoTotale,
            /** Riga dell'ordine cliente evasa (fattura immediata da ordine). */
            Long ordineRigaId,
            /** Riga di DDT fatturata (fattura differita): va rimandata invariata nelle modifiche. */
            Long ddtRigaId,
            /** Sola lettura: numero e data del DDT. */
            String riferimentoDdt,
            LocalDate dataDdt) {
    }

    public record Riepilogo(BigDecimal aliquota, String natura, BigDecimal imponibile, BigDecimal imposta) {
    }

    public record Dettaglio(
            Long id,
            TipoDocumento tipoDocumento,
            Integer anno,
            Integer numero,
            String numeroCompleto,
            @NotNull LocalDate data,
            @NotNull Long clienteId,
            String cliente,
            StatoFattura stato,
            @Size(max = 1000) String causale,
            @Pattern(regexp = "^TP0[1-3]$", message = "condizioni di pagamento TP01, TP02 o TP03") String condizioniPagamento,
            @Pattern(regexp = "^MP(0[1-9]|1[0-9]|2[0-3])$", message = "modalità di pagamento MP01..MP23") String modalitaPagamento,
            LocalDate dataScadenza,
            Boolean scaricaMagazzino,
            Long depositoId,
            String note,
            @NotEmpty List<@Valid Riga> righe,
            List<Riepilogo> riepilogoIva,
            BigDecimal imponibileTotale,
            BigDecimal ivaTotale,
            BigDecimal totale,
            BigDecimal incassato,
            String progressivoInvio,
            String nomeFileXml,
            Instant dataEmissione,
            Instant dataInvio,
            String identificativoSdi,
            String esitoSdi,
            /**
             * Note di credito e di debito: fattura del gestionale a cui si riferiscono.
             * In alternativa (fattura precedente all'avvio del gestionale) numero e data.
             */
            Long fatturaCollegataId,
            @Size(max = 20) String fatturaCollegataNumero,
            LocalDate fatturaCollegataData) {
    }

    /** Notifica di esito ricevuta dallo SDI (o inserita a mano). */
    public record EsitoSdi(@NotNull StatoFattura stato, @Size(max = 50) String identificativoSdi, String messaggio) {
    }
}
