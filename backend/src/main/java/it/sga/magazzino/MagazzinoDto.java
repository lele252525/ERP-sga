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
            /** Costo unitario applicato: per gli scarichi è il costo medio del momento. */
            BigDecimal costoUnitario,
            String riferimento,
            Long fatturaId,
            String note,
            Long ddtId,
            Long ordineProduzioneId,
            /** Movimento annullato da questo storno. */
            Long stornoDiId,
            /** Storno che annulla questo movimento, se c'è. */
            Long stornatoDaId,
            /** Costo medio ponderato dell'articolo dopo il movimento. */
            BigDecimal costoMedioDopo) {

        public static Movimento from(MovimentoMagazzino m) {
            return from(m, null);
        }

        public static Movimento from(MovimentoMagazzino m, Long stornatoDaId) {
            var a = m.getArticolo();
            return new Movimento(m.getId(), m.getData(), a.getId(), a.getCodice(), a.getDescrizione(),
                    a.getUnitaMisura(), m.getDeposito().getId(), m.getDeposito().getCodice(), m.getTipo(),
                    m.getCausale(), m.getQuantita(), m.getCostoUnitario(), m.getRiferimento(), m.getFatturaId(),
                    m.getNote(), m.getDdtId(), m.getOrdineProduzioneId(), m.getStornoDiId(), stornatoDaId,
                    m.getCostoMedioDopo());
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
            /** Quantità impegnata nel deposito (o in tutti) da ordini clienti e di produzione. */
            BigDecimal impegnato,
            /** Giacenza meno impegnato. */
            BigDecimal disponibile,
            BigDecimal scortaMinima,
            boolean sottoScorta,
            /** Costo di valorizzazione: costo medio ponderato, o prezzo d'acquisto se manca. */
            BigDecimal costoUnitario,
            BigDecimal valore,
            BigDecimal costoMedio,
            BigDecimal ultimoCostoAcquisto) {
    }

    public record RigaInventario(@NotNull Long articoloId, @NotNull @DecimalMin("0") BigDecimal quantitaRilevata) {
    }

    public record Inventario(
            LocalDate data,
            Long depositoId,
            @NotEmpty List<@Valid RigaInventario> righe,
            @Size(max = 500) String note) {
    }

    /** Impegno di merce in un deposito da parte di un documento. */
    public record Impegno(Long id, Long articoloId, String articoloCodice, String articoloDescrizione, String unitaMisura,
                          Long depositoId, String depositoCodice, BigDecimal quantita, FonteImpegno fonteTipo,
                          Long fonteId, Long fonteRigaId, LocalDate dataPrevista, String riferimento) {
    }

    /** Storno di un movimento manuale: la nota spiega il motivo. */
    public record Storno(@Size(max = 500) String note) {
    }

    /**
     * Differenza tra un dato derivato e la somma dei movimenti: {@code depositoId} nullo indica il
     * valore per articolo (tutti i depositi). In condizioni normali l'elenco è vuoto.
     */
    public record Differenza(Long articoloId, String codice, Long depositoId, BigDecimal registrato,
                             BigDecimal calcolato) {
    }
}
