package it.sga.distintabase;

import it.sga.anagrafiche.Articolo;
import it.sga.anagrafiche.ArticoloService;
import it.sga.anagrafiche.TipoArticolo;
import it.sga.common.BusinessException;
import it.sga.distintabase.DistintaBaseDto.AnalisiEliminazione;
import it.sga.distintabase.DistintaBaseDto.Azione;
import it.sga.distintabase.DistintaBaseDto.DistintaDuplicata;
import it.sga.distintabase.DistintaBaseDto.Esclusivo;
import it.sga.distintabase.DistintaBaseDto.FabbisognoPiano;
import it.sga.distintabase.DistintaBaseDto.GruppoDuplicati;
import it.sga.distintabase.DistintaBaseDto.Implosione;
import it.sga.distintabase.DistintaBaseDto.LivelloArticolo;
import it.sga.distintabase.DistintaBaseDto.Nodo;
import it.sga.distintabase.DistintaBaseDto.PianoFabbisogni;
import it.sga.distintabase.DistintaBaseDto.ProfiloLivello;
import it.sga.distintabase.DistintaBaseDto.RichiestaPiano;
import it.sga.distintabase.DistintaBaseDto.Riepilogo;
import it.sga.distintabase.DistintaBaseDto.VoceImplosione;
import it.sga.distintabase.DistintaBaseDto.VoceRiepilogo;
import it.sga.magazzino.MagazzinoService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Analisi sulla struttura delle distinte in uso:
 * <ul>
 *   <li><b>esplosione riepilogativa</b>: ogni codice una volta con la quantità totale, livello,
 *       profilo di numerosità e lead time cumulativo;</li>
 *   <li><b>low-level coding</b>: livello di ogni codice = il più basso a cui è usato;</li>
 *   <li><b>implosione</b>: quanto di un componente c'è in ogni semilavorato e prodotto, a tutti i livelli;</li>
 *   <li><b>eliminazione</b>: componenti usati solo dal codice da eliminare (rimanenze inutili);</li>
 *   <li><b>duplicati</b>: distinte uguali, candidate alla standardizzazione;</li>
 *   <li><b>piano dei fabbisogni</b>: fabbisogni lordi e netti di più prodotti, livello per livello.</li>
 * </ul>
 * Tutte usano le versioni rilasciate e la vista di produzione.
 */
@Service
@Transactional(readOnly = true)
public class AnalisiStrutturaService {

    private static final int SCALA = 4;

    private final DistintaBaseRepository repository;
    private final DistintaBaseService distinte;
    private final ArticoloService articoli;
    private final MagazzinoService magazzino;

    public AnalisiStrutturaService(DistintaBaseRepository repository, DistintaBaseService distinte,
                                   ArticoloService articoli, MagazzinoService magazzino) {
        this.repository = repository;
        this.distinte = distinte;
        this.articoli = articoli;
        this.magazzino = magazzino;
    }

    private Struttura struttura() {
        return new Struttura(repository.rilasciateConRighe());
    }

    // ------------------------------------------------------------------ esplosione riepilogativa

