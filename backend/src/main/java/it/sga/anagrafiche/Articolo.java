package it.sga.anagrafiche;

import it.sga.common.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@Entity
@Table(name = "articolo")
public class Articolo extends AuditedEntity {

    @Column(nullable = false)
    private String codice;

    @Column(nullable = false)
    private String descrizione;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoArticolo tipo;

    @Column(nullable = false)
    private String unitaMisura = "PZ";

    @Column(nullable = false)
    private BigDecimal prezzoAcquisto = BigDecimal.ZERO;

    @Column(nullable = false)
    private BigDecimal prezzoVendita = BigDecimal.ZERO;

    @Column(nullable = false)
    private BigDecimal aliquotaIva = BigDecimal.valueOf(22);

    /** Natura IVA (N1..N7) per articoli esenti/non imponibili. */
    private String naturaIva;

    @Column(nullable = false)
    private BigDecimal scortaMinima = BigDecimal.ZERO;

    @Column(name = "gestito_a_magazzino", nullable = false)
    private boolean gestitoAMagazzino = true;

    private boolean attivo = true;

    private String note;
}
