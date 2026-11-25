package it.sga.anagrafiche;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** DTO delle unità di misura e delle conversioni. */
public final class UnitaMisuraDto {

    private UnitaMisuraDto() {
    }

    public record Unita(
            Long id,
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9._/-]{0,9}$",
                    message = "da 1 a 10 caratteri: lettere, numeri, '.', '_', '/', '-'") String codice,
            @NotBlank @Size(max = 100) String descrizione,
            DimensioneUnita dimensione,
            @Min(0) @Max(4) Integer decimali,
            Boolean attivo) {

        static Unita from(UnitaMisura u) {
            return new Unita(u.getId(), u.getCodice(), u.getDescrizione(), u.getDimensione(), (int) u.getDecimali(),
                    u.isAttivo());
        }
    }

    /** Conversione generale: 1 {@code da} = {@code fattore} {@code a} (es. KG → G = 1000). */
    public record Conversione(@NotBlank String da, @NotBlank String a,
                              @NotNull @DecimalMin(value = "0", inclusive = false) BigDecimal fattore) {
    }

    /** Conversione propria dell'articolo: 1 {@code unita} = {@code fattore} unità base (es. 1 CF = 12 PZ). */
    public record ConversioneArticolo(@NotBlank String unita,
                                      @NotNull @DecimalMin(value = "0", inclusive = false) BigDecimal fattore,
                                      @Size(max = 200) String note) {
    }

    /** Conversioni dell'articolo con l'unità base, per comporre i menu delle unità ammesse. */
    public record ConversioniArticolo(Long articoloId, String unitaBase, java.util.List<ConversioneArticolo> conversioni) {
    }
}
