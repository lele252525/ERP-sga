package it.sga.vendite;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDate;
import java.util.List;

public interface DdtRepository extends JpaRepository<Ddt, Long>, JpaSpecificationExecutor<Ddt> {

    /** Coerenza tra numerazione e date: un DDT con numero inferiore non può avere data successiva. */
    boolean existsByAnnoAndNumeroLessThanAndDataAfter(Integer anno, Integer numero, LocalDate data);

    List<Ddt> findByFatturaId(Long fatturaId);
}
