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
import it.sga.distintabase.DistintaBaseDto.Dettaglio;
import it.sga.distintabase.DistintaBaseDto.Esplosione;
import it.sga.distintabase.DistintaBaseDto.Fabbisogno;
import it.sga.distintabase.DistintaBaseDto.Fase;
import it.sga.distintabase.DistintaBaseDto.Impiego;
import it.sga.distintabase.DistintaBaseDto.Lavorazione;
import it.sga.distintabase.DistintaBaseDto.Nodo;
import it.sga.distintabase.DistintaBaseDto.Riga;
import it.sga.distintabase.DistintaBaseDto.Sintesi;
import it.sga.distintabase.DistintaBaseDto.TempoReparto;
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
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Distinta base multilivello: versioni con stati (bozza, rilasciata, obsoleta), ciclo di lavorazione,
 * esplosione, costi (materiali + lavorazioni), tempi, fabbisogni e "dove usato".
 * <p>
 * <b>Versioni</b>: solo la bozza si modifica. Il rilascio controlla la struttura e rende la versione
 * immutabile; la versione rilasciata in precedenza diventa obsoleta. Esplosioni e calcoli usano
 * sempre la versione rilasciata dei semilavorati.
 * <p>
 * <b>Regole di calcolo</b> per una quantità Q dell'articolo:
 * <ul>
 *   <li>quantità dei componenti nell'unità base: quantità della riga × fattore di conversione,
 *       maggiorata dello scarto;</li>
 *   <li>materiali: costo di riferimento delle foglie dell'esplosione (politica di costo dell'azienda)
 *       × quantità necessaria;</li>
 *   <li>fase interna: minuti = attrezzaggio + ciclo × pezzi, costo = minuti / 60 × costo orario;</li>
 *   <li>fase esterna (terzista): costo = pezzi × costo per pezzo;</li>
 *   <li>i semilavorati con distinta rilasciata sono calcolati per la quantità richiesta dal padre,
 *       quindi anche il loro attrezzaggio si ripartisce su quella quantità;</li>
 *   <li>costo standard = costo unitario calcolato sul lotto standard della distinta.</li>
 * </ul>
 */
@Service
@Transactional
public class DistintaBaseService {

