package it.sga.produzione;

import it.sga.distintabase.DistintaBaseDto.RichiestaConfigurazione;
import it.sga.magazzino.MagazzinoDto.Movimento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** DTO degli ordini di produzione. */
public final class ProduzioneDto {

    private ProduzioneDto() {
    }

    /** Nuova bozza dalla versione rilasciata di una distinta. */
    public record NuovoOrdine(@NotNull Long distintaId, @NotNull @Positive BigDecimal quantita, Long depositoId,
                              LocalDate data, @Size(max = 500) String note,
                              /** Scelte per una distinta configurabile (null = predefinite). */
                              @Valid RichiestaConfigurazione configurazione) {
    }

    /** Modifica della bozza: con una quantità diversa le quantità previste si ricalcolano. */
    public record Modifica(@NotNull @Positive BigDecimal quantita, Long depositoId, @NotNull LocalDate data,
                           @Size(max = 500) String note, List<@Valid ModificaRiga> righe) {
    }

    /** Quantità effettiva di un materiale (unità base dell'articolo). */
    public record ModificaRiga(@NotNull Long id, @NotNull @DecimalMin("0") BigDecimal quantitaEffettiva,
                               @Size(max = 500) String note) {
    }

    public record Storno(@NotBlank @Size(max = 500) String motivo) {
    }

    public record Sintesi(Long id, String numero, LocalDate data, Long articoloId, String articoloCodice,
                          String articoloDescrizione, String unitaMisura, Long distintaId, int distintaVersione,
                          BigDecimal quantita, Long depositoId, String depositoCodice, StatoOrdineProduzione stato,
                          BigDecimal costoStandard, BigDecimal costoUnitario,
                          /** Scelte di configurazione (null se la distinta non è configurabile). */
                          String configurazione) {
    }

    /** Materiale dell'ordine; {@code giacenza} è quella del deposito dell'ordine (solo in bozza). */
    public record Riga(Long id, int posizione, Long distintaRigaId, Long articoloId, String articoloCodice,
                       String articoloDescrizione, String unitaMisura, BigDecimal quantitaPrevista,
                       BigDecimal quantitaEffettiva, String note, BigDecimal giacenza) {
    }

    public record Dettaglio(Long id, String numero, LocalDate data, Long articoloId, String articoloCodice,
                            String articoloDescrizione, String unitaMisura, Long distintaId, int distintaVersione,
                            BigDecimal quantita, Long depositoId, String depositoCodice, StatoOrdineProduzione stato,
                            String note, BigDecimal costoStandard, BigDecimal costoMateriali,
                            BigDecimal costoLavorazioni, BigDecimal costoUnitario, Instant confermatoIl,
                            String confermatoDa, Instant stornatoIl, String stornatoDa, String motivoStorno,
                            List<Riga> righe, List<Movimento> movimenti,
                            /** Scelte di configurazione (null se la distinta non è configurabile). */
                            String configurazione) {
    }
}
