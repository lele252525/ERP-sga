package it.sga.distintabase;

import it.sga.anagrafiche.Articolo;
import it.sga.anagrafiche.ArticoloService;
import it.sga.anagrafiche.ProcessoService;
import it.sga.anagrafiche.TipoArticolo;
import it.sga.anagrafiche.UnitaMisuraService;
import it.sga.common.BusinessException;
import it.sga.common.CodiceErrore;
import it.sga.common.Repositories;
import it.sga.distintabase.DistintaBaseDto.AnalisiCosti;
import it.sga.distintabase.DistintaBaseDto.AnalisiFabbisogni;
import it.sga.distintabase.DistintaBaseDto.AnalisiTempi;
import it.sga.distintabase.DistintaBaseDto.Configurato;
import it.sga.distintabase.DistintaBaseDto.CostoCategoria;
import it.sga.distintabase.DistintaBaseDto.Dettaglio;
import it.sga.distintabase.DistintaBaseDto.DomandaParametro;
import it.sga.distintabase.DistintaBaseDto.Esplosione;
import it.sga.distintabase.DistintaBaseDto.Fabbisogno;
import it.sga.distintabase.DistintaBaseDto.Facoltativa;
import it.sga.distintabase.DistintaBaseDto.Fase;
import it.sga.distintabase.DistintaBaseDto.GruppoOpzioni;
import it.sga.distintabase.DistintaBaseDto.Impiego;
import it.sga.distintabase.DistintaBaseDto.Lavorazione;
import it.sga.distintabase.DistintaBaseDto.Nodo;
import it.sga.distintabase.DistintaBaseDto.Opzione;
import it.sga.distintabase.DistintaBaseDto.Opzioni;
import it.sga.distintabase.DistintaBaseDto.Parametro;
import it.sga.distintabase.DistintaBaseDto.RichiestaConfigurazione;
import it.sga.distintabase.DistintaBaseDto.Riga;
import it.sga.distintabase.DistintaBaseDto.Sintesi;
import it.sga.distintabase.DistintaBaseDto.TempoReparto;
import it.sga.distintabase.DistintaBaseDto.Vincolo;
import it.sga.distintabase.DistintaBaseDto.VoceMateriale;
import it.sga.magazzino.CostiRiferimento;
import it.sga.magazzino.MagazzinoService;
import it.sga.sicurezza.Sicurezza;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Distinta base multilivello: versioni con stati (bozza, rilasciata, obsoleta), ciclo di lavorazione,
 * esplosione, costi (materiali + lavorazioni), tempi, fabbisogni, "dove usato" e configuratore.
 * <p>
 * <b>Versioni</b>: solo la bozza si modifica. Il rilascio controlla la struttura e rende la versione
 * immutabile; la versione rilasciata in precedenza diventa obsoleta. Esplosioni e calcoli usano
 * sempre la versione rilasciata dei semilavorati.
 * <p>
 * <b>Tipologie di distinta</b>:
 * <ul>
 *   <li><b>combinata</b>: ogni riga appartiene alla vista tecnica, a quella di produzione o a entrambe;
 *       produzione, costi, fabbisogni e impegni usano la vista di produzione;</li>
 *   <li><b>per opzioni</b>: gruppi di varianti (una sola alternativa), accessori facoltativi, parametri
 *       numerici e vincoli; quello che la configurazione non dice prende la scelta predefinita;</li>
 *   <li><b>fantasma</b>: un componente non gestito a magazzino con distinta rilasciata non si preleva:
 *       si prelevano i suoi componenti e si aggiungono le sue lavorazioni;</li>
 *   <li><b>di pianificazione</b> (famiglia, super bill, modulare): distinta di un codice fittizio, con le
 *       quantità usate come coefficienti d'uso (es. 0,45 = 45% del mix); non si produce.</li>
 * </ul>
 * <p>
 * <b>Regole di calcolo</b> per una quantità Q dell'articolo:
 * <ul>
 *   <li>quantità dei componenti nell'unità base: quantità della riga × fattore di conversione
 *       (× valore del parametro), maggiorata dello scarto;</li>
 *   <li>materiali: costo di riferimento delle foglie dell'esplosione (politica di costo dell'azienda)
 *       × quantità necessaria;</li>
 *   <li>fase interna: minuti = attrezzaggio + ciclo × pezzi, costo = minuti / 60 × costo orario;</li>
 *   <li>fase esterna (terzista): costo = pezzi × costo per pezzo;</li>
 *   <li>i semilavorati con distinta rilasciata sono calcolati per la quantità richiesta dal padre,
 *       quindi anche il loro attrezzaggio si ripartisce su quella quantità;</li>
 *   <li>costo standard = costo unitario calcolato sul lotto standard della distinta;</li>
 *   <li>profilo temporale: un codice va avviato (o ordinato) il suo lead time prima che serva al padre;
 *       il lead time cumulativo è il percorso più lungo fino alla consegna.</li>
 * </ul>
 */
@Service
@Transactional
public class DistintaBaseService {

    /** Protezione contro strutture anomale: profondità massima dell'esplosione. */
    static final int PROFONDITA_MASSIMA = 25;
    private static final int SCALA_CALCOLO = 10;

    private final DistintaBaseRepository repository;
    private final ArticoloService articoloService;
    private final ProcessoService processoService;
    private final MagazzinoService magazzinoService;
    private final UnitaMisuraService unitaService;
    private final Clock clock;

