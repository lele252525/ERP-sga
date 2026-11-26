package it.sga.distintabase;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DistintaBaseRepository extends JpaRepository<DistintaBase, Long> {

    @Query("select d from DistintaBase d join fetch d.articolo a order by a.codice, d.versione desc")
    List<DistintaBase> elenco();

    Optional<DistintaBase> findFirstByArticoloIdAndStato(Long articoloId, StatoDistinta stato);

    default Optional<DistintaBase> rilasciata(Long articoloId) {
        return findFirstByArticoloIdAndStato(articoloId, StatoDistinta.RILASCIATA);
    }

    List<DistintaBase> findByArticoloId(Long articoloId);

    @Query("select coalesce(max(d.versione), 0) from DistintaBase d where d.articolo.id = :articoloId")
    int ultimaVersione(@Param("articoloId") Long articoloId);

    /** Distinte in cui l'articolo compare come componente ("dove usato"). */
    @Query("""
            select r from DistintaBaseRiga r
              join fetch r.distinta d
              join fetch d.articolo
            where r.componente.id = :articoloId
            order by d.articolo.codice
            """)
    List<DistintaBaseRiga> doveUsato(@Param("articoloId") Long articoloId);

    /** Versioni rilasciate con righe e componenti: la struttura in uso di tutta l'azienda. */
    @Query("""
            select distinct d from DistintaBase d
              join fetch d.articolo
              left join fetch d.righe r
              left join fetch r.componente
            where d.stato = it.sga.distintabase.StatoDistinta.RILASCIATA
            """)
    List<DistintaBase> rilasciateConRighe();

    @Query("select count(r) from DistintaBaseRiga r where r.distinta.id = :distintaId")
    long contaRighe(@Param("distintaId") Long distintaId);
}
