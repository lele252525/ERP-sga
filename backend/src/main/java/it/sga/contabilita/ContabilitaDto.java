package it.sga.contabilita;

import it.sga.contabilita.Enums.CausaleContabile;
import it.sga.contabilita.Enums.RegistroIva;
import it.sga.contabilita.Enums.RuoloConto;
import it.sga.contabilita.Enums.TipoConto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** DTO del modulo contabilità e prima nota. */
public final class ContabilitaDto {

    private ContabilitaDto() {
    }

    // ------------------------------------------------------------------ piano dei conti

    public record ContoDto(
            Long id,
            @NotBlank @Size(max = 20) String codice,
            @NotBlank @Size(max = 200) String descrizione,
            @NotNull TipoConto tipo,
            Boolean liquidita,
            RuoloConto ruoloSistema,
            Boolean attivo) {

        public static ContoDto from(Conto c) {
            return new ContoDto(c.getId(), c.getCodice(), c.getDescrizione(), c.getTipo(), c.isLiquidita(),
                    c.getRuoloSistema(), c.isAttivo());
        }
    }

    // ------------------------------------------------------------------ registrazioni

    public record RigaDto(
            Long id,
            @NotNull Long contoId,
            String contoCodice,
            String contoDescrizione,
            @DecimalMin("0") BigDecimal dare,
            @DecimalMin("0") BigDecimal avere,
            @Size(max = 500) String descrizione) {
    }

    public record IvaDto(RegistroIva registro, BigDecimal aliquota, String natura,
                         BigDecimal imponibile, BigDecimal imposta) {
    }

    public record RegistrazioneDto(
            Long id,
            Integer anno,
            Integer numero,
            LocalDate dataRegistrazione,
            CausaleContabile causale,
            String descrizione,
            String numeroDocumento,
            LocalDate dataDocumento,
            Long soggettoId,
            String soggettoNome,
            Long fatturaId,
            Long riferimentoRegistrazioneId,
            BigDecimal totaleDocumento,
            BigDecimal totaleDare,
            BigDecimal totaleAvere,
            List<RigaDto> righe,
            List<IvaDto> righeIva) {
    }

    /** Registrazione libera in partita doppia (giroconti, rettifiche, apertura...). */
    public record NuovaRegistrazione(
            LocalDate dataRegistrazione,
            CausaleContabile causale,
            @NotBlank @Size(max = 500) String descrizione,
            @Size(max = 50) String numeroDocumento,
            LocalDate dataDocumento,
            Long soggettoId,
            @NotEmpty @Size(min = 2) List<@Valid RigaDto> righe) {
    }

    // ------------------------------------------------------------------ prima nota

    public enum VersoPrimaNota { ENTRATA, USCITA }

    public record MovimentoPrimaNota(
            Long registrazioneId,
            Integer numero,
            LocalDate data,
            CausaleContabile causale,
            String descrizione,
            Long contoId,
            String contoDescrizione,
            String contropartita,
            String soggetto,
            BigDecimal entrata,
            BigDecimal uscita,
            BigDecimal saldoProgressivo) {
    }

    public record PrimaNota(LocalDate dal, LocalDate al, Long contoId, BigDecimal saldoIniziale,
                            BigDecimal totaleEntrate, BigDecimal totaleUscite, BigDecimal saldoFinale,
                            List<MovimentoPrimaNota> movimenti) {
    }

    public record NuovoMovimentoPrimaNota(
            LocalDate data,
            @NotNull VersoPrimaNota verso,
            @NotNull Long contoLiquiditaId,
            @NotNull Long contropartitaId,
            @NotNull @Positive BigDecimal importo,
            @NotBlank @Size(max = 500) String descrizione,
            Long soggettoId,
            @Size(max = 50) String numeroDocumento) {
    }

    public record SaldoLiquidita(Long contoId, String codice, String descrizione, BigDecimal saldo) {
    }

    // ------------------------------------------------------------------ incassi / pagamenti

    public record Incasso(
            LocalDate data,
            @NotNull @Positive BigDecimal importo,
            Long contoLiquiditaId,
            @Size(max = 500) String descrizione) {
    }

    public record Pagamento(
            LocalDate data,
            @NotNull @Positive BigDecimal importo,
            Long contoLiquiditaId,
            @Size(max = 500) String descrizione) {
    }

    // ------------------------------------------------------------------ fatture d'acquisto

    public record CastellettoIva(
            @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal aliquota,
            String natura,
            @NotNull BigDecimal imponibile,
            BigDecimal imposta) {
    }

    public record NuovaFatturaAcquisto(
            @NotNull Long fornitoreId,
            @NotBlank @Size(max = 50) String numeroDocumento,
            @NotNull LocalDate dataDocumento,
            LocalDate dataRegistrazione,
            Long contoCostoId,
            @Size(max = 500) String descrizione,
            @NotEmpty List<@Valid CastellettoIva> castelletto) {
    }

    public record FatturaAcquisto(
            Long registrazioneId,
            Integer numeroProtocollo,
            LocalDate dataRegistrazione,
            String numeroDocumento,
            LocalDate dataDocumento,
            Long fornitoreId,
            String fornitore,
            String descrizione,
            BigDecimal imponibile,
            BigDecimal imposta,
            BigDecimal totale,
            BigDecimal pagato,
            BigDecimal residuo) {
    }

    // ------------------------------------------------------------------ report

    public record SaldoConto(Long contoId, String codice, String descrizione, TipoConto tipo,
                             BigDecimal totaleDare, BigDecimal totaleAvere, BigDecimal saldoDare,
                             BigDecimal saldoAvere) {
    }

    public record BilancioVerifica(LocalDate dal, LocalDate al, List<SaldoConto> conti,
                                   BigDecimal totaleDare, BigDecimal totaleAvere,
                                   BigDecimal totaleCosti, BigDecimal totaleRicavi, BigDecimal risultato) {
    }

    public record RigaRegistroIva(Long registrazioneId, Integer protocollo, LocalDate dataRegistrazione,
                                  String numeroDocumento, LocalDate dataDocumento, String soggetto,
                                  BigDecimal aliquota, String natura, BigDecimal imponibile, BigDecimal imposta) {
    }

    public record RegistroIvaDto(RegistroIva registro, LocalDate dal, LocalDate al, List<RigaRegistroIva> righe,
                                 BigDecimal totaleImponibile, BigDecimal totaleImposta) {
    }

    /**
     * @param riportoPrecedente credito (+) o debito sotto soglia (-) riportato dal periodo precedente
     * @param saldo             IVA vendite - IVA acquisti - riporto: positivo = a debito
     * @param interessi         interessi 1% per i contribuenti trimestrali
     * @param daVersare         importo da versare con F24 (0 se a credito o sotto soglia)
     */
    public record PeriodoIva(int periodo, String descrizione, LocalDate dal, LocalDate al,
                             BigDecimal ivaVendite, BigDecimal ivaAcquisti, BigDecimal riportoPrecedente,
                             BigDecimal saldo, BigDecimal interessi, BigDecimal daVersare, String esito) {
    }

    public record LiquidazioneIva(int anno, Enums.Periodicita periodicita, List<PeriodoIva> periodi,
                                  BigDecimal totaleIvaVendite, BigDecimal totaleIvaAcquisti) {
    }
}
