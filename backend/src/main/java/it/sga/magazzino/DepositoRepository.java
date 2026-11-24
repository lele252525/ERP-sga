package it.sga.magazzino;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DepositoRepository extends JpaRepository<Deposito, Long> {

    List<Deposito> findAllByOrderByCodiceAsc();

    Optional<Deposito> findFirstByPredefinitoTrue();
}
