package it.sga.magazzino;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface MovimentoMagazzinoRepository
        extends JpaRepository<MovimentoMagazzino, Long>, JpaSpecificationExecutor<MovimentoMagazzino> {

    String SALDO = "coalesce(sum(case when m.tipo = it.sga.magazzino.TipoMovimento.CARICO then m.quantita else -m.quantita end), 0)";

    @Query("select " + SALDO + " from MovimentoMagazzino m where m.articolo.id = :articoloId")
    BigDecimal giacenzaTotale(@Param("articoloId") Long articoloId);

    @Query("select " + SALDO + " from MovimentoMagazzino m where m.articolo.id = :articoloId and m.deposito.id = :depositoId")
    BigDecimal giacenza(@Param("articoloId") Long articoloId, @Param("depositoId") Long depositoId);

    /** Righe [articoloId, giacenza] su tutti i depositi. */
    @Query("select m.articolo.id, " + SALDO + " from MovimentoMagazzino m group by m.articolo.id")
    List<Object[]> giacenzePerArticolo();

    /** Righe [articoloId, giacenza] per un singolo deposito. */
    @Query("select m.articolo.id, " + SALDO + " from MovimentoMagazzino m where m.deposito.id = :depositoId group by m.articolo.id")
    List<Object[]> giacenzePerArticolo(@Param("depositoId") Long depositoId);

    List<MovimentoMagazzino> findByFatturaId(Long fatturaId);

    List<MovimentoMagazzino> findByDdtId(Long ddtId);

    /**
     * Righe [articoloId, quantità impegnata]: residuo da evadere delle righe aperte
     * degli ordini clienti aperti o evasi in parte.
     */
    @Query("""
            select r.articolo.id, sum(r.quantita - r.quantitaEvasa)
            from OrdineClienteRiga r
            where r.articolo is not null and r.chiusa = false and r.quantita > r.quantitaEvasa
              and r.ordine.stato in (it.sga.vendite.StatoOrdine.APERTO, it.sga.vendite.StatoOrdine.PARZIALE)
            group by r.articolo.id""")
    List<Object[]> impegnatoPerArticolo();
}
