package it.sga.magazzino;

import it.sga.anagrafiche.Articolo;
import it.sga.anagrafiche.ArticoloRepository;
import it.sga.anagrafiche.ArticoloService;
import it.sga.common.BusinessException;
import it.sga.common.CodiceErrore;
import it.sga.common.Repositories;
import it.sga.config.SgaProperties;
import it.sga.magazzino.MagazzinoDto.DepositoDto;
import it.sga.magazzino.MagazzinoDto.Differenza;
import it.sga.magazzino.MagazzinoDto.Giacenza;
import it.sga.magazzino.MagazzinoDto.Impegno;
import it.sga.magazzino.MagazzinoDto.Inventario;
import it.sga.magazzino.MagazzinoDto.Movimento;
import it.sga.magazzino.MagazzinoDto.NuovoMovimento;
import it.sga.tenant.TenantService;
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
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Controllo magazzino: depositi, registro dei movimenti, giacenze, impegni, costo medio e inventario.
 * <p>
 * Regole del registro:
 * <ul>
 *   <li>ogni movimento passa da {@link #movimenta}: verifiche, lock del saldo, inserimento;</li>
 *   <li>uno scarico blocca la riga di saldo ({@code SELECT … FOR UPDATE}) prima di verificare la
 *       giacenza: due scarichi contemporanei non possono superarla;</li>
 *   <li>i movimenti non si cancellano: si stornano con un movimento opposto collegato;</li>
 *   <li>saldo e costo medio sono aggiornati dal database nella stessa transazione del movimento.</li>
 * </ul>
 */
@Service
@Transactional
public class MagazzinoService {

    /**
     * Movimento da registrare. I documenti che lo generano valorizzano il proprio riferimento
     * (fattura, DDT, ordine di produzione), che non si potrà più cambiare.
     */
    public record Registrazione(Articolo articolo, Deposito deposito, TipoMovimento tipo, CausaleMovimento causale,
                                BigDecimal quantita, LocalDate data, String riferimento, BigDecimal costoUnitario,
                                String note, Long fatturaId, Long ddtId, Long ordineProduzioneId) {

        public static Registrazione di(Articolo articolo, Deposito deposito, TipoMovimento tipo,
                                       CausaleMovimento causale, BigDecimal quantita, LocalDate data,
                                       String riferimento) {
            return new Registrazione(articolo, deposito, tipo, causale, quantita, data, riferimento,
                    null, null, null, null, null);
        }

        public Registrazione costo(BigDecimal costo) {
            return new Registrazione(articolo, deposito, tipo, causale, quantita, data, riferimento, costo, note,
                    fatturaId, ddtId, ordineProduzioneId);
        }

        public Registrazione note(String testo) {
            return new Registrazione(articolo, deposito, tipo, causale, quantita, data, riferimento, costoUnitario,
                    testo, fatturaId, ddtId, ordineProduzioneId);
        }

        public Registrazione fattura(Long id) {
            return new Registrazione(articolo, deposito, tipo, causale, quantita, data, riferimento, costoUnitario,
                    note, id, ddtId, ordineProduzioneId);
        }

        public Registrazione ddt(Long id) {
            return new Registrazione(articolo, deposito, tipo, causale, quantita, data, riferimento, costoUnitario,
                    note, fatturaId, id, ordineProduzioneId);
        }

        public Registrazione ordineProduzione(Long id) {
            return new Registrazione(articolo, deposito, tipo, causale, quantita, data, riferimento, costoUnitario,
                    note, fatturaId, ddtId, id);
        }
    }

    /** Impegno richiesto da un documento: quantità nell'unità base dell'articolo. */
    public record RichiestaImpegno(Long fonteRigaId, Articolo articolo, Deposito deposito, BigDecimal quantita,
                                   LocalDate dataPrevista) {
    }

    private final DepositoRepository depositoRepository;
    private final MovimentoMagazzinoRepository movimentoRepository;
    private final ArticoloRepository articoloRepository;
    private final ArticoloService articoloService;
    private final RegistroMagazzino registro;
    private final TenantService tenantService;
    private final SgaProperties properties;

    public MagazzinoService(DepositoRepository depositoRepository,
                            MovimentoMagazzinoRepository movimentoRepository,
                            ArticoloRepository articoloRepository,
                            ArticoloService articoloService,
                            RegistroMagazzino registro,
                            TenantService tenantService,
                            SgaProperties properties) {
        this.depositoRepository = depositoRepository;
        this.movimentoRepository = movimentoRepository;
        this.articoloRepository = articoloRepository;
        this.articoloService = articoloService;
        this.registro = registro;
        this.tenantService = tenantService;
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
        var movimenti = movimentoRepository.findAll(spec, pagina).getContent();
        return conStorni(movimenti);
    }

    /** Movimenti di un ordine di produzione (anche gli storni), in ordine di registrazione. */
    @Transactional(readOnly = true)
    public List<Movimento> movimentiOrdineProduzione(Long ordineProduzioneId) {
        return conStorni(movimentoRepository.findByOrdineProduzioneIdOrderById(ordineProduzioneId));
    }

    private List<Movimento> conStorni(List<MovimentoMagazzino> movimenti) {
        Map<Long, Long> storni = new HashMap<>();
        var ids = movimenti.stream().map(MovimentoMagazzino::getId).toList();
        if (!ids.isEmpty()) {
            for (Object[] r : movimentoRepository.storniDi(ids)) {
                storni.put((Long) r[0], (Long) r[1]);
            }
        }
        return movimenti.stream().map(m -> Movimento.from(m, storni.get(m.getId()))).toList();
    }

    /** Movimento inserito manualmente dall'utente. */
    public Movimento registraManuale(NuovoMovimento req) {
        BusinessException.check(req.causale().isManuale(),
                "La causale " + req.causale() + " è generata automaticamente (fatture, DDT, produzione)");
        var articolo = articoloService.trova(req.articoloId());
        var deposito = depositoOPredefinito(req.depositoId());
        var movimento = movimenta(Registrazione.di(articolo, deposito, req.tipo(), req.causale(), req.quantita(),
                        req.data() == null ? LocalDate.now() : req.data(), req.riferimento())
                .costo(req.costoUnitario())
                .note(req.note()));
        // Il carico d'acquisto aggiorna l'ultimo costo d'acquisto nel registro, non l'anagrafica
        return Movimento.from(movimento);
    }

    /**
     * Registra un movimento: è il punto unico usato da tutti i moduli.
     * Verifica coerenza causale/verso, blocca il saldo e, se configurato, impedisce giacenze negative.
     * Il costo non indicato è il costo medio di magazzino o, in mancanza, il costo di riferimento.
     */
    public MovimentoMagazzino movimenta(Registrazione r) {
        var articolo = r.articolo();
        BusinessException.check(articolo.isGestitoAMagazzino(),
                "L'articolo " + articolo.getCodice() + " non è gestito a magazzino");
        BusinessException.check(r.quantita() != null && r.quantita().signum() > 0, "La quantità deve essere maggiore di zero");
        BusinessException.check(r.causale().compatibileCon(r.tipo()),
                "La causale " + r.causale() + " non è compatibile con un movimento di " + r.tipo());
        var costo = r.costoUnitario();
        if (costo == null) {
            var valore = registro.valore(articolo.getId());
            if (valore == null || valore.costoMedio() == null) {
                costo = costiRiferimento().costo(articolo);
            }
        }
        return inserisci(r.articolo(), r.deposito(), r.tipo(), r.causale(), r.quantita(), r.data(), r.riferimento(),
                costo, r.note(), r.fatturaId(), r.ddtId(), r.ordineProduzioneId(), null);
    }

    private MovimentoMagazzino inserisci(Articolo articolo, Deposito deposito, TipoMovimento tipo,
                                         CausaleMovimento causale, BigDecimal quantita, LocalDate data,
                                         String riferimento, BigDecimal costo, String note, Long fatturaId,
                                         Long ddtId, Long ordineProduzioneId, Long stornoDiId) {
        if (tipo == TipoMovimento.SCARICO) {
            var giacenza = registro.saldoBloccato(articolo.getId(), deposito.getId());
            BusinessException.check(properties.magazzino().consentiGiacenzaNegativa() || giacenza.compareTo(quantita) >= 0,
                    CodiceErrore.GIACENZA_INSUFFICIENTE,
                    "Giacenza insufficiente per " + articolo.getCodice() + " nel deposito " + deposito.getCodice()
                            + ": disponibile " + giacenza.stripTrailingZeros().toPlainString()
                            + ", richiesto " + quantita.stripTrailingZeros().toPlainString());
        }
        var m = new MovimentoMagazzino();
        m.setArticolo(articolo);
        m.setDeposito(deposito);
        m.setTipo(tipo);
        m.setCausale(causale);
        m.setQuantita(quantita);
        m.setCostoUnitario(costo);
        m.setData(data);
        m.setRiferimento(riferimento);
        m.setNote(note == null || note.isBlank() ? null : note.trim());
        m.setFatturaId(fatturaId);
        m.setDdtId(ddtId);
        m.setOrdineProduzioneId(ordineProduzioneId);
        m.setStornoDiId(stornoDiId);
        // Costo applicato e costo medio risultante sono fissati dal database e riletti (@Generated)
        return movimentoRepository.saveAndFlush(m);
    }

    /**
     * Blocca i saldi degli articoli nel deposito, in ordine di id: i documenti con più righe lo
     * chiamano prima di movimentare, così transazioni concorrenti non si bloccano a vicenda.
     */
    public void bloccaSaldi(Deposito deposito, Collection<Articolo> articoli) {
        registro.blocca(deposito.getId(), articoli.stream().filter(Articolo::isGestitoAMagazzino).map(Articolo::getId).toList());
    }

    // ------------------------------------------------------------------ storni

    /**
     * Storna un movimento: registra il movimento opposto, con la stessa data, quantità e costo,
     * collegato all'originale. Lo storno di un carico è uno scarico e richiede giacenza sufficiente.
     */
    MovimentoMagazzino storna(MovimentoMagazzino originale, String note) {
        BusinessException.check(!originale.isStorno(), CodiceErrore.DOCUMENTO_NON_MODIFICABILE,
                "Il movimento " + originale.getId() + " è già uno storno: si annulla registrando un nuovo movimento");
        BusinessException.check(!movimentoRepository.existsByStornoDiId(originale.getId()),
                CodiceErrore.DOCUMENTO_NON_MODIFICABILE, "Il movimento " + originale.getId() + " è già stornato");
        var verso = originale.getTipo() == TipoMovimento.CARICO ? TipoMovimento.SCARICO : TipoMovimento.CARICO;
        var riferimento = "Storno: " + (originale.getRiferimento() == null ? "movimento " + originale.getId()
                : originale.getRiferimento());
        return inserisci(originale.getArticolo(), originale.getDeposito(), verso, originale.getCausale(),
                originale.getQuantita(), originale.getData(), riferimento.length() > 200 ? riferimento.substring(0, 200) : riferimento,
                originale.getCostoUnitario(), note, originale.getFatturaId(), originale.getDdtId(),
                originale.getOrdineProduzioneId(), originale.getId());
    }

    private List<MovimentoMagazzino> stornaTutti(List<MovimentoMagazzino> movimenti, String note) {
        Map<Long, List<Articolo>> perDeposito = new HashMap<>();
        for (var m : movimenti) {
            perDeposito.computeIfAbsent(m.getDeposito().getId(), k -> new ArrayList<>()).add(m.getArticolo());
        }
        perDeposito.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(e -> registro.blocca(e.getKey(), e.getValue().stream().map(Articolo::getId).toList()));
        return movimenti.stream().map(m -> storna(m, note)).toList();
    }

    /** Storna i movimenti di un DDT (riapertura): lo scarico torna in giacenza, la storia resta. */
    public List<MovimentoMagazzino> stornaMovimentiDdt(Long ddtId, String note) {
        return stornaTutti(movimentoRepository.validiDelDdt(ddtId), note);
    }

    /** Storna i movimenti di una fattura (riapertura). */
    public List<MovimentoMagazzino> stornaMovimentiFattura(Long fatturaId, String note) {
        return stornaTutti(movimentoRepository.validiDellaFattura(fatturaId), note);
    }

    /** Storna i movimenti di un ordine di produzione confermato. */
    public List<MovimentoMagazzino> stornaMovimentiOrdineProduzione(Long ordineProduzioneId, String note) {
        return stornaTutti(movimentoRepository.validiDellOrdineProduzione(ordineProduzioneId), note);
    }

    /** Storno di un movimento inserito a mano (quelli dei documenti si stornano dal documento). */
    public Movimento stornaManuale(Long id, String note) {
        var movimento = Repositories.trova(movimentoRepository, id, "Movimento");
        BusinessException.check(movimento.getFatturaId() == null, CodiceErrore.DOCUMENTO_NON_MODIFICABILE,
                "Il movimento è stato generato da una fattura: per annullarlo riapri la fattura");
        BusinessException.check(movimento.getDdtId() == null, CodiceErrore.DOCUMENTO_NON_MODIFICABILE,
                "Il movimento è stato generato da un DDT: per annullarlo riapri il DDT");
        BusinessException.check(movimento.getOrdineProduzioneId() == null, CodiceErrore.DOCUMENTO_NON_MODIFICABILE,
                "Il movimento è stato generato da un ordine di produzione: per annullarlo storna l'ordine");
        BusinessException.check(movimento.getCausale().isManuale(), CodiceErrore.DOCUMENTO_NON_MODIFICABILE,
                "I movimenti di produzione non si stornano singolarmente");
        return Movimento.from(storna(movimento, note));
    }

    // ------------------------------------------------------------------ giacenze

    @Transactional(readOnly = true)
    public BigDecimal giacenza(Long articoloId, Long depositoId) {
        return registro.saldo(articoloId, depositoId);
    }

    /** Giacenza per articolo in un deposito o, con deposito nullo, in tutti. */
    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> mappaGiacenze(Long depositoId) {
        return registro.saldi(depositoId);
    }

    /** Quantità impegnata per articolo in un deposito o, con deposito nullo, in tutti. */
    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> mappaImpegnato(Long depositoId) {
        return registro.impegnato(depositoId);
    }

    @Transactional(readOnly = true)
    public List<Giacenza> giacenze(Long depositoId, boolean soloSottoScorta, String testo) {
        var mappa = registro.saldi(depositoId);
        var impegni = registro.impegnato(depositoId);
        var valori = registro.valori();
        String filtro = testo == null ? "" : testo.trim().toLowerCase();
        return articoloRepository.findAll(Sort.by("codice")).stream()
                .filter(Articolo::isGestitoAMagazzino)
                .filter(a -> filtro.isEmpty() || a.getCodice().toLowerCase().contains(filtro)
                        || a.getDescrizione().toLowerCase().contains(filtro))
                .map(a -> {
                    var qta = mappa.getOrDefault(a.getId(), BigDecimal.ZERO);
                    var impegnato = impegni.getOrDefault(a.getId(), BigDecimal.ZERO);
                    boolean sotto = a.getScortaMinima().signum() > 0 && qta.compareTo(a.getScortaMinima()) < 0;
                    var v = valori.get(a.getId());
                    var medio = v == null || v.costoMedio() == null ? null : v.costoMedio().setScale(4, RoundingMode.HALF_UP);
                    var costo = medio != null ? medio : a.getPrezzoAcquisto();
                    var valore = qta.signum() > 0 ? qta.multiply(costo).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
                    return new Giacenza(a.getId(), a.getCodice(), a.getDescrizione(), a.getTipo(),
                            a.getUnitaMisura(), qta, impegnato, qta.subtract(impegnato), a.getScortaMinima(),
                            sotto, costo, valore, medio, v == null ? null : v.ultimoCostoAcquisto());
                })
                .filter(g -> !soloSottoScorta || g.sottoScorta())
                .sorted(Comparator.comparing(Giacenza::codice))
                .toList();
    }

    // ------------------------------------------------------------------ impegni

    /**
     * Sostituisce gli impegni di un documento (comando chiamato dal modulo proprietario del documento
     * nella sua transazione). Una lista vuota libera tutto l'impegnato del documento.
     */
    public void impegna(FonteImpegno fonte, Long fonteId, String riferimento, List<RichiestaImpegno> richieste) {
        var righe = richieste.stream()
                .filter(r -> r.articolo() != null && r.articolo().isGestitoAMagazzino())
                .map(r -> new RegistroMagazzino.RigaImpegno(r.fonteRigaId(), r.articolo().getId(),
                        r.deposito().getId(), r.quantita(), r.dataPrevista(), riferimento))
                .toList();
        registro.sostituisciImpegni(fonte, fonteId, righe);
    }

    @Transactional(readOnly = true)
    public List<Impegno> impegni(Long articoloId, Long depositoId) {
        return registro.impegni(articoloId, depositoId);
    }

    // ------------------------------------------------------------------ costi

    /** Costi di riferimento dei materiali secondo la politica dell'azienda (fotografia per un calcolo). */
    @Transactional(readOnly = true)
    public CostiRiferimento costiRiferimento() {
        return new CostiRiferimento(tenantService.corrente().getPoliticaCosto(), registro.valori());
    }

    /** Controllo di coerenza tra saldi, valori e movimenti. */
    @Transactional(readOnly = true)
    public List<Differenza> riconciliazione() {
        return registro.differenze();
    }

    // ------------------------------------------------------------------ inventario

    /**
     * Confronta le quantità rilevate fisicamente con le giacenze contabili
     * e genera le rettifiche inventariali necessarie.
     */
    public List<Movimento> registraInventario(Inventario req) {
        var deposito = depositoOPredefinito(req.depositoId());
        var data = req.data() == null ? LocalDate.now() : req.data();
        var articoli = req.righe().stream().map(r -> articoloService.trova(r.articoloId())).toList();
        bloccaSaldi(deposito, articoli);
        List<Movimento> rettifiche = new ArrayList<>();
        for (int i = 0; i < articoli.size(); i++) {
            var articolo = articoli.get(i);
            var contabile = registro.saldoBloccato(articolo.getId(), deposito.getId());
            var differenza = req.righe().get(i).quantitaRilevata().subtract(contabile);
            if (differenza.signum() == 0) {
                continue;
            }
            var tipo = differenza.signum() > 0 ? TipoMovimento.CARICO : TipoMovimento.SCARICO;
            var m = movimenta(Registrazione.di(articolo, deposito, tipo, CausaleMovimento.RETTIFICA_INVENTARIALE,
                    differenza.abs(), data, "Inventario del " + data).note(req.note()));
            rettifiche.add(Movimento.from(m));
        }
        return rettifiche;
    }

    /** Vero se l'articolo ha movimenti di magazzino. */
    @Transactional(readOnly = true)
    public boolean haMovimenti(Long articoloId) {
        return movimentoRepository.existsByArticoloId(articoloId);
    }
}
