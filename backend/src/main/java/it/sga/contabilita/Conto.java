package it.sga.contabilita;

import it.sga.common.AuditedEntity;
import it.sga.contabilita.Enums.RuoloConto;
import it.sga.contabilita.Enums.TipoConto;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Conto del piano dei conti. */
@Getter
@Setter
@Entity
@Table(name = "conto")
public class Conto extends AuditedEntity {

    @Column(nullable = false)
    private String codice;

    @Column(nullable = false)
    private String descrizione;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoConto tipo;

    /** true per cassa e banche: i movimenti su questi conti formano la prima nota. */
    private boolean liquidita;

    @Enumerated(EnumType.STRING)
    private RuoloConto ruoloSistema;

    private boolean attivo = true;
}
