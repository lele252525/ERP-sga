package it.sga.vendite;

import it.sga.common.RigaDocumento;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "ddt_riga")
public class DdtRiga extends RigaDocumento {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ddt_id")
    private Ddt ddt;

    /** Riga dell'ordine cliente consegnata con questa riga. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ordine_riga_id")
    private OrdineClienteRiga ordineRiga;
}