    public DistintaBaseService(DistintaBaseRepository repository, ArticoloService articoloService,
                               ProcessoService processoService, MagazzinoService magazzinoService,
                               UnitaMisuraService unitaService, Clock clock) {
        this.repository = repository;
        this.articoloService = articoloService;
        this.processoService = processoService;
        this.magazzinoService = magazzinoService;
        this.unitaService = unitaService;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ versioni

    @Transactional(readOnly = true)
    public List<Sintesi> elenco() {
        return elenco(null, false);
    }

    /**
     * Elenco delle distinte. {@code categoriaId} filtra per categoria dell'articolo, comprese le
     * sottocategorie; {@code senzaCategoria} mostra solo le distinte di articoli non classificati.
     */
    @Transactional(readOnly = true)
    public List<Sintesi> elenco(Long categoriaId, boolean senzaCategoria) {
        return repository.elenco().stream()
                .filter(d -> categoriaId == null || (d.getArticolo().getCategoria() != null
                        && d.getArticolo().getCategoria().appartieneA(categoriaId)))
                .filter(d -> !senzaCategoria || d.getArticolo().getCategoria() == null)
                .map(d -> {
                    var a = d.getArticolo();
                    var macro = a.getMacroCategoria();
                    return new Sintesi(d.getId(), a.getId(), a.getCodice(), a.getDescrizione(), a.getTipo(),
                            d.getVersione(), d.getDescrizione(), d.isAttiva(), d.getRighe().size(), d.getFasi().size(),
                            d.getStato(), d.isPianificazione(), d.isConfigurabile(), a.getCategoriaId(),
                            a.getCategoriaPercorso(), macro == null ? null : macro.getId());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public Dettaglio dettaglio(Long id) {
        return toDettaglio(trova(id));
    }

    /**
     * Crea una nuova versione, sempre in bozza: si mette in uso con il rilascio. Il campo
     * {@code attiva} in ingresso è ignorato (una versione appena creata non è mai in uso).
     */
    public Dettaglio crea(Dettaglio dto) {
        var padre = articoloService.trova(dto.articoloId());
        BusinessException.check(padre.getTipo() == TipoArticolo.PRODOTTO_FINITO || padre.getTipo() == TipoArticolo.SEMILAVORATO
                        || padre.getTipo() == TipoArticolo.FITTIZIO,
                "La distinta base si può definire solo per prodotti finiti, semilavorati o codici fittizi");
        var distinta = new DistintaBase();
        distinta.setArticolo(padre);
        distinta.setVersione(repository.ultimaVersione(padre.getId()) + 1);
        distinta.setStato(StatoDistinta.BOZZA);
        applica(distinta, dto);
        return toDettaglio(repository.saveAndFlush(distinta));
    }

    /** Modifica una bozza. Le versioni rilasciate e obsolete non si modificano. */
    public Dettaglio aggiorna(Long id, Dettaglio dto) {
        var distinta = trova(id);
        verificaModificabile(distinta);
        BusinessException.check(distinta.getArticolo().getId().equals(dto.articoloId()),
                "Non è possibile cambiare l'articolo di una distinta: crearne una nuova");
        distinta.getRighe().clear();
        repository.flush();
        applica(distinta, dto);
        return toDettaglio(repository.saveAndFlush(distinta));
    }

    /**
     * Rende in uso la versione: una bozza viene controllata e rilasciata, una versione obsoleta
     * torna in uso così com'è. La versione rilasciata in precedenza diventa obsoleta.
     */
    public Dettaglio rilascia(Long id) {
        return toDettaglio(rilascia(trova(id)));
    }

    private DistintaBase rilascia(DistintaBase distinta) {
        if (distinta.getStato() == StatoDistinta.RILASCIATA) {
            return distinta;
        }
        BusinessException.check(!distinta.getRighe().isEmpty(), "Una distinta senza componenti non si rilascia");
        for (var riga : distinta.getRighe()) {
            verificaCiclo(distinta.getArticolo(), riga.getComponente());
            if (riga.getComponente().getTipo() == TipoArticolo.FITTIZIO) {
                BusinessException.check(repository.rilasciata(riga.getComponente().getId()).isPresent(),
                        "Il codice fittizio " + riga.getComponente().getCodice()
                                + " non ha una distinta in uso: rilasciala prima di usarlo come componente");
            }
        }
        // La configurazione predefinita deve essere ammessa dai vincoli
        new Risolutore(Configurazione.PRODUZIONE).risolvi(distinta);
        repository.rilasciata(distinta.getArticolo().getId()).ifPresent(precedente -> {
            precedente.setStato(StatoDistinta.OBSOLETA);
            repository.saveAndFlush(precedente);
        });
        if (distinta.getStato() == StatoDistinta.BOZZA) {
            distinta.setRilasciataIl(clock.instant());
            distinta.setRilasciataDa(Sicurezza.usernameCorrente());
        }
        distinta.setStato(StatoDistinta.RILASCIATA);
        return repository.saveAndFlush(distinta);
    }

    /** Toglie dall'uso la versione rilasciata senza sostituirla: l'articolo resta senza distinta in uso. */
    public Dettaglio rendiObsoleta(Long id) {
        var distinta = trova(id);
        BusinessException.check(distinta.getStato() == StatoDistinta.RILASCIATA, "Solo la versione rilasciata diventa obsoleta");
        distinta.setStato(StatoDistinta.OBSOLETA);
        return toDettaglio(repository.saveAndFlush(distinta));
    }

    /** Nuova versione in bozza, copia di quella indicata (componenti, ciclo, parametri, vincoli e lotto standard). */
    public Dettaglio nuovaVersione(Long id) {
        var origine = trova(id);
        var copia = new DistintaBase();
        copia.setArticolo(origine.getArticolo());
        copia.setVersione(repository.ultimaVersione(origine.getArticolo().getId()) + 1);
        copia.setStato(StatoDistinta.BOZZA);
        copia.setDescrizione(origine.getDescrizione());
        copia.setNote(origine.getNote());
        copia.setLottoStandard(origine.getLottoStandard());
        for (var r : origine.getRighe()) {
            var riga = new DistintaBaseRiga();
            riga.setComponente(r.getComponente());
            riga.setPosizione(r.getPosizione());
            riga.setQuantita(r.getQuantita());
            riga.setUnitaMisura(r.getUnitaMisura());
            // Il fattore si ricalcola: le conversioni dell'articolo possono essere cambiate
            riga.setFattoreConversione(unitaService.fattore(r.getComponente(), r.getUnitaMisura()));
            riga.setScartoPercentuale(r.getScartoPercentuale());
            riga.setNote(r.getNote());
            riga.setVista(r.getVista());
            riga.setVariante(r.getVariante());
            riga.setOpzionale(r.isOpzionale());
            riga.setPredefinita(r.isPredefinita());
            riga.setParametro(r.getParametro());
            copia.aggiungiRiga(riga);
        }
        for (var f : origine.getFasi()) {
            var fase = new DistintaBaseFase();
            fase.setProcesso(f.getProcesso());
            fase.setPosizione(f.getPosizione());
            fase.setDescrizione(f.getDescrizione());
            fase.setTempoAttrezzaggio(f.getTempoAttrezzaggio());
            fase.setTempoCiclo(f.getTempoCiclo());
            fase.setNote(f.getNote());
            fase.setAttrezzature(f.getAttrezzature());
            copia.aggiungiFase(fase);
        }
        for (var p : origine.getParametri()) {
            var parametro = new DistintaParametro();
            parametro.setCodice(p.getCodice());
            parametro.setDescrizione(p.getDescrizione());
            parametro.setUnitaMisura(p.getUnitaMisura());
            parametro.setMinimo(p.getMinimo());
            parametro.setMassimo(p.getMassimo());
            parametro.setPredefinito(p.getPredefinito());
            copia.aggiungiParametro(parametro);
        }
        for (var v : origine.getVincoli()) {
            var vincolo = new DistintaVincolo();
            vincolo.setTipo(v.getTipo());
            vincolo.setSe(v.getSe());
            vincolo.setAllora(v.getAllora());
            vincolo.setNote(v.getNote());
            copia.aggiungiVincolo(vincolo);
        }
        return toDettaglio(repository.saveAndFlush(copia));
    }

    /** Elimina una bozza. Le versioni rilasciate o obsolete restano per la tracciabilità. */
    public void elimina(Long id) {
        var distinta = trova(id);
        BusinessException.check(distinta.isModificabile(), CodiceErrore.DOCUMENTO_NON_MODIFICABILE,
                "La versione " + distinta.getVersione() + " è " + descrizione(distinta.getStato())
                        + ": non si elimina, resta nello storico");
        repository.delete(distinta);
    }

    public DistintaBase trova(Long id) {
        return Repositories.trova(repository, id, "Distinta base");
    }

    private static void verificaModificabile(DistintaBase distinta) {
        BusinessException.check(distinta.isModificabile(), CodiceErrore.DOCUMENTO_NON_MODIFICABILE,
                "La versione " + distinta.getVersione() + " è " + descrizione(distinta.getStato())
                        + " e non si modifica: crea una nuova versione");
    }

    private static String descrizione(StatoDistinta stato) {
        return switch (stato) {
            case BOZZA -> "in bozza";
            case RILASCIATA -> "rilasciata";
            case OBSOLETA -> "obsoleta";
        };
    }

    private void applica(DistintaBase distinta, Dettaglio dto) {
        distinta.setDescrizione(dto.descrizione());
        distinta.setNote(dto.note());
        if (dto.lottoStandard() != null) {
            distinta.setLottoStandard(dto.lottoStandard());
        }
        if (dto.parametri() != null) {
            applicaParametri(distinta, dto.parametri());
        }
        Set<String> codiciParametri = distinta.getParametri().stream().map(DistintaParametro::getCodice)
                .collect(Collectors.toSet());
        List<DistintaBaseRiga> inserite = new ArrayList<>();
        int posizione = 0;
        for (var r : dto.righe()) {
            var componente = articoloService.trova(r.componenteId());
            BusinessException.check(componente.getTipo() != TipoArticolo.SERVIZIO,
                    "Un servizio non può essere componente di una distinta");
            verificaCiclo(distinta.getArticolo(), componente);
            var riga = new DistintaBaseRiga();
            riga.setComponente(componente);
            posizione += 10;
            riga.setPosizione(r.posizione() != null ? r.posizione() : posizione);
            riga.setQuantita(r.quantita());
            var unita = r.unitaMisura() == null || r.unitaMisura().isBlank()
                    || r.unitaMisura().trim().equalsIgnoreCase(componente.getUnitaMisura())
                    ? null : r.unitaMisura().trim().toUpperCase();
            riga.setUnitaMisura(unita);
            riga.setFattoreConversione(unitaService.fattore(componente, unita));
            riga.setScartoPercentuale(r.scartoPercentuale() == null ? BigDecimal.ZERO : r.scartoPercentuale());
            riga.setNote(r.note());
            riga.setVista(r.vista() == null ? VistaDistinta.TUTTE : r.vista());
            riga.setVariante(r.variante() == null || r.variante().isBlank() ? null : r.variante().trim().toUpperCase());
            riga.setOpzionale(Boolean.TRUE.equals(r.opzionale()));
            BusinessException.check(!(riga.isOpzionale() && riga.getVariante() != null),
                    componente.getCodice() + ": una riga è o un'alternativa di un gruppo o un accessorio facoltativo, non entrambe");
            riga.setPredefinita(riga.isCondizionata() && Boolean.TRUE.equals(r.predefinita()));
            var parametro = r.parametro() == null || r.parametro().isBlank() ? null : r.parametro().trim().toUpperCase();
            BusinessException.check(parametro == null || codiciParametri.contains(parametro),
                    componente.getCodice() + ": il parametro " + parametro + " non è definito nella distinta");
            riga.setParametro(parametro);
            for (var altra : inserite) {
                BusinessException.check(!altra.getComponente().getId().equals(componente.getId())
                                || altra.isCondizionata() || riga.isCondizionata()
                                || !altra.getVista().compareIn(riga.getVista()),
                        "Il componente " + componente.getCodice() + " è presente più volte nella stessa vista");
            }
            inserite.add(riga);
            distinta.aggiungiRiga(riga);
        }
        Map<String, Long> predefinitePerGruppo = inserite.stream().filter(r -> r.getVariante() != null && r.isPredefinita())
                .collect(Collectors.groupingBy(DistintaBaseRiga::getVariante, Collectors.counting()));
        predefinitePerGruppo.forEach((gruppo, n) -> BusinessException.check(n <= 1,
                "Nel gruppo " + gruppo + " una sola alternativa può essere predefinita"));
        if (distinta.getArticolo().getTipo() == TipoArticolo.FITTIZIO) {
            BusinessException.check(dto.fasi() == null || dto.fasi().isEmpty(),
                    "Un codice fittizio non si lavora: la sua distinta non ha ciclo di lavorazione");
        }
        if (dto.fasi() != null) {
            applicaFasi(distinta, dto.fasi());
        }
        applicaVincoli(distinta, dto.vincoli());
    }

    private static void applicaParametri(DistintaBase distinta, List<Parametro> parametri) {
        Map<String, DistintaParametro> esistenti = new HashMap<>();
        distinta.getParametri().forEach(p -> esistenti.put(p.getCodice(), p));
        Set<String> visti = new HashSet<>();
        for (var p : parametri) {
            var codice = p.codice().trim().toUpperCase();
            BusinessException.check(visti.add(codice), "Il parametro " + codice + " è indicato più volte");
            BusinessException.check(p.minimo() == null || p.massimo() == null || p.minimo().compareTo(p.massimo()) <= 0,
                    "Parametro " + codice + ": il minimo supera il massimo");
            BusinessException.check(p.predefinito() == null
                            || ((p.minimo() == null || p.predefinito().compareTo(p.minimo()) >= 0)
                            && (p.massimo() == null || p.predefinito().compareTo(p.massimo()) <= 0)),
                    "Parametro " + codice + ": il valore proposto è fuori dall'intervallo");
            var parametro = esistenti.getOrDefault(codice, new DistintaParametro());
            parametro.setCodice(codice);
            parametro.setDescrizione(p.descrizione() == null || p.descrizione().isBlank() ? null : p.descrizione().trim());
            parametro.setUnitaMisura(p.unitaMisura() == null || p.unitaMisura().isBlank() ? null : p.unitaMisura().trim().toUpperCase());
            parametro.setMinimo(p.minimo());
            parametro.setMassimo(p.massimo());
            parametro.setPredefinito(p.predefinito());
            if (parametro.getDistinta() == null) {
                distinta.aggiungiParametro(parametro);
            }
        }
        distinta.getParametri().removeIf(p -> !visti.contains(p.getCodice()));
    }

    /**
     * Vincoli tra componenti condizionati della distinta. Con {@code null} restano quelli esistenti,
     * tranne quelli i cui componenti non sono più righe condizionate (tolti senza errore).
     */
    private void applicaVincoli(DistintaBase distinta, List<Vincolo> vincoli) {
        Set<Long> condizionati = distinta.getRighe().stream().filter(DistintaBaseRiga::isCondizionata)
                .map(r -> r.getComponente().getId()).collect(Collectors.toSet());
        if (vincoli == null) {
            distinta.getVincoli().removeIf(v -> !condizionati.contains(v.getSe().getId())
                    || !condizionati.contains(v.getAllora().getId()));
            return;
        }
        distinta.getVincoli().clear();
        Set<String> visti = new HashSet<>();
        for (var v : vincoli) {
            var se = articoloService.trova(v.seComponenteId());
            var allora = articoloService.trova(v.alloraComponenteId());
            BusinessException.check(!se.getId().equals(allora.getId()), "Un vincolo collega due componenti diversi");
            BusinessException.check(condizionati.contains(se.getId()) && condizionati.contains(allora.getId()),
                    "Vincolo " + se.getCodice() + " / " + allora.getCodice()
                            + ": i vincoli collegano solo alternative di varianti o accessori facoltativi");
            BusinessException.check(visti.add(v.tipo() + ":" + se.getId() + ":" + allora.getId()),
                    "Vincolo " + se.getCodice() + " / " + allora.getCodice() + " indicato più volte");
            var vincolo = new DistintaVincolo();
            vincolo.setTipo(v.tipo());
            vincolo.setSe(se);
            vincolo.setAllora(allora);
            vincolo.setNote(v.note() == null || v.note().isBlank() ? null : v.note().trim());
            distinta.aggiungiVincolo(vincolo);
        }
    }

    /**
     * Sostituisce il ciclo di lavorazione. L'ordine di esecuzione è quello della lista:
     * la posizione viene riassegnata (10, 20, ...) e quella eventualmente inviata è ignorata.
     * Un processo disattivato resta ammesso solo se era già presente nel ciclo.
     */
    private void applicaFasi(DistintaBase distinta, List<Fase> fasi) {
        Set<Long> processiPresenti = distinta.getFasi().stream()
                .map(f -> f.getProcesso().getId())
                .collect(Collectors.toSet());
        distinta.getFasi().clear();
        int posizione = 0;
        for (var f : fasi) {
            var processo = processoService.trova(f.processoId());
            BusinessException.check(processo.isAttivo() || processiPresenti.contains(processo.getId()),
                    "Il processo " + processo.getCodice() + " è disattivato: riattivalo nell'anagrafica dei processi");
            var fase = new DistintaBaseFase();
            fase.setProcesso(processo);
            posizione += 10;
            fase.setPosizione(posizione);
            fase.setDescrizione(f.descrizione() == null || f.descrizione().isBlank() ? null : f.descrizione().trim());
            fase.setTempoAttrezzaggio(f.tempoAttrezzaggio() == null ? BigDecimal.ZERO : f.tempoAttrezzaggio());
            fase.setTempoCiclo(f.tempoCiclo() == null ? BigDecimal.ZERO : f.tempoCiclo());
            fase.setNote(f.note());
            fase.setAttrezzature(f.attrezzature() == null || f.attrezzature().isBlank() ? null : f.attrezzature().trim());
            distinta.aggiungiFase(fase);
        }
    }

    /** Impedisce che un articolo contenga (direttamente o indirettamente) sé stesso. */
    private void verificaCiclo(Articolo padre, Articolo componente) {
        BusinessException.check(!padre.getId().equals(componente.getId()),
                "Un articolo non può essere componente di sé stesso");
        BusinessException.check(!contiene(componente.getId(), padre.getId(), 0),
                "Riferimento circolare: " + componente.getCodice() + " contiene già " + padre.getCodice());
    }

    private boolean contiene(Long articoloId, Long cercato, int profondita) {
        if (profondita > PROFONDITA_MASSIMA) {
            return true;
        }
        var distinta = repository.rilasciata(articoloId);
        if (distinta.isEmpty()) {
            return false;
        }
        for (var riga : distinta.get().getRighe()) {
            Long figlio = riga.getComponente().getId();
            if (figlio.equals(cercato) || contiene(figlio, cercato, profondita + 1)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ esplosione, costi e tempi

    /**
     * Esplosione multilivello. {@code vista} sceglie la distinta tecnica o di produzione (default);
     * {@code completa} mostra tutte le alternative e gli accessori (prodotto "con tutte le opzioni").
     */
    @Transactional(readOnly = true)
    public Esplosione esplodi(Long id, BigDecimal quantita, VistaDistinta vista, boolean completa) {
        var distinta = trova(id);
        var q = quantita == null ? BigDecimal.ONE : quantita;
        var v = vista == null ? VistaDistinta.PRODUZIONE : vista;
        var cfg = completa ? Configurazione.completa(v) : Configurazione.vista(v);
        var c = calcola(distinta, q, magazzinoService.costiRiferimento(), cfg);
        return new Esplosione(distinta.getId(), q, c.radice, v, c.risolutore.descrizione(), c.leadTimeCumulativo, completa);
    }

    @Transactional(readOnly = true)
    public Esplosione esplodi(Long id, BigDecimal quantita) {
        return esplodi(id, quantita, VistaDistinta.PRODUZIONE, false);
    }

    /** Configuratore: applica scelte e parametri, controlla i vincoli, restituisce struttura e costo. */
    @Transactional(readOnly = true)
    public Configurato configura(Long id, RichiestaConfigurazione req) {
        var distinta = trova(id);
        var q = req.quantita() == null ? BigDecimal.ONE : req.quantita();
        var c = calcola(distinta, q, magazzinoService.costiRiferimento(), req.configurazione());
        c.risolutore.verificaScelte();
        var lavorazioni = c.costoInterne.add(c.costoEsterne);
        return new Configurato(distinta.getId(), q, c.risolutore.descrizione(), c.radice, euro(c.costoMateriali),
                euro(lavorazioni), quattro(c.costoUnitario), euro(c.costoMateriali.add(lavorazioni)), c.leadTimeCumulativo);
    }

    /**
     * Questionario del configuratore: gruppi di varianti, accessori e parametri della distinta e dei
     * semilavorati (versioni rilasciate) di tutta la struttura, con i vincoli.
     */
    @Transactional(readOnly = true)
    public Opzioni opzioni(Long id) {
        var distinta = trova(id);
        List<GruppoOpzioni> gruppi = new ArrayList<>();
        List<Facoltativa> facoltative = new ArrayList<>();
        Map<String, DomandaParametro> parametri = new LinkedHashMap<>();
        List<Vincolo> vincoli = new ArrayList<>();
        raccogliOpzioni(distinta, gruppi, facoltative, parametri, vincoli, new HashSet<>(), 0);
        return new Opzioni(distinta.getId(), gruppi, facoltative, List.copyOf(parametri.values()), vincoli);
    }

    private void raccogliOpzioni(DistintaBase d, List<GruppoOpzioni> gruppi, List<Facoltativa> facoltative,
                                 Map<String, DomandaParametro> parametri, List<Vincolo> vincoli, Set<Long> visitate,
                                 int livello) {
        BusinessException.check(livello <= PROFONDITA_MASSIMA, "Struttura della distinta troppo profonda o circolare");
        if (!visitate.add(d.getId())) {
            return;
        }
        var codice = d.getArticolo().getCodice();
        var righe = d.getRighe().stream().filter(r -> r.getVista().compareIn(VistaDistinta.PRODUZIONE)).toList();
        Map<String, List<Opzione>> perGruppo = new LinkedHashMap<>();
        for (var r : righe) {
            var o = new Opzione(r.getId(), r.getComponente().getId(), r.getComponente().getCodice(),
                    r.getComponente().getDescrizione(), r.getQuantita(),
                    r.getUnitaMisura() == null ? r.getComponente().getUnitaMisura() : r.getUnitaMisura(), r.isPredefinita());
            if (r.getVariante() != null) {
                perGruppo.computeIfAbsent(r.getVariante(), k -> new ArrayList<>()).add(o);
            } else if (r.isOpzionale()) {
                facoltative.add(new Facoltativa(d.getId(), codice, o));
            }
        }
        perGruppo.forEach((nome, alternative) -> gruppi.add(new GruppoOpzioni(d.getId(), codice, nome, alternative)));
        Set<String> usati = righe.stream().map(DistintaBaseRiga::getParametro).filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        for (var p : d.getParametri()) {
            if (usati.contains(p.getCodice())) {
                parametri.putIfAbsent(p.getCodice(), new DomandaParametro(d.getId(), codice, toParametro(p)));
            }
        }
        d.getVincoli().forEach(v -> vincoli.add(toVincolo(v)));
        for (var r : righe) {
            repository.rilasciata(r.getComponente().getId())
                    .ifPresent(sotto -> raccogliOpzioni(sotto, gruppi, facoltative, parametri, vincoli, visitate, livello + 1));
        }
    }

    /** Tab "Costi": materiali e lavorazioni per la quantità indicata (default: lotto standard). */
    @Transactional(readOnly = true)
    public AnalisiCosti costi(Long id, BigDecimal quantita) {
        var distinta = trova(id);
        var q = quantita == null ? distinta.getLottoStandard() : quantita;
        var costi = magazzinoService.costiRiferimento();
        var c = calcola(distinta, q, costi, Configurazione.PRODUZIONE);
        var materiali = c.materiali.entrySet().stream()
                .map(e -> {
                    var a = e.getKey();
                    var costo = costi.costo(a);
                    var macro = a.getMacroCategoria();
                    return new VoceMateriale(a.getId(), a.getCodice(), a.getDescrizione(), a.getUnitaMisura(),
                            quattro(e.getValue()), costo, euro(costo.multiply(e.getValue())), a.getCategoriaId(),
                            a.getCategoriaPercorso(), macro == null ? null : macro.getId(),
                            macro == null ? null : macro.getDescrizione());
                })
                .sorted(Comparator.comparing(VoceMateriale::codice))
                .toList();
        var lavorazioni = c.costoInterne.add(c.costoEsterne);
        var totale = c.costoMateriali.add(lavorazioni);
        return new AnalisiCosti(distinta.getId(), q, distinta.getLottoStandard(), euro(c.costoMateriali),
                euro(c.costoInterne), euro(c.costoEsterne), euro(lavorazioni), euro(totale),
                quattro(c.costoUnitario), materiali, c.lavorazioni, costiPerCategoria(c.materiali.keySet(), materiali));
    }

    /**
     * Raggruppa il costo dei materiali per macro categoria (in ordine di costo decrescente) e, dentro
     * ciascuna, per la categoria assegnata. I materiali senza categoria finiscono in una voce a parte.
     */
    static List<CostoCategoria> costiPerCategoria(Collection<Articolo> articoli, List<VoceMateriale> materiali) {
        Map<Long, Articolo> perId = new HashMap<>();
        articoli.forEach(a -> perId.put(a.getId(), a));
        var totale = materiali.stream().map(VoceMateriale::costoTotale).reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<Long, List<VoceMateriale>> perMacro = new LinkedHashMap<>();
        for (var m : materiali) {
            perMacro.computeIfAbsent(m.macroCategoriaId(), k -> new ArrayList<>()).add(m);
        }
        List<CostoCategoria> voci = new ArrayList<>();
        perMacro.forEach((macroId, voce) -> {
            Map<Long, List<VoceMateriale>> perCategoria = new LinkedHashMap<>();
            voce.forEach(m -> perCategoria.computeIfAbsent(m.categoriaId(), k -> new ArrayList<>()).add(m));
            List<CostoCategoria> dettaglio = new ArrayList<>();
            if (macroId != null) {
                perCategoria.forEach((categoriaId, gruppo) -> {
                    var categoria = perId.get(gruppo.getFirst().articoloId()).getCategoria();
                    dettaglio.add(costoCategoria(categoriaId, categoria.getCodice(), categoria.getPercorso(), gruppo,
                            totale, List.of()));
                });
                dettaglio.sort(Comparator.comparing(CostoCategoria::costo).reversed());
            }
            var macro = macroId == null ? null : perId.get(voce.getFirst().articoloId()).getMacroCategoria();
            voci.add(costoCategoria(macroId, macro == null ? null : macro.getCodice(),
                    macro == null ? "Senza categoria" : macro.getDescrizione(), voce, totale, dettaglio));
        });
        voci.sort(Comparator.comparing((CostoCategoria v) -> v.categoriaId() == null)
                .thenComparing(CostoCategoria::costo, Comparator.reverseOrder()));
        return voci;
    }

    private static CostoCategoria costoCategoria(Long id, String codice, String descrizione, List<VoceMateriale> gruppo,
                                                 BigDecimal totale, List<CostoCategoria> dettaglio) {
        var costo = gruppo.stream().map(VoceMateriale::costoTotale).reduce(BigDecimal.ZERO, BigDecimal::add);
        var percentuale = totale.signum() == 0 ? BigDecimal.ZERO
                : costo.multiply(BigDecimal.valueOf(100)).divide(totale, 2, RoundingMode.HALF_UP);
        return new CostoCategoria(id, codice, descrizione, gruppo.size(), euro(costo), percentuale, dettaglio);
    }

    /** Tab "Tempi": contenuto di lavoro in minuti per la quantità indicata (default: lotto standard). */
    @Transactional(readOnly = true)
    public AnalisiTempi tempi(Long id, BigDecimal quantita) {
        var distinta = trova(id);
        var q = quantita == null ? distinta.getLottoStandard() : quantita;
        var c = calcola(distinta, q, magazzinoService.costiRiferimento(), Configurazione.PRODUZIONE);
        var totale = c.tempoAttrezzaggio.add(c.tempoCiclo);
        var reparti = c.reparti.entrySet().stream()
                .map(e -> new TempoReparto(e.getKey(), minuti(e.getValue()[0]), minuti(e.getValue()[1]),
                        minuti(e.getValue()[0].add(e.getValue()[1]))))
                .sorted(Comparator.comparing(TempoReparto::tempoTotale).reversed())
                .toList();
        return new AnalisiTempi(distinta.getId(), q, distinta.getLottoStandard(), minuti(c.tempoAttrezzaggio),
                minuti(c.tempoCiclo), minuti(totale), minuti(perPezzo(totale, q)),
                reparti, c.lavorazioni);
    }

    /** Costo standard unitario: materiali + lavorazioni, calcolato sul lotto standard. */
    @Transactional(readOnly = true)
    public BigDecimal costoStandard(DistintaBase distinta) {
        return costoStandard(distinta, Configurazione.PRODUZIONE);
    }

    /** Costo standard unitario di una configurazione, calcolato sul lotto standard. */
    @Transactional(readOnly = true)
    public BigDecimal costoStandard(DistintaBase distinta, Configurazione cfg) {
        return quattro(calcola(distinta, distinta.getLottoStandard(), magazzinoService.costiRiferimento(), cfg).costoUnitario);
    }

    /** Costo standard unitario della versione rilasciata dell'articolo, se c'è. */
    @Transactional(readOnly = true)
    public Optional<BigDecimal> costoStandard(Articolo articolo) {
        return repository.rilasciata(articolo.getId()).map(this::costoStandard);
    }

    /** Versione rilasciata (in uso) dell'articolo, se c'è. */
    @Transactional(readOnly = true)
    public Optional<DistintaBase> rilasciata(Long articoloId) {
        return repository.rilasciata(articoloId);
    }

    /** Fantasma: non gestito a magazzino e con una distinta in uso (si preleva ciò che contiene). */
    @Transactional(readOnly = true)
    public boolean fantasma(Articolo articolo) {
        return !articolo.isGestitoAMagazzino() && repository.rilasciata(articolo.getId()).isPresent();
    }

    /**
     * Costo delle fasi del ciclo della distinta e dei fantasmi che contiene (senza i livelli prelevati
     * da magazzino) per la quantità: è il costo di trasformazione aggiunto quando i componenti si
     * prelevano da magazzino.
     */
    @Transactional(readOnly = true)
    public BigDecimal costoLavorazioniProprie(DistintaBase distinta, BigDecimal quantita) {
        return costoLavorazioniProprie(distinta, quantita, Configurazione.PRODUZIONE);
    }

    @Transactional(readOnly = true)
    public BigDecimal costoLavorazioniProprie(DistintaBase distinta, BigDecimal quantita, Configurazione cfg) {
        return lavorazioniProprie(distinta, quantita, new Risolutore(cfg), 0);
    }

    private BigDecimal lavorazioniProprie(DistintaBase distinta, BigDecimal quantita, Risolutore risolutore, int livello) {
        BusinessException.check(livello <= PROFONDITA_MASSIMA, "Struttura della distinta troppo profonda o circolare");
        BigDecimal costo = BigDecimal.ZERO;
        for (var fase : distinta.getFasi()) {
            var minutiFase = fase.getTempoAttrezzaggio().add(fase.getTempoCiclo().multiply(quantita));
            costo = costo.add(fase.getProcesso().costo(quantita, minutiFase));
        }
        for (var attiva : risolutore.risolvi(distinta)) {
            var componente = attiva.riga().getComponente();
            if (!componente.isGestitoAMagazzino()) {
                var sotto = repository.rilasciata(componente.getId());
                if (sotto.isPresent()) {
                    costo = costo.add(lavorazioniProprie(sotto.get(), attiva.quantita().multiply(quantita), risolutore, livello + 1));
                }
            }
        }
        return costo;
    }

    /**
     * Materiali da prelevare per produrre {@code quantita}: righe gestite a magazzino del primo livello
     * e, attraverso i fantasmi, dei livelli sottostanti. Applica vista di produzione e configurazione.
     */
    @Transactional(readOnly = true)
    public Prelievo.Elenco prelievi(DistintaBase distinta, BigDecimal quantita, Configurazione cfg) {
        var produzione = new Configurazione(VistaDistinta.PRODUZIONE, cfg.scelte(), cfg.escluse(), cfg.parametri(), false);
        var risolutore = new Risolutore(produzione);
        Map<Long, Prelievo> perRiga = new LinkedHashMap<>();
        raccogliPrelievi(distinta, quantita, risolutore, perRiga, null, 0);
        risolutore.verificaScelte();
        return new Prelievo.Elenco(List.copyOf(perRiga.values()), risolutore.descrizione());
    }

    private void raccogliPrelievi(DistintaBase distinta, BigDecimal quantita, Risolutore risolutore,
                                  Map<Long, Prelievo> perRiga, Integer posizione, int livello) {
        BusinessException.check(livello <= PROFONDITA_MASSIMA, "Struttura della distinta troppo profonda o circolare");
        for (var attiva : risolutore.risolvi(distinta)) {
            var riga = attiva.riga();
            var componente = riga.getComponente();
            var qta = attiva.quantita().multiply(quantita).setScale(4, RoundingMode.HALF_UP);
            int pos = posizione == null ? riga.getPosizione() : posizione;
            if (componente.isGestitoAMagazzino()) {
                perRiga.merge(riga.getId(), new Prelievo(riga.getId(), componente, pos, qta),
                        (a, b) -> new Prelievo(a.rigaId(), a.articolo(), a.posizione(), a.quantita().add(b.quantita())));
            } else {
                var sotto = repository.rilasciata(componente.getId());
                sotto.ifPresent(d -> raccogliPrelievi(d, qta, risolutore, perRiga, pos, livello + 1));
            }
        }
    }

    /** Accumula materiali, lavorazioni e tempi durante l'esplosione. Valori non arrotondati. */
    private static final class Calcolo {
        final CostiRiferimento costi;
        final Risolutore risolutore;
        final Map<Articolo, BigDecimal> materiali = new LinkedHashMap<>();
        final List<Lavorazione> lavorazioni = new ArrayList<>();
        /** reparto -> [minuti attrezzaggio, minuti ciclo] */
        final Map<String, BigDecimal[]> reparti = new LinkedHashMap<>();
        final Map<Long, Optional<DistintaBase>> rilasciate = new HashMap<>();
        BigDecimal costoMateriali = BigDecimal.ZERO;
        BigDecimal costoInterne = BigDecimal.ZERO;
        BigDecimal costoEsterne = BigDecimal.ZERO;
        BigDecimal tempoAttrezzaggio = BigDecimal.ZERO;
        BigDecimal tempoCiclo = BigDecimal.ZERO;
        BigDecimal costoUnitario;
        int leadTimeCumulativo;
        Nodo radice;

        Calcolo(CostiRiferimento costi, Configurazione cfg) {
            this.costi = costi;
            this.risolutore = new Risolutore(cfg);
        }
    }

    private record Risultato(Nodo nodo, BigDecimal costoUnitario) {
    }

    private Calcolo calcola(DistintaBase distinta, BigDecimal quantita, CostiRiferimento costi, Configurazione cfg) {
        BusinessException.check(quantita.signum() > 0, "La quantità deve essere maggiore di zero");
        var c = new Calcolo(costi, cfg);
        var articolo = distinta.getArticolo();
        var r = nodo(articolo, distinta, null, BigDecimal.ONE, quantita, 0, articolo.getLeadTimeGiorni(), c);
        c.radice = r.nodo();
        c.costoUnitario = r.costoUnitario();
        return c;
    }

    private Optional<DistintaBase> rilasciata(Long articoloId, Calcolo calc) {
        return calc.rilasciate.computeIfAbsent(articoloId, repository::rilasciata);
    }

    private Risultato nodo(Articolo articolo, DistintaBase distinta, DistintaBaseRiga riga, BigDecimal perPadre,
                           BigDecimal totale, int livello, int inizio, Calcolo calc) {
        BusinessException.check(livello <= PROFONDITA_MASSIMA, "Struttura della distinta troppo profonda o circolare");
        calc.leadTimeCumulativo = Math.max(calc.leadTimeCumulativo, inizio);
        boolean fantasma = distinta != null && !articolo.isGestitoAMagazzino();
        Long rigaId = riga == null ? null : riga.getId();
        boolean condizionata = riga != null && riga.isCondizionata();
        String variante = riga == null ? null : riga.getVariante();
        VistaDistinta vista = riga == null ? null : riga.getVista();
        if (distinta == null) {
            var costo = calc.costi.costo(articolo);
            var costoTotale = costo.multiply(totale);
            calc.materiali.merge(articolo, totale, BigDecimal::add);
            calc.costoMateriali = calc.costoMateriali.add(costoTotale);
            var nodo = new Nodo(articolo.getId(), articolo.getCodice(), articolo.getDescrizione(), articolo.getTipo(),
                    articolo.getUnitaMisura(), livello, perPadre, totale, costo, euro(costoTotale),
                    euro(BigDecimal.ZERO), minuti(BigDecimal.ZERO), List.of(), rigaId, false, condizionata, variante,
                    vista, articolo.getLeadTimeGiorni(), inizio, articolo.getCategoriaId(),
                    articolo.getCategoriaPercorso());
            return new Risultato(nodo, costo);
        }
        // Componenti (prima i livelli inferiori: le loro fasi precedono quelle del padre)
        List<Nodo> figli = new ArrayList<>();
        BigDecimal costoComponenti = BigDecimal.ZERO;
        for (var attiva : calc.risolutore.risolvi(distinta)) {
            var componente = attiva.riga().getComponente();
            var sotto = rilasciata(componente.getId(), calc).orElse(null);
            var qEff = attiva.quantita();
            var figlio = nodo(componente, sotto, attiva.riga(), qEff, qEff.multiply(totale), livello + 1,
                    inizio + componente.getLeadTimeGiorni(), calc);
            figli.add(figlio.nodo());
            costoComponenti = costoComponenti.add(figlio.costoUnitario().multiply(qEff));
        }
        // Fasi del ciclo di lavorazione di questo articolo
        BigDecimal costoFasi = BigDecimal.ZERO;
        BigDecimal minutiFasi = BigDecimal.ZERO;
        for (var fase : distinta.getFasi()) {
            var processo = fase.getProcesso();
            var ciclo = fase.getTempoCiclo().multiply(totale);
            var minutiFase = fase.getTempoAttrezzaggio().add(ciclo);
            var costoFase = processo.costo(totale, minutiFase);
            if (processo.isEsterno()) {
                calc.costoEsterne = calc.costoEsterne.add(costoFase);
            } else {
                calc.costoInterne = calc.costoInterne.add(costoFase);
            }
            calc.tempoAttrezzaggio = calc.tempoAttrezzaggio.add(fase.getTempoAttrezzaggio());
            calc.tempoCiclo = calc.tempoCiclo.add(ciclo);
            var reparto = calc.reparti.computeIfAbsent(processo.getReparto(),
                    k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            reparto[0] = reparto[0].add(fase.getTempoAttrezzaggio());
            reparto[1] = reparto[1].add(ciclo);
            costoFasi = costoFasi.add(costoFase);
            minutiFasi = minutiFasi.add(minutiFase);
            calc.lavorazioni.add(new Lavorazione(livello, articolo.getId(), articolo.getCodice(), articolo.getDescrizione(),
                    fase.getId(), fase.getPosizione(), processo.getId(), processo.getCodice(), processo.getDescrizione(),
                    processo.getReparto(), processo.isEsterno(), fase.getDescrizione(), quattro(totale),
                    fase.getTempoAttrezzaggio(), fase.getTempoCiclo(), minuti(minutiFase),
                    processo.getCostoOrario(), processo.getCostoPezzo(), euro(costoFase)));
        }
        var costoUnitario = costoComponenti.add(perPezzo(costoFasi, totale));
        var nodo = new Nodo(articolo.getId(), articolo.getCodice(), articolo.getDescrizione(), articolo.getTipo(),
                articolo.getUnitaMisura(), livello, perPadre, totale, quattro(costoUnitario),
                euro(costoUnitario.multiply(totale)), euro(costoFasi), minuti(minutiFasi), figli, rigaId, fantasma,
                condizionata, variante, vista, articolo.getLeadTimeGiorni(), inizio, articolo.getCategoriaId(),
                articolo.getCategoriaPercorso());
        return new Risultato(nodo, costoUnitario);
    }

    // ------------------------------------------------------------------ fabbisogni

    @Transactional(readOnly = true)
    public AnalisiFabbisogni fabbisogni(Long id, BigDecimal quantita, Long depositoId) {
        var distinta = trova(id);
        var q = quantita == null ? BigDecimal.ONE : quantita;
        var giacenze = magazzinoService.mappaGiacenze(depositoId);
        var impegnato = magazzinoService.mappaImpegnato(depositoId);

        // Ciò che la produzione preleva davvero: primo livello e, attraverso i fantasmi, i livelli sotto
        Map<Articolo, BigDecimal> diretti = new LinkedHashMap<>();
        for (var p : prelievi(distinta, q, Configurazione.PRODUZIONE).righe()) {
            diretti.merge(p.articolo(), p.quantita(), BigDecimal::add);
        }
        // Materie prime: foglie dell'esplosione completa
        Map<Articolo, BigDecimal> foglie = new LinkedHashMap<>();
        raccogliFoglie(distinta, q, foglie, new Risolutore(Configurazione.PRODUZIONE), 0);

        var listaDiretti = confronta(diretti, giacenze, impegnato);
        var listaFoglie = confronta(foglie, giacenze, impegnato);
        boolean producibile = listaDiretti.stream().allMatch(f -> f.mancante().signum() == 0);
        return new AnalisiFabbisogni(q, depositoId, producibile, listaDiretti, listaFoglie);
    }

    private void raccogliFoglie(DistintaBase distinta, BigDecimal quantita, Map<Articolo, BigDecimal> foglie,
                                Risolutore risolutore, int livello) {
        BusinessException.check(livello <= PROFONDITA_MASSIMA, "Struttura della distinta troppo profonda o circolare");
        for (var attiva : risolutore.risolvi(distinta)) {
            var componente = attiva.riga().getComponente();
            var qta = attiva.quantita().multiply(quantita);
            var sotto = repository.rilasciata(componente.getId());
            if (sotto.isPresent()) {
                raccogliFoglie(sotto.get(), qta, foglie, risolutore, livello + 1);
            } else if (componente.isGestitoAMagazzino()) {
                foglie.merge(componente, qta, BigDecimal::add);
            }
        }
    }

    private static List<Fabbisogno> confronta(Map<Articolo, BigDecimal> fabbisogni, Map<Long, BigDecimal> giacenze,
                                              Map<Long, BigDecimal> impegnato) {
        return fabbisogni.entrySet().stream()
                .map(e -> {
                    var a = e.getKey();
                    var richiesto = e.getValue().setScale(4, RoundingMode.HALF_UP);
                    var giacenza = giacenze.getOrDefault(a.getId(), BigDecimal.ZERO);
                    var mancante = richiesto.subtract(giacenza.max(BigDecimal.ZERO)).max(BigDecimal.ZERO);
                    return new Fabbisogno(a.getId(), a.getCodice(), a.getDescrizione(), a.getUnitaMisura(),
                            richiesto, giacenza, mancante, impegnato.getOrDefault(a.getId(), BigDecimal.ZERO));
                })
                .sorted(Comparator.comparing(Fabbisogno::codice))
                .toList();
    }

    // ------------------------------------------------------------------ dove usato

    @Transactional(readOnly = true)
    public List<Impiego> doveUsato(Long articoloId) {
        articoloService.trova(articoloId);
        return repository.doveUsato(articoloId).stream()
                .map(r -> new Impiego(r.getDistinta().getId(), r.getDistinta().getArticolo().getId(),
                        r.getDistinta().getArticolo().getCodice(), r.getDistinta().getArticolo().getDescrizione(),
                        r.getDistinta().getVersione(), r.getDistinta().isAttiva(), r.getQuantita(),
                        r.getDistinta().getStato()))
                .toList();
    }

    // ------------------------------------------------------------------ mapping

    private Dettaglio toDettaglio(DistintaBase d) {
        var costi = magazzinoService.costiRiferimento();
        var righe = d.getRighe().stream()
                .map(r -> {
                    var c = r.getComponente();
                    boolean haDistinta = repository.rilasciata(c.getId()).isPresent();
                    return new Riga(r.getId(), c.getId(), c.getCodice(), c.getDescrizione(), c.getTipo(),
                            r.getUnitaMisura() == null ? c.getUnitaMisura() : r.getUnitaMisura(), r.getPosizione(),
                            r.getQuantita(), r.getScartoPercentuale(), r.getNote(), costi.costo(c), haDistinta,
                            r.getFattoreConversione().stripTrailingZeros(), r.getQuantitaBase(), c.getUnitaMisura(),
                            r.getVista(), r.getVariante(), r.isOpzionale(), r.isPredefinita(), r.getParametro(),
                            haDistinta && !c.isGestitoAMagazzino(), c.getCategoriaId(), c.getCategoriaPercorso());
                })
                .toList();
        var fasi = d.getFasi().stream()
                .map(f -> {
                    var p = f.getProcesso();
                    return new Fase(f.getId(), f.getPosizione(), p.getId(), p.getCodice(), p.getDescrizione(),
                            p.getReparto(), p.isEsterno(), f.getDescrizione(), f.getTempoAttrezzaggio(),
                            f.getTempoCiclo(), f.getNote(), f.getAttrezzature());
                })
                .toList();
        var lotto = d.getLottoStandard();
        Calcolo c;
        try {
            c = calcola(d, lotto, costi, Configurazione.PRODUZIONE);
        } catch (BusinessException e) {
            // Bozza con una configurazione predefinita non ammessa: il dettaglio resta consultabile
            c = calcola(d, lotto, costi, Configurazione.completa(VistaDistinta.PRODUZIONE));
        }
        return new Dettaglio(d.getId(), d.getArticolo().getId(), d.getArticolo().getCodice(),
                d.getArticolo().getDescrizione(), d.getVersione(), d.getDescrizione(), d.isAttiva(), d.getNote(),
                lotto, righe, fasi,
                quattro(perPezzo(c.costoMateriali, lotto)),
                quattro(perPezzo(c.costoInterne.add(c.costoEsterne), lotto)),
                quattro(c.costoUnitario),
                minuti(perPezzo(c.tempoAttrezzaggio.add(c.tempoCiclo), lotto)),
                d.getStato(), d.getRilasciataIl(), d.getRilasciataDa(),
                d.getParametri().stream().map(DistintaBaseService::toParametro).toList(),
                d.getVincoli().stream().map(DistintaBaseService::toVincolo).toList(),
                d.isPianificazione(), d.isConfigurabile());
    }

    static Parametro toParametro(DistintaParametro p) {
        return new Parametro(p.getId(), p.getCodice(), p.getDescrizione(), p.getUnitaMisura(), p.getMinimo(),
                p.getMassimo(), p.getPredefinito());
    }

    static Vincolo toVincolo(DistintaVincolo v) {
        return new Vincolo(v.getId(), v.getTipo(), v.getSe().getId(), v.getSe().getCodice(), v.getAllora().getId(),
                v.getAllora().getCodice(), v.getNote());
    }

    private static BigDecimal perPezzo(BigDecimal valore, BigDecimal quantita) {
        return valore.divide(quantita, SCALA_CALCOLO, RoundingMode.HALF_UP);
    }

    private static BigDecimal euro(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal quattro(BigDecimal v) {
        return v.setScale(4, RoundingMode.HALF_UP);
    }

    private static BigDecimal minuti(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }
}
