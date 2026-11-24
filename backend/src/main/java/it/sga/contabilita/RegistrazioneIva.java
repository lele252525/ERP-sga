package it.sga.contabilita;

import it.sga.common.TenantOwnedEntity;
import it.sga.contabilita.Enums.RegistroIva;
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

/** Riga del castelletto IVA di una registrazione (alimenta registri IVA e liquidazione). */
@Getter
@Setter
@Entity
@Table(name = "registrazione_iva")
public class RegistrazioneIva extends TenantOwnedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registrazione_id")
    private Registrazione registrazione;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RegistroIva registro;

    @Column(nullable = false)
    private BigDecimal aliquota;

    private String natura;

    @Column(nullable = false)
    private BigDecimal imponibile;

    @Column(nullable = false)
    private BigDecimal imposta;
}
