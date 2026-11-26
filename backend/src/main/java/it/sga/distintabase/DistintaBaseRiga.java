package it.sga.distintabase;

import it.sga.anagrafiche.Articolo;
import it.sga.common.TenantOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Getter
@Setter
@Entity
@Table(name = "distinta_base_riga")
public class DistintaBaseRiga extends TenantOwnedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "distinta_id")
    private DistintaBase distinta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "componente_id")
    private Articolo componente;

    @Column(nullable = false)
    private Integer posizione = 10;

    /** Quantità del componente necessaria per 1 unità del padre, nell'unità della riga. */
    @Column(nullable = false)
    private BigDecimal quantita;

    /** Unità della quantità; nulla = unità base del componente. */
    private String unitaMisura;

    /** Unità base del componente per 1 unità della riga, fissato al salvataggio della distinta. */
    @Column(nullable = false)
    private BigDecimal fattoreConversione = BigDecimal.ONE;

    /** Percentuale di scarto di lavorazione: aumenta il fabbisogno effettivo. */
    @Column(nullable = false)
    private BigDecimal scartoPercentuale = BigDecimal.ZERO;

    private String note;

    /** Distinta combinata: la riga vale per entrambe le viste, solo per quella tecnica o solo per la produzione. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VistaDistinta vista = VistaDistinta.TUTTE;

    /** Gruppo di alternative (distinta per opzioni): in una configurazione se ne sceglie una sola. */
    private String variante;

    /** Riga facoltativa (accessorio): in una configurazione si accetta o si rifiuta. */
    @Column(nullable = false)
    private boolean opzionale;

    /** Scelta proposta quando la configurazione non dice nulla (alternativa del gruppo o accessorio incluso). */
    @Column(nullable = false)
    private boolean predefinita;

    /** Codice del parametro della distinta che moltiplica la quantità (es. lunghezza in metri). */
    private String parametro;

    /** La riga dipende da una scelta di configurazione. */
    public boolean isCondizionata() {
        return variante != null || opzionale;
    }

    /** Quantità effettiva con il valore del parametro (1 se la riga non ha parametro). */
    public BigDecimal getQuantitaEffettiva(BigDecimal valoreParametro) {
        var q = getQuantitaEffettiva();
        return valoreParametro == null ? q : q.multiply(valoreParametro).setScale(4, RoundingMode.HALF_UP);
    }

    /** Quantità nell'unità base del componente per 1 unità del padre, senza scarto. */
    public BigDecimal getQuantitaBase() {
        return quantita.multiply(fattoreConversione).setScale(4, RoundingMode.HALF_UP);
    }

    /** Quantità effettiva nell'unità base del componente per 1 unità del padre, scarto incluso. */
    public BigDecimal getQuantitaEffettiva() {
        var fattore = BigDecimal.ONE.add(scartoPercentuale.divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP));
        return quantita.multiply(fattoreConversione).multiply(fattore).setScale(4, RoundingMode.HALF_UP);
    }
}
