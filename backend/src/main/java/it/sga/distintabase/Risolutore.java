package it.sga.distintabase;

import it.sga.common.BusinessException;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Applica una {@link Configurazione} alle righe di una distinta: vista (tecnica o produzione),
 * alternative dei gruppi di varianti, accessori facoltativi, vincoli e parametri.
 * <p>
 * Un'istanza serve per un calcolo (anche su più livelli): raccoglie le scelte applicate per la
 * descrizione della configurazione e le righe condizionate incontrate, per segnalare le scelte che
 * non appartengono alla struttura.
 */
final class Risolutore {

    /** Riga valida nel calcolo, con la quantità effettiva per 1 unità del padre (parametro incluso). */
    record RigaAttiva(DistintaBaseRiga riga, BigDecimal quantita) {
    }

    private final Configurazione cfg;
    private final Set<String> descrizioni = new LinkedHashSet<>();
    private final Set<Long> condizionateViste = new HashSet<>();

    Risolutore(Configurazione cfg) {
        this.cfg = cfg == null ? Configurazione.PRODUZIONE : cfg;
    }

    Configurazione configurazione() {
        return cfg;
    }

    /** Righe della distinta valide per la configurazione, nell'ordine della distinta. */
    List<RigaAttiva> risolvi(DistintaBase d) {
        var candidate = d.getRighe().stream().filter(r -> r.getVista().compareIn(cfg.vista())).toList();
        candidate.stream().filter(DistintaBaseRiga::isCondizionata).forEach(r -> condizionateViste.add(r.getId()));
        if (cfg.completa()) {
            List<RigaAttiva> tutte = new ArrayList<>();
            for (var r : candidate) {
                tutte.add(new RigaAttiva(r, r.getQuantitaEffettiva(valoreCompleta(d, r))));
            }
            return tutte;
        }
        String padre = d.getArticolo().getCodice();
        Set<DistintaBaseRiga> incluse = new LinkedHashSet<>();
        Map<String, DistintaBaseRiga> sceltaGruppo = new LinkedHashMap<>();
        Set<String> gruppiEspliciti = new HashSet<>();

        Map<String, List<DistintaBaseRiga>> gruppi = new LinkedHashMap<>();
        for (var r : candidate) {
            if (r.getVariante() != null) {
                gruppi.computeIfAbsent(r.getVariante(), k -> new ArrayList<>()).add(r);
            }
        }
        for (var e : gruppi.entrySet()) {
            var scelte = e.getValue().stream().filter(r -> cfg.scelte().contains(r.getId())).toList();
            BusinessException.check(scelte.size() <= 1,
                    padre + ": per " + e.getKey() + " si sceglie una sola alternativa");
            if (scelte.size() == 1) {
                sceltaGruppo.put(e.getKey(), scelte.getFirst());
                gruppiEspliciti.add(e.getKey());
            } else {
                sceltaGruppo.put(e.getKey(), e.getValue().stream().filter(DistintaBaseRiga::isPredefinita)
                        .findFirst().orElse(e.getValue().getFirst()));
            }
        }
        for (var r : candidate) {
            if (!r.isCondizionata()) {
                incluse.add(r);
            } else if (r.isOpzionale()
                    && (cfg.scelte().contains(r.getId()) || (r.isPredefinita() && !cfg.escluse().contains(r.getId())))) {
                incluse.add(r);
            }
        }
        incluse.addAll(sceltaGruppo.values());

        // Vincoli RICHIEDE: inseriscono gli accessori o cambiano l'alternativa non scelta esplicitamente
        for (int giro = 0; giro < 50; giro++) {
            boolean cambiato = false;
            for (var v : d.getVincoli()) {
                if (v.getTipo() != TipoVincolo.RICHIEDE || !contiene(incluse, v.getSe().getId())
                        || contiene(incluse, v.getAllora().getId())) {
                    continue;
                }
                var bersaglio = candidate.stream().filter(r -> r.getComponente().getId().equals(v.getAllora().getId()))
                        .findFirst().orElse(null);
                if (bersaglio == null) {
                    continue;
                }
                String motivo = padre + ": " + v.getSe().getCodice() + " richiede " + v.getAllora().getCodice();
                if (bersaglio.isOpzionale()) {
                    BusinessException.check(!cfg.escluse().contains(bersaglio.getId()), motivo + ", che è stato escluso");
                    incluse.add(bersaglio);
                } else if (bersaglio.getVariante() != null) {
                    var gruppo = bersaglio.getVariante();
                    BusinessException.check(!gruppiEspliciti.contains(gruppo),
                            motivo + ", ma per " + gruppo + " è stato scelto " + sceltaGruppo.get(gruppo).getComponente().getCodice());
                    incluse.remove(sceltaGruppo.get(gruppo));
                    sceltaGruppo.put(gruppo, bersaglio);
                    incluse.add(bersaglio);
                    gruppiEspliciti.add(gruppo);
                }
                cambiato = true;
            }
            if (!cambiato) {
                break;
            }
        }
        // Vincoli ESCLUDE: combinazioni non ammesse
        for (var v : d.getVincoli()) {
            if (v.getTipo() == TipoVincolo.ESCLUDE && contiene(incluse, v.getSe().getId())
                    && contiene(incluse, v.getAllora().getId())) {
                throw new BusinessException(padre + ": combinazione non ammessa, " + v.getSe().getCodice()
                        + " esclude " + v.getAllora().getCodice()
                        + (v.getNote() == null ? "" : " (" + v.getNote() + ")"));
            }
        }

        List<RigaAttiva> attive = new ArrayList<>();
        for (var r : candidate) {
            if (!incluse.contains(r)) {
                continue;
            }
            if (r.getVariante() != null) {
                descrizioni.add(r.getVariante() + ": " + r.getComponente().getCodice());
            } else if (r.isOpzionale()) {
                descrizioni.add("con " + r.getComponente().getCodice());
            }
            attive.add(new RigaAttiva(r, r.getQuantitaEffettiva(valore(d, r))));
        }
        return attive;
    }

