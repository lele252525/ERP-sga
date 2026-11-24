package it.sga.fatturazione;

import java.util.Map;
import java.util.Set;

/** Codici "Natura" ammessi dalle specifiche FatturaPA 1.2.x e relativi riferimenti normativi. */
public final class NaturaIva {

    private static final Map<String, String> RIFERIMENTI = Map.ofEntries(
            Map.entry("N1", "Escluse ex art. 15 DPR 633/72"),
            Map.entry("N2.1", "Non soggette ad IVA ai sensi degli artt. da 7 a 7-septies DPR 633/72"),
            Map.entry("N2.2", "Non soggette - altri casi"),
            Map.entry("N3.1", "Non imponibili - esportazioni (art. 8 DPR 633/72)"),
            Map.entry("N3.2", "Non imponibili - cessioni intracomunitarie (art. 41 DL 331/93)"),
            Map.entry("N3.3", "Non imponibili - cessioni verso San Marino"),
            Map.entry("N3.4", "Non imponibili - operazioni assimilate alle cessioni all'esportazione"),
            Map.entry("N3.5", "Non imponibili - a seguito di dichiarazioni d'intento"),
            Map.entry("N3.6", "Non imponibili - altre operazioni"),
            Map.entry("N4", "Esenti ex art. 10 DPR 633/72"),
            Map.entry("N5", "Regime del margine / IVA non esposta in fattura"),
            Map.entry("N6.1", "Inversione contabile - cessione di rottami e altri materiali di recupero"),
            Map.entry("N6.2", "Inversione contabile - cessione di oro e argento"),
            Map.entry("N6.3", "Inversione contabile - subappalto nel settore edile"),
            Map.entry("N6.4", "Inversione contabile - cessione di fabbricati"),
            Map.entry("N6.5", "Inversione contabile - cessione di telefoni cellulari"),
            Map.entry("N6.6", "Inversione contabile - cessione di prodotti elettronici"),
            Map.entry("N6.7", "Inversione contabile - prestazioni comparto edile e settori connessi"),
            Map.entry("N6.8", "Inversione contabile - operazioni settore energetico"),
            Map.entry("N6.9", "Inversione contabile - altri casi"),
            Map.entry("N7", "IVA assolta in altro stato UE")
    );

    /** Nature soggette a imposta di bollo (2 € oltre 77,47 € di importo non soggetto a IVA). */
    private static final Set<String> SOGGETTE_BOLLO = Set.of("N1", "N2.1", "N2.2", "N3.5", "N3.6", "N4");

    private NaturaIva() {
    }

    public static boolean valida(String natura) {
        return natura != null && RIFERIMENTI.containsKey(natura);
    }

    public static String riferimentoNormativo(String natura) {
        return RIFERIMENTI.getOrDefault(natura, "Operazione non soggetta");
    }

    public static boolean soggettaBollo(String natura) {
        return natura != null && SOGGETTE_BOLLO.contains(natura);
    }
}
