package it.sga.anagrafiche;

import it.sga.common.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Categoria degli articoli, in un albero per azienda: le categorie senza padre sono le
 * <b>macro categorie</b> (livello 1), sotto ci sono categorie e sottocategorie fino al
 * livello {@link #PROFONDITA_MASSIMA}. Un articolo può appartenere a una categoria di qualsiasi livello.
 */
@Getter
@Setter
@Entity
@Table(name = "categoria_articolo")
public class CategoriaArticolo extends AuditedEntity {

    /** Livelli dell'albero: 1 = macro categoria. Lo stesso limite è nel trigger del database. */
    public static final int PROFONDITA_MASSIMA = 5;

    /** Separatore del percorso (es. "Materie prime › Legno › Tavole"). */
    public static final String SEPARATORE = " › ";

    @Column(nullable = false)
    private String codice;

    @Column(nullable = false)
    private String descrizione;

    /** Null = macro categoria. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "padre_id")
    private CategoriaArticolo padre;

    /** Ordine tra le categorie dello stesso padre. */
    @Column(nullable = false)
    private int ordine;

    private boolean attiva = true;

    private String note;

    /** Dalla macro categoria a questa (compresa). */
    public List<CategoriaArticolo> getAntenati() {
        List<CategoriaArticolo> catena = new ArrayList<>();
        for (var c = this; c != null && catena.size() <= PROFONDITA_MASSIMA; c = c.getPadre()) {
            catena.add(c);
        }
        Collections.reverse(catena);
        return catena;
    }

    /** 1 = macro categoria. */
    public int getLivello() {
        return getAntenati().size();
    }

    /** La macro categoria in cima al ramo (questa stessa, se è una macro categoria). */
    public CategoriaArticolo getMacroCategoria() {
        return getAntenati().getFirst();
    }

    /** Descrizioni dalla macro categoria a questa, es. "Materie prime › Legno". */
    public String getPercorso() {
        return String.join(SEPARATORE, getAntenati().stream().map(CategoriaArticolo::getDescrizione).toList());
    }

    /** Vero se questa categoria è {@code id} o sta sotto di essa. */
    public boolean appartieneA(Long id) {
        return id != null && getAntenati().stream().anyMatch(c -> Objects.equals(c.getId(), id));
    }

    /** Si può assegnare a un articolo: attiva lei e tutte quelle sopra. */
    public boolean isUsabile() {
        return getAntenati().stream().allMatch(CategoriaArticolo::isAttiva);
    }
}
