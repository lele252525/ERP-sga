package it.sga.magazzino;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface MovimentoMagazzinoRepository
        extends JpaRepository<MovimentoMagazzino, Long>, JpaSpecificationExecutor<MovimentoMagazzino> {

    String NON_STORNATO = " and m.stornoDiId is null"
            + " and not exists (select 1 from MovimentoMagazzino s where s.stornoDiId = m.id)";

    /** Movimenti di un DDT ancora validi: né storni né già stornati. */
    @Query("select m from MovimentoMagazzino m where m.ddtId = :id" + NON_STORNATO + " order by m.id")
    List<MovimentoMagazzino> validiDelDdt(@Param("id") Long ddtId);

    @Query("select m from MovimentoMagazzino m where m.fatturaId = :id" + NON_STORNATO + " order by m.id")
    List<MovimentoMagazzino> validiDellaFattura(@Param("id") Long fatturaId);

    @Query("select m from MovimentoMagazzino m where m.ordineProduzioneId = :id" + NON_STORNATO + " order by m.id")
    List<MovimentoMagazzino> validiDellOrdineProduzione(@Param("id") Long ordineProduzioneId);

    List<MovimentoMagazzino> findByOrdineProduzioneIdOrderById(Long ordineProduzioneId);

    boolean existsByStornoDiId(Long id);

    /** Righe [id originale, id storno] per i movimenti indicati che sono stati stornati. */
    @Query("select s.stornoDiId, s.id from MovimentoMagazzino s where s.stornoDiId in :ids")
    List<Object[]> storniDi(@Param("ids") Collection<Long> ids);

    boolean existsByArticoloId(Long articoloId);
}
