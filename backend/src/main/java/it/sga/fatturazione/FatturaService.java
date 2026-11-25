package it.sga.fatturazione;

import it.sga.anagrafiche.ArticoloService;
import it.sga.anagrafiche.PartitaIva;
import it.sga.anagrafiche.Soggetto;
import it.sga.anagrafiche.SoggettoService;
import it.sga.common.BusinessException;
import it.sga.common.NumeratoreService;
import it.sga.common.Repositories;
import it.sga.config.SgaProperties;
import it.sga.contabilita.ContabilitaDto.Incasso;
import it.sga.contabilita.ContabilitaDto.IvaDto;
import it.sga.contabilita.ContabilitaDto.RegistrazioneDto;
import it.sga.contabilita.ContabilitaService;
import it.sga.contabilita.Enums.RegistroIva;
import it.sga.contabilita.PrimaNotaService;
import it.sga.contabilita.PrimaNotaService.DocumentoVendita;
import it.sga.fatturazione.FatturaDto.Dettaglio;
import it.sga.fatturazione.FatturaDto.EsitoSdi;
import it.sga.fatturazione.FatturaDto.Riepilogo;
import it.sga.fatturazione.FatturaDto.Riga;
import it.sga.fatturazione.FatturaDto.Sintesi;
import it.sga.fatturazione.sdi.SdiGateway;
import it.sga.fatturazione.xml.FatturaPaXmlBuilder;
import it.sga.magazzino.CausaleMovimento;
import it.sga.magazzino.MagazzinoService;
import it.sga.magazzino.TipoMovimento;
import it.sga.tenant.Tenant;
import it.sga.tenant.TenantService;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

/**
 * Fatturazione elettronica attiva: bozze, emissione (numerazione, XML FatturaPA,
 * scarico magazzino e contabilizzazione), invio allo SDI, esiti e incassi.
 */
@Slf4j
@Service
@Transactional
public class FatturaService {

    public record FileXml(String nome, String contenuto) {
    }

    private final FatturaRepository repository;
    private final SoggettoService soggettoService;
    private final ArticoloService articoloService;
    private final MagazzinoService magazzinoService;
    private final PrimaNotaService primaNotaService;
    private final ContabilitaService contabilitaService;
    private final TenantService tenantService;
    private final NumeratoreService numeratoreService;
    private final SdiGateway sdiGateway;
    private final SgaProperties properties;
    private final CollegamentiFattura collegamenti;

    public FatturaService(FatturaRepository repository, SoggettoService soggettoService,
                          ArticoloService articoloService, MagazzinoService magazzinoService,
                          PrimaNotaService primaNotaService, ContabilitaService contabilitaService,
                          TenantService tenantService, NumeratoreService numeratoreService,
                          SdiGateway sdiGateway, SgaProperties properties,
                          CollegamentiFattura collegamenti) {
        this.repository = repository;
        this.soggettoService = soggettoService;
        this.articoloService = articoloService;
        this.magazzinoService = magazzinoService;
        this.primaNotaService = primaNotaService;
        this.contabilitaService = contabilitaService;
        this.tenantService = tenantService;
        this.numeratoreService = numeratoreService;
        this.sdiGateway = sdiGateway;
        this.properties = properties;
        this.collegamenti = collegamenti;
    }

    // ------------------------------------------------------------------ consultazione