    /** Esplosione riepilogativa della distinta per la quantità (default 1). */
    public Riepilogo riepilogo(Long distintaId, BigDecimal quantita, VistaDistinta vista) {
        var esplosione = distinte.esplodi(distintaId, quantita, vista, false);
        Map<Long, Nodo> primi = new LinkedHashMap<>();
        Map<Long, BigDecimal> totali = new HashMap<>();
        Map<Long, Integer> livelli = new HashMap<>();
        Map<Long, Integer> inizi = new HashMap<>();
        var coda = new ArrayDeque<>(esplosione.radice().componenti());
        int profondita = 0;
        while (!coda.isEmpty()) {
            var n = coda.poll();
            primi.putIfAbsent(n.articoloId(), n);
            totali.merge(n.articoloId(), n.quantitaTotale(), BigDecimal::add);
            livelli.merge(n.articoloId(), n.livello(), Math::max);
            inizi.merge(n.articoloId(), n.inizioGiorni(), Math::max);
            profondita = Math.max(profondita, n.livello());
            coda.addAll(n.componenti());
        }
        var codici = primi.values().stream()
                .map(n -> new VoceRiepilogo(n.articoloId(), n.codice(), n.descrizione(), n.tipo(), n.unitaMisura(),
                        livelli.get(n.articoloId()), totali.get(n.articoloId()).setScale(SCALA, RoundingMode.HALF_UP),
                        azione(n), n.leadTimeGiorni(), inizi.get(n.articoloId()), n.categoriaId(), n.categoria()))
                .sorted(Comparator.comparingInt(VoceRiepilogo::livello).thenComparing(VoceRiepilogo::codice))
                .toList();
        List<ProfiloLivello> profilo = new ArrayList<>();
        for (int l = 1; l <= profondita; l++) {
            int livello = l;
            profilo.add(new ProfiloLivello(l, (int) codici.stream().filter(c -> c.livello() == livello).count()));
        }
        var radice = esplosione.radice();
        return new Riepilogo(distintaId, radice.articoloId(), radice.codice(), esplosione.quantita(), esplosione.vista(),
                profondita, profondita <= 1 ? "A_PETTINE" : "COMPLESSA", esplosione.leadTimeCumulativo(), codici, profilo);
    }

    private static Azione azione(Nodo n) {
        if (n.tipo() == TipoArticolo.FITTIZIO) {
            return Azione.PIANIFICAZIONE;
        }
        if (n.fantasma()) {
            return Azione.FANTASMA;
        }
        return n.componenti().isEmpty() ? Azione.ACQUISTARE : Azione.PRODURRE;
    }

    // ------------------------------------------------------------------ livelli

    /** Low-level code di tutti i codici presenti nelle distinte in uso. */
    public List<LivelloArticolo> livelli() {
        var s = struttura();
        return s.articoli().values().stream()
                .map(a -> new LivelloArticolo(a.getId(), a.getCodice(), a.getDescrizione(), a.getTipo(), s.livello(a.getId()),
                        s.distinta(a.getId()).isPresent(), s.fantasma(a),
                        (int) s.padri(a.getId()).stream().map(r -> r.getDistinta().getArticolo().getId()).distinct().count()))
                .sorted(Comparator.comparingInt(LivelloArticolo::livello).thenComparing(LivelloArticolo::codice))
                .toList();
    }

    // ------------------------------------------------------------------ implosione

    private record Contenuto(BigDecimal quantita, boolean condizionata) {
    }

    /**
     * Implosione: per ogni semilavorato e prodotto che contiene il componente (a qualunque livello)
     * la quantità contenuta in 1 unità, sommando tutti i percorsi.
     */
    public Implosione implosione(Long articoloId) {
        var articolo = articoli.trova(articoloId);
        var s = struttura();
        Set<Long> antenati = new LinkedHashSet<>();
        var coda = new ArrayDeque<Long>();
        coda.add(articoloId);
        while (!coda.isEmpty()) {
            for (var r : s.padri(coda.poll())) {
                var padre = r.getDistinta().getArticolo().getId();
                if (antenati.add(padre)) {
                    coda.add(padre);
                }
            }
        }
        Map<Long, Contenuto> memo = new HashMap<>();
        List<VoceImplosione> voci = new ArrayList<>();
        for (var id : antenati) {
            var c = contenuto(id, articoloId, antenati, s, memo, 0);
            var d = s.distinta(id).orElseThrow();
            var a = d.getArticolo();
            boolean diretto = s.figli(id).stream().anyMatch(r -> r.getComponente().getId().equals(articoloId));
            voci.add(new VoceImplosione(a.getId(), a.getCodice(), a.getDescrizione(), a.getTipo(), s.livello(id),
                    c.quantita().setScale(SCALA, RoundingMode.HALF_UP), diretto, c.condizionata(), d.getId(), d.getVersione()));
        }
        voci.sort(Comparator.comparingInt(VoceImplosione::livello).thenComparing(VoceImplosione::codice));
        return new Implosione(articolo.getId(), articolo.getCodice(), articolo.getDescrizione(), s.livello(articoloId), voci);
    }

