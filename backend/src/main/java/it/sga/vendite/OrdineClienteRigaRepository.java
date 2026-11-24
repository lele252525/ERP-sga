package it.sga.vendite;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface OrdineClienteRigaRepository extends JpaRepository<OrdineClienteRiga, Long> {

    /** Righe bloccate in scrittura: evasione e controllo del residuo non si sovrappongono. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from OrdineClienteRiga r join fetch r.ordine where r.id in :ids")
    List<OrdineClienteRiga> perAggiornamento(@Param("ids") Collection<Long> ids);

    @Query("select r from OrdineClienteRiga r join fetch r.ordine o join fetch o.cliente where r.id in :ids")
    List<OrdineClienteRiga> conOrdine(@Param("ids") Collection<Long> ids);

    /** Righe [rigaOrdineId, quantità] consegnate con DDT emessi. */
    @Query("""
            select r.ordineRiga.id, sum(r.quantita) from DdtRiga r
            where r.ordineRiga.id in :ids and r.ddt.stato <> it.sga.vendite.StatoDdt.BOZZA
            group by r.ordineRiga.id""")
    List<Object[]> consegnato(@Param("ids") Collection<Long> ids);

    /** Righe [rigaOrdineId, quantità] fatturate direttamente (senza DDT) con fatture emesse. */
    @Query("""
            select r.ordineRigaId, sum(r.quantita) from FatturaRiga r
            where r.ordineRigaId in :ids and r.ddtRigaId is null
              and r.fattura.stato <> it.sga.fatturazione.StatoFattura.BOZZA
              and r.fattura.tipoDocumento <> it.sga.fatturazione.TipoDocumento.TD04
            group by r.ordineRigaId""")
    List<Object[]> fatturato(@Param("ids") Collection<Long> ids);

    /** Righe con residuo da consegnare degli ordini aperti, per data di consegna. */
    @Query("""
            select r from OrdineClienteRiga r join fetch r.ordine o join fetch o.cliente
            where o.stato in (it.sga.vendite.StatoOrdine.APERTO, it.sga.vendite.StatoOrdine.PARZIALE)
              and r.chiusa = false and r.quantita > r.quantitaEvasa
            order by coalesce(r.dataConsegna, o.dataConsegna, o.data), o.anno, o.numero, r.numeroLinea""")
    List<OrdineClienteRiga> daEvadere();

    @Query("select count(d) from DdtRiga d where d.ordineRiga.id in :ids")
    long contaRigheDdt(@Param("ids") Collection<Long> ids);

    @Query("select count(f) from FatturaRiga f where f.ordineRigaId in :ids")
    long contaRigheFattura(@Param("ids") Collection<Long> ids);

    /** La riga è citata da un DDT o da una fattura, anche in bozza. */
    default boolean usate(Collection<Long> ids) {
        return !ids.isEmpty() && (contaRigheDdt(ids) > 0 || contaRigheFattura(ids) > 0);
    }
}
