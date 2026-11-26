package it.sga.distintabase;

import it.sga.common.TenantOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Parametro numerico del configuratore (es. larghezza di una finestra in metri), con intervallo
 * ammesso. Le righe che lo indicano moltiplicano la quantità per il valore scelto.
 */
@Getter
@Setter
@Entity
@Table(name = "distinta_parametro")
public class DistintaParametro extends TenantOwnedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "distinta_id")
    private DistintaBase distinta;

    @Column(nullable = false)
    private String codice;

    private String descrizione;

    private String unitaMisura;

    private BigDecimal minimo;

    private BigDecimal massimo;

    private BigDecimal predefinito;
}
