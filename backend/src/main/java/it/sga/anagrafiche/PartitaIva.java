package it.sga.anagrafiche;

/** Validazione formale della partita IVA italiana (cifra di controllo). */
public final class PartitaIva {

    private PartitaIva() {
    }

    public static boolean valida(String piva) {
        if (piva == null || !piva.matches("\\d{11}")) {
            return false;
        }
        int somma = 0;
        for (int i = 0; i < 10; i++) {
            int cifra = piva.charAt(i) - '0';
            if (i % 2 == 1) {
                cifra *= 2;
                if (cifra > 9) {
                    cifra -= 9;
                }
            }
            somma += cifra;
        }
        int controllo = (10 - somma % 10) % 10;
        return controllo == piva.charAt(10) - '0';
    }
}
