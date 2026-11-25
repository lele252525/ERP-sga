package it.sga.anagrafiche;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UnitaMisuraRepository extends JpaRepository<UnitaMisura, Long> {

    List<UnitaMisura> findAllByOrderByCodiceAsc();

    Optional<UnitaMisura> findByCodice(String codice);

    boolean existsByCodice(String codice);

    boolean existsByCodiceAndIdNot(String codice, Long id);
}
