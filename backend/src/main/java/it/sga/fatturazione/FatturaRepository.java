package it.sga.fatturazione;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDate;

public interface FatturaRepository extends JpaRepository<Fattura, Long>, JpaSpecificationExecutor<Fattura> {

    /** Verifica di coerenza tra numerazione e date: una fattura con numero inferiore non può avere data successiva. */
    boolean existsByAnnoAndNumeroLessThanAndDataAfter(Integer anno, Integer numero, LocalDate data);
}
