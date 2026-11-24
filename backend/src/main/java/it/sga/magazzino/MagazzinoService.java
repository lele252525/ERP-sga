package it.sga.magazzino;

import it.sga.anagrafiche.Articolo;
import it.sga.anagrafiche.ArticoloRepository;
import it.sga.anagrafiche.ArticoloService;
import it.sga.common.BusinessException;
import it.sga.common.Repositories;
import it.sga.config.SgaProperties;
import it.sga.magazzino.MagazzinoDto.DepositoDto;
import it.sga.magazzino.MagazzinoDto.Giacenza;
import it.sga.magazzino.MagazzinoDto.Inventario;
import it.sga.magazzino.MagazzinoDto.Movimento;
import it.sga.magazzino.MagazzinoDto.NuovoMovimento;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Controllo magazzino: depositi, movimenti di carico/scarico, giacenze,
 * articoli sotto scorta e rettifiche inventariali.
 */
@Service
@Transactional
public class MagazzinoService {

    private final DepositoRepository depositoRepository;
    private final MovimentoMagazzinoRepository movimentoRepository;
    private final ArticoloRepository articoloRepository;
    private final ArticoloService articoloService;
    private final SgaProperties properties;

    public MagazzinoService(DepositoRepository depositoRepository,
                            MovimentoMagazzinoRepository movimentoRepository,
                            ArticoloRepository articoloRepository,
                            ArticoloService articoloService,
                            SgaProperties properties) {
        this.depositoRepository = depositoRepository;
        this.movimentoRepository = movimentoRepository;
        this.articoloRepository = articoloRepository;
        this.articoloService = articoloService;
        this.properties = properties;
    }

    // ------------------------------------------------------------------ depositi

    @Transactional(readOnly = true)
    public List<DepositoDto> depositi() {
        return depositoRepository.findAllByOrderByCodiceAsc().stream().map(DepositoDto::from).toList();
    }

    public DepositoDto salvaDeposito(Long id, DepositoDto dto) {
        var deposito = id == null ? new Deposito() : trovaDeposito(id);
        deposito.setCodice(dto.codice().trim().toUpperCase());
        deposito.setDescrizione(dto.descrizione().trim());
        deposito.setAttivo(dto.attivo() == null || dto.attivo());
        if (Boolean.TRUE.equals(dto.predefinito()) && !deposito.isPredefinito()) {
            depositoRepository.findFirstByPredefinitoTrue().ifPresent(d -> {
                d.setPredefinito(false);
                depositoRepository.saveAndFlush(d);
            });
            deposito.setPredefinito(true);
        }
        return DepositoDto.from(depositoRepository.save(deposito));
    }

    public Deposito trovaDeposito(Long id) {
        return Repositories.trova(depositoRepository, id, "Deposito");
    }

    /** Deposito indicato oppure, se nullo, quello predefinito del tenant. */
    public Deposito depositoOPredefinito(Long id) {
        if (id != null) {
            return trovaDeposito(id);
        }
        return depositoRepository.findFirstByPredefinitoTrue()
                .orElseThrow(() -> new BusinessException("Nessun deposito predefinito configurato"));
    }

    // ------------------------------------------------------------------ movimenti

    @Transactional(readOnly = true)
    public List<Movimento> movimenti(Long articoloId, Long depositoId, LocalDate dal, LocalDate al) {
        Specification<MovimentoMagazzino> spec = (root, query, cb) -> {
            List<Predicate> filtri = new ArrayList<>();
            if (articoloId != null) filtri.add(cb.equal(root.get("articolo").get("id"), articoloId));
            if (depositoId != null) filtri.add(cb.equal(root.get("deposito").get("id"), depositoId));
            if (dal != null) filtri.add(cb.greaterThanOrEqualTo(root.get("data"), dal));
            if (al != null) filtri.add(cb.lessThanOrEqualTo(root.get("data"), al));
            return cb.and(filtri.toArray(Predicate[]::new));
        };
        var pagina = PageRequest.of(0, 1000, Sort.by(Sort.Order.desc("data"), Sort.Order.desc("id")));
        return movimentoRepository.findAll(spec, pagina).stream().map(Movimento::from).toList();
    }

