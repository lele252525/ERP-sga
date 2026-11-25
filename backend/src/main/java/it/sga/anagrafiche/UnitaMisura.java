package it.sga.anagrafiche;

import it.sga.common.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Unità di misura dell'azienda. Il codice è il riferimento usato da articoli e distinte. */
@Getter
@Setter
@Entity
@Table(name = "unita_misura")
public class UnitaMisura extends AuditedEntity {

    @Column(nullable = false)
    private String codice;

    @Column(nullable = false)
    private String descrizione;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DimensioneUnita dimensione = DimensioneUnita.ALTRO;

    /** Decimali ammessi nelle quantità espresse in questa unità (0 = solo interi). */
    @Column(nullable = false)
    private short decimali = 2;

    private boolean attivo = true;
}
