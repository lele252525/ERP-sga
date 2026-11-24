package it.sga.fatturazione;

import it.sga.common.Importi;
import it.sga.common.RigaDocumento;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Calcoli della fattura secondo le regole FatturaPA:
 * <ul>
 *   <li>PrezzoTotale riga = Quantità × PrezzoUnitario × (1 − sconto%), arrotondato a 2 decimali;</li>
 *   <li>riepilogo per coppia (aliquota, natura): imponibile = Σ PrezzoTotale, imposta = imponibile × aliquota;</li>
 *   <li>totale documento = Σ imponibili + Σ imposte.</li>
 * </ul>
 */
public final class CalcoloFattura {

    public record Riepilogo(BigDecimal aliquota, String natura, BigDecimal imponibile, BigDecimal imposta) {
    }

    public record Totali(BigDecimal imponibile, BigDecimal imposta, BigDecimal totale, List<Riepilogo> riepiloghi) {
    }

    private CalcoloFattura() {
    }

    public static BigDecimal prezzoTotale(BigDecimal quantita, BigDecimal prezzoUnitario, BigDecimal scontoPercentuale) {
        var lordo = Importi.nz(quantita).multiply(Importi.nz(prezzoUnitario));
        var fattore = BigDecimal.ONE.subtract(Importi.nz(scontoPercentuale).divide(Importi.CENTO, 6, RoundingMode.HALF_UP));
        return lordo.multiply(fattore).setScale(2, RoundingMode.HALF_UP);
    }

    /** Ricalcola i totali di riga e di testata della fattura. */
    public static Totali ricalcola(Fattura fattura) {
        var totali = ricalcolaRighe(fattura.getRighe());
        fattura.setImponibileTotale(totali.imponibile());
        fattura.setIvaTotale(totali.imposta());
        fattura.setTotale(totali.totale());
        return totali;
    }

    /** Numera le righe, ne ricalcola il prezzo totale e restituisce i totali del documento. */
    public static Totali ricalcolaRighe(List<? extends RigaDocumento> righe) {
        int linea = 1;
        for (var riga : righe) {
            riga.setNumeroLinea(linea++);
            riga.setPrezzoTotale(prezzoTotale(riga.getQuantita(), riga.getPrezzoUnitario(), riga.getScontoPercentuale()));
        }
        return totali(righe);
    }

    public static Totali totali(List<? extends RigaDocumento> righe) {
        Map<String, BigDecimal[]> gruppi = new LinkedHashMap<>();
        for (var r : righe) {
            var aliquota = r.getAliquotaIva().setScale(2, RoundingMode.HALF_UP);
            String chiave = aliquota.toPlainString() + "|" + Objects.toString(r.getNatura(), "");
            gruppi.computeIfAbsent(chiave, k -> new BigDecimal[]{aliquota, BigDecimal.ZERO});
            gruppi.get(chiave)[1] = gruppi.get(chiave)[1].add(r.getPrezzoTotale());
        }
        List<Riepilogo> riepiloghi = new ArrayList<>();
        BigDecimal imponibile = BigDecimal.ZERO, imposta = BigDecimal.ZERO;
        for (var e : gruppi.entrySet()) {
            var aliquota = e.getValue()[0];
            var base = Importi.euro(e.getValue()[1]);
            var iva = Importi.percentuale(base, aliquota);
            String natura = e.getKey().substring(e.getKey().indexOf('|') + 1);
            riepiloghi.add(new Riepilogo(aliquota, natura.isEmpty() ? null : natura, base, iva));
            imponibile = imponibile.add(base);
            imposta = imposta.add(iva);
        }
        riepiloghi.sort((a, b) -> b.aliquota().compareTo(a.aliquota()));
        return new Totali(imponibile, imposta, imponibile.add(imposta), riepiloghi);
    }
}