    /** Movimento inserito manualmente dall'utente. */
    public Movimento registraManuale(NuovoMovimento req) {
        BusinessException.check(req.causale().isManuale(),
                "La causale " + req.causale() + " è generata automaticamente (fatture / produzione)");
        var articolo = articoloService.trova(req.articoloId());
        var deposito = depositoOPredefinito(req.depositoId());
        var movimento = movimenta(articolo, deposito, req.tipo(), req.causale(), req.quantita(),
                req.costoUnitario(), req.data() == null ? LocalDate.now() : req.data(), req.riferimento(), null);
        movimento.setNote(req.note());
        // Su un carico d'acquisto aggiorniamo l'ultimo costo d'acquisto dell'articolo
        if (req.causale() == CausaleMovimento.ACQUISTO && req.costoUnitario() != null && req.costoUnitario().signum() > 0) {
            articolo.setPrezzoAcquisto(req.costoUnitario());
        }
        return Movimento.from(movimento);
    }

    /**
     * Registra un movimento: è il punto unico usato anche da fatturazione e produzione.
     * Verifica coerenza causale/verso e, se configurato, impedisce giacenze negative.
     */
    public MovimentoMagazzino movimenta(Articolo articolo, Deposito deposito, TipoMovimento tipo,
                                        CausaleMovimento causale, BigDecimal quantita, BigDecimal costoUnitario,
                                        LocalDate data, String riferimento, Long fatturaId) {
        BusinessException.check(articolo.isGestitoAMagazzino(),
                "L'articolo " + articolo.getCodice() + " non è gestito a magazzino");
        BusinessException.check(quantita != null && quantita.signum() > 0, "La quantità deve essere maggiore di zero");
        BusinessException.check(causale.compatibileCon(tipo),
                "La causale " + causale + " non è compatibile con un movimento di " + tipo);

        if (tipo == TipoMovimento.SCARICO && !properties.magazzino().consentiGiacenzaNegativa()) {
            var disponibile = movimentoRepository.giacenza(articolo.getId(), deposito.getId());
            BusinessException.check(disponibile.compareTo(quantita) >= 0,
                    "Giacenza insufficiente per " + articolo.getCodice() + " nel deposito " + deposito.getCodice()
                            + ": disponibile " + disponibile.stripTrailingZeros().toPlainString()
                            + ", richiesto " + quantita.stripTrailingZeros().toPlainString());
        }

        var m = new MovimentoMagazzino();
        m.setArticolo(articolo);
        m.setDeposito(deposito);
        m.setTipo(tipo);
        m.setCausale(causale);
        m.setQuantita(quantita);
        m.setCostoUnitario(costoUnitario != null ? costoUnitario : articolo.getPrezzoAcquisto());
        m.setData(data);
        m.setRiferimento(riferimento);
        m.setFatturaId(fatturaId);
        return movimentoRepository.saveAndFlush(m);
    }

    /** Annulla i movimenti generati da un DDT (usato alla riapertura del DDT). */
    public void annullaMovimentiDdt(Long ddtId) {
        movimentoRepository.deleteAll(movimentoRepository.findByDdtId(ddtId));
        movimentoRepository.flush();
    }

    /** Annulla i movimenti generati da una fattura (usato alla riapertura della fattura). */
    public void annullaMovimentiFattura(Long fatturaId) {
        movimentoRepository.deleteAll(movimentoRepository.findByFatturaId(fatturaId));
        movimentoRepository.flush();
    }

    public void eliminaMovimento(Long id) {
        var movimento = Repositories.trova(movimentoRepository, id, "Movimento");
        BusinessException.check(movimento.getFatturaId() == null,
                "Il movimento è stato generato da una fattura e non può essere eliminato");
        BusinessException.check(movimento.getDdtId() == null,
                "Il movimento è stato generato da un DDT: per annullarlo riapri il DDT");
        BusinessException.check(movimento.getCausale().isManuale(),
                "I movimenti di produzione non possono essere eliminati singolarmente");
        movimentoRepository.delete(movimento);
    }

