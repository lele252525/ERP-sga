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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.Immutable;
import org.hibernate.generator.EventType;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Movimento del registro di magazzino. Non si modifica né si cancella (anche il database lo
 * impedisce): un errore si corregge con un movimento di storno che punta all'originale.
 * <p>
 * All'inserimento il database aggiorna saldo e costo medio e fissa il costo applicato
 * ({@code costoUnitario}: per gli scarichi è il costo medio) e il costo medio risultante.
 */
@Getter
@Setter(AccessLevel.PACKAGE)
@Entity
@Immutable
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

    /** Costo unitario applicato (fissato dal database all'inserimento e riletto). */
    @Generated(event = EventType.INSERT, writable = true)
    private BigDecimal costoUnitario;

    /** Costo medio ponderato dell'articolo dopo questo movimento (fissato dal database e riletto). */
    @Generated(event = EventType.INSERT, writable = true)
    private BigDecimal costoMedioDopo;

    private String riferimento;

    /** Fattura che ha generato il movimento (scarico per vendita). */
    private Long fatturaId;

    /** DDT che ha generato il movimento (scarico alla spedizione). */
    private Long ddtId;

    /** Ordine di produzione che ha generato il movimento. */
    private Long ordineProduzioneId;

    /** Movimento annullato da questo storno. */
    private Long stornoDiId;

    private String note;

    public BigDecimal getQuantitaConSegno() {
        return tipo == TipoMovimento.CARICO ? quantita : quantita.negate();
    }

    public boolean isStorno() {
        return stornoDiId != null;
    }
}
