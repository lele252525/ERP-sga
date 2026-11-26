package it.sga.distintabase;

import it.sga.anagrafiche.Articolo;
import it.sga.common.TenantOwnedEntity;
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

/**
 * Vincolo tra due componenti condizionati della stessa distinta. I componenti si indicano per
 * articolo (non per riga) perché le righe di una bozza si ricreano a ogni salvataggio.
 */
@Getter
@Setter
@Entity
@Table(name = "distinta_vincolo")
public class DistintaVincolo extends TenantOwnedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "distinta_id")
    private DistintaBase distinta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoVincolo tipo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "se_componente_id")
    private Articolo se;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "allora_componente_id")
    private Articolo allora;

    private String note;
}
