package it.sga.contabilita;

import it.sga.anagrafiche.SoggettoService;
import it.sga.common.BusinessException;
import it.sga.common.Importi;
import it.sga.contabilita.ContabilitaDto.CastellettoIva;
import it.sga.contabilita.ContabilitaDto.FatturaAcquisto;
import it.sga.contabilita.ContabilitaDto.Incasso;
import it.sga.contabilita.ContabilitaDto.IvaDto;
import it.sga.contabilita.ContabilitaDto.MovimentoPrimaNota;
import it.sga.contabilita.ContabilitaDto.NuovaFatturaAcquisto;
import it.sga.contabilita.ContabilitaDto.NuovoMovimentoPrimaNota;
import it.sga.contabilita.ContabilitaDto.Pagamento;
import it.sga.contabilita.ContabilitaDto.PrimaNota;
import it.sga.contabilita.ContabilitaDto.RegistrazioneDto;
import it.sga.contabilita.ContabilitaDto.SaldoLiquidita;
import it.sga.contabilita.ContabilitaDto.VersoPrimaNota;
import it.sga.contabilita.Enums.CausaleContabile;
import it.sga.contabilita.Enums.RegistroIva;
import it.sga.contabilita.Enums.RuoloConto;
import it.sga.contabilita.Enums.TipoConto;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Prima nota (movimenti di cassa e banca) e registrazioni automatiche:
 * fatture di vendita/acquisto, incassi e pagamenti.
 */
@Service
@Transactional
public class PrimaNotaService {

    /** Dati di una fattura di vendita da contabilizzare (disaccoppia contabilità e fatturazione). */
    public record DocumentoVendita(Long fatturaId, Long clienteId, String numero, LocalDate data,
                                   boolean notaCredito, BigDecimal imponibile, BigDecimal imposta,
                                   BigDecimal totale, List<IvaDto> castelletto) {
    }

    private final ContabilitaService contabilita;
    private final RegistrazioneRepository registrazioneRepository;
    private final ContoRepository contoRepository;
    private final SoggettoService soggettoService;

    public PrimaNotaService(ContabilitaService contabilita, RegistrazioneRepository registrazioneRepository,
                            ContoRepository contoRepository, SoggettoService soggettoService) {
        this.contabilita = contabilita;
        this.registrazioneRepository = registrazioneRepository;
        this.contoRepository = contoRepository;
        this.soggettoService = soggettoService;
    }

    // ------------------------------------------------------------------ prima nota

    @Transactional(readOnly = true)
    public PrimaNota primaNota(LocalDate dal, LocalDate al, Long contoId) {
        var fine = al == null ? LocalDate.now() : al;
        var inizio = dal == null ? fine.withDayOfMonth(1) : dal;
        if (contoId != null) {
            contabilita.contoLiquidita(contoId);
        }
        BigDecimal saldoIniziale = BigDecimal.ZERO;
        for (var c : contoRepository.findByLiquiditaTrueAndAttivoTrueOrderByCodiceAsc()) {
            if (contoId == null || c.getId().equals(contoId)) {
                saldoIniziale = saldoIniziale.add(registrazioneRepository.saldoContoPrimaDi(c.getId(), inizio));
            }
        }
        List<MovimentoPrimaNota> movimenti = new ArrayList<>();
        BigDecimal saldo = saldoIniziale, entrate = BigDecimal.ZERO, uscite = BigDecimal.ZERO;
        for (var riga : registrazioneRepository.movimentiLiquidita(inizio, fine)) {
            if (contoId != null && !riga.getConto().getId().equals(contoId)) {
                continue;
            }
            var r = riga.getRegistrazione();
            String contropartita = r.getRighe().stream()
                    .filter(x -> !x.getId().equals(riga.getId()))
                    .map(x -> x.getConto().getDescrizione())
                    .distinct()
                    .collect(Collectors.joining(", "));
            saldo = saldo.add(riga.getDare()).subtract(riga.getAvere());
            entrate = entrate.add(riga.getDare());
            uscite = uscite.add(riga.getAvere());
            movimenti.add(new MovimentoPrimaNota(r.getId(), r.getNumero(), r.getDataRegistrazione(), r.getCausale(),
                    r.getDescrizione(), riga.getConto().getId(), riga.getConto().getDescrizione(), contropartita,
                    r.getSoggetto() == null ? null : r.getSoggetto().getNomeVisualizzato(),
                    riga.getDare(), riga.getAvere(), saldo));
        }
        return new PrimaNota(inizio, fine, contoId, saldoIniziale, entrate, uscite, saldo, movimenti);
    }

