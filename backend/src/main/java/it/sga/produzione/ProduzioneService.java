package it.sga.produzione;

import it.sga.anagrafiche.Articolo;
import it.sga.common.BusinessException;
import it.sga.common.CodiceErrore;
import it.sga.common.NumeratoreService;
import it.sga.common.Repositories;
import it.sga.distintabase.Configurazione;
import it.sga.distintabase.DistintaBase;
import it.sga.distintabase.DistintaBaseDto.EsitoProduzione;
import it.sga.distintabase.DistintaBaseDto.Produzione;
import it.sga.distintabase.DistintaBaseService;
import it.sga.distintabase.StatoDistinta;
import it.sga.magazzino.CausaleMovimento;
import it.sga.magazzino.FonteImpegno;
import it.sga.magazzino.MagazzinoService;
import it.sga.magazzino.MagazzinoService.Registrazione;
import it.sga.magazzino.MagazzinoService.RichiestaImpegno;
import it.sga.magazzino.TipoMovimento;
import it.sga.produzione.ProduzioneDto.Dettaglio;
import it.sga.produzione.ProduzioneDto.Modifica;
import it.sga.produzione.ProduzioneDto.NuovoOrdine;
import it.sga.produzione.ProduzioneDto.Riga;
import it.sga.produzione.ProduzioneDto.Sintesi;
import it.sga.sicurezza.Sicurezza;
import jakarta.persistence.criteria.Predicate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ordini di produzione (PRO-01…04): bozza dalla versione rilasciata della distinta, conferma
 * atomica (scarico dei materiali e carico del prodotto), storno con movimenti opposti.
 * <p>
 * <b>Costo del prodotto alla conferma</b> (materiali e lavorazioni, D07):
 * materiali = somma delle quantità prelevate × costo applicato dal magazzino (costo medio);
 * lavorazioni = fasi del ciclo della distinta per la quantità prodotta; i semilavorati prelevati da
 * magazzino portano già con sé le proprie lavorazioni nel costo medio.
 */
@Slf4j
@Service
@Transactional
public class ProduzioneService {

    private final OrdineProduzioneRepository repository;
    private final DistintaBaseService distintaService;
    private final MagazzinoService magazzinoService;
    private final NumeratoreService numeratoreService;
    private final Clock clock;