    private Contenuto contenuto(Long padre, Long cercato, Set<Long> antenati, Struttura s, Map<Long, Contenuto> memo,
                                int profondita) {
        BusinessException.check(profondita <= DistintaBaseService.PROFONDITA_MASSIMA, "Struttura troppo profonda o circolare");
        var noto = memo.get(padre);
        if (noto != null) {
            return noto;
        }
        BigDecimal q = BigDecimal.ZERO;
        boolean condizionata = false;
        for (var r : s.figli(padre)) {
            var figlio = r.getComponente().getId();
            if (figlio.equals(cercato)) {
                q = q.add(Struttura.quantita(r));
                condizionata |= r.isCondizionata();
            } else if (antenati.contains(figlio)) {
                var sotto = contenuto(figlio, cercato, antenati, s, memo, profondita + 1);
                q = q.add(Struttura.quantita(r).multiply(sotto.quantita()));
                condizionata |= r.isCondizionata() || sotto.condizionata();
            }
        }
        var c = new Contenuto(q, condizionata);
        memo.put(padre, c);
        return c;
    }

    // ------------------------------------------------------------------ eliminazione

    /**
     * Prima di eliminare un codice: dove è usato e quali componenti della sua struttura sono usati
     * solo da lui (da eliminare con lui, con la giacenza che resterebbe inutilizzata).
     */
    public AnalisiEliminazione eliminazione(Long articoloId) {
        var articolo = articoli.trova(articoloId);
        var s = struttura();
        Set<Long> discendenti = new LinkedHashSet<>();
        var coda = new ArrayDeque<Long>();
        coda.add(articoloId);
        while (!coda.isEmpty()) {
            for (var r : s.figliTutti(coda.poll())) {
                var figlio = r.getComponente().getId();
                if (!figlio.equals(articoloId) && discendenti.add(figlio)) {
                    coda.add(figlio);
                }
            }
        }
        var ordinati = discendenti.stream().sorted(Comparator.comparingInt(s::livello)).toList();
        Map<Long, BigDecimal> esclusivi = new LinkedHashMap<>();
        for (var id : ordinati) {
            var righe = s.padriTutti(id);
            boolean solo = righe.stream().map(r -> r.getDistinta().getArticolo().getId())
                    .allMatch(p -> p.equals(articoloId) || esclusivi.containsKey(p));
            if (!solo) {
                continue;
            }
            BigDecimal q = BigDecimal.ZERO;
            for (var r : righe) {
                var p = r.getDistinta().getArticolo().getId();
                if (r.getVista().compareIn(VistaDistinta.PRODUZIONE)) {
                    q = q.add(Struttura.quantita(r).multiply(p.equals(articoloId) ? BigDecimal.ONE : esclusivi.get(p)));
                }
            }
            esclusivi.put(id, q);
        }
        var giacenze = magazzino.mappaGiacenze(null);
        var voci = esclusivi.entrySet().stream()
                .map(e -> {
                    var a = s.articoli().get(e.getKey());
                    return new Esclusivo(a.getId(), a.getCodice(), a.getDescrizione(), a.getTipo(), a.getUnitaMisura(),
                            s.livello(a.getId()), e.getValue().setScale(SCALA, RoundingMode.HALF_UP),
                            giacenze.getOrDefault(a.getId(), BigDecimal.ZERO), s.distinta(a.getId()).isPresent());
                })
                .sorted(Comparator.comparingInt(Esclusivo::livello).thenComparing(Esclusivo::codice))
                .toList();
        return new AnalisiEliminazione(articolo.getId(), articolo.getCodice(), articolo.getDescrizione(),
                distinte.doveUsato(articoloId), voci);
    }

