package it.sga.distintabase;

import it.sga.anagrafiche.Processo;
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

/** Fase del ciclo di lavorazione di una distinta base. Tempi in minuti. */
@Getter
@Setter
@Entity
@Table(name = "distinta_base_fase")
public class DistintaBaseFase extends TenantOwnedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "distinta_id")
    private DistintaBase distinta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "processo_id")
    private Processo processo;

    @Column(nullable = false)
    private Integer posizione = 10;

    /** Descrizione specifica della fase (facoltativa, in aggiunta a quella del processo). */
    private String descrizione;

    /** Minuti di attrezzaggio per lotto (ripartiti sulla quantità prodotta). */
    @Column(nullable = false)
    private BigDecimal tempoAttrezzaggio = BigDecimal.ZERO;

    /** Minuti di lavorazione per pezzo. */
    @Column(nullable = false)
    private BigDecimal tempoCiclo = BigDecimal.ZERO;

    private String note;

    /** Materiali accessori della fase: attrezzature, utensili, maschere. */
    private String attrezzature;

    /** Minuti complessivi per lavorare {@code pezzi} pezzi: attrezzaggio + ciclo × pezzi. */
    public BigDecimal tempoTotale(BigDecimal pezzi) {
        return tempoAttrezzaggio.add(tempoCiclo.multiply(pezzi));
    }
}