    public ProduzioneService(OrdineProduzioneRepository repository, DistintaBaseService distintaService,
                             MagazzinoService magazzinoService, NumeratoreService numeratoreService, Clock clock) {
        this.repository = repository;
        this.distintaService = distintaService;
        this.magazzinoService = magazzinoService;
        this.numeratoreService = numeratoreService;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ consultazione

    @Transactional(readOnly = true)
    public List<Sintesi> elenco(Integer anno, StatoOrdineProduzione stato, Long articoloId) {
        Specification<OrdineProduzione> spec = (root, query, cb) -> {
            List<Predicate> filtri = new ArrayList<>();
            if (anno != null) filtri.add(cb.equal(root.get("anno"), anno));
            if (stato != null) filtri.add(cb.equal(root.get("stato"), stato));
            if (articoloId != null) filtri.add(cb.equal(root.get("articolo").get("id"), articoloId));
            return cb.and(filtri.toArray(Predicate[]::new));
        };
        return repository.findAll(spec, Sort.by(Sort.Order.desc("anno"), Sort.Order.desc("numero"))).stream()
                .map(o -> new Sintesi(o.getId(), o.getNumeroCompleto(), o.getData(), o.getArticolo().getId(),
                        o.getArticolo().getCodice(), o.getArticolo().getDescrizione(), o.getArticolo().getUnitaMisura(),
                        o.getDistinta().getId(), o.getDistintaVersione(), o.getQuantita(), o.getDeposito().getId(),
                        o.getDeposito().getCodice(), o.getStato(), o.getCostoStandard(), o.getCostoUnitario(),
                        o.getConfigurazioneDescrizione()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Dettaglio dettaglio(Long id) {
        return toDettaglio(trova(id));
    }

    // ------------------------------------------------------------------ bozza

    public Dettaglio crea(NuovoOrdine req) {
        return toDettaglio(creaBozza(req));
    }

    private OrdineProduzione creaBozza(NuovoOrdine req) {
        var distinta = distintaService.trova(req.distintaId());
        BusinessException.check(distinta.getStato() == StatoDistinta.RILASCIATA,
                "Si produce solo dalla versione rilasciata della distinta (la v" + distinta.getVersione() + " è "
                        + distinta.getStato().name().toLowerCase() + ")");
        var articolo = distinta.getArticolo();
        BusinessException.check(articolo.isGestitoAMagazzino(), "L'articolo prodotto non è gestito a magazzino");
        var data = req.data() == null ? LocalDate.now(clock) : req.data();
        var o = new OrdineProduzione();
        o.setAnno(data.getYear());
        o.setNumero(numeratoreService.prossimo(NumeratoreService.ORDINE_PRODUZIONE, data.getYear()));
        o.setData(data);
        o.setArticolo(articolo);
        o.setDistinta(distinta);
        o.setDistintaVersione(distinta.getVersione());
        o.setQuantita(req.quantita());
        o.setDeposito(magazzinoService.depositoOPredefinito(req.depositoId()));
        o.setNote(vuotoANull(req.note()));
        var cfg = req.configurazione() == null ? Configurazione.PRODUZIONE : req.configurazione().configurazione();
        var prelievi = distintaService.prelievi(distinta, req.quantita(), cfg);
        if (distinta.isConfigurabile() || !cfg.isPredefinita()) {
            o.setConfigurazione(cfg.codifica());
            o.setConfigurazioneDescrizione(prelievi.configurazione().isBlank() ? null : prelievi.configurazione());
        }
        o.setCostoStandard(distintaService.costoStandard(distinta, cfg));
        copiaRighe(o, Map.of());
        o = repository.saveAndFlush(o);
        impegna(o);
        return o;
    }

    /** Modifica la bozza: quantità, data, deposito, note e quantità effettive dei materiali. */
    public Dettaglio aggiorna(Long id, Modifica req) {
        var o = trova(id);
        verificaBozza(o);
        BusinessException.check(req.data().getYear() == o.getAnno(),
                "La data deve restare nell'anno " + o.getAnno() + " (anno di numerazione dell'ordine)");
        Map<Long, ProduzioneDto.ModificaRiga> modifiche = new HashMap<>();
        if (req.righe() != null) {
            for (var r : req.righe()) {
                BusinessException.check(o.getRighe().stream().anyMatch(x -> x.getId().equals(r.id())),
                        "La riga " + r.id() + " non appartiene all'ordine");
                modifiche.put(r.id(), r);
            }
        }
        o.setData(req.data());
        o.setNote(vuotoANull(req.note()));
        o.setDeposito(magazzinoService.depositoOPredefinito(req.depositoId()));
        if (req.quantita().compareTo(o.getQuantita()) != 0) {
            // Quantità diversa: le previste si ricalcolano dalla stessa versione di distinta
            Map<Long, ProduzioneDto.ModificaRiga> perRigaDistinta = new HashMap<>();
            for (var riga : o.getRighe()) {
                if (modifiche.containsKey(riga.getId())) {
                    perRigaDistinta.put(riga.getDistintaRigaId(), modifiche.get(riga.getId()));
                }
            }
            o.setQuantita(req.quantita());
            o.getRighe().clear();
            repository.flush();
            copiaRighe(o, perRigaDistinta);
        } else {
            for (var riga : o.getRighe()) {
                var m = modifiche.get(riga.getId());
                if (m != null) {
                    riga.setQuantitaEffettiva(m.quantitaEffettiva().setScale(4, RoundingMode.HALF_UP));
                    riga.setNote(vuotoANull(m.note()));
                }
            }
        }
        o = repository.saveAndFlush(o);
        impegna(o);
        return toDettaglio(o);
    }

    /** Elimina una bozza e libera i materiali impegnati. Il numero non si recupera. */
    public void elimina(Long id) {
        var o = trova(id);
        verificaBozza(o);
        magazzinoService.impegna(FonteImpegno.ORDINE_PRODUZIONE, o.getId(), null, List.of());
        repository.delete(o);
    }

    // ------------------------------------------------------------------ conferma e storno

    /**
     * Conferma: scarica i materiali (quantità effettive) e carica il prodotto al costo consuntivo,
     * tutto nella stessa transazione. Se un materiale non basta non si registra nulla.
     */
    public Dettaglio conferma(Long id) {
        return toDettaglio(conferma(trova(id)));
    }

    private OrdineProduzione conferma(OrdineProduzione o) {
        verificaBozza(o);
        var deposito = o.getDeposito();
        var articoli = new ArrayList<Articolo>();
        o.getRighe().forEach(r -> articoli.add(r.getArticolo()));
        articoli.add(o.getArticolo());
        magazzinoService.bloccaSaldi(deposito, articoli);

        String riferimento = "Produzione " + o.getNumeroCompleto() + " " + o.getArticolo().getCodice()
                + " (DB v" + o.getDistintaVersione() + ")";
        var costi = magazzinoService.costiRiferimento();
        BigDecimal materiali = BigDecimal.ZERO;
        for (var riga : o.getRighe()) {
            if (riga.getQuantitaEffettiva().signum() == 0) {
                continue;
            }
            var componente = riga.getArticolo();
            // Senza costo medio (mai movimentato) vale il costo standard della sua distinta o il costo di riferimento
            BigDecimal partenza = null;
            if (costi.costoMedio(componente) == null) {
                partenza = distintaService.costoStandard(componente).orElse(costi.costo(componente));
            }
            var scarico = magazzinoService.movimenta(Registrazione.di(componente, deposito, TipoMovimento.SCARICO,
                            CausaleMovimento.PRODUZIONE_SCARICO, riga.getQuantitaEffettiva(), o.getData(), riferimento)
                    .costo(partenza)
                    .ordineProduzione(o.getId()));
            materiali = materiali.add(riga.getQuantitaEffettiva().multiply(scarico.getCostoUnitario()));
        }
        var lavorazioni = distintaService.costoLavorazioniProprie(o.getDistinta(), o.getQuantita(),
                Configurazione.decodifica(o.getConfigurazione()));
        var unitario = materiali.add(lavorazioni).divide(o.getQuantita(), 4, RoundingMode.HALF_UP);
        magazzinoService.movimenta(Registrazione.di(o.getArticolo(), deposito, TipoMovimento.CARICO,
                        CausaleMovimento.PRODUZIONE_CARICO, o.getQuantita(), o.getData(), riferimento)
                .costo(unitario)
                .note(o.getNote())
                .ordineProduzione(o.getId()));

        o.setCostoMateriali(materiali.setScale(2, RoundingMode.HALF_UP));
        o.setCostoLavorazioni(lavorazioni.setScale(2, RoundingMode.HALF_UP));
        o.setCostoUnitario(unitario);
        o.setStato(StatoOrdineProduzione.CONFERMATO);
        o.setConfermatoIl(clock.instant());
        o.setConfermatoDa(Sicurezza.usernameCorrente());
        magazzinoService.impegna(FonteImpegno.ORDINE_PRODUZIONE, o.getId(), null, List.of());
        log.info("Confermato ordine di produzione {} ({} x {})", o.getNumeroCompleto(), o.getQuantita(),
                o.getArticolo().getCodice());
        return repository.saveAndFlush(o);
    }

    /**
     * Storna un ordine confermato: ogni movimento viene annullato da un movimento opposto (il prodotto
     * esce, i materiali rientrano). Serve che il prodotto sia ancora in giacenza.
     */
    public Dettaglio storna(Long id, String motivo) {
        var o = trova(id);
        BusinessException.check(o.getStato() == StatoOrdineProduzione.CONFERMATO, CodiceErrore.DOCUMENTO_NON_MODIFICABILE,
                o.getStato() == StatoOrdineProduzione.BOZZA
                        ? "L'ordine è in bozza: non ha movimenti da stornare, si può eliminare"
                        : "L'ordine è già stornato");
        magazzinoService.stornaMovimentiOrdineProduzione(o.getId(), "Storno ordine di produzione " + o.getNumeroCompleto()
                + ": " + motivo.trim());
        o.setStato(StatoOrdineProduzione.STORNATO);
        o.setStornatoIl(clock.instant());
        o.setStornatoDa(Sicurezza.usernameCorrente());
        o.setMotivoStorno(motivo.trim());
        log.info("Stornato ordine di produzione {}", o.getNumeroCompleto());
        return toDettaglio(repository.saveAndFlush(o));
    }

    /**
     * Produzione rapida (compatibilità con la funzione della distinta): bozza e conferma in un'unica
     * operazione, con il riferimento all'ordine di produzione creato.
     */
    public EsitoProduzione produzioneRapida(Long distintaId, Produzione req) {
        var o = conferma(creaBozza(new NuovoOrdine(distintaId, req.quantita(), req.depositoId(), req.data(), req.note(),
                req.configurazione())));
        int movimenti = (int) o.getRighe().stream().filter(r -> r.getQuantitaEffettiva().signum() > 0).count() + 1;
        return new EsitoProduzione(o.getArticolo().getId(), o.getArticolo().getCodice(), o.getQuantita(),
                o.getCostoUnitario(), movimenti, o.getId(), o.getNumeroCompleto());
    }

    // ------------------------------------------------------------------ supporto

    OrdineProduzione trova(Long id) {
        return Repositories.trova(repository, id, "Ordine di produzione");
    }

    private static void verificaBozza(OrdineProduzione o) {
        BusinessException.check(o.getStato() == StatoOrdineProduzione.BOZZA, CodiceErrore.DOCUMENTO_NON_MODIFICABILE,
                "L'ordine di produzione " + o.getNumeroCompleto() + " è " + o.getStato().name().toLowerCase()
                        + " e non si modifica");
    }

    /**
     * Copia i materiali da prelevare per la quantità dell'ordine: componenti gestiti a magazzino della
     * distinta e, attraverso i fantasmi, dei livelli sottostanti, secondo la configurazione dell'ordine.
     */
    private void copiaRighe(OrdineProduzione o, Map<Long, ProduzioneDto.ModificaRiga> effettive) {
        DistintaBase distinta = o.getDistinta();
        var cfg = Configurazione.decodifica(o.getConfigurazione());
        for (var p : distintaService.prelievi(distinta, o.getQuantita(), cfg).righe()) {
            var riga = new OrdineProduzioneRiga();
            riga.setPosizione(p.posizione());
            riga.setDistintaRigaId(p.rigaId());
            riga.setArticolo(p.articolo());
            var prevista = p.quantita();
            riga.setQuantitaPrevista(prevista);
            var m = effettive.get(p.rigaId());
            riga.setQuantitaEffettiva(m == null ? prevista : m.quantitaEffettiva().setScale(4, RoundingMode.HALF_UP));
            riga.setNote(m == null ? null : vuotoANull(m.note()));
            o.aggiungiRiga(riga);
        }
    }

    /** I materiali della bozza restano impegnati nel deposito fino alla conferma o all'eliminazione. */
    private void impegna(OrdineProduzione o) {
        var richieste = o.getRighe().stream()
                .map(r -> new RichiestaImpegno(r.getId(), r.getArticolo(), o.getDeposito(), r.getQuantitaEffettiva(), o.getData()))
                .toList();
        magazzinoService.impegna(FonteImpegno.ORDINE_PRODUZIONE, o.getId(),
                "Ordine di produzione " + o.getNumeroCompleto(), richieste);
    }

    private Dettaglio toDettaglio(OrdineProduzione o) {
        var bozza = o.getStato() == StatoOrdineProduzione.BOZZA;
        var giacenze = bozza ? magazzinoService.mappaGiacenze(o.getDeposito().getId()) : Map.<Long, BigDecimal>of();
        var righe = o.getRighe().stream()
                .map(r -> new Riga(r.getId(), r.getPosizione(), r.getDistintaRigaId(), r.getArticolo().getId(),
                        r.getArticolo().getCodice(), r.getArticolo().getDescrizione(), r.getArticolo().getUnitaMisura(),
                        r.getQuantitaPrevista(), r.getQuantitaEffettiva(), r.getNote(),
                        bozza ? giacenze.getOrDefault(r.getArticolo().getId(), BigDecimal.ZERO) : null))
                .toList();
        var a = o.getArticolo();
        return new Dettaglio(o.getId(), o.getNumeroCompleto(), o.getData(), a.getId(), a.getCodice(), a.getDescrizione(),
                a.getUnitaMisura(), o.getDistinta().getId(), o.getDistintaVersione(), o.getQuantita(),
                o.getDeposito().getId(), o.getDeposito().getCodice(), o.getStato(), o.getNote(), o.getCostoStandard(),
                o.getCostoMateriali(), o.getCostoLavorazioni(), o.getCostoUnitario(), o.getConfermatoIl(),
                o.getConfermatoDa(), o.getStornatoIl(), o.getStornatoDa(), o.getMotivoStorno(), righe,
                bozza ? List.of() : magazzinoService.movimentiOrdineProduzione(o.getId()),
                o.getConfigurazioneDescrizione());
    }

    private static String vuotoANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
