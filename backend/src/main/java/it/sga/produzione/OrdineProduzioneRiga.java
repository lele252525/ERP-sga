package it.sga.produzione;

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

/** Materiale dell'ordine: copia della riga di distinta, con la quantità effettivamente prelevata. */
@Getter
@Setter
@Entity
@Table(name = "ordine_produzione_riga")
public class OrdineProduzioneRiga extends TenantOwnedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ordine_id")
    private OrdineProduzione ordine;

    @Column(nullable = false)
    private Integer posizione;

    /** Riga della distinta da cui deriva. */
    private Long distintaRigaId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "articolo_id")
    private Articolo articolo;

    /** Quantità da distinta (unità base, scarto incluso) per la quantità dell'ordine. */
    @Column(nullable = false)
    private BigDecimal quantitaPrevista;

    /** Quantità da prelevare: modificabile in bozza (sfridi, sostituzioni parziali). */
    @Column(nullable = false)
    private BigDecimal quantitaEffettiva;

    private String note;
}
