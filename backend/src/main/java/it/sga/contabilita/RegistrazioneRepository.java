package it.sga.contabilita;

import it.sga.contabilita.Enums.CausaleContabile;
import it.sga.contabilita.Enums.RegistroIva;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface RegistrazioneRepository extends JpaRepository<Registrazione, Long>, JpaSpecificationExecutor<Registrazione> {

    List<Registrazione> findByFatturaIdAndCausaleIn(Long fatturaId, Collection<CausaleContabile> causali);

    List<Registrazione> findByRiferimentoRegistrazioneId(Long registrazioneId);

    /** Totale incassato per fattura (registrazioni di INCASSO). */
    @Query("""
            select coalesce(sum(r.totaleDocumento), 0) from Registrazione r
            where r.fatturaId = :fatturaId and r.causale = :causale
            """)
    BigDecimal sommaPerFattura(@Param("fatturaId") Long fatturaId, @Param("causale") CausaleContabile causale);

    default BigDecimal incassatoFattura(Long fatturaId) {
        return sommaPerFattura(fatturaId, CausaleContabile.INCASSO);
    }

    /** Righe [fatturaId, incassato] per tutte le fatture con incassi. */
    @Query("""
            select r.fatturaId, sum(r.totaleDocumento) from Registrazione r
            where r.fatturaId is not null and r.causale = :causale
            group by r.fatturaId
            """)
    List<Object[]> sommaPerFattura(@Param("causale") CausaleContabile causale);

    default List<Object[]> incassatoPerFattura() {
        return sommaPerFattura(CausaleContabile.INCASSO);
    }

    /** Righe [registrazioneId, pagato] per le fatture d'acquisto con pagamenti. */
    @Query("""
            select r.riferimentoRegistrazioneId, sum(r.totaleDocumento) from Registrazione r
            where r.riferimentoRegistrazioneId is not null and r.causale = :causale
            group by r.riferimentoRegistrazioneId
            """)
    List<Object[]> sommaPerRiferimento(@Param("causale") CausaleContabile causale);

    default List<Object[]> pagatoPerFatturaAcquisto() {
        return sommaPerRiferimento(CausaleContabile.PAGAMENTO);
    }

    // ---------------------------------------------------------------- saldi

    /** Righe [contoId, totaleDare, totaleAvere] fino alla data indicata (inclusa). */
    @Query("""
            select rr.conto.id, coalesce(sum(rr.dare), 0), coalesce(sum(rr.avere), 0)
            from RegistrazioneRiga rr join rr.registrazione r
            where r.dataRegistrazione <= :al
            group by rr.conto.id
            """)
    List<Object[]> saldiConti(@Param("al") LocalDate al);

    /** Righe [contoId, totaleDare, totaleAvere] in un intervallo di date. */
    @Query("""
            select rr.conto.id, coalesce(sum(rr.dare), 0), coalesce(sum(rr.avere), 0)
            from RegistrazioneRiga rr join rr.registrazione r
            where r.dataRegistrazione between :dal and :al
            group by rr.conto.id
            """)
    List<Object[]> movimentiConti(@Param("dal") LocalDate dal, @Param("al") LocalDate al);

    @Query("""
            select coalesce(sum(rr.dare - rr.avere), 0)
            from RegistrazioneRiga rr join rr.registrazione r
            where rr.conto.id = :contoId and r.dataRegistrazione < :prima
            """)
    BigDecimal saldoContoPrimaDi(@Param("contoId") Long contoId, @Param("prima") LocalDate prima);

    /** Movimenti sui conti di liquidità (prima nota) nel periodo. */
    @Query("""
            select rr from RegistrazioneRiga rr
              join fetch rr.registrazione r
              join fetch rr.conto c
            where c.liquidita = true and r.dataRegistrazione between :dal and :al
            order by r.dataRegistrazione, r.numero, rr.id
            """)
    List<RegistrazioneRiga> movimentiLiquidita(@Param("dal") LocalDate dal, @Param("al") LocalDate al);

    // ---------------------------------------------------------------- IVA

    @Query("""
            select ri from RegistrazioneIva ri
              join fetch ri.registrazione r
              left join fetch r.soggetto
            where ri.registro = :registro and r.dataRegistrazione between :dal and :al
            order by r.dataRegistrazione, r.numero
            """)
    List<RegistrazioneIva> registroIva(@Param("registro") RegistroIva registro,
                                       @Param("dal") LocalDate dal, @Param("al") LocalDate al);
}