    // ------------------------------------------------------------------ giacenze

    @Transactional(readOnly = true)
    public BigDecimal giacenza(Long articoloId, Long depositoId) {
        return depositoId == null
                ? movimentoRepository.giacenzaTotale(articoloId)
                : movimentoRepository.giacenza(articoloId, depositoId);
    }

    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> mappaGiacenze(Long depositoId) {
        var righe = depositoId == null
                ? movimentoRepository.giacenzePerArticolo()
                : movimentoRepository.giacenzePerArticolo(depositoId);
        Map<Long, BigDecimal> mappa = new HashMap<>();
        for (Object[] r : righe) {
            mappa.put((Long) r[0], (BigDecimal) r[1]);
        }
        return mappa;
    }

    @Transactional(readOnly = true)
    public List<Giacenza> giacenze(Long depositoId, boolean soloSottoScorta, String testo) {
        var mappa = mappaGiacenze(depositoId);
        // L'impegno degli ordini non è per deposito: si confronta con la giacenza mostrata
        Map<Long, BigDecimal> impegni = new HashMap<>();
        for (Object[] r : movimentoRepository.impegnatoPerArticolo()) {
            impegni.put((Long) r[0], (BigDecimal) r[1]);
        }
        String filtro = testo == null ? "" : testo.trim().toLowerCase();
        return articoloRepository.findAll(Sort.by("codice")).stream()
                .filter(Articolo::isGestitoAMagazzino)
                .filter(a -> filtro.isEmpty() || a.getCodice().toLowerCase().contains(filtro)
                        || a.getDescrizione().toLowerCase().contains(filtro))
                .map(a -> {
                    var qta = mappa.getOrDefault(a.getId(), BigDecimal.ZERO);
                    var impegnato = impegni.getOrDefault(a.getId(), BigDecimal.ZERO);
                    boolean sotto = a.getScortaMinima().signum() > 0 && qta.compareTo(a.getScortaMinima()) < 0;
                    var costo = a.getPrezzoAcquisto();
                    var valore = qta.signum() > 0 ? qta.multiply(costo).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
                    return new Giacenza(a.getId(), a.getCodice(), a.getDescrizione(), a.getTipo(),
                            a.getUnitaMisura(), qta, impegnato, qta.subtract(impegnato), a.getScortaMinima(),
                            sotto, costo, valore);
                })
                .filter(g -> !soloSottoScorta || g.sottoScorta())
                .sorted(Comparator.comparing(Giacenza::codice))
                .toList();
    }

    // ------------------------------------------------------------------ inventario

    /**
     * Confronta le quantità rilevate fisicamente con le giacenze contabili
     * e genera le rettifiche inventariali necessarie.
     */
    public List<Movimento> registraInventario(Inventario req) {
        var deposito = depositoOPredefinito(req.depositoId());
        var data = req.data() == null ? LocalDate.now() : req.data();
        List<Movimento> rettifiche = new ArrayList<>();
        for (var riga : req.righe()) {
            var articolo = articoloService.trova(riga.articoloId());
            var contabile = movimentoRepository.giacenza(articolo.getId(), deposito.getId());
            var differenza = riga.quantitaRilevata().subtract(contabile);
            if (differenza.signum() == 0) {
                continue;
            }
            var tipo = differenza.signum() > 0 ? TipoMovimento.CARICO : TipoMovimento.SCARICO;
            var m = new MovimentoMagazzino();
            m.setArticolo(articolo);
            m.setDeposito(deposito);
            m.setTipo(tipo);
            m.setCausale(CausaleMovimento.RETTIFICA_INVENTARIALE);
            m.setQuantita(differenza.abs());
            m.setCostoUnitario(articolo.getPrezzoAcquisto());
            m.setData(data);
            m.setRiferimento("Inventario del " + data);
            m.setNote(req.note());
            rettifiche.add(Movimento.from(movimentoRepository.save(m)));
        }
        return rettifiche;
    }
}
