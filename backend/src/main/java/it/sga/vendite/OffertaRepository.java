package it.sga.vendite;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface OffertaRepository extends JpaRepository<Offerta, Long>, JpaSpecificationExecutor<Offerta> {
}
