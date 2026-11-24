package it.sga.anagrafiche;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface ArticoloRepository extends JpaRepository<Articolo, Long>, JpaSpecificationExecutor<Articolo> {

    Optional<Articolo> findByCodice(String codice);

    boolean existsByCodiceAndIdNot(String codice, Long id);

    boolean existsByCodice(String codice);
}