    /** Movimento di cassa/banca (spese, versamenti, prelievi, giroconti...). */
    public RegistrazioneDto registraMovimento(NuovoMovimentoPrimaNota req) {
        var liquidita = contabilita.contoLiquidita(req.contoLiquiditaId());
        var contropartita = contabilita.trovaConto(req.contropartitaId());
        BusinessException.check(!liquidita.getId().equals(contropartita.getId()),
                "Il conto di contropartita deve essere diverso dal conto di cassa/banca");
        var r = new Registrazione();
        r.setDataRegistrazione(req.data() == null ? LocalDate.now() : req.data());
        r.setCausale(contropartita.isLiquidita() ? CausaleContabile.GIROCONTO : CausaleContabile.GENERICA);
        r.setDescrizione(req.descrizione());
        r.setNumeroDocumento(req.numeroDocumento());
        r.setTotaleDocumento(req.importo());
        if (req.soggettoId() != null) {
            r.setSoggetto(soggettoService.trova(req.soggettoId()));
        }
        if (req.verso() == VersoPrimaNota.ENTRATA) {
            r.dare(liquidita, req.importo(), null);
            r.avere(contropartita, req.importo(), null);
        } else {
            r.dare(contropartita, req.importo(), null);
            r.avere(liquidita, req.importo(), null);
        }
        return ContabilitaService.toDto(contabilita.registra(r));
    }

    @Transactional(readOnly = true)
    public List<SaldoLiquidita> saldiLiquidita() {
        var domani = LocalDate.now().plusDays(1);
        return contoRepository.findByLiquiditaTrueAndAttivoTrueOrderByCodiceAsc().stream()
                .map(c -> new SaldoLiquidita(c.getId(), c.getCodice(), c.getDescrizione(),
                        registrazioneRepository.saldoContoPrimaDi(c.getId(), domani)))
                .toList();
    }

    // ------------------------------------------------------------------ fatture di vendita

    /**
     * Fattura: DARE Crediti v/clienti (totale) / AVERE Ricavi (imponibile) + IVA a debito (imposta).
     * Nota di credito: scritture invertite e importi negativi nel registro IVA vendite.
     */
    public Long registraFatturaVendita(DocumentoVendita doc) {
        var crediti = contabilita.contoDiSistema(RuoloConto.CREDITI_CLIENTI);
        var ricavi = contabilita.contoDiSistema(RuoloConto.RICAVI_VENDITE);
        var ivaDebito = contabilita.contoDiSistema(RuoloConto.IVA_DEBITO);
        var cliente = soggettoService.trova(doc.clienteId());

        var r = new Registrazione();
        r.setDataRegistrazione(doc.data());
        r.setCausale(doc.notaCredito() ? CausaleContabile.NOTA_CREDITO_VENDITA : CausaleContabile.FATTURA_VENDITA);
        r.setDescrizione((doc.notaCredito() ? "Nota di credito " : "Fattura ") + doc.numero() + " - " + cliente.getNomeVisualizzato());
        r.setNumeroDocumento(doc.numero());
        r.setDataDocumento(doc.data());
        r.setSoggetto(cliente);
        r.setFatturaId(doc.fatturaId());
        r.setTotaleDocumento(doc.totale());
        if (doc.notaCredito()) {
            r.dare(ricavi, doc.imponibile(), null);
            r.dare(ivaDebito, doc.imposta(), null);
            r.avere(crediti, doc.totale(), null);
        } else {
            r.dare(crediti, doc.totale(), null);
            r.avere(ricavi, doc.imponibile(), null);
            r.avere(ivaDebito, doc.imposta(), null);
        }
        int segno = doc.notaCredito() ? -1 : 1;
        for (var c : doc.castelletto()) {
            aggiungiIva(r, RegistroIva.VENDITE, c.aliquota(), c.natura(),
                    c.imponibile().multiply(BigDecimal.valueOf(segno)), c.imposta().multiply(BigDecimal.valueOf(segno)));
        }
        return contabilita.registra(r).getId();
    }