    @Transactional(readOnly = true)
    public List<Sintesi> elenco(Integer anno, StatoFattura stato, Long clienteId, String testo) {
        Specification<Fattura> spec = (root, query, cb) -> {
            List<Predicate> filtri = new ArrayList<>();
            if (anno != null) {
                filtri.add(cb.between(root.get("data"), LocalDate.of(anno, 1, 1), LocalDate.of(anno, 12, 31)));
            }
            if (stato != null) filtri.add(cb.equal(root.get("stato"), stato));
            if (clienteId != null) filtri.add(cb.equal(root.get("cliente").get("id"), clienteId));
            if (testo != null && !testo.isBlank()) {
                var cliente = root.join("cliente");
                String like = "%" + testo.trim().toLowerCase(Locale.ROOT) + "%";
                Expression<String> nome = cb.coalesce(cliente.get("nome"), "");
                Expression<String> cognome = cb.coalesce(cliente.get("cognome"), "");
                filtri.add(cb.or(
                        cb.like(cb.lower(cb.coalesce(cliente.get("denominazione"), "")), like),
                        // persone fisiche: "Mario Rossi" oppure "Rossi Mario"
                        cb.like(cb.lower(cb.concat(cb.concat(nome, " "), cognome)), like),
                        cb.like(cb.lower(cb.concat(cb.concat(cognome, " "), nome)), like),
                        cb.like(cb.lower(cb.coalesce(root.get("causale"), "")), like)));
            }
            return cb.and(filtri.toArray(Predicate[]::new));
        };
        var incassi = primaNotaService.incassatoPerFattura();
        return repository.findAll(spec, Sort.by(Sort.Order.desc("data"), Sort.Order.desc("id"))).stream()
                .map(f -> {
                    var incassato = incassi.getOrDefault(f.getId(), BigDecimal.ZERO);
                    var residuo = f.getStato() == StatoFattura.BOZZA ? BigDecimal.ZERO : f.getTotale().subtract(incassato);
                    return new Sintesi(f.getId(), f.getTipoDocumento(), f.getNumeroCompleto(), f.getData(),
                            f.getCliente().getId(), f.getCliente().getNomeVisualizzato(), f.getStato(),
                            f.getImponibileTotale(), f.getIvaTotale(), f.getTotale(), incassato, residuo,
                            f.getDataScadenza());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public Dettaglio dettaglio(Long id) {
        return toDettaglio(trova(id));
    }

    @Transactional(readOnly = true)
    public FileXml xml(Long id) {
        var f = trova(id);
        BusinessException.check(f.getXmlContent() != null, "L'XML è disponibile solo dopo l'emissione della fattura");
        return new FileXml(f.getNomeFileXml(), f.getXmlContent());
    }

    @Transactional(readOnly = true)
    public List<RegistrazioneDto> registrazioni(Long id) {
        trova(id);
        return primaNotaService.registrazioniFattura(id);
    }

    // ------------------------------------------------------------------ bozze

    public Dettaglio crea(Dettaglio dto) {
        var f = new Fattura();
        applica(f, dto);
        f = repository.saveAndFlush(f);
        collegamenti.dopoSalvataggio(f);
        return toDettaglio(f);
    }

    public Dettaglio aggiorna(Long id, Dettaglio dto) {
        var f = trova(id);
        BusinessException.check(f.getStato().isModificabile(), "Solo le fatture in bozza sono modificabili");
        BusinessException.check(f.getAnno() == null || dto.data().getYear() == f.getAnno(),
                "La fattura ha già il numero " + f.getNumeroCompleto() + ": la data deve restare nell'anno " + f.getAnno());
        var ddtPrima = righeDdt(f.getRighe().stream().map(FatturaRiga::getDdtRigaId).toList());
        var ddtDopo = righeDdt(dto.righe().stream().map(Riga::ddtRigaId).toList());
        BusinessException.check(ddtPrima.equals(ddtDopo),
                "Le righe che vengono dai DDT non si aggiungono né si tolgono: per cambiare i DDT inclusi "
                        + "elimina la bozza e generala di nuovo dai DDT");
        f.getRighe().clear();
        repository.flush();
        applica(f, dto);
        f = repository.saveAndFlush(f);
        collegamenti.dopoSalvataggio(f);
        return toDettaglio(f);
    }

    public void elimina(Long id) {
        var f = trova(id);
        BusinessException.check(f.getStato() == StatoFattura.BOZZA && f.getNumero() == null,
                "Si possono eliminare solo le bozze mai emesse (per non creare buchi nella numerazione)");
        collegamenti.primaDellEliminazione(f);
        repository.delete(f);
    }

    private void applica(Fattura f, Dettaglio dto) {
        var cliente = soggettoService.trova(dto.clienteId());
        BusinessException.check(cliente.getTipo().isCliente(), cliente.getNomeVisualizzato() + " non è un cliente");
        f.setTipoDocumento(dto.tipoDocumento() == null ? TipoDocumento.TD01 : dto.tipoDocumento());
        f.setData(dto.data());
        f.setCliente(cliente);
        f.setCausale(dto.causale());
        f.setCondizioniPagamento(dto.condizioniPagamento() == null ? "TP02" : dto.condizioniPagamento());
        f.setModalitaPagamento(dto.modalitaPagamento() == null ? "MP05" : dto.modalitaPagamento());
        f.setDataScadenza(dto.dataScadenza());
        f.setScaricaMagazzino(dto.scaricaMagazzino() == null || dto.scaricaMagazzino());
        f.setDeposito(dto.depositoId() == null ? null : magazzinoService.trovaDeposito(dto.depositoId()));
        f.setNote(dto.note());
        applicaFatturaCollegata(f, dto);
        for (Riga r : dto.righe()) {
            var riga = new FatturaRiga();
            if (r.articoloId() != null) {
                var articolo = articoloService.trova(r.articoloId());
                riga.setArticolo(articolo);
                riga.setCodiceArticolo(articolo.getCodice());
                riga.setUnitaMisura(blank(r.unitaMisura()) ? articolo.getUnitaMisura() : r.unitaMisura());
            } else {
                riga.setCodiceArticolo(blank(r.codiceArticolo()) ? null : r.codiceArticolo().trim());
                riga.setUnitaMisura(blank(r.unitaMisura()) ? null : r.unitaMisura().trim());
            }
            riga.setDescrizione(r.descrizione().trim());
            riga.setQuantita(r.quantita());
            riga.setPrezzoUnitario(r.prezzoUnitario());
            riga.setScontoPercentuale(r.scontoPercentuale() == null ? BigDecimal.ZERO : r.scontoPercentuale());
            riga.setAliquotaIva(r.aliquotaIva());
            riga.setOrdineRigaId(r.ordineRigaId());
            riga.setDdtRigaId(r.ddtRigaId());
            if (r.aliquotaIva().signum() > 0) {
                riga.setNatura(null);
            } else {
                BusinessException.check(NaturaIva.valida(r.natura()),
                        "Riga \"" + r.descrizione() + "\": con aliquota 0% indicare una natura IVA valida (es. N2.2, N3.1, N4)");
                riga.setNatura(r.natura());
            }
            f.aggiungiRiga(riga);
        }
        CalcoloFattura.ricalcola(f);
        collegamenti.completaRighe(f);
    }

    /**
     * Note di credito e di debito: fattura rettificata. Se è nel gestionale numero e data si prendono da lì,
     * altrimenti (fattura del gestionale precedente) si indicano a mano. Per gli altri tipi si azzera.
     */
    private void applicaFatturaCollegata(Fattura f, Dettaglio dto) {
        f.setFatturaCollegataId(null);
        f.setFatturaCollegataNumero(null);
        f.setFatturaCollegataData(null);
        if (!f.getTipoDocumento().isRettifica()) {
            return;
        }
        if (dto.fatturaCollegataId() != null) {
            var collegata = trova(dto.fatturaCollegataId());
            BusinessException.check(!collegata.getId().equals(f.getId()), "Una nota non può riferirsi a sé stessa");
            BusinessException.check(collegata.getNumero() != null && collegata.getStato() != StatoFattura.BOZZA,
                    "La fattura da rettificare deve essere emessa");
            BusinessException.check(!collegata.getTipoDocumento().isRettifica(),
                    "Una nota di credito o di debito si riferisce a una fattura, non a un'altra nota");
            BusinessException.check(collegata.getCliente().getId().equals(f.getCliente().getId()),
                    "La fattura " + collegata.getNumeroCompleto() + " è intestata a un altro cliente");
            BusinessException.check(!collegata.getData().isAfter(f.getData()),
                    "La fattura " + collegata.getNumeroCompleto() + " ha una data successiva a quella della nota");
            f.setFatturaCollegataId(collegata.getId());
            f.setFatturaCollegataNumero(collegata.getNumeroCompleto());
            f.setFatturaCollegataData(collegata.getData());
            return;
        }
        boolean numero = !blank(dto.fatturaCollegataNumero());
        boolean data = dto.fatturaCollegataData() != null;
        BusinessException.check(numero == data, "Della fattura da rettificare indica sia il numero sia la data");
        if (numero) {
            BusinessException.check(!dto.fatturaCollegataData().isAfter(f.getData()),
                    "La fattura da rettificare ha una data successiva a quella della nota");
            f.setFatturaCollegataNumero(dto.fatturaCollegataNumero().trim());
            f.setFatturaCollegataData(dto.fatturaCollegataData());
        }
    }

    // ------------------------------------------------------------------ emissione

    /**
     * Emette la fattura: assegna il numero, genera l'XML FatturaPA,
     * scarica il magazzino e registra la scrittura contabile. Tutto in un'unica transazione.
     */
    public Dettaglio emetti(Long id) {
        var f = trova(id);
        BusinessException.check(f.getStato() == StatoFattura.BOZZA, "La fattura è già stata emessa");
        var cedente = tenantService.corrente();
        validaCedente(cedente);
        validaCliente(f.getCliente());
        var totali = CalcoloFattura.ricalcola(f);
        BusinessException.check(!f.getRighe().isEmpty(), "La fattura non ha righe");
        BusinessException.check(totali.totale().signum() > 0, "Il totale della fattura deve essere maggiore di zero");
        BusinessException.check(!f.getTipoDocumento().isRettifica() || f.getFatturaCollegataNumero() != null,
                "Indica la fattura a cui si riferisce la " + f.getTipoDocumento().getDescrizione().toLowerCase()
                        + " (numero e data)");
        collegamenti.primaDellEmissione(f);

        int anno = f.getData().getYear();
        if (f.getNumero() == null || f.getAnno() != anno) {
            f.setAnno(anno);
            f.setNumero(numeratoreService.prossimo(NumeratoreService.FATTURA_VENDITA, anno));
        }
        BusinessException.check(!repository.existsByAnnoAndNumeroLessThanAndDataAfter(anno, f.getNumero(), f.getData()),
                "Esistono fatture con numero inferiore e data successiva al " + f.getData()
                        + ": la numerazione deve rispettare l'ordine cronologico");

        String progressivo = progressivoInvio(numeratoreService.prossimo(NumeratoreService.PROGRESSIVO_INVIO_SDI, 0));
        String idTrasmittente = blank(properties.sdi().idTrasmittente())
                ? cedente.getPartitaIva() : properties.sdi().idTrasmittente();
        f.setProgressivoInvio(progressivo);
        f.setNomeFileXml("IT" + cedente.getPartitaIva() + "_" + progressivo + ".xml");
        f.setXmlContent(new FatturaPaXmlBuilder().genera(f, cedente, progressivo, idTrasmittente));
        f.setStato(StatoFattura.EMESSA);
        f.setDataEmissione(Instant.now());
        f.setDataInvio(null);
        f.setIdentificativoSdi(null);

        movimentaMagazzino(f);
        primaNotaService.registraFatturaVendita(documento(f));
        log.info("Emessa fattura {} ({})", f.getNumeroCompleto(), f.getNomeFileXml());
        f = repository.saveAndFlush(f);
        collegamenti.dopoCambioStato(f);
        return toDettaglio(f);
    }

    private void movimentaMagazzino(Fattura f) {
        if (!f.isScaricaMagazzino() || f.getTipoDocumento() == TipoDocumento.TD05) {
            return;
        }
        var deposito = magazzinoService.depositoOPredefinito(f.getDeposito() == null ? null : f.getDeposito().getId());
        boolean reso = f.getTipoDocumento().isNotaCredito();
        String riferimento = f.getTipoDocumento().getDescrizione() + " " + f.getNumeroCompleto();
        magazzinoService.bloccaSaldi(deposito, f.getRighe().stream()
                .filter(r -> r.getDdtRigaId() == null).map(r -> r.getArticolo()).filter(java.util.Objects::nonNull).toList());
        for (var riga : f.getRighe()) {
            var articolo = riga.getArticolo();
            // Le righe che vengono da un DDT sono già state scaricate all'emissione del DDT
            if (articolo == null || !articolo.isGestitoAMagazzino() || riga.getDdtRigaId() != null) {
                continue;
            }
            magazzinoService.movimenta(MagazzinoService.Registrazione.di(articolo, deposito,
                            reso ? TipoMovimento.CARICO : TipoMovimento.SCARICO,
                            reso ? CausaleMovimento.RESO_CLIENTE : CausaleMovimento.VENDITA,
                            riga.getQuantita(), f.getData(), riferimento)
                    .fattura(f.getId()));
        }
    }

    /**
     * Riapre una fattura emessa ma non ancora accettata dallo SDI (o scartata):
     * storna i movimenti di magazzino, annulla la scrittura contabile, mantiene il numero.
     */
    public Dettaglio riapri(Long id) {
        var f = trova(id);
        BusinessException.check(f.getStato().isRiapribile(),
                "Si possono riaprire solo fatture emesse e non inviate, oppure scartate dallo SDI");
        contabilitaService.annullaRegistrazioniFattura(f.getId());
        magazzinoService.stornaMovimentiFattura(f.getId(), "Riapertura della fattura " + f.getNumeroCompleto());
        f.setStato(StatoFattura.BOZZA);
        f.setXmlContent(null);
        f.setNomeFileXml(null);
        f.setProgressivoInvio(null);
        f.setDataEmissione(null);
        f.setDataInvio(null);
        f = repository.saveAndFlush(f);
        collegamenti.dopoCambioStato(f);
        return toDettaglio(f);
    }

    // ------------------------------------------------------------------ SDI

    public Dettaglio invia(Long id) {
        var f = trova(id);
        BusinessException.check(f.getStato() == StatoFattura.EMESSA, "Si possono inviare solo fatture emesse e non ancora inviate");
        var esito = sdiGateway.invia(f.getNomeFileXml(), f.getXmlContent());
        f.setEsitoSdi(esito.messaggio());
        if (esito.accettato()) {
            f.setStato(StatoFattura.INVIATA);
            f.setDataInvio(Instant.now());
            f.setIdentificativoSdi(esito.identificativo());
        }
        return toDettaglio(f);
    }

    public Dettaglio registraEsito(Long id, EsitoSdi esito) {
        var f = trova(id);
        var ammessi = EnumSet.of(StatoFattura.CONSEGNATA, StatoFattura.NON_CONSEGNATA, StatoFattura.SCARTATA);
        BusinessException.check(ammessi.contains(esito.stato()), "Esito non valido: " + esito.stato());
        BusinessException.check(f.getStato() == StatoFattura.INVIATA || f.getStato() == StatoFattura.NON_CONSEGNATA,
                "L'esito si può registrare solo per fatture inviate");
        f.setStato(esito.stato());
        if (!blank(esito.identificativoSdi())) {
            f.setIdentificativoSdi(esito.identificativoSdi());
        }
        f.setEsitoSdi(esito.messaggio());
        return toDettaglio(f);
    }

    // ------------------------------------------------------------------ incassi

    public RegistrazioneDto registraIncasso(Long id, Incasso incasso) {
        var f = trova(id);
        BusinessException.check(f.getStato() != StatoFattura.BOZZA && f.getStato() != StatoFattura.SCARTATA,
                "Si possono incassare solo fatture emesse");
        return primaNotaService.registraIncassoFattura(documento(f), incasso);
    }

    // ------------------------------------------------------------------ validazioni

    private static void validaCedente(Tenant t) {
        List<String> mancanti = new ArrayList<>();
        if (!PartitaIva.valida(t.getPartitaIva())) mancanti.add("partita IVA valida");
        if (blank(t.getIndirizzo())) mancanti.add("indirizzo");
        if (blank(t.getCap())) mancanti.add("CAP");
        if (blank(t.getComune())) mancanti.add("comune");
        BusinessException.check(mancanti.isEmpty(),
                "Completa i dati dell'azienda (Sistema › Impostazioni azienda): " + String.join(", ", mancanti));
    }

    private static void validaCliente(Soggetto c) {
        List<String> mancanti = new ArrayList<>();
        if (blank(c.getPartitaIva()) && blank(c.getCodiceFiscale())) mancanti.add("partita IVA o codice fiscale");
        if (blank(c.getIndirizzo())) mancanti.add("indirizzo");
        if (blank(c.getComune())) mancanti.add("comune");
        if ("IT".equals(c.getNazione()) && (blank(c.getCap()) || !c.getCap().matches("\\d{5}"))) mancanti.add("CAP");
        BusinessException.check(mancanti.isEmpty(),
                "Dati del cliente incompleti per la fattura elettronica: " + String.join(", ", mancanti));
        BusinessException.check(c.getCodiceDestinatario().length() == 7,
                "Le fatture verso la Pubblica Amministrazione (formato FPA12, codice ufficio di 6 caratteri) non sono ancora supportate");
    }

    // ------------------------------------------------------------------ util

    /** Progressivo d'invio SDI: 5 caratteri alfanumerici (base 36). */
    static String progressivoInvio(int n) {
        String s = Integer.toString(n, 36).toUpperCase(Locale.ROOT);
        BusinessException.check(s.length() <= 5, "Progressivo d'invio SDI esaurito");
        return "0".repeat(5 - s.length()) + s;
    }

    private Fattura trova(Long id) {
        return Repositories.trova(repository, id, "Fattura");
    }

    private static DocumentoVendita documento(Fattura f) {
        var totali = CalcoloFattura.totali(f.getRighe());
        var castelletto = totali.riepiloghi().stream()
                .map(r -> new IvaDto(RegistroIva.VENDITE, r.aliquota(), r.natura(), r.imponibile(), r.imposta()))
                .toList();
        return new DocumentoVendita(f.getId(), f.getCliente().getId(), f.getNumeroCompleto(), f.getData(),
                f.getTipoDocumento().isNotaCredito(), totali.imponibile(), totali.imposta(), totali.totale(), castelletto);
    }

    private Dettaglio toDettaglio(Fattura f) {
        var righe = f.getRighe().stream()
                .map(r -> new Riga(r.getId(), r.getNumeroLinea(),
                        r.getArticolo() == null ? null : r.getArticolo().getId(), r.getCodiceArticolo(),
                        r.getDescrizione(), r.getQuantita(), r.getUnitaMisura(), r.getPrezzoUnitario(),
                        r.getScontoPercentuale(), r.getAliquotaIva(), r.getNatura(), r.getPrezzoTotale(),
                        r.getOrdineRigaId(), r.getDdtRigaId(), r.getRiferimentoDdt(), r.getDataDdt()))
                .toList();
        var riepilogo = CalcoloFattura.totali(f.getRighe()).riepiloghi().stream()
                .map(r -> new Riepilogo(r.aliquota(), r.natura(), r.imponibile(), r.imposta()))
                .toList();
        var incassato = f.getId() == null || f.getStato() == StatoFattura.BOZZA
                ? BigDecimal.ZERO : primaNotaService.incassato(f.getId());
        return new Dettaglio(f.getId(), f.getTipoDocumento(), f.getAnno(), f.getNumero(), f.getNumeroCompleto(),
                f.getData(), f.getCliente().getId(), f.getCliente().getNomeVisualizzato(), f.getStato(),
                f.getCausale(), f.getCondizioniPagamento(), f.getModalitaPagamento(), f.getDataScadenza(),
                f.isScaricaMagazzino(), f.getDeposito() == null ? null : f.getDeposito().getId(), f.getNote(),
                righe, riepilogo, f.getImponibileTotale(), f.getIvaTotale(), f.getTotale(), incassato,
                f.getProgressivoInvio(), f.getNomeFileXml(), f.getDataEmissione(), f.getDataInvio(),
                f.getIdentificativoSdi(), f.getEsitoSdi(), f.getFatturaCollegataId(), f.getFatturaCollegataNumero(),
                f.getFatturaCollegataData());
    }

    private static java.util.Set<Long> righeDdt(List<Long> ids) {
        var set = new java.util.HashSet<Long>();
        for (var id : ids) {
            if (id != null) set.add(id);
        }
        return set;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
