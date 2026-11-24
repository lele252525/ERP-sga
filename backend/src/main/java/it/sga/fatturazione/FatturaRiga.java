package it.sga.fatturazione;

import it.sga.common.RigaDocumento;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@Entity
@Table(name = "fattura_riga")
public class FatturaRiga extends RigaDocumento {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fattura_id")
    private Fattura fattura;

    /** Riga dell'ordine cliente evasa da questa riga (fattura immediata o differita). */
    private Long ordineRigaId;

    /** Riga del DDT fatturata (fattura differita): il magazzino è già stato scaricato dal DDT. */
    private Long ddtRigaId;

    /** Numero e data del DDT, copiati per l'XML (DatiDDT) e la stampa. */
    private String riferimentoDdt;
    private LocalDate dataDdt;
}
