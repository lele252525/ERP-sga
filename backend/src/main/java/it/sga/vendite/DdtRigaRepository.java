package it.sga.vendite;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface DdtRigaRepository extends JpaRepository<DdtRiga, Long> {

    @Query("""
            select r from DdtRiga r join fetch r.ddt d join fetch d.destinatario
            left join fetch r.ordineRiga where r.id in :ids""")
    List<DdtRiga> conDdt(@Param("ids") Collection<Long> ids);
}
