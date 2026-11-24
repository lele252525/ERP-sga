package it.sga.anagrafiche;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProcessoDto(
        Long id,
        @NotBlank @Size(max = 50) String codice,
        @NotBlank @Size(max = 500) String descrizione,
        @Size(max = 100) String reparto,
        Boolean esterno,
        @DecimalMin("0") BigDecimal costoOrario,
        @DecimalMin("0") BigDecimal costoPezzo,
        Boolean attivo,
        String note
) {

    public static ProcessoDto from(Processo p) {
        return new ProcessoDto(p.getId(), p.getCodice(), p.getDescrizione(), p.getReparto(), p.isEsterno(),
                p.getCostoOrario(), p.getCostoPezzo(), p.isAttivo(), p.getNote());
    }

    void applyTo(Processo p) {
        p.setCodice(codice.trim().toUpperCase());
        p.setDescrizione(descrizione.trim());
        p.setReparto(reparto == null || reparto.isBlank() ? null : reparto.trim());
        p.setEsterno(esterno != null && esterno);
        p.setCostoOrario(costoOrario == null ? BigDecimal.ZERO : costoOrario);
        p.setCostoPezzo(costoPezzo == null ? BigDecimal.ZERO : costoPezzo);
        p.setAttivo(attivo == null || attivo);
        p.setNote(note);
    }
}
