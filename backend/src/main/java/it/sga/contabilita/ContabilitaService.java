package it.sga.contabilita;

import it.sga.anagrafiche.SoggettoService;
import it.sga.common.BusinessException;
import it.sga.common.NumeratoreService;
import it.sga.common.Repositories;
import it.sga.contabilita.ContabilitaDto.BilancioVerifica;
import it.sga.contabilita.ContabilitaDto.ContoDto;
import it.sga.contabilita.ContabilitaDto.IvaDto;
import it.sga.contabilita.ContabilitaDto.LiquidazioneIva;
import it.sga.contabilita.ContabilitaDto.NuovaRegistrazione;
import it.sga.contabilita.ContabilitaDto.PeriodoIva;
import it.sga.contabilita.ContabilitaDto.RegistrazioneDto;
import it.sga.contabilita.ContabilitaDto.RegistroIvaDto;
import it.sga.contabilita.ContabilitaDto.RigaDto;
import it.sga.contabilita.ContabilitaDto.RigaRegistroIva;
import it.sga.contabilita.ContabilitaDto.SaldoConto;
import it.sga.contabilita.Enums.CausaleContabile;
import it.sga.contabilita.Enums.Periodicita;
import it.sga.contabilita.Enums.RegistroIva;
import it.sga.contabilita.Enums.RuoloConto;
import it.sga.contabilita.Enums.TipoConto;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Contabilità minima: piano dei conti, registrazioni in partita doppia,
 * bilancio di verifica, registri IVA e liquidazione periodica.
 */
@Service
@Transactional
public class ContabilitaService {

    /** Sotto questa soglia il debito IVA non si versa ma si riporta al periodo successivo. */
    static final BigDecimal SOGLIA_VERSAMENTO_IVA = new BigDecimal("25.82");
    static final BigDecimal INTERESSI_TRIMESTRALI = new BigDecimal("0.01");

    private final ContoRepository contoRepository;
    private final RegistrazioneRepository registrazioneRepository;
    private final NumeratoreService numeratoreService;
    private final SoggettoService soggettoService;

    public ContabilitaService(ContoRepository contoRepository, RegistrazioneRepository registrazioneRepository,
                              NumeratoreService numeratoreService, SoggettoService soggettoService) {
        this.contoRepository = contoRepository;
        this.registrazioneRepository = registrazioneRepository;
        this.numeratoreService = numeratoreService;
        this.soggettoService = soggettoService;
    }

    // ------------------------------------------------------------------ piano dei conti

    @Transactional(readOnly = true)
    public List<ContoDto> conti() {
        return contoRepository.findAllByOrderByCodiceAsc().stream().map(ContoDto::from).toList();
    }

    /** Conti di cassa e banca attivi: servono a chi registra incassi e pagamenti. */
    @Transactional(readOnly = true)
    public List<ContoDto> contiLiquidita() {
        return contoRepository.findAllByOrderByCodiceAsc().stream()
                .filter(c -> c.isLiquidita() && c.isAttivo())
                .map(ContoDto::from).toList();
    }

    public ContoDto salvaConto(Long id, ContoDto dto) {
        var conto = id == null ? new Conto() : trovaConto(id);
        String codice = dto.codice().trim();
        BusinessException.check(id == null ? !contoRepository.existsByCodice(codice)
                : !contoRepository.existsByCodiceAndIdNot(codice, id), "Esiste già un conto con codice " + codice);
        if (conto.getRuoloSistema() != null) {
            BusinessException.check(conto.getTipo() == dto.tipo(),
                    "Non è possibile cambiare il tipo di un conto di sistema");
        }
        conto.setCodice(codice);
        conto.setDescrizione(dto.descrizione().trim());
        conto.setTipo(dto.tipo());
        conto.setLiquidita(Boolean.TRUE.equals(dto.liquidita()));
        BusinessException.check(!conto.isLiquidita() || dto.tipo() == TipoConto.ATTIVITA,
                "Un conto di liquidità (cassa/banca) deve essere di tipo ATTIVITA");
        conto.setAttivo(dto.attivo() == null || dto.attivo() || conto.getRuoloSistema() != null);
        return ContoDto.from(contoRepository.save(conto));
    }

    public Conto trovaConto(Long id) {
        return Repositories.trova(contoRepository, id, "Conto");
    }

