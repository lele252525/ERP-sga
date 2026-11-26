package it.sga.distintabase;

import it.sga.common.BusinessException;
import it.sga.distintabase.DistintaBaseDto.VocePiano;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lettura dei parametri compatti delle richieste di calcolo in GET. */
final class Parametri {

    private Parametri() {
    }

    /** {@code "1,2,3"} diventa [1, 2, 3]. */
    static List<Long> id(String testo) {
        List<Long> id = new ArrayList<>();
        if (testo == null || testo.isBlank()) {
            return id;
        }
        for (var parte : testo.split(",")) {
            if (!parte.isBlank()) {
                id.add(intero(parte.trim(), "identificativo"));
            }
        }
        return id;
    }

    /** {@code "L:1.2,H:0.8"} diventa {L=1.2, H=0.8}. */
    static Map<String, BigDecimal> valori(String testo) {
        Map<String, BigDecimal> valori = new LinkedHashMap<>();
        if (testo == null || testo.isBlank()) {
            return valori;
        }
        for (var coppia : testo.split(",")) {
            int dp = coppia.indexOf(':');
            BusinessException.check(dp > 0, "Parametro non valido: " + coppia + " (atteso CODICE:valore)");
            valori.put(coppia.substring(0, dp).trim().toUpperCase(), numero(coppia.substring(dp + 1).trim(), "valore"));
        }
        return valori;
    }

    /** {@code "12:100,15:50"} diventa le voci del piano. */
    static List<VocePiano> voci(String testo) {
        List<VocePiano> voci = new ArrayList<>();
        BusinessException.check(testo != null && !testo.isBlank(), "Indica almeno un articolo e la quantità");
        for (var coppia : testo.split(",")) {
            int dp = coppia.indexOf(':');
            BusinessException.check(dp > 0, "Voce non valida: " + coppia + " (atteso articoloId:quantità)");
            var quantita = numero(coppia.substring(dp + 1).trim(), "quantità");
            BusinessException.check(quantita.signum() > 0, "Le quantità del piano devono essere maggiori di zero");
            voci.add(new VocePiano(intero(coppia.substring(0, dp).trim(), "articolo"), quantita));
        }
        return voci;
    }

    private static Long intero(String testo, String cosa) {
        try {
            return Long.valueOf(testo);
        } catch (NumberFormatException e) {
            throw new BusinessException("Numero non valido per " + cosa + ": " + testo);
        }
    }

    private static BigDecimal numero(String testo, String cosa) {
        try {
            return new BigDecimal(testo);
        } catch (NumberFormatException e) {
            throw new BusinessException("Numero non valido per " + cosa + ": " + testo);
        }
    }
}
