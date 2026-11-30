package it.sga.anagrafiche;

import it.sga.common.AuditedEntity;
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

import java.math.BigDecimal;

@Getter
@Setter
@Entity
@Table(name = "articolo")
public class Articolo extends AuditedEntity {

    @Column(nullable = false)
    private String codice;

    @Column(nullable = false)
    private String descrizione;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoArticolo tipo;

    @Column(nullable = false)
    private String unitaMisura = "PZ";

    @Column(nullable = false)
    private BigDecimal prezzoAcquisto = BigDecimal.ZERO;

    @Column(nullable = false)
    private BigDecimal prezzoVendita = BigDecimal.ZERO;

    @Column(nullable = false)
    private BigDecimal aliquotaIva = BigDecimal.valueOf(22);

    /** Natura IVA (N1..N7) per articoli esenti/non imponibili. */
    private String naturaIva;

    @Column(nullable = false)
    private BigDecimal scortaMinima = BigDecimal.ZERO;

    @Column(name = "gestito_a_magazzino", nullable = false)
    private boolean gestitoAMagazzino = true;

    private boolean attivo = true;

    /** Famiglia: codici raggruppati per caratteristiche comuni (es. ciclo produttivo simile). */
    private String famiglia;

    /** Tempo di approvvigionamento (acquisto) o di produzione, in giorni lavorativi. */
    @Column(nullable = false)
    private int leadTimeGiorni;

    /** Lotto di riordino: gli ordini suggeriti si arrotondano al multiplo (0 = nessun arrotondamento). */
    @Column(nullable = false)
    private BigDecimal lottoRiordino = BigDecimal.ZERO;

    /** Fornitore abituale. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fornitore_id")
    private Soggetto fornitore;

    /** Categoria nell'albero macro categorie / categorie (facoltativa, di qualsiasi livello). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id")
    private CategoriaArticolo categoria;

    private String note;

    /** Percorso della categoria (es. "Materie prime › Legno"), null se l'articolo non ha categoria. */
    public String getCategoriaPercorso() {
        return categoria == null ? null : categoria.getPercorso();
    }

    public Long getCategoriaId() {
        return categoria == null ? null : categoria.getId();
    }

    /** Macro categoria del ramo della categoria, null se l'articolo non ha categoria. */
    public CategoriaArticolo getMacroCategoria() {
        return categoria == null ? null : categoria.getMacroCategoria();
    }
}
