package it.sga.vendite;

import it.sga.common.RigaDocumento;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@Entity
@Table(name = "ordine_cliente_riga")
public class OrdineClienteRiga extends RigaDocumento {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ordine_id")
    private OrdineCliente ordine;

    private LocalDate dataConsegna;

    /** Quantità consegnata (DDT emessi) o fatturata direttamente (fatture emesse). */
    @Column(nullable = false)
    private BigDecimal quantitaEvasa = BigDecimal.ZERO;

    /** Chiusa a saldo: il residuo non verrà più consegnato. */
    private boolean chiusa;

    public BigDecimal getQuantitaResidua() {
        if (chiusa) {
            return BigDecimal.ZERO;
        }
        var residuo = getQuantita().subtract(quantitaEvasa);
        return residuo.signum() > 0 ? residuo : BigDecimal.ZERO;
    }
}
