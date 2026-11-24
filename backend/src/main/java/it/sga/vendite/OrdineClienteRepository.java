package it.sga.vendite;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OrdineClienteRepository extends JpaRepository<OrdineCliente, Long>, JpaSpecificationExecutor<OrdineCliente> {

    Optional<OrdineCliente> findByOffertaId(Long offertaId);

    /** Righe [offertaId, ordineId, numero, anno] degli ordini generati dalle offerte indicate. */
    @Query("select o.offerta.id, o.id, o.numero, o.anno from OrdineCliente o where o.offerta.id in :offerte")
    List<Object[]> perOfferte(@Param("offerte") Collection<Long> offerte);
}
