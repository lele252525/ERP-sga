package it.sga.anagrafiche;

import it.sga.common.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Anagrafica dei processi: le lavorazioni che compongono i cicli delle distinte base.
 * <ul>
 *   <li>processo <b>interno</b>: costo = tempo (attrezzaggio + ciclo) × costo orario;</li>
 *   <li>processo <b>esterno</b> (terzista): costo = pezzi lavorati × costo per pezzo.</li>
 * </ul>
 */
@Getter
@Setter
@Entity
@Table(name = "processo")
public class Processo extends AuditedEntity {

    private static final BigDecimal MINUTI_ORA = BigDecimal.valueOf(60);

    @Column(nullable = false)
    private String codice;

    @Column(nullable = false)
    private String descrizione;

    /** Reparto / centro di lavoro (testo libero, usato per raggruppare i tempi). */
    private String reparto;

    /** Lavorazione svolta da un terzista. */
    private boolean esterno;

    /** €/ora, per i processi interni. */
    @Column(nullable = false)
    private BigDecimal costoOrario = BigDecimal.ZERO;

    /** €/pezzo, per i processi esterni. */
    @Column(nullable = false)
    private BigDecimal costoPezzo = BigDecimal.ZERO;

    private boolean attivo = true;

    private String note;

    /**
     * Costo della lavorazione di {@code pezzi} pezzi con i tempi indicati (minuti).
     * Per i processi esterni conta solo il costo a pezzo.
     */
    public BigDecimal costo(BigDecimal pezzi, BigDecimal minutiTotali) {
        if (esterno) {
            return costoPezzo.multiply(pezzi);
        }
        return minutiTotali.multiply(costoOrario).divide(MINUTI_ORA, 6, RoundingMode.HALF_UP);
    }
}
