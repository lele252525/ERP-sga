package it.sga.distintabase;

import it.sga.anagrafiche.Articolo;
import it.sga.common.TenantOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

    /** Quantità del componente necessaria per 1 unità del padre. */
    @Column(nullable = false)
    private BigDecimal quantita;

    /** Percentuale di scarto di lavorazione: aumenta il fabbisogno effettivo. */
    @Column(nullable = false)
    private BigDecimal scartoPercentuale = BigDecimal.ZERO;

    private String note;

    /** Quantità effettiva per 1 unità del padre, scarto incluso. */
    public BigDecimal getQuantitaEffettiva() {
        var fattore = BigDecimal.ONE.add(scartoPercentuale.divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP));
        return quantita.multiply(fattore).setScale(4, RoundingMode.HALF_UP);
    }
}
