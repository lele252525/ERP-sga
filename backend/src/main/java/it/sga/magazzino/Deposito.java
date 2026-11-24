package it.sga.magazzino;

import it.sga.common.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "deposito")
public class Deposito extends AuditedEntity {

    @Column(nullable = false)
    private String codice;

    @Column(nullable = false)
    private String descrizione;

    private boolean predefinito;

    private boolean attivo = true;
}