    // ------------------------------------------------------------------ duplicati

    /** Distinte in uso con gli stessi componenti, quantità e opzioni (standardizzazione). */
    public List<GruppoDuplicati> duplicati() {
        var s = struttura();
        Map<String, List<DistintaBase>> perFirma = new LinkedHashMap<>();
        for (var d : s.distinte()) {
            if (d.getRighe().isEmpty()) {
                continue;
            }
            var firma = d.getRighe().stream()
                    .map(r -> r.getComponente().getId() + "|" + r.getQuantitaEffettiva().stripTrailingZeros().toPlainString()
                            + "|" + r.getVista() + "|" + r.getVariante() + "|" + r.isOpzionale() + "|" + r.getParametro())
                    .sorted()
                    .collect(Collectors.joining(";"));
            perFirma.computeIfAbsent(firma, k -> new ArrayList<>()).add(d);
        }
        return perFirma.values().stream()
                .filter(g -> g.size() > 1)
                .map(g -> new GruppoDuplicati(g.getFirst().getRighe().size(), g.stream()
                        .sorted(Comparator.comparing(d -> d.getArticolo().getCodice()))
                        .map(d -> new DistintaDuplicata(d.getId(), d.getArticolo().getId(), d.getArticolo().getCodice(),
                                d.getArticolo().getDescrizione(), d.getVersione()))
                        .toList()))
                .sorted(Comparator.comparing(g -> g.distinte().getFirst().codice()))
                .toList();
    }

    // ------------------------------------------------------------------ piano dei fabbisogni

