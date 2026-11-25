package it.sga.vendite;

import it.sga.anagrafiche.Soggetto;
import it.sga.anagrafiche.SoggettoService;
import it.sga.common.BusinessException;
import it.sga.common.NumeratoreService;
import it.sga.common.Repositories;
import it.sga.fatturazione.CalcoloFattura;
import it.sga.magazzino.MagazzinoService;
import it.sga.magazzino.TipoMovimento;
import it.sga.vendite.VenditeDto.Causale;
import it.sga.vendite.VenditeDto.DaOrdini;
import it.sga.vendite.VenditeDto.DdtSintesi;
import it.sga.vendite.VenditeDto.Riga;
import jakarta.persistence.criteria.Predicate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Documenti di trasporto: bozza (anche da ordini), emissione (numero, scarico magazzino,
 * evasione degli ordini) e riapertura. La fatturazione dei DDT è in {@link FatturazioneDocumentiService}.
 */
@Slf4j
@Service
@Transactional
public class DdtService {

    private final DdtRepository repository;
    private final OrdineClienteService ordineService;
    private final SoggettoService soggettoService;
    private final MagazzinoService magazzinoService;
    private final NumeratoreService numeratoreService;
    private final RigheVendita righeVendita;
    private final Clock clock;

    public DdtService(DdtRepository repository, OrdineClienteService ordineService, SoggettoService soggettoService,
                      MagazzinoService magazzinoService, NumeratoreService numeratoreService,
                      RigheVendita righeVendita, Clock clock) {
        this.repository = repository;
        this.ordineService = ordineService;
        this.soggettoService = soggettoService;
        this.magazzinoService = magazzinoService;
        this.numeratoreService = numeratoreService;
        this.righeVendita = righeVendita;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ consultazione

    /** Elenco; {@code daFatturare} = DDT di vendita emessi e non ancora in una fattura. */
    @Transactional(readOnly = true)
    public List<DdtSintesi> elenco(Integer anno, StatoDdt stato, Long destinatarioId, String testo, boolean daFatturare) {
        Specification<Ddt> spec = (root, query, cb) -> {
            List<Predicate> filtri = new ArrayList<>();
            if (anno != null) {
                filtri.add(cb.between(root.get("data"), LocalDate.of(anno, 1, 1), LocalDate.of(anno, 12, 31)));
            }
            if (stato != null) filtri.add(cb.equal(root.get("stato"), stato));
            if (daFatturare) {
                filtri.add(cb.equal(root.get("stato"), StatoDdt.EMESSO));
                filtri.add(cb.equal(root.get("causaleTrasporto"), CausaleTrasporto.VENDITA));
            }
            if (destinatarioId != null) filtri.add(cb.equal(root.get("destinatario").get("id"), destinatarioId));
            if (testo != null && !testo.isBlank()) {
                filtri.add(RigheVendita.oNumero(cb, root, testo, RigheVendita.testo(cb, root.join("destinatario"), testo,
                        List.of(root.get("vettore"), root.get("note")))));
            }
            return cb.and(filtri.toArray(Predicate[]::new));
        };
        return repository.findAll(spec, Sort.by(Sort.Order.desc("data"), Sort.Order.desc("id"))).stream()
                .map(d -> new DdtSintesi(d.getId(), d.getNumeroCompleto(), d.getData(), d.getDestinatario().getId(),
                        d.getDestinatario().getNomeVisualizzato(), d.getCausaleTrasporto(), d.getStato(),
                        d.getNumeroColli(), d.getImponibileTotale(), d.getFatturaId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public VenditeDto.Ddt dettaglio(Long id) {
        return toDto(trova(id));
    }

    public List<Causale> causali() {
        return Arrays.stream(CausaleTrasporto.values())
                .map(c -> new Causale(c, c.getDescrizione(), c.isFatturabile()))
                .toList();
    }

    // ------------------------------------------------------------------ bozze

    public VenditeDto.Ddt crea(VenditeDto.Ddt dto) {
        var d = new Ddt();
        applica(d, dto);
        return toDto(repository.saveAndFlush(d));
    }

    public VenditeDto.Ddt aggiorna(Long id, VenditeDto.Ddt dto) {
        var d = trova(id);
        BusinessException.check(d.getStato() == StatoDdt.BOZZA, "Solo i DDT in bozza sono modificabili");
        BusinessException.check(d.getAnno() == null || dto.data().getYear() == d.getAnno(),
                "Il DDT ha già il numero " + d.getNumeroCompleto() + ": la data deve restare nell'anno " + d.getAnno());
        d.getRighe().clear();
        repository.flush();
        applica(d, dto);
        return toDto(repository.saveAndFlush(d));
    }

    public void elimina(Long id) {
        var d = trova(id);
        BusinessException.check(d.getStato() == StatoDdt.BOZZA && d.getNumero() == null,
                "Si possono eliminare solo le bozze mai emesse (per non creare buchi nella numerazione)");
        repository.delete(d);
    }

    /** Bozza di DDT con tutto il residuo da consegnare degli ordini indicati (stesso cliente). */
    public VenditeDto.Ddt creaDaOrdini(DaOrdini req) {
        var ordini = req.ordineIds().stream().distinct().map(ordineService::trova).toList();
        var primo = ordini.getFirst();
        for (var o : ordini) {
            BusinessException.check(o.getCliente().getId().equals(primo.getCliente().getId()),
                    "Gli ordini devono essere dello stesso cliente");
            BusinessException.check(o.getStato().isEvadibile(), "L'ordine " + o.getNumeroCompleto() + " non è da evadere");
        }
        var d = new Ddt();
        d.setData(req.data() != null ? req.data() : LocalDate.now(clock));
        d.setDestinatario(primo.getCliente());
        d.setCausaleTrasporto(CausaleTrasporto.VENDITA);
        d.setCondizioniPagamento(primo.getCondizioniPagamento());
        d.setModalitaPagamento(primo.getModalitaPagamento());
        var deposito = req.depositoId() != null ? magazzinoService.trovaDeposito(req.depositoId()) : primo.getDeposito();
        d.setDeposito(deposito);
        for (var o : ordini) {
            for (var r : o.getRighe()) {
                if (r.getQuantitaResidua().signum() == 0) continue;
                var riga = new DdtRiga();
                riga.copiaDa(r);
                riga.setQuantita(r.getQuantitaResidua());
                riga.setOrdineRiga(r);
                d.aggiungiRiga(riga);
            }
        }
        BusinessException.check(!d.getRighe().isEmpty(), "Gli ordini indicati non hanno nulla da consegnare");
        d.applicaTotali(CalcoloFattura.ricalcolaRighe(d.getRighe()));
        return toDto(repository.saveAndFlush(d));
    }

    private void applica(Ddt d, VenditeDto.Ddt dto) {
        var destinatario = soggettoService.trova(dto.destinatarioId());
        var causale = dto.causaleTrasporto() == null ? CausaleTrasporto.VENDITA : dto.causaleTrasporto();
        d.setDestinatario(destinatario);
        d.setCausaleTrasporto(causale);
        d.setData(dto.data());
        d.setDestinazioneDenominazione(testo(dto.destinazioneDenominazione()));
        d.setDestinazioneIndirizzo(testo(dto.destinazioneIndirizzo()));
        d.setDestinazioneCap(testo(dto.destinazioneCap()));
        d.setDestinazioneComune(testo(dto.destinazioneComune()));
        d.setDestinazioneProvincia(dto.destinazioneProvincia() == null ? null : testo(dto.destinazioneProvincia().toUpperCase()));
        d.setDestinazioneNazione(dto.destinazioneNazione() == null ? null : testo(dto.destinazioneNazione().toUpperCase()));
        d.setTrasportoACura(dto.trasportoACura() == null ? TrasportoACura.MITTENTE : dto.trasportoACura());
        d.setVettore(testo(dto.vettore()));
        d.setPorto(dto.porto());
        d.setAspettoBeni(testo(dto.aspettoBeni()));
        d.setNumeroColli(dto.numeroColli());
        d.setPesoLordo(dto.pesoLordo());
        d.setPesoNetto(dto.pesoNetto());
        d.setDataOraTrasporto(dto.dataOraTrasporto());
        d.setDeposito(dto.depositoId() == null ? null : magazzinoService.trovaDeposito(dto.depositoId()));
        d.setCondizioniPagamento(dto.condizioniPagamento() == null ? "TP02" : dto.condizioniPagamento());
        d.setModalitaPagamento(dto.modalitaPagamento() == null ? "MP05" : dto.modalitaPagamento());
        d.setNote(dto.note());

        var idOrdine = dto.righe().stream().map(Riga::ordineRigaId).filter(Objects::nonNull).distinct().toList();
        Map<Long, OrdineClienteRiga> righeOrdine = ordineService.righe(idOrdine).stream()
                .collect(Collectors.toMap(OrdineClienteRiga::getId, Function.identity()));
        for (var r : dto.righe()) {
            var riga = new DdtRiga();
            if (r.ordineRigaId() != null) {
                var ro = righeOrdine.get(r.ordineRigaId());
                BusinessException.check(ro != null, "Riga d'ordine " + r.ordineRigaId() + " inesistente");
                BusinessException.check(causale == CausaleTrasporto.VENDITA,
                        "Solo i DDT di vendita possono evadere ordini clienti");
                BusinessException.check(ro.getOrdine().getCliente().getId().equals(destinatario.getId()),
                        "L'ordine " + ro.getOrdine().getNumeroCompleto() + " è di un altro cliente");
                // Righe da ordine: i dati non indicati arrivano dalla riga d'ordine
                righeVendita.compila(riga, completaDaOrdine(r, ro));
                BusinessException.check(RigheVendita.stessoArticolo(riga, ro),
                        "La riga \"" + riga.getDescrizione() + "\" deve avere lo stesso articolo della riga d'ordine");
                riga.setOrdineRiga(ro);
            } else {
                righeVendita.compila(riga, r);
            }
            d.aggiungiRiga(riga);
        }
        d.applicaTotali(CalcoloFattura.ricalcolaRighe(d.getRighe()));
    }

    private static Riga completaDaOrdine(Riga r, OrdineClienteRiga ro) {
        return new Riga(r.id(), r.numeroLinea(),
                r.articoloId() != null ? r.articoloId() : ro.getArticolo() == null ? null : ro.getArticolo().getId(),
                r.codiceArticolo() != null ? r.codiceArticolo() : ro.getCodiceArticolo(),
                !RigheVendita.blank(r.descrizione()) ? r.descrizione() : ro.getDescrizione(),
                r.quantita(),
                r.unitaMisura() != null ? r.unitaMisura() : ro.getUnitaMisura(),
                r.prezzoUnitario() != null ? r.prezzoUnitario() : ro.getPrezzoUnitario(),
                r.scontoPercentuale() != null ? r.scontoPercentuale() : ro.getScontoPercentuale(),
                r.aliquotaIva() != null ? r.aliquotaIva() : ro.getAliquotaIva(),
                r.aliquotaIva() != null ? r.natura() : ro.getNatura(),
                null, null, null, null, null, r.ordineRigaId(), null);
    }

    // ------------------------------------------------------------------ emissione

    /** Emette il DDT: numero, scarico di magazzino ed evasione degli ordini, in un'unica transazione. */
    public VenditeDto.Ddt emetti(Long id) {
        var d = trova(id);
        BusinessException.check(d.getStato() == StatoDdt.BOZZA, "Il DDT è già stato emesso");
        BusinessException.check(!d.getRighe().isEmpty(), "Il DDT non ha righe");
        validaDestinatario(d);

        Map<Long, BigDecimal> daEvadere = new LinkedHashMap<>();
        for (var r : d.getRighe()) {
            if (r.getOrdineRiga() != null) daEvadere.merge(r.getOrdineRiga().getId(), r.getQuantita(), BigDecimal::add);
        }
        ordineService.verificaResiduo(daEvadere, "DDT");

        int anno = d.getData().getYear();
        if (d.getNumero() == null || d.getAnno() != anno) {
            d.setAnno(anno);
            d.setNumero(numeratoreService.prossimo(NumeratoreService.DDT, anno));
        }
        BusinessException.check(!repository.existsByAnnoAndNumeroLessThanAndDataAfter(anno, d.getNumero(), d.getData()),
                "Esistono DDT con numero inferiore e data successiva al " + d.getData()
                        + ": la numerazione deve rispettare l'ordine cronologico");
        d.setStato(StatoDdt.EMESSO);
        d.setDataEmissione(clock.instant());
        d.applicaTotali(CalcoloFattura.ricalcolaRighe(d.getRighe()));

        var deposito = magazzinoService.depositoOPredefinito(d.getDeposito() == null ? null : d.getDeposito().getId());
        String riferimento = "DDT " + d.getNumeroCompleto();
        magazzinoService.bloccaSaldi(deposito, d.getRighe().stream().map(DdtRiga::getArticolo).filter(Objects::nonNull).toList());
        for (var r : d.getRighe()) {
            var articolo = r.getArticolo();
            if (articolo == null || !articolo.isGestitoAMagazzino()) continue;
            magazzinoService.movimenta(MagazzinoService.Registrazione.di(articolo, deposito, TipoMovimento.SCARICO,
                            d.getCausaleTrasporto().getCausaleMagazzino(), r.getQuantita(), d.getData(), riferimento)
                    .ddt(d.getId()));
        }
        d = repository.saveAndFlush(d);
        ordineService.ricalcolaEvasione(daEvadere.keySet());
        log.info("Emesso DDT {}", d.getNumeroCompleto());
        return toDto(d);
    }

    /** Riapre un DDT emesso e non fatturato: storna lo scarico, annulla l'evasione, mantiene il numero. */
    public VenditeDto.Ddt riapri(Long id) {
        var d = trova(id);
        BusinessException.check(d.getStato() == StatoDdt.EMESSO,
                d.getStato() == StatoDdt.FATTURATO
                        ? "Il DDT è in una fattura: si libera solo eliminando la fattura, se è una bozza mai emessa"
                        : "Il DDT non è emesso");
        magazzinoService.stornaMovimentiDdt(d.getId(), "Riapertura del DDT " + d.getNumeroCompleto());
        d.setStato(StatoDdt.BOZZA);
        d.setDataEmissione(null);
        d = repository.saveAndFlush(d);
        ordineService.ricalcolaEvasione(d.getRighe().stream()
                .map(DdtRiga::getOrdineRiga).filter(Objects::nonNull).map(OrdineClienteRiga::getId).toList());
        return toDto(d);
    }

    private static void validaDestinatario(Ddt d) {
        Soggetto s = d.getDestinatario();
        var causale = d.getCausaleTrasporto();
        if (causale == CausaleTrasporto.VENDITA) {
            BusinessException.check(s.getTipo().isCliente(), s.getNomeVisualizzato() + " non è un cliente");
        }
        if (causale == CausaleTrasporto.RESO_A_FORNITORE) {
            BusinessException.check(s.getTipo().isFornitore(), s.getNomeVisualizzato() + " non è un fornitore");
        }
        boolean sede = !RigheVendita.blank(s.getIndirizzo()) && !RigheVendita.blank(s.getComune());
        boolean destinazione = !RigheVendita.blank(d.getDestinazioneIndirizzo()) && !RigheVendita.blank(d.getDestinazioneComune());
        BusinessException.check(sede || destinazione,
                "Indicare l'indirizzo del destinatario (in anagrafica) o il luogo di destinazione");
    }

    // ------------------------------------------------------------------ util

    Ddt trova(Long id) {
        return Repositories.trova(repository, id, "DDT");
    }

    private static String testo(String s) {
        return RigheVendita.blank(s) ? null : s.trim();
    }

    private VenditeDto.Ddt toDto(Ddt d) {
        Map<Long, String> riferimenti = new HashMap<>();
        var righe = d.getRighe().stream()
                .map(r -> {
                    var ro = r.getOrdineRiga();
                    String rif = ro == null ? null
                            : riferimenti.computeIfAbsent(ro.getOrdine().getId(), k -> "Ordine " + ro.getOrdine().getNumeroCompleto());
                    return RigheVendita.dto(r, null, null, null, null, ro == null ? null : ro.getId(), rif);
                })
                .toList();
        return new VenditeDto.Ddt(d.getId(), d.getAnno(), d.getNumero(), d.getNumeroCompleto(), d.getData(),
                d.getDestinatario().getId(), d.getDestinatario().getNomeVisualizzato(), d.getCausaleTrasporto(),
                d.getStato(), d.getDestinazioneDenominazione(), d.getDestinazioneIndirizzo(), d.getDestinazioneCap(),
                d.getDestinazioneComune(), d.getDestinazioneProvincia(), d.getDestinazioneNazione(),
                d.getTrasportoACura(), d.getVettore(), d.getPorto(), d.getAspettoBeni(), d.getNumeroColli(),
                d.getPesoLordo(), d.getPesoNetto(), d.getDataOraTrasporto(),
                d.getDeposito() == null ? null : d.getDeposito().getId(), d.getCondizioniPagamento(),
                d.getModalitaPagamento(), d.getNote(), righe, RigheVendita.riepilogo(d.getRighe()),
                d.getImponibileTotale(), d.getIvaTotale(), d.getTotale(), d.getFatturaId(), d.getDataEmissione(),
                d.getCreatedAt(), d.getCreatedBy());
    }
}
