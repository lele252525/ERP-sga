package it.sga.contabilita;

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

@Getter
@Setter
@Entity
@Table(name = "registrazione_riga")
public class RegistrazioneRiga extends TenantOwnedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registrazione_id")
    private Registrazione registrazione;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conto_id")
    private Conto conto;

    @Column(nullable = false)
    private BigDecimal dare = BigDecimal.ZERO;

    @Column(nullable = false)
    private BigDecimal avere = BigDecimal.ZERO;

    private String descrizione;
}