    public Conto contoDiSistema(RuoloConto ruolo) {
        return contoRepository.findByRuoloSistema(ruolo)
                .orElseThrow(() -> new BusinessException("Conto di sistema " + ruolo + " non configurato nel piano dei conti"));
    }

    public Conto contoLiquidita(Long id) {
        var conto = id == null ? contoDiSistema(RuoloConto.BANCA) : trovaConto(id);
        BusinessException.check(conto.isLiquidita(), "Il conto " + conto.getCodice() + " non è un conto di cassa/banca");
        return conto;
    }

    // ------------------------------------------------------------------ registrazioni

    @Transactional(readOnly = true)
    public List<RegistrazioneDto> registrazioni(LocalDate dal, LocalDate al, CausaleContabile causale) {
        Specification<Registrazione> spec = (root, query, cb) -> {
            List<Predicate> filtri = new ArrayList<>();
            if (dal != null) filtri.add(cb.greaterThanOrEqualTo(root.get("dataRegistrazione"), dal));
            if (al != null) filtri.add(cb.lessThanOrEqualTo(root.get("dataRegistrazione"), al));
            if (causale != null) filtri.add(cb.equal(root.get("causale"), causale));
            return cb.and(filtri.toArray(Predicate[]::new));
        };
        return registrazioneRepository.findAll(spec, Sort.by(Sort.Order.desc("dataRegistrazione"), Sort.Order.desc("numero")))
                .stream().map(ContabilitaService::toDto).toList();
    }

    @Transactional(readOnly = true)
    public RegistrazioneDto dettaglio(Long id) {
        return toDto(trovaRegistrazione(id));
    }

    public Registrazione trovaRegistrazione(Long id) {
        return Repositories.trova(registrazioneRepository, id, "Registrazione");
    }

    /** Registrazione libera in partita doppia inserita dall'utente. */
    public RegistrazioneDto registraLibera(NuovaRegistrazione req) {
        var causale = req.causale() == null ? CausaleContabile.GENERICA : req.causale();
        BusinessException.check(causale == CausaleContabile.GENERICA || causale == CausaleContabile.GIROCONTO,
                "Per fatture, incassi e pagamenti usare le funzioni dedicate");
        var r = new Registrazione();
        r.setDataRegistrazione(req.dataRegistrazione() == null ? LocalDate.now() : req.dataRegistrazione());
        r.setCausale(causale);
        r.setDescrizione(req.descrizione());
        r.setNumeroDocumento(req.numeroDocumento());
        r.setDataDocumento(req.dataDocumento());
        if (req.soggettoId() != null) {
            r.setSoggetto(soggettoService.trova(req.soggettoId()));
        }
        for (RigaDto riga : req.righe()) {
            var dare = riga.dare() == null ? BigDecimal.ZERO : riga.dare();
            var avere = riga.avere() == null ? BigDecimal.ZERO : riga.avere();
            BusinessException.check(dare.signum() == 0 || avere.signum() == 0,
                    "Ogni riga deve avere un importo solo in DARE oppure solo in AVERE");
            var conto = trovaConto(riga.contoId());
            if (dare.signum() > 0) r.dare(conto, dare, riga.descrizione());
            if (avere.signum() > 0) r.avere(conto, avere, riga.descrizione());
        }
        r.setTotaleDocumento(r.getTotaleDare());
        return toDto(registra(r));
    }

    /**
     * Punto unico di salvataggio: verifica la quadratura e assegna il protocollo.
     */
    public Registrazione registra(Registrazione r) {
        BusinessException.check(r.getRighe().size() >= 2, "Una registrazione deve avere almeno due righe");
        var dare = r.getTotaleDare().setScale(2, RoundingMode.HALF_UP);
        var avere = r.getTotaleAvere().setScale(2, RoundingMode.HALF_UP);
        BusinessException.check(dare.compareTo(avere) == 0,
                "Registrazione non quadrata: DARE " + dare + " ≠ AVERE " + avere);
        BusinessException.check(dare.signum() > 0, "La registrazione non può avere importo zero");
        for (var riga : r.getRighe()) {
            BusinessException.check(riga.getConto().isAttivo(), "Il conto " + riga.getConto().getCodice() + " è disattivato");
        }
        int anno = r.getDataRegistrazione().getYear();
        r.setAnno(anno);
        r.setNumero(numeratoreService.prossimo(NumeratoreService.PROTOCOLLO_CONTABILE, anno));
        return registrazioneRepository.saveAndFlush(r);
    }