    /** Protezione contro strutture anomale: profondità massima dell'esplosione. */
    private static final int PROFONDITA_MASSIMA = 25;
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
        return repository.elenco().stream()
                .map(d -> new Sintesi(d.getId(), d.getArticolo().getId(), d.getArticolo().getCodice(),
                        d.getArticolo().getDescrizione(), d.getArticolo().getTipo(), d.getVersione(),
                        d.getDescrizione(), d.isAttiva(), d.getRighe().size(), d.getFasi().size(), d.getStato()))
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
        BusinessException.check(padre.getTipo() == TipoArticolo.PRODOTTO_FINITO || padre.getTipo() == TipoArticolo.SEMILAVORATO,
                "La distinta base si può definire solo per prodotti finiti o semilavorati");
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
        }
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

    /** Nuova versione in bozza, copia di quella indicata (componenti, unità, ciclo e lotto standard). */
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
            copia.aggiungiFase(fase);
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
        Set<Long> componentiUsati = new HashSet<>();
        int posizione = 0;
        for (var r : dto.righe()) {
            var componente = articoloService.trova(r.componenteId());
            BusinessException.check(componentiUsati.add(componente.getId()),
                    "Il componente " + componente.getCodice() + " è presente più volte");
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
            distinta.aggiungiRiga(riga);
        }
        if (dto.fasi() != null) {
            applicaFasi(distinta, dto.fasi());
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

    @Transactional(readOnly = true)
    public Esplosione esplodi(Long id, BigDecimal quantita) {
        var distinta = trova(id);
        var q = quantita == null ? BigDecimal.ONE : quantita;
        return new Esplosione(distinta.getId(), q, calcola(distinta, q, magazzinoService.costiRiferimento()).radice);
    }

    /** Tab "Costi": materiali e lavorazioni per la quantità indicata (default: lotto standard). */
    @Transactional(readOnly = true)
    public AnalisiCosti costi(Long id, BigDecimal quantita) {
        var distinta = trova(id);
        var q = quantita == null ? distinta.getLottoStandard() : quantita;
        var costi = magazzinoService.costiRiferimento();
        var c = calcola(distinta, q, costi);
        var materiali = c.materiali.entrySet().stream()
                .map(e -> {
                    var a = e.getKey();
                    var costo = costi.costo(a);
                    return new VoceMateriale(a.getId(), a.getCodice(), a.getDescrizione(), a.getUnitaMisura(),
                            quattro(e.getValue()), costo, euro(costo.multiply(e.getValue())));
                })
                .sorted(Comparator.comparing(VoceMateriale::codice))
                .toList();
        var lavorazioni = c.costoInterne.add(c.costoEsterne);
        var totale = c.costoMateriali.add(lavorazioni);
        return new AnalisiCosti(distinta.getId(), q, distinta.getLottoStandard(), euro(c.costoMateriali),
                euro(c.costoInterne), euro(c.costoEsterne), euro(lavorazioni), euro(totale),
                quattro(c.costoUnitario), materiali, c.lavorazioni);
    }

    /** Tab "Tempi": contenuto di lavoro in minuti per la quantità indicata (default: lotto standard). */
    @Transactional(readOnly = true)
    public AnalisiTempi tempi(Long id, BigDecimal quantita) {
        var distinta = trova(id);
        var q = quantita == null ? distinta.getLottoStandard() : quantita;
        var c = calcola(distinta, q, magazzinoService.costiRiferimento());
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
        return quattro(calcola(distinta, distinta.getLottoStandard(), magazzinoService.costiRiferimento()).costoUnitario);
    }

    /** Costo standard unitario della versione rilasciata dell'articolo, se c'è. */
    @Transactional(readOnly = true)
    public java.util.Optional<BigDecimal> costoStandard(Articolo articolo) {
        return repository.rilasciata(articolo.getId()).map(this::costoStandard);
    }

    /** Versione rilasciata (in uso) dell'articolo, se c'è. */
    @Transactional(readOnly = true)
    public java.util.Optional<DistintaBase> rilasciata(Long articoloId) {
        return repository.rilasciata(articoloId);
    }

    /**
     * Costo delle sole fasi del ciclo della distinta (senza i livelli inferiori) per la quantità:
     * è il costo di trasformazione aggiunto quando i componenti si prelevano da magazzino.
     */
    @Transactional(readOnly = true)
    public BigDecimal costoLavorazioniProprie(DistintaBase distinta, BigDecimal quantita) {
        BigDecimal costo = BigDecimal.ZERO;
        for (var fase : distinta.getFasi()) {
            var minutiFase = fase.getTempoAttrezzaggio().add(fase.getTempoCiclo().multiply(quantita));
            costo = costo.add(fase.getProcesso().costo(quantita, minutiFase));
        }
        return costo;
    }

    /** Accumula materiali, lavorazioni e tempi durante l'esplosione. Valori non arrotondati. */
    private static final class Calcolo {
        final CostiRiferimento costi;
        final Map<Articolo, BigDecimal> materiali = new LinkedHashMap<>();
        final List<Lavorazione> lavorazioni = new ArrayList<>();
        /** reparto -> [minuti attrezzaggio, minuti ciclo] */
        final Map<String, BigDecimal[]> reparti = new LinkedHashMap<>();
        BigDecimal costoMateriali = BigDecimal.ZERO;
        BigDecimal costoInterne = BigDecimal.ZERO;
        BigDecimal costoEsterne = BigDecimal.ZERO;
        BigDecimal tempoAttrezzaggio = BigDecimal.ZERO;
        BigDecimal tempoCiclo = BigDecimal.ZERO;
        BigDecimal costoUnitario;
        Nodo radice;

        Calcolo(CostiRiferimento costi) {
            this.costi = costi;
        }
    }

    private record Risultato(Nodo nodo, BigDecimal costoUnitario) {
    }

    private Calcolo calcola(DistintaBase distinta, BigDecimal quantita, CostiRiferimento costi) {
        BusinessException.check(quantita.signum() > 0, "La quantità deve essere maggiore di zero");
        var c = new Calcolo(costi);
        var r = nodo(distinta.getArticolo(), distinta, BigDecimal.ONE, quantita, 0, c);
        c.radice = r.nodo();
        c.costoUnitario = r.costoUnitario();
        return c;
    }

    private Risultato nodo(Articolo articolo, DistintaBase distinta, BigDecimal perPadre, BigDecimal totale,
                           int livello, Calcolo calc) {
        BusinessException.check(livello <= PROFONDITA_MASSIMA, "Struttura della distinta troppo profonda o circolare");
        if (distinta == null) {
            var costo = calc.costi.costo(articolo);
            var costoTotale = costo.multiply(totale);
            calc.materiali.merge(articolo, totale, BigDecimal::add);
            calc.costoMateriali = calc.costoMateriali.add(costoTotale);
            var nodo = new Nodo(articolo.getId(), articolo.getCodice(), articolo.getDescrizione(), articolo.getTipo(),
                    articolo.getUnitaMisura(), livello, perPadre, totale, costo, euro(costoTotale),
                    euro(BigDecimal.ZERO), minuti(BigDecimal.ZERO), List.of());
            return new Risultato(nodo, costo);
        }
        // Componenti (prima i livelli inferiori: le loro fasi precedono quelle del padre)
        List<Nodo> figli = new ArrayList<>();
        BigDecimal costoComponenti = BigDecimal.ZERO;
        for (var riga : distinta.getRighe()) {
            var componente = riga.getComponente();
            var sotto = repository.rilasciata(componente.getId()).orElse(null);
            var qEff = riga.getQuantitaEffettiva();
            var figlio = nodo(componente, sotto, qEff, qEff.multiply(totale), livello + 1, calc);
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
                euro(costoUnitario.multiply(totale)), euro(costoFasi), minuti(minutiFasi), figli);
        return new Risultato(nodo, costoUnitario);
    }

    // ------------------------------------------------------------------ fabbisogni

    @Transactional(readOnly = true)
    public AnalisiFabbisogni fabbisogni(Long id, BigDecimal quantita, Long depositoId) {
        var distinta = trova(id);
        var q = quantita == null ? BigDecimal.ONE : quantita;
        var giacenze = magazzinoService.mappaGiacenze(depositoId);
        var impegnato = magazzinoService.mappaImpegnato(depositoId);

        // Componenti di primo livello (ciò che la produzione scarica davvero)
        Map<Articolo, BigDecimal> diretti = new LinkedHashMap<>();
        for (var riga : distinta.getRighe()) {
            if (riga.getComponente().isGestitoAMagazzino()) {
                diretti.merge(riga.getComponente(), riga.getQuantitaEffettiva().multiply(q), BigDecimal::add);
            }
        }
        // Materie prime: foglie dell'esplosione completa
        Map<Articolo, BigDecimal> foglie = new LinkedHashMap<>();
        raccogliFoglie(distinta, q, foglie, 0);

        var listaDiretti = confronta(diretti, giacenze, impegnato);
        var listaFoglie = confronta(foglie, giacenze, impegnato);
        boolean producibile = listaDiretti.stream().allMatch(f -> f.mancante().signum() == 0);
        return new AnalisiFabbisogni(q, depositoId, producibile, listaDiretti, listaFoglie);
    }

    private void raccogliFoglie(DistintaBase distinta, BigDecimal quantita, Map<Articolo, BigDecimal> foglie, int livello) {
        BusinessException.check(livello <= PROFONDITA_MASSIMA, "Struttura della distinta troppo profonda o circolare");
        for (var riga : distinta.getRighe()) {
            var componente = riga.getComponente();
            var qta = riga.getQuantitaEffettiva().multiply(quantita);
            var sotto = repository.rilasciata(componente.getId());
            if (sotto.isPresent()) {
                raccogliFoglie(sotto.get(), qta, foglie, livello + 1);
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
                            r.getFattoreConversione().stripTrailingZeros(), r.getQuantitaBase(), c.getUnitaMisura());
                })
                .toList();
        var fasi = d.getFasi().stream()
                .map(f -> {
                    var p = f.getProcesso();
                    return new Fase(f.getId(), f.getPosizione(), p.getId(), p.getCodice(), p.getDescrizione(),
                            p.getReparto(), p.isEsterno(), f.getDescrizione(), f.getTempoAttrezzaggio(),
                            f.getTempoCiclo(), f.getNote());
                })
                .toList();
        var lotto = d.getLottoStandard();
        var c = calcola(d, lotto, costi);
        return new Dettaglio(d.getId(), d.getArticolo().getId(), d.getArticolo().getCodice(),
                d.getArticolo().getDescrizione(), d.getVersione(), d.getDescrizione(), d.isAttiva(), d.getNote(),
                lotto, righe, fasi,
                quattro(perPezzo(c.costoMateriali, lotto)),
                quattro(perPezzo(c.costoInterne.add(c.costoEsterne), lotto)),
                quattro(c.costoUnitario),
                minuti(perPezzo(c.tempoAttrezzaggio.add(c.tempoCiclo), lotto)),
                d.getStato(), d.getRilasciataIl(), d.getRilasciataDa());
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
