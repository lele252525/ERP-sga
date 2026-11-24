package it.sga.anagrafiche;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface SoggettoRepository extends JpaRepository<Soggetto, Long>, JpaSpecificationExecutor<Soggetto> {
}
