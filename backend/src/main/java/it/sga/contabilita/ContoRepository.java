package it.sga.contabilita;

import it.sga.contabilita.Enums.RuoloConto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ContoRepository extends JpaRepository<Conto, Long> {

    List<Conto> findAllByOrderByCodiceAsc();

    List<Conto> findByLiquiditaTrueAndAttivoTrueOrderByCodiceAsc();

    Optional<Conto> findByRuoloSistema(RuoloConto ruolo);

    boolean existsByCodiceAndIdNot(String codice, Long id);

    boolean existsByCodice(String codice);
}
