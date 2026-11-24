package it.sga.anagrafiche;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ArticoloDto(
        Long id,
        @NotBlank @Size(max = 50) String codice,
        @NotBlank @Size(max = 500) String descrizione,
        @NotNull TipoArticolo tipo,
        @Size(max = 10) String unitaMisura,
        @DecimalMin("0") BigDecimal prezzoAcquisto,
        @DecimalMin("0") BigDecimal prezzoVendita,
        @DecimalMin("0") @DecimalMax("100") BigDecimal aliquotaIva,
        @Pattern(regexp = "^$|^N[1-7](\\.\\d)?$", message = "natura IVA non valida (es. N2.2, N4)") String naturaIva,
        @DecimalMin("0") BigDecimal scortaMinima,
        Boolean gestitoAMagazzino,
        Boolean attivo,
        String note
) {

    public static ArticoloDto from(Articolo a) {
        return new ArticoloDto(a.getId(), a.getCodice(), a.getDescrizione(), a.getTipo(), a.getUnitaMisura(),
                a.getPrezzoAcquisto(), a.getPrezzoVendita(), a.getAliquotaIva(), a.getNaturaIva(),
                a.getScortaMinima(), a.isGestitoAMagazzino(), a.isAttivo(), a.getNote());
    }

    void applyTo(Articolo a) {
        a.setCodice(codice.trim().toUpperCase());
        a.setDescrizione(descrizione.trim());
        a.setTipo(tipo);
        a.setUnitaMisura(unitaMisura == null || unitaMisura.isBlank() ? "PZ" : unitaMisura.trim().toUpperCase());
        a.setPrezzoAcquisto(nz(prezzoAcquisto));
        a.setPrezzoVendita(nz(prezzoVendita));
        a.setAliquotaIva(aliquotaIva == null ? BigDecimal.valueOf(22) : aliquotaIva);
        a.setNaturaIva(naturaIva == null || naturaIva.isBlank() ? null : naturaIva);
        a.setScortaMinima(nz(scortaMinima));
        a.setGestitoAMagazzino(gestitoAMagazzino == null ? tipo != TipoArticolo.SERVIZIO : gestitoAMagazzino);
        a.setAttivo(attivo == null || attivo);
        a.setNote(note);
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
