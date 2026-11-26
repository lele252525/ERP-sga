package it.sga.distintabase;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Quali righe di distinta valgono in un calcolo.
 * <ul>
 *   <li>{@code vista}: distinta tecnica o di produzione (distinta combinata);</li>
 *   <li>{@code scelte}: righe scelte (alternativa di un gruppo di varianti, accessorio accettato);</li>
 *   <li>{@code escluse}: accessori rifiutati anche se proposti di default;</li>
 *   <li>{@code parametri}: valori dei parametri numerici, per codice (valgono a tutti i livelli);</li>
 *   <li>{@code completa}: struttura completa con tutte le alternative (prodotto "con tutte le opzioni",
 *       solo per consultazione: non si usa per costi, fabbisogni e produzione).</li>
 * </ul>
 * Quello che la configurazione non dice prende la scelta predefinita della distinta.
 */
public record Configurazione(VistaDistinta vista, Set<Long> scelte, Set<Long> escluse,
                             Map<String, BigDecimal> parametri, boolean completa) {

    /** Distinta di produzione con le scelte predefinite. */
    public static final Configurazione PRODUZIONE =
            new Configurazione(VistaDistinta.PRODUZIONE, Set.of(), Set.of(), Map.of(), false);

    public Configurazione {
        vista = vista == null ? VistaDistinta.PRODUZIONE : vista;
        scelte = scelte == null ? Set.of() : Set.copyOf(scelte);
        escluse = escluse == null ? Set.of() : Set.copyOf(escluse);
        parametri = parametri == null ? Map.of() : normalizza(parametri);
    }

    public static Configurazione vista(VistaDistinta vista) {
        return new Configurazione(vista, Set.of(), Set.of(), Map.of(), false);
    }

    public static Configurazione completa(VistaDistinta vista) {
        return new Configurazione(vista, Set.of(), Set.of(), Map.of(), true);
    }

    /** Nessuna scelta esplicita: tutto predefinito. */
    public boolean isPredefinita() {
        return scelte.isEmpty() && escluse.isEmpty() && parametri.isEmpty();
    }

    private static Map<String, BigDecimal> normalizza(Map<String, BigDecimal> parametri) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        parametri.forEach((k, v) -> {
            if (k != null && v != null) {
                m.put(k.trim().toUpperCase(), v);
            }
        });
        return Map.copyOf(m);
    }

    /** Forma compatta salvata sull'ordine di produzione: {@code v=PRODUZIONE;s=1,2;e=3;p=L:1.2,H:0.8}. */
    public String codifica() {
        return "v=" + vista
                + ";s=" + new TreeSet<>(scelte).stream().map(String::valueOf).collect(Collectors.joining(","))
                + ";e=" + new TreeSet<>(escluse).stream().map(String::valueOf).collect(Collectors.joining(","))
                + ";p=" + new java.util.TreeMap<>(parametri).entrySet().stream()
                .map(e -> e.getKey() + ":" + e.getValue().toPlainString()).collect(Collectors.joining(","));
    }

    public static Configurazione decodifica(String testo) {
        if (testo == null || testo.isBlank()) {
            return PRODUZIONE;
        }
        VistaDistinta vista = VistaDistinta.PRODUZIONE;
        Set<Long> scelte = Set.of();
        Set<Long> escluse = Set.of();
        Map<String, BigDecimal> parametri = new LinkedHashMap<>();
        for (var parte : testo.split(";")) {
            int uguale = parte.indexOf('=');
            if (uguale < 0) {
                continue;
            }
            var chiave = parte.substring(0, uguale);
            var valore = parte.substring(uguale + 1);
            switch (chiave) {
                case "v" -> vista = VistaDistinta.valueOf(valore);
                case "s" -> scelte = id(valore);
                case "e" -> escluse = id(valore);
                case "p" -> {
                    for (var coppia : valore.split(",")) {
                        int dp = coppia.indexOf(':');
                        if (dp > 0) {
                            parametri.put(coppia.substring(0, dp), new BigDecimal(coppia.substring(dp + 1)));
                        }
                    }
                }
                default -> {
                }
            }
        }
        return new Configurazione(vista, scelte, escluse, parametri, false);
    }

    private static Set<Long> id(String elenco) {
        if (elenco.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(elenco.split(",")).map(Long::valueOf).collect(Collectors.toSet());
    }
}