    private static boolean contiene(Set<DistintaBaseRiga> righe, Long componenteId) {
        return righe.stream().anyMatch(r -> r.getComponente().getId().equals(componenteId));
    }

    private BigDecimal valore(DistintaBase d, DistintaBaseRiga r) {
        if (r.getParametro() == null) {
            return null;
        }
        var p = parametro(d, r.getParametro());
        var valore = cfg.parametri().getOrDefault(p.getCodice(), p.getPredefinito());
        String nome = p.getDescrizione() == null ? p.getCodice() : p.getDescrizione() + " (" + p.getCodice() + ")";
        BusinessException.check(valore != null, d.getArticolo().getCodice() + ": indica il valore di " + nome);
        BusinessException.check(valore.signum() > 0, d.getArticolo().getCodice() + ": " + nome + " deve essere maggiore di zero");
        BusinessException.check(p.getMinimo() == null || valore.compareTo(p.getMinimo()) >= 0,
                d.getArticolo().getCodice() + ": " + nome + " vale almeno " + numero(p.getMinimo()));
        BusinessException.check(p.getMassimo() == null || valore.compareTo(p.getMassimo()) <= 0,
                d.getArticolo().getCodice() + ": " + nome + " vale al massimo " + numero(p.getMassimo()));
        descrizioni.add(p.getCodice() + " = " + numero(valore) + (p.getUnitaMisura() == null ? "" : " " + p.getUnitaMisura()));
        return valore;
    }

    private static BigDecimal valoreCompleta(DistintaBase d, DistintaBaseRiga r) {
        if (r.getParametro() == null) {
            return null;
        }
        var p = parametro(d, r.getParametro());
        return p.getPredefinito() == null ? BigDecimal.ONE : p.getPredefinito();
    }

    private static DistintaParametro parametro(DistintaBase d, String codice) {
        return d.getParametri().stream().filter(p -> p.getCodice().equals(codice)).findFirst()
                .orElseThrow(() -> new BusinessException(d.getArticolo().getCodice() + ": il parametro " + codice
                        + " usato da una riga non è definito"));
    }

    /** Controlla che le scelte indicate appartengano alla struttura calcolata. */
    void verificaScelte() {
        var sconosciute = new LinkedHashSet<Long>();
        cfg.scelte().stream().filter(id -> !condizionateViste.contains(id)).forEach(sconosciute::add);
        cfg.escluse().stream().filter(id -> !condizionateViste.contains(id)).forEach(sconosciute::add);
        BusinessException.check(sconosciute.isEmpty(),
                "Scelte non valide per questa distinta (righe " + sconosciute + "): ricarica le opzioni");
    }

    /** Descrizione leggibile delle scelte applicate (vuota se la distinta non è configurabile). */
    String descrizione() {
        return String.join("; ", descrizioni);
    }

    static String numero(BigDecimal v) {
        var f = new DecimalFormat("#,##0.####", DecimalFormatSymbols.getInstance(Locale.ITALY));
        return f.format(v);
    }
}