    public void elimina(Long id) {
        var r = trovaRegistrazione(id);
        BusinessException.check(!r.getCausale().isDaFatturazione(),
                "La registrazione deriva da una fattura emessa: per annullarla riaprire la fattura");
        BusinessException.check(registrazioneRepository.findByRiferimentoRegistrazioneId(id).isEmpty(),
                "Alla registrazione sono collegati dei pagamenti: eliminarli prima");
        registrazioneRepository.delete(r);
    }

    /** Usato dalla fatturazione quando una fattura viene riaperta. */
    public void annullaRegistrazioniFattura(Long fatturaId) {
        var incassi = registrazioneRepository.findByFatturaIdAndCausaleIn(fatturaId, List.of(CausaleContabile.INCASSO));
        BusinessException.check(incassi.isEmpty(), "La fattura ha incassi registrati: eliminarli prima di riaprirla");
        registrazioneRepository.deleteAll(registrazioneRepository.findByFatturaIdAndCausaleIn(fatturaId,
                List.of(CausaleContabile.FATTURA_VENDITA, CausaleContabile.NOTA_CREDITO_VENDITA)));
        registrazioneRepository.flush();
    }

    // ------------------------------------------------------------------ bilancio di verifica

    @Transactional(readOnly = true)
    public BilancioVerifica bilancioVerifica(LocalDate dal, LocalDate al) {
        var fine = al == null ? LocalDate.now() : al;
        var inizio = dal == null ? fine.withDayOfYear(1) : dal;
        Map<Long, BigDecimal[]> movimenti = new HashMap<>();
        for (Object[] r : registrazioneRepository.movimentiConti(inizio, fine)) {
            movimenti.put((Long) r[0], new BigDecimal[]{(BigDecimal) r[1], (BigDecimal) r[2]});
        }
        List<SaldoConto> conti = new ArrayList<>();
        BigDecimal totDare = BigDecimal.ZERO, totAvere = BigDecimal.ZERO, costi = BigDecimal.ZERO, ricavi = BigDecimal.ZERO;
        for (var c : contoRepository.findAllByOrderByCodiceAsc()) {
            var m = movimenti.get(c.getId());
            if (m == null) {
                continue;
            }
            var saldo = m[0].subtract(m[1]);
            conti.add(new SaldoConto(c.getId(), c.getCodice(), c.getDescrizione(), c.getTipo(), m[0], m[1],
                    saldo.max(BigDecimal.ZERO), saldo.negate().max(BigDecimal.ZERO)));
            totDare = totDare.add(m[0]);
            totAvere = totAvere.add(m[1]);
            if (c.getTipo() == TipoConto.COSTO) costi = costi.add(saldo);
            if (c.getTipo() == TipoConto.RICAVO) ricavi = ricavi.add(saldo.negate());
        }
        return new BilancioVerifica(inizio, fine, conti, totDare, totAvere, costi, ricavi, ricavi.subtract(costi));
    }

    // ------------------------------------------------------------------ IVA

    @Transactional(readOnly = true)
    public RegistroIvaDto registroIva(RegistroIva registro, LocalDate dal, LocalDate al) {
        var fine = al == null ? LocalDate.now() : al;
        var inizio = dal == null ? fine.withDayOfMonth(1) : dal;
        var righe = registrazioneRepository.registroIva(registro, inizio, fine).stream()
                .map(ri -> {
                    var r = ri.getRegistrazione();
                    return new RigaRegistroIva(r.getId(), r.getNumero(), r.getDataRegistrazione(),
                            r.getNumeroDocumento(), r.getDataDocumento(),
                            r.getSoggetto() == null ? null : r.getSoggetto().getNomeVisualizzato(),
                            ri.getAliquota(), ri.getNatura(), ri.getImponibile(), ri.getImposta());
                })
                .toList();
        var imponibile = righe.stream().map(RigaRegistroIva::imponibile).reduce(BigDecimal.ZERO, BigDecimal::add);
        var imposta = righe.stream().map(RigaRegistroIva::imposta).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new RegistroIvaDto(registro, inizio, fine, righe, imponibile, imposta);
    }

