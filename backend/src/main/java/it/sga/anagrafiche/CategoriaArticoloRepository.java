package it.sga.anagrafiche;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface CategoriaArticoloRepository extends JpaRepository<CategoriaArticolo, Long> {

    boolean existsByCodice(String codice);

    boolean existsByCodiceAndIdNot(String codice, Long id);

    /** Numero di articoli assegnati direttamente a ogni categoria: [categoriaId, numero]. */
    @Query("select a.categoria.id, count(a) from Articolo a where a.categoria is not null group by a.categoria.id")
    List<Object[]> contaArticoli();
}
