package it.sga.distintabase;

import it.sga.anagrafiche.Articolo;
import it.sga.common.BusinessException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Fotografia della struttura in uso (versioni rilasciate di tutte le distinte, vista di produzione):
 * grafo padre-figlio su cui si calcolano livelli, implosione, componenti esclusivi e piano.
 */
final class Struttura {

    private final Map<Long, DistintaBase> perArticolo = new HashMap<>();
    /** componente -> righe (rilasciate, vista di produzione) in cui compare */
    private final Map<Long, List<DistintaBaseRiga>> padri = new HashMap<>();
    /** componente -> righe rilasciate di qualunque vista (anche solo tecnica) */
    private final Map<Long, List<DistintaBaseRiga>> padriTutti = new HashMap<>();
    private final Map<Long, Articolo> articoli = new HashMap<>();
    private final Map<Long, Integer> livelli = new HashMap<>();

    Struttura(List<DistintaBase> rilasciate) {
        for (var d : rilasciate) {
            perArticolo.put(d.getArticolo().getId(), d);
            articoli.put(d.getArticolo().getId(), d.getArticolo());
            for (var r : d.getRighe()) {
                articoli.putIfAbsent(r.getComponente().getId(), r.getComponente());
                padriTutti.computeIfAbsent(r.getComponente().getId(), k -> new ArrayList<>()).add(r);
                if (r.getVista().compareIn(VistaDistinta.PRODUZIONE)) {
                    padri.computeIfAbsent(r.getComponente().getId(), k -> new ArrayList<>()).add(r);
                }
            }
        }
    }

    Optional<DistintaBase> distinta(Long articoloId) {
        return Optional.ofNullable(perArticolo.get(articoloId));
    }

    List<DistintaBaseRiga> padri(Long articoloId) {
        return padri.getOrDefault(articoloId, List.of());
    }

    /** Righe in cui il codice compare, in qualunque vista. */
    List<DistintaBaseRiga> padriTutti(Long articoloId) {
        return padriTutti.getOrDefault(articoloId, List.of());
    }

    /** Tutte le righe della distinta in uso dell'articolo, in qualunque vista. */
    List<DistintaBaseRiga> figliTutti(Long articoloId) {
        var d = perArticolo.get(articoloId);
        return d == null ? List.of() : d.getRighe();
    }

    List<DistintaBase> distinte() {
        return List.copyOf(perArticolo.values());
    }

    /** Righe di produzione della distinta in uso dell'articolo (tutte le alternative). */
    List<DistintaBaseRiga> figli(Long articoloId) {
        var d = perArticolo.get(articoloId);
        return d == null ? List.of()
                : d.getRighe().stream().filter(r -> r.getVista().compareIn(VistaDistinta.PRODUZIONE)).toList();
    }

    Map<Long, Articolo> articoli() {
        return articoli;
    }

    boolean fantasma(Articolo a) {
        return !a.isGestitoAMagazzino() && perArticolo.containsKey(a.getId());
    }

    /**
     * Low-level code: 0 per i codici che non sono componenti di nulla, altrimenti uno più del livello
     * più basso tra i padri. Ogni codice si calcola dopo tutti i suoi padri.
     */
    int livello(Long articoloId) {
        return livello(articoloId, 0);
    }

    private int livello(Long articoloId, int profondita) {
        BusinessException.check(profondita <= DistintaBaseService.PROFONDITA_MASSIMA,
                "Struttura delle distinte troppo profonda o circolare");
        var noto = livelli.get(articoloId);
        if (noto != null) {
            return noto;
        }
        int livello = 0;
        for (var r : padri(articoloId)) {
            livello = Math.max(livello, livello(r.getDistinta().getArticolo().getId(), profondita + 1) + 1);
        }
        livelli.put(articoloId, livello);
        return livello;
    }

    /** Quantità effettiva di una riga per la struttura (parametro al valore proposto, altrimenti 1). */
    static BigDecimal quantita(DistintaBaseRiga r) {
        if (r.getParametro() == null) {
            return r.getQuantitaEffettiva();
        }
        var valore = r.getDistinta().getParametri().stream().filter(p -> p.getCodice().equals(r.getParametro()))
                .map(DistintaParametro::getPredefinito).filter(java.util.Objects::nonNull).findFirst()
                .orElse(BigDecimal.ONE);
        return r.getQuantitaEffettiva(valore);
    }
}
