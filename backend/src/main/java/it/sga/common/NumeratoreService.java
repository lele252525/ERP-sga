package it.sga.common;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Numerazioni progressive per tenant/anno senza "buchi":
 * il numero viene assegnato nella stessa transazione del documento,
 * quindi se il documento va in rollback il numero non viene consumato.
 */
@Service
public class NumeratoreService {

    public static final String FATTURA_VENDITA = "FATTURA_VENDITA";
    public static final String PROTOCOLLO_CONTABILE = "PROTOCOLLO_CONTABILE";
    public static final String PROGRESSIVO_INVIO_SDI = "PROGRESSIVO_INVIO_SDI";
    public static final String OFFERTA = "OFFERTA";
    public static final String ORDINE_CLIENTE = "ORDINE_CLIENTE";
    public static final String DDT = "DDT";
    public static final String ORDINE_PRODUZIONE = "ORDINE_PRODUZIONE";

    private final EntityManager em;

    public NumeratoreService(EntityManager em) {
        this.em = em;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public int prossimo(String tipo, int anno) {
        var numeratore = em.createQuery(
                        "select n from Numeratore n where n.tipo = :tipo and n.anno = :anno", Numeratore.class)
                .setParameter("tipo", tipo)
                .setParameter("anno", anno)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultStream()
                .findFirst()
                .orElseGet(() -> {
                    var nuovo = new Numeratore();
                    nuovo.setTipo(tipo);
                    nuovo.setAnno(anno);
                    em.persist(nuovo);
                    em.flush();
                    return nuovo;
                });
        numeratore.setUltimoNumero(numeratore.getUltimoNumero() + 1);
        return numeratore.getUltimoNumero();
    }
}