    /** Incasso (o rimborso, per le note di credito) di una fattura di vendita. */
    public RegistrazioneDto registraIncassoFattura(DocumentoVendita doc, Incasso req) {
        var residuo = doc.totale().subtract(registrazioneRepository.incassatoFattura(doc.fatturaId()));
        BusinessException.check(req.importo().compareTo(residuo) <= 0,
                "Importo superiore al residuo da incassare (" + residuo + " €)");
        var liquidita = contabilita.contoLiquidita(req.contoLiquiditaId());
        var crediti = contabilita.contoDiSistema(RuoloConto.CREDITI_CLIENTI);
        var cliente = soggettoService.trova(doc.clienteId());

        var r = new Registrazione();
        r.setDataRegistrazione(req.data() == null ? LocalDate.now() : req.data());
        r.setCausale(CausaleContabile.INCASSO);
        r.setDescrizione(req.descrizione() != null && !req.descrizione().isBlank() ? req.descrizione()
                : (doc.notaCredito() ? "Rimborso nota di credito " : "Incasso fattura ") + doc.numero()
                  + " - " + cliente.getNomeVisualizzato());
        r.setNumeroDocumento(doc.numero());
        r.setDataDocumento(doc.data());
        r.setSoggetto(cliente);
        r.setFatturaId(doc.fatturaId());
        r.setTotaleDocumento(req.importo());
        if (doc.notaCredito()) {
            r.dare(crediti, req.importo(), null);
            r.avere(liquidita, req.importo(), null);
        } else {
            r.dare(liquidita, req.importo(), null);
            r.avere(crediti, req.importo(), null);
        }
        return ContabilitaService.toDto(contabilita.registra(r));
    }

    @Transactional(readOnly = true)
    public BigDecimal incassato(Long fatturaId) {
        return registrazioneRepository.incassatoFattura(fatturaId);
    }

    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> incassatoPerFattura() {
        Map<Long, BigDecimal> mappa = new HashMap<>();
        for (Object[] r : registrazioneRepository.incassatoPerFattura()) {
            mappa.put((Long) r[0], (BigDecimal) r[1]);
        }
        return mappa;
    }

    @Transactional(readOnly = true)
    public List<RegistrazioneDto> registrazioniFattura(Long fatturaId) {
        return registrazioneRepository.findByFatturaIdAndCausaleIn(fatturaId, List.of(CausaleContabile.values()))
                .stream().map(ContabilitaService::toDto).toList();
    }

    // ------------------------------------------------------------------ fatture d'acquisto

    /**
     * Fattura d'acquisto: DARE Costo (imponibile) + IVA a credito (imposta) / AVERE Debiti v/fornitori (totale).
     */
    public RegistrazioneDto registraFatturaAcquisto(NuovaFatturaAcquisto req) {
        var fornitore = soggettoService.trova(req.fornitoreId());
        BusinessException.check(fornitore.getTipo().isFornitore(), fornitore.getNomeVisualizzato() + " non è un fornitore");
        var costo = req.contoCostoId() == null
                ? contabilita.contoDiSistema(RuoloConto.COSTI_ACQUISTI)
                : contabilita.trovaConto(req.contoCostoId());
        BusinessException.check(costo.getTipo() == TipoConto.COSTO || costo.getTipo() == TipoConto.ATTIVITA,
                "Il conto di imputazione deve essere un conto di costo (o di attività per i beni strumentali)");
        var ivaCredito = contabilita.contoDiSistema(RuoloConto.IVA_CREDITO);
        var debiti = contabilita.contoDiSistema(RuoloConto.DEBITI_FORNITORI);

        var r = new Registrazione();
        r.setDataRegistrazione(req.dataRegistrazione() == null ? LocalDate.now() : req.dataRegistrazione());
        BusinessException.check(!r.getDataRegistrazione().isBefore(req.dataDocumento()),
                "La data di registrazione non può precedere la data del documento");
        r.setCausale(CausaleContabile.FATTURA_ACQUISTO);
        r.setDescrizione(req.descrizione() != null && !req.descrizione().isBlank() ? req.descrizione()
                : "Fattura acquisto " + req.numeroDocumento() + " - " + fornitore.getNomeVisualizzato());
        r.setNumeroDocumento(req.numeroDocumento());
        r.setDataDocumento(req.dataDocumento());
        r.setSoggetto(fornitore);

        BigDecimal imponibile = BigDecimal.ZERO, imposta = BigDecimal.ZERO;
        for (CastellettoIva c : req.castelletto()) {
            BusinessException.check(c.aliquota().signum() > 0 || (c.natura() != null && !c.natura().isBlank()),
                    "Per le righe con aliquota 0% indicare la natura IVA");
            var imp = Importi.euro(c.imponibile());
            var iva = c.imposta() != null ? Importi.euro(c.imposta()) : Importi.percentuale(imp, c.aliquota());
            aggiungiIva(r, RegistroIva.ACQUISTI, c.aliquota(), c.natura(), imp, iva);
            imponibile = imponibile.add(imp);
            imposta = imposta.add(iva);
        }
        var totale = imponibile.add(imposta);
        BusinessException.check(totale.signum() > 0, "Il totale della fattura deve essere positivo");
        r.setTotaleDocumento(totale);
        r.dare(costo, imponibile, null);
        r.dare(ivaCredito, imposta, null);
        r.avere(debiti, totale, null);
        return ContabilitaService.toDto(contabilita.registra(r));
    }

