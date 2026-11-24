package it.sga.anagrafiche;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProcessoRepository extends JpaRepository<Processo, Long>, JpaSpecificationExecutor<Processo> {

    boolean existsByCodice(String codice);

    boolean existsByCodiceAndIdNot(String codice, Long id);

    @Query("select distinct p.reparto from Processo p where p.reparto is not null order by p.reparto")
    List<String> reparti();

    /** Numero di distinte base che usano il processo nel proprio ciclo. */
    @Query("select count(distinct f.distinta.id) from DistintaBaseFase f where f.processo.id = :processoId")
    long contaDistinte(@Param("processoId") Long processoId);
}
