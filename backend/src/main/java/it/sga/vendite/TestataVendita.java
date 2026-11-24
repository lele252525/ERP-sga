package it.sga.vendite;

import it.sga.common.AuditedEntity;
import it.sga.fatturazione.CalcoloFattura;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Dati comuni alle testate di offerte, ordini clienti e DDT. */
@Getter
@Setter
@MappedSuperclass
public abstract class TestataVendita extends AuditedEntity {

    private Integer anno;
    private Integer numero;

    @Column(nullable = false)
    private LocalDate data;

    /** TP01 a rate, TP02 pagamento completo, TP03 anticipo: passa alla fattura. */
    @Column(nullable = false)
    private String condizioniPagamento = "TP02";

    /** MP01 contanti, MP05 bonifico, MP12 RiBa, ...: passa alla fattura. */
    @Column(nullable = false)
    private String modalitaPagamento = "MP05";

    @Column(nullable = false)
    private BigDecimal imponibileTotale = BigDecimal.ZERO;

    @Column(nullable = false)
    private BigDecimal ivaTotale = BigDecimal.ZERO;

    @Column(nullable = false)
    private BigDecimal totale = BigDecimal.ZERO;

    private String note;

    public String getNumeroCompleto() {
        return numero == null ? null : numero + "/" + anno;
    }

    void applicaTotali(CalcoloFattura.Totali totali) {
        imponibileTotale = totali.imponibile();
        ivaTotale = totali.imposta();
        totale = totali.totale();
    }
}