    /**
     * Liquidazione IVA periodica (mensile o trimestrale) con riporto del credito
     * e del debito inferiore a 25,82 € e interessi dell'1% per i trimestrali.
     */
    @Transactional(readOnly = true)
    public LiquidazioneIva liquidazioneIva(int anno, Periodicita periodicita) {
        int periodi = periodicita == Periodicita.MENSILE ? 12 : 4;
        int mesiPerPeriodo = 12 / periodi;
        List<PeriodoIva> risultato = new ArrayList<>();
        BigDecimal riporto = BigDecimal.ZERO;
        BigDecimal totVendite = BigDecimal.ZERO, totAcquisti = BigDecimal.ZERO;
        for (int p = 1; p <= periodi; p++) {
            var dal = LocalDate.of(anno, (p - 1) * mesiPerPeriodo + 1, 1);
            var al = dal.plusMonths(mesiPerPeriodo).minusDays(1);
            var vendite = sommaImposta(RegistroIva.VENDITE, dal, al);
            var acquisti = sommaImposta(RegistroIva.ACQUISTI, dal, al);
            totVendite = totVendite.add(vendite);
            totAcquisti = totAcquisti.add(acquisti);
            var saldo = vendite.subtract(acquisti).subtract(riporto);
            BigDecimal interessi = BigDecimal.ZERO, daVersare = BigDecimal.ZERO;
            String esito;
            var riportoPeriodo = riporto;
            if (saldo.signum() == 0) {
                esito = "NESSUN VERSAMENTO";
                riporto = BigDecimal.ZERO;
            } else if (saldo.signum() < 0) {
                esito = "A CREDITO";
                riporto = saldo.negate();
            } else if (saldo.compareTo(SOGLIA_VERSAMENTO_IVA) < 0) {
                esito = "DEBITO SOTTO SOGLIA (riportato)";
                riporto = saldo.negate();
            } else {
                if (periodicita == Periodicita.TRIMESTRALE && p < 4) {
                    interessi = saldo.multiply(INTERESSI_TRIMESTRALI).setScale(2, RoundingMode.HALF_UP);
                }
                daVersare = saldo.add(interessi);
                esito = p == 4 && periodicita == Periodicita.TRIMESTRALE ? "A DEBITO (saldo annuale)" : "A DEBITO";
                riporto = BigDecimal.ZERO;
            }
            risultato.add(new PeriodoIva(p, descrizionePeriodo(periodicita, p, dal), dal, al, vendite, acquisti,
                    riportoPeriodo, saldo, interessi, daVersare, esito));
        }
        return new LiquidazioneIva(anno, periodicita, risultato, totVendite, totAcquisti);
    }

    private BigDecimal sommaImposta(RegistroIva registro, LocalDate dal, LocalDate al) {
        return registrazioneRepository.registroIva(registro, dal, al).stream()
                .map(RegistrazioneIva::getImposta)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String descrizionePeriodo(Periodicita periodicita, int p, LocalDate dal) {
        if (periodicita == Periodicita.TRIMESTRALE) {
            return p + "° trimestre";
        }
        String mese = Month.of(dal.getMonthValue()).getDisplayName(TextStyle.FULL, Locale.ITALIAN);
        return Character.toUpperCase(mese.charAt(0)) + mese.substring(1);
    }

    // ------------------------------------------------------------------ mapping

    static RegistrazioneDto toDto(Registrazione r) {
        var righe = r.getRighe().stream()
                .map(x -> new RigaDto(x.getId(), x.getConto().getId(), x.getConto().getCodice(),
                        x.getConto().getDescrizione(), x.getDare(), x.getAvere(), x.getDescrizione()))
                .toList();
        var iva = r.getRigheIva().stream()
                .map(x -> new IvaDto(x.getRegistro(), x.getAliquota(), x.getNatura(), x.getImponibile(), x.getImposta()))
                .toList();
        return new RegistrazioneDto(r.getId(), r.getAnno(), r.getNumero(), r.getDataRegistrazione(), r.getCausale(),
                r.getDescrizione(), r.getNumeroDocumento(), r.getDataDocumento(),
                r.getSoggetto() == null ? null : r.getSoggetto().getId(),
                r.getSoggetto() == null ? null : r.getSoggetto().getNomeVisualizzato(),
                r.getFatturaId(), r.getRiferimentoRegistrazioneId(), r.getTotaleDocumento(),
                r.getTotaleDare(), r.getTotaleAvere(), righe, iva);
    }
}
