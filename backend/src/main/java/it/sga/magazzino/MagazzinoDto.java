package it.sga.magazzino;

import it.sga.anagrafiche.TipoArticolo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** DTO del modulo magazzino. */
public final class MagazzinoDto {

    private MagazzinoDto() {
    }

    public record DepositoDto(
            Long id,
            @NotBlank @Size(max = 20) String codice,
            @NotBlank @Size(max = 200) String descrizione,
            Boolean predefinito,
            Boolean attivo) {

        public static DepositoDto from(Deposito d) {
            return new DepositoDto(d.getId(), d.getCodice(), d.getDescrizione(), d.isPredefinito(), d.isAttivo());
        }
    }

    public record Movimento(
            Long id,
            LocalDate data,
            Long articoloId,
            String articoloCodice,
            String articoloDescrizione,
            String unitaMisura,
            Long depositoId,
            String depositoCodice,
            TipoMovimento tipo,
            CausaleMovimento causale,
            BigDecimal quantita,
            BigDecimal costoUnitario,
            String riferimento,
            Long fatturaId,
            String note,
            Long ddtId) {

        public static Movimento from(MovimentoMagazzino m) {
            var a = m.getArticolo();
            return new Movimento(m.getId(), m.getData(), a.getId(), a.getCodice(), a.getDescrizione(),
                    a.getUnitaMisura(), m.getDeposito().getId(), m.getDeposito().getCodice(), m.getTipo(),
                    m.getCausale(), m.getQuantita(), m.getCostoUnitario(), m.getRiferimento(), m.getFatturaId(),
                    m.getNote(), m.getDdtId());
        }
    }

    public record NuovoMovimento(
            LocalDate data,
            @NotNull Long articoloId,
            Long depositoId,
            @NotNull TipoMovimento tipo,
            @NotNull CausaleMovimento causale,
            @NotNull @Positive BigDecimal quantita,
            @DecimalMin("0") BigDecimal costoUnitario,
            @Size(max = 200) String riferimento,
            @Size(max = 500) String note) {
    }

    public record Giacenza(
            Long articoloId,
            String codice,
            String descrizione,
            TipoArticolo tipo,
            String unitaMisura,
            BigDecimal giacenza,
            /** Residuo da consegnare degli ordini clienti aperti. */
            BigDecimal impegnato,
            /** Giacenza meno impegnato. */
            BigDecimal disponibile,
            BigDecimal scortaMinima,
            boolean sottoScorta,
            BigDecimal costoUnitario,
            BigDecimal valore) {
    }

    public record RigaInventario(@NotNull Long articoloId, @NotNull @DecimalMin("0") BigDecimal quantitaRilevata) {
    }

    public record Inventario(
            LocalDate data,
            Long depositoId,
            @NotEmpty List<@Valid RigaInventario> righe,
            @Size(max = 500) String note) {
    }
}
