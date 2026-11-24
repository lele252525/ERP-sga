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
@Table(name = "offerta_riga")
public class OffertaRiga extends RigaDocumento {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offerta_id")
    private Offerta offerta;
}
