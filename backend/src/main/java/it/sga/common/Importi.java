package it.sga.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Utilità per importi monetari (arrotondamento commerciale a 2 decimali). */
public final class Importi {

    public static final BigDecimal CENTO = BigDecimal.valueOf(100);

    private Importi() {
    }

    public static BigDecimal euro(BigDecimal valore) {
        return nz(valore).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal nz(BigDecimal valore) {
        return valore == null ? BigDecimal.ZERO : valore;
    }

    public static boolean positivo(BigDecimal valore) {
        return valore != null && valore.signum() > 0;
    }

    /** valore * percentuale / 100, arrotondato al centesimo. */
    public static BigDecimal percentuale(BigDecimal valore, BigDecimal percentuale) {
        return euro(nz(valore).multiply(nz(percentuale)).divide(CENTO, 6, RoundingMode.HALF_UP));
    }
}
