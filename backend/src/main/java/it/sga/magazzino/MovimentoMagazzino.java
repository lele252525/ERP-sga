package it.sga.magazzino;

import it.sga.anagrafiche.Articolo;
import it.sga.common.AuditedEntity;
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
import java.time.LocalDate;

@Getter
@Setter
@Entity
@Table(name = "movimento_magazzino")
public class MovimentoMagazzino extends AuditedEntity {

    @Column(nullable = false)
    private LocalDate data;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "articolo_id")
    private Articolo articolo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "deposito_id")
    private Deposito deposito;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoMovimento tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CausaleMovimento causale;

    @Column(nullable = false)
    private BigDecimal quantita;

    private BigDecimal costoUnitario;

    private String riferimento;

    /** Fattura che ha generato il movimento (scarico per vendita). */
    private Long fatturaId;

    /** DDT che ha generato il movimento (scarico alla spedizione). */
    private Long ddtId;

    private String note;

    public BigDecimal getQuantitaConSegno() {
        return tipo == TipoMovimento.CARICO ? quantita : quantita.negate();
    }
}