    @Transactional(readOnly = true)
    public List<FatturaAcquisto> fattureAcquisto(boolean soloDaPagare) {
        Map<Long, BigDecimal> pagato = new HashMap<>();
        for (Object[] r : registrazioneRepository.pagatoPerFatturaAcquisto()) {
            pagato.put((Long) r[0], (BigDecimal) r[1]);
        }
        return registrazioneRepository.findAll(
                        (root, query, cb) -> cb.equal(root.get("causale"), CausaleContabile.FATTURA_ACQUISTO),
                        Sort.by(Sort.Order.desc("dataRegistrazione"), Sort.Order.desc("numero")))
                .stream()
                .map(r -> toFatturaAcquisto(r, pagato.getOrDefault(r.getId(), BigDecimal.ZERO)))
                .filter(f -> !soloDaPagare || f.residuo().signum() > 0)
                .toList();
    }

    public RegistrazioneDto registraPagamento(Long registrazioneAcquistoId, Pagamento req) {
        var fattura = contabilita.trovaRegistrazione(registrazioneAcquistoId);
        BusinessException.check(fattura.getCausale() == CausaleContabile.FATTURA_ACQUISTO,
                "La registrazione indicata non è una fattura d'acquisto");
        var giaPagato = registrazioneRepository.findByRiferimentoRegistrazioneId(fattura.getId()).stream()
                .map(Registrazione::getTotaleDocumento).reduce(BigDecimal.ZERO, BigDecimal::add);
        var residuo = fattura.getTotaleDocumento().subtract(giaPagato);
        BusinessException.check(req.importo().compareTo(residuo) <= 0,
                "Importo superiore al residuo da pagare (" + residuo + " €)");
        var liquidita = contabilita.contoLiquidita(req.contoLiquiditaId());
        var debiti = contabilita.contoDiSistema(RuoloConto.DEBITI_FORNITORI);

        var r = new Registrazione();
        r.setDataRegistrazione(req.data() == null ? LocalDate.now() : req.data());
        r.setCausale(CausaleContabile.PAGAMENTO);
        r.setDescrizione(req.descrizione() != null && !req.descrizione().isBlank() ? req.descrizione()
                : "Pagamento fattura " + fattura.getNumeroDocumento() + " - " + fattura.getSoggetto().getNomeVisualizzato());
        r.setNumeroDocumento(fattura.getNumeroDocumento());
        r.setDataDocumento(fattura.getDataDocumento());
        r.setSoggetto(fattura.getSoggetto());
        r.setRiferimentoRegistrazioneId(fattura.getId());
        r.setTotaleDocumento(req.importo());
        r.dare(debiti, req.importo(), null);
        r.avere(liquidita, req.importo(), null);
        return ContabilitaService.toDto(contabilita.registra(r));
    }

    // ------------------------------------------------------------------ util

    private static void aggiungiIva(Registrazione r, RegistroIva registro, BigDecimal aliquota, String natura,
                                    BigDecimal imponibile, BigDecimal imposta) {
        var iva = new RegistrazioneIva();
        iva.setRegistrazione(r);
        iva.setRegistro(registro);
        iva.setAliquota(aliquota);
        iva.setNatura(natura == null || natura.isBlank() ? null : natura);
        iva.setImponibile(imponibile);
        iva.setImposta(imposta);
        r.getRigheIva().add(iva);
    }

    private static FatturaAcquisto toFatturaAcquisto(Registrazione r, BigDecimal pagato) {
        var imponibile = r.getRigheIva().stream().map(RegistrazioneIva::getImponibile).reduce(BigDecimal.ZERO, BigDecimal::add);
        var imposta = r.getRigheIva().stream().map(RegistrazioneIva::getImposta).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new FatturaAcquisto(r.getId(), r.getNumero(), r.getDataRegistrazione(), r.getNumeroDocumento(),
                r.getDataDocumento(), r.getSoggetto().getId(), r.getSoggetto().getNomeVisualizzato(), r.getDescrizione(),
                imponibile, imposta, r.getTotaleDocumento(), pagato, r.getTotaleDocumento().subtract(pagato));
    }
}