    /**
     * Piano dei fabbisogni per più prodotti (anche famiglie e prodotti medi con coefficienti d'uso).
     * I codici si elaborano per livello (low-level code), così ognuno riceve tutto il fabbisogno dai
     * padri prima di essere esploso:
     * <ul>
     *   <li>lordo = domanda indipendente + quantità richieste dai padri;</li>
     *   <li>disponibile = giacenza − impegnato − scorta di sicurezza (secondo le opzioni);</li>
     *   <li>netto = lordo − disponibile, non negativo (con {@code netto = false}: netto = lordo);</li>
     *   <li>ordine suggerito = netto arrotondato al multiplo del lotto di riordino;</li>
     *   <li>i codici prodotti si esplodono per l'ordine suggerito; fantasmi e codici fittizi non hanno
     *       scorta né lotti e si esplodono per il loro fabbisogno.</li>
     * </ul>
     * Le distinte configurabili usano le scelte predefinite.
     */
    public PianoFabbisogni piano(RichiestaPiano req) {
        boolean netto = req.netto() == null || req.netto();
        boolean impegni = req.considerareImpegni() == null || req.considerareImpegni();
        boolean scorta = req.considerareScorta() == null || req.considerareScorta();
        var s = struttura();
        var risolutore = new Risolutore(Configurazione.PRODUZIONE);
        Map<Long, List<Risolutore.RigaAttiva>> righeAttive = new HashMap<>();

        Map<Long, Articolo> coinvolti = new LinkedHashMap<>();
        Map<Long, BigDecimal> lordo = new HashMap<>();
        var coda = new ArrayDeque<Articolo>();
        for (var v : req.righe()) {
            var a = articoli.trova(v.articoloId());
            BusinessException.check(a.getTipo() != TipoArticolo.SERVIZIO, a.getCodice() + " è un servizio: non ha fabbisogni");
            lordo.merge(a.getId(), v.quantita(), BigDecimal::add);
            if (coinvolti.putIfAbsent(a.getId(), a) == null) {
                coda.add(a);
            }
        }
        while (!coda.isEmpty()) {
            var a = coda.poll();
            var d = s.distinta(a.getId());
            if (d.isEmpty()) {
                continue;
            }
            var attive = risolutore.risolvi(d.get());
            righeAttive.put(a.getId(), attive);
            for (var r : attive) {
                var c = r.riga().getComponente();
                if (coinvolti.putIfAbsent(c.getId(), c) == null) {
                    coda.add(c);
                }
            }
        }

        var giacenze = magazzino.mappaGiacenze(req.depositoId());
        var impegnato = impegni ? magazzino.mappaImpegnato(req.depositoId()) : Map.<Long, BigDecimal>of();
        var ordine = coinvolti.values().stream()
                .sorted(Comparator.comparingInt((Articolo a) -> s.livello(a.getId())).thenComparing(Articolo::getCodice))
                .toList();
        List<FabbisognoPiano> righe = new ArrayList<>();
        for (var a : ordine) {
            var l = lordo.getOrDefault(a.getId(), BigDecimal.ZERO).setScale(SCALA, RoundingMode.HALF_UP);
            boolean haDistinta = righeAttive.containsKey(a.getId());
            Azione azione = a.getTipo() == TipoArticolo.FITTIZIO ? Azione.PIANIFICAZIONE
                    : !a.isGestitoAMagazzino() && haDistinta ? Azione.FANTASMA
                    : haDistinta ? Azione.PRODURRE : Azione.ACQUISTARE;
            boolean fisico = a.isGestitoAMagazzino();
            BigDecimal giacenza = fisico ? giacenze.getOrDefault(a.getId(), BigDecimal.ZERO) : null;
            BigDecimal imp = fisico ? impegnato.getOrDefault(a.getId(), BigDecimal.ZERO) : null;
            BigDecimal ss = fisico && scorta ? a.getScortaMinima() : (fisico ? BigDecimal.ZERO : null);
            BigDecimal disponibile = null;
            BigDecimal n = l;
            if (fisico && netto) {
                disponibile = giacenza.subtract(imp).subtract(ss);
                n = l.subtract(disponibile).max(BigDecimal.ZERO);
            }
            BigDecimal ordineSuggerito = null;
            BigDecimal daEsplodere = n;
            if (azione == Azione.PRODURRE || azione == Azione.ACQUISTARE) {
                ordineSuggerito = arrotonda(n, a.getLottoRiordino());
                daEsplodere = ordineSuggerito;
            }
            righe.add(new FabbisognoPiano(a.getId(), a.getCodice(), a.getDescrizione(), a.getTipo(), a.getUnitaMisura(),
                    a.getFamiglia(), s.livello(a.getId()), l, giacenza, imp, ss, disponibile,
                    n.setScale(SCALA, RoundingMode.HALF_UP), fisico ? a.getLottoRiordino() : null, ordineSuggerito, azione,
                    a.getLeadTimeGiorni(), a.getFornitore() == null ? null : a.getFornitore().getId(),
                    a.getFornitore() == null ? null : a.getFornitore().getNomeVisualizzato(),
                    a.getCategoriaId(), a.getCategoriaPercorso()));
            if (haDistinta && daEsplodere.signum() > 0) {
                for (var r : righeAttive.get(a.getId())) {
                    lordo.merge(r.riga().getComponente().getId(), r.quantita().multiply(daEsplodere), BigDecimal::add);
                }
            }
        }
        return new PianoFabbisogni(req.depositoId(), netto, righe);
    }

    private static BigDecimal arrotonda(BigDecimal quantita, BigDecimal lotto) {
        if (quantita.signum() == 0 || lotto == null || lotto.signum() == 0) {
            return quantita.setScale(SCALA, RoundingMode.HALF_UP);
        }
        var lotti = quantita.divide(lotto, 0, RoundingMode.CEILING);
        return lotti.multiply(lotto).setScale(SCALA, RoundingMode.HALF_UP);
    }
}
