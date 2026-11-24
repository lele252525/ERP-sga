package it.sga.common;

import it.sga.anagrafiche.Articolo;
import jakarta.persistence.Column;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Riga di un documento commerciale (offerta, ordine, DDT, fattura): articolo, quantità,
 * prezzo, sconto e IVA. Il prezzo totale è calcolato con le regole FatturaPA
 * ({@code CalcoloFattura}), così lo stesso importo passa invariato da un documento all'altro.
 */
@Getter
@Setter
@MappedSuperclass
public abstract class RigaDocumento extends TenantOwnedEntity {

    @Column(nullable = false)
    private Integer numeroLinea;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "articolo_id")
    private Articolo articolo;

    private String codiceArticolo;

    @Column(nullable = false)
    private String descrizione;

    @Column(nullable = false)
    private BigDecimal quantita = BigDecimal.ONE;

    private String unitaMisura;

    @Column(nullable = false)
    private BigDecimal prezzoUnitario = BigDecimal.ZERO;

    @Column(nullable = false)
    private BigDecimal scontoPercentuale = BigDecimal.ZERO;

    @Column(nullable = false)
    private BigDecimal aliquotaIva = BigDecimal.valueOf(22);

    private String natura;

    /** Quantità × prezzo unitario − sconto, arrotondato al centesimo. */
    @Column(nullable = false)
    private BigDecimal prezzoTotale = BigDecimal.ZERO;

    /** Copia i dati commerciali (non i collegamenti) da un'altra riga. */
    public void copiaDa(RigaDocumento altra) {
        articolo = altra.articolo;
        codiceArticolo = altra.codiceArticolo;
        descrizione = altra.descrizione;
        quantita = altra.quantita;
        unitaMisura = altra.unitaMisura;
        prezzoUnitario = altra.prezzoUnitario;
        scontoPercentuale = altra.scontoPercentuale;
        aliquotaIva = altra.aliquotaIva;
        natura = altra.natura;
    }
}
