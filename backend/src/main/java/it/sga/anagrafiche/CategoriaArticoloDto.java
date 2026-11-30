package it.sga.anagrafiche;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/** DTO delle categorie degli articoli. */
public final class CategoriaArticoloDto {

    private CategoriaArticoloDto() {
    }

    /**
     * Categoria in lettura e scrittura. In scrittura contano codice, descrizione, padreId (null = macro
     * categoria), ordine, attiva e note; gli altri campi sono di sola lettura.
     */
    public record Categoria(
            Long id,
            @NotBlank @Size(max = 30) String codice,
            @NotBlank @Size(max = 200) String descrizione,
            Long padreId,
            @Min(0) @Max(9999) Integer ordine,
            Boolean attiva,
            String note,
            /** Sola lettura: descrizione del padre. */
            String padreDescrizione,
            /** Sola lettura: 1 = macro categoria. */
            Integer livello,
            /** Sola lettura: es. "Materie prime › Legno". */
            String percorso,
            /** Sola lettura: macro categoria del ramo. */
            Long macroCategoriaId,
            /** Sola lettura: attiva lei e tutte quelle sopra (si può assegnare agli articoli). */
            Boolean usabile,
            /** Sola lettura: articoli assegnati direttamente. */
            Long numeroArticoli,
            /** Sola lettura: articoli della categoria e di tutte le sottocategorie. */
            Long numeroArticoliTotali,
            /** Sola lettura: sottocategorie dirette. */
            Integer numeroSottocategorie) {
    }

    /** Nodo dell'albero (GET /api/categorie-articoli). */
    public record Nodo(Long id, String codice, String descrizione, Long padreId, int livello, int ordine,
                       boolean attiva, boolean usabile, String note, long numeroArticoli,
                       long numeroArticoliTotali, List<Nodo> figli) {
    }

    /**
     * Voce dell'elenco piatto, in ordine di albero (GET /api/categorie-articoli/elenco): per le
     * tendine di scelta, con il percorso completo e il livello per il rientro.
     */
    public record Voce(Long id, String codice, String descrizione, Long padreId, int livello, String percorso,
                       Long macroCategoriaId, boolean attiva, boolean usabile) {
    }
}
