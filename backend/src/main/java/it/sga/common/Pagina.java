package it.sga.common;

import java.util.List;

/**
 * Pagina di risultati di un elenco paginato.
 *
 * @param pagina numero della pagina, a partire da 0
 */
public record Pagina<T>(List<T> contenuto, int pagina, int dimensione, long totaleElementi, int totalePagine) {

    public static <T> Pagina<T> di(List<T> contenuto, int pagina, int dimensione, long totaleElementi) {
        int totalePagine = dimensione == 0 ? 0 : (int) ((totaleElementi + dimensione - 1) / dimensione);
        return new Pagina<>(contenuto, pagina, dimensione, totaleElementi, totalePagine);
    }
}
