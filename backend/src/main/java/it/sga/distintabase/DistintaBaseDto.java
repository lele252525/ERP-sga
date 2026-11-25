package it.sga.distintabase;

import it.sga.anagrafiche.TipoArticolo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** DTO del modulo distinta base. */
public final class DistintaBaseDto {

    private DistintaBaseDto() {
    }

    public record Sintesi(Long id, Long articoloId, String articoloCodice, String articoloDescrizione,
                          TipoArticolo articoloTipo, int versione, String descrizione, boolean attiva,
                          long numeroComponenti, long numeroFasi, StatoDistinta stato) {
    }

    public record Riga(
            Long id,
            @NotNull Long componenteId,
            String componenteCodice,
            String componenteDescrizione,
            TipoArticolo componenteTipo,
            /** Unità della quantità (in scrittura: vuota = unità base del componente). */
            @Size(max = 10) String unitaMisura,
            Integer posizione,
            @NotNull @Positive BigDecimal quantita,
            @DecimalMin("0") @DecimalMax("99.99") BigDecimal scartoPercentuale,
            @Size(max = 500) String note,
            BigDecimal costoUnitario,
            Boolean haDistinta,
            /** Unità base del componente per 1 unità della riga (sola lettura). */
            BigDecimal fattoreConversione,
            /** Quantità nell'unità base del componente, senza scarto (sola lettura). */
            BigDecimal quantitaBase,
            /** Unità base del componente (sola lettura). */
            String unitaBase) {
    }

    /** Fase del ciclo di lavorazione. Tempi in minuti: attrezzaggio per lotto, ciclo per pezzo. */
    public record Fase(
            Long id,
            Integer posizione,
            @NotNull Long processoId,
            String processoCodice,
            String processoDescrizione,
            String reparto,
            Boolean esterno,
            @Size(max = 500) String descrizione,
            @DecimalMin("0") @Digits(integer = 8, fraction = 2) BigDecimal tempoAttrezzaggio,
            @DecimalMin("0") @Digits(integer = 8, fraction = 4) BigDecimal tempoCiclo,
            @Size(max = 500) String note) {
    }

    /**
     * Dettaglio della distinta.
     * <p>
     * In scrittura {@code fasi = null} lascia invariato il ciclo di lavorazione
     * (compatibilità con i client che non lo gestiscono); {@code fasi = []} lo svuota.
     * I costi (sola lettura) sono per 1 unità, calcolati sul lotto standard.
     */
    public record Dettaglio(
            Long id,
            @NotNull Long articoloId,
            String articoloCodice,
            String articoloDescrizione,
            Integer versione,
            @Size(max = 500) String descrizione,
            Boolean attiva,
            String note,
            @Positive @Digits(integer = 11, fraction = 4) BigDecimal lottoStandard,
            @NotEmpty List<@Valid Riga> righe,
            List<@Valid Fase> fasi,
            BigDecimal costoMateriali,
            BigDecimal costoLavorazioni,
            BigDecimal costoStandard,
            BigDecimal tempoPerPezzo,
            /** Sola lettura: si cambia con rilascio e nuova versione. */
            StatoDistinta stato,
            Instant rilasciataIl,
            String rilasciataDa) {
    }

    /**
     * Nodo dell'albero di esplosione multilivello. {@code costoUnitario} comprende materiali
     * e lavorazioni dei livelli sottostanti; {@code costoLavorazioni} e {@code tempoLavorazioni}
     * (minuti) si riferiscono alle sole fasi di questo nodo, per la sua quantità totale.
     */
    public record Nodo(Long articoloId, String codice, String descrizione, TipoArticolo tipo, String unitaMisura,
                       int livello, BigDecimal quantitaPerPadre, BigDecimal quantitaTotale,
                       BigDecimal costoUnitario, BigDecimal costoTotale,
                       BigDecimal costoLavorazioni, BigDecimal tempoLavorazioni, List<Nodo> componenti) {
    }

    /**
     * Fase calcolata per una quantità: una riga delle tab Costi e Tempi.
     * {@code livello} 0 = articolo della distinta, 1+ = semilavorati dei livelli inferiori.
     * Tempi in minuti, costi in euro.
     */
    public record Lavorazione(int livello, Long articoloId, String articoloCodice, String articoloDescrizione,
                              Long faseId, int posizione, Long processoId, String processoCodice,
                              String processoDescrizione, String reparto, boolean esterno, String descrizione,
                              BigDecimal quantita, BigDecimal tempoAttrezzaggio, BigDecimal tempoCiclo,
                              BigDecimal tempoTotale, BigDecimal costoOrario, BigDecimal costoPezzo,
                              BigDecimal costo) {
    }

    /** Materiale d'acquisto (foglia dell'esplosione), aggregato su tutti i livelli. */
    public record VoceMateriale(Long articoloId, String codice, String descrizione, String unitaMisura,
                                BigDecimal quantita, BigDecimal costoUnitario, BigDecimal costoTotale) {
    }

    /** Tab "Costi": per la quantità indicata (default: lotto standard). */
    public record AnalisiCosti(Long distintaId, BigDecimal quantita, BigDecimal lottoStandard,
                               BigDecimal costoMateriali, BigDecimal costoLavorazioniInterne,
                               BigDecimal costoLavorazioniEsterne, BigDecimal costoLavorazioni,
                               BigDecimal costoTotale, BigDecimal costoUnitario,
                               List<VoceMateriale> materiali, List<Lavorazione> lavorazioni) {
    }

    /** Tempi raggruppati per reparto (reparto null = processi senza reparto). */
    public record TempoReparto(String reparto, BigDecimal tempoAttrezzaggio, BigDecimal tempoCiclo,
                               BigDecimal tempoTotale) {
    }

    /**
     * Tab "Tempi": contenuto di lavoro (minuti) per la quantità indicata, somma di tutte
     * le fasi di tutti i livelli. Non è il tempo di attraversamento (le fasi non sono in parallelo).
     */
    public record AnalisiTempi(Long distintaId, BigDecimal quantita, BigDecimal lottoStandard,
                               BigDecimal tempoAttrezzaggio, BigDecimal tempoCiclo, BigDecimal tempoTotale,
                               BigDecimal tempoPerPezzo, List<TempoReparto> reparti,
                               List<Lavorazione> lavorazioni) {
    }

    public record Esplosione(Long distintaId, BigDecimal quantita, Nodo radice) {
    }

    public record Fabbisogno(Long articoloId, String codice, String descrizione, String unitaMisura,
                             BigDecimal fabbisogno, BigDecimal giacenza, BigDecimal mancante,
                             /** Già impegnato da ordini clienti e di produzione nello stesso ambito. */
                             BigDecimal impegnato) {
    }

    public record AnalisiFabbisogni(BigDecimal quantita, Long depositoId, boolean producibile,
                                    List<Fabbisogno> componentiDiretti, List<Fabbisogno> materiePrime) {
    }

    public record Produzione(@NotNull @Positive BigDecimal quantita, Long depositoId, LocalDate data,
                             @Size(max = 500) String note) {
    }

    public record EsitoProduzione(Long articoloId, String articoloCodice, BigDecimal quantitaProdotta,
                                  BigDecimal costoUnitario, int movimentiGenerati, Long ordineProduzioneId,
                                  String numeroOrdine) {
    }

    public record Impiego(Long distintaId, Long articoloId, String articoloCodice, String articoloDescrizione,
                          int versione, boolean attiva, BigDecimal quantita, StatoDistinta stato) {
    }
}
