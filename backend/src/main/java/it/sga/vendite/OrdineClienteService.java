package it.sga.vendite;

import it.sga.anagrafiche.SoggettoService;
import it.sga.common.BusinessException;
import it.sga.common.NumeratoreService;
import it.sga.common.Repositories;
import it.sga.fatturazione.CalcoloFattura;
import it.sga.magazzino.FonteImpegno;
import it.sga.magazzino.MagazzinoService;
import it.sga.magazzino.MagazzinoService.RichiestaImpegno;
import it.sga.vendite.VenditeDto.DaOfferta;
import it.sga.vendite.VenditeDto.Ordine;
import it.sga.vendite.VenditeDto.OrdineSintesi;
import it.sga.vendite.VenditeDto.Riga;
import it.sga.vendite.VenditeDto.RigaDaEvadere;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Ordini clienti: inserimento, modifica, evasione (da DDT e fatture), chiusura a saldo e annullamento.
 * <p>
 * La quantità evasa di ogni riga non si scrive a mano: si ricalcola dai DDT emessi e dalle
 * fatture emesse che citano la riga ({@link #ricalcolaEvasione}).
 */
@Service
@Transactional
public class OrdineClienteService {

    private final OrdineClienteRepository repository;
    private final OrdineClienteRigaRepository righeRepository;
    private final SoggettoService soggettoService;
    private final MagazzinoService magazzinoService;
    private final NumeratoreService numeratoreService;
    private final RigheVendita righeVendita;

    public OrdineClienteService(OrdineClienteRepository repository, OrdineClienteRigaRepository righeRepository,
                                SoggettoService soggettoService, MagazzinoService magazzinoService,
                                NumeratoreService numeratoreService, RigheVendita righeVendita) {
        this.repository = repository;
        this.righeRepository = righeRepository;
        this.soggettoService = soggettoService;
        this.magazzinoService = magazzinoService;
        this.numeratoreService = numeratoreService;
        this.righeVendita = righeVendita;
    }

    // ------------------------------------------------------------------ consultazione

    @Transactional(readOnly = true)
    public List<OrdineSintesi> elenco(Integer anno, StatoOrdine stato, Long clienteId, String testo, boolean daEvadere) {
        Specification<OrdineCliente> spec = (root, query, cb) -> {
            List<Predicate> filtri = new ArrayList<>();
            if (anno != null) filtri.add(cb.equal(root.get("anno"), anno));
            if (stato != null) filtri.add(cb.equal(root.get("stato"), stato));
            if (daEvadere) filtri.add(root.get("stato").in(StatoOrdine.APERTO, StatoOrdine.PARZIALE));
            if (clienteId != null) filtri.add(cb.equal(root.get("cliente").get("id"), clienteId));
            if (testo != null && !testo.isBlank()) {
                filtri.add(RigheVendita.oNumero(cb, root, testo, RigheVendita.testo(cb, root.join("cliente"), testo,
                        List.of(root.get("riferimentoCliente"), root.get("note")))));
            }
            return cb.and(filtri.toArray(Predicate[]::new));
        };
        var ordinamento = Sort.by(Sort.Order.desc("anno"), Sort.Order.desc("numero"));
        return repository.findAll(spec, ordinamento).stream()
                .map(o -> new OrdineSintesi(o.getId(), o.getNumeroCompleto(), o.getData(), o.getCliente().getId(),
                        o.getCliente().getNomeVisualizzato(), o.getStato(), o.getRiferimentoCliente(),
                        o.getDataConsegna(), o.getImponibileTotale(), o.getTotale(), o.getImponibileResiduo()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Ordine dettaglio(Long id) {
        return toDto(trova(id));
    }

    /** Righe con residuo da consegnare, eventualmente di un solo cliente, con la giacenza attuale. */
    @Transactional(readOnly = true)
    public List<RigaDaEvadere> righeDaEvadere(Long clienteId) {
        var giacenze = magazzinoService.mappaGiacenze(null);
        return righeRepository.daEvadere().stream()
                .filter(r -> clienteId == null || r.getOrdine().getCliente().getId().equals(clienteId))
                .map(r -> {
                    var o = r.getOrdine();
                    var articoloId = r.getArticolo() == null ? null : r.getArticolo().getId();
                    return new RigaDaEvadere(r.getId(), o.getId(), o.getNumeroCompleto(), o.getData(),
                            o.getCliente().getId(), o.getCliente().getNomeVisualizzato(), o.getRiferimentoCliente(),
                            articoloId, r.getCodiceArticolo(), r.getDescrizione(), r.getUnitaMisura(),
                            r.getQuantita(), r.getQuantitaEvasa(), r.getQuantitaResidua(),
                            r.getDataConsegna() != null ? r.getDataConsegna() : o.getDataConsegna(),
                            r.getPrezzoUnitario(), r.getScontoPercentuale(),
                            articoloId == null ? null : giacenze.getOrDefault(articoloId, BigDecimal.ZERO));
                })
                .toList();
    }

    // ------------------------------------------------------------------ inserimento e modifica

    public Ordine crea(Ordine dto) {
        var o = new OrdineCliente();
        numera(o, dto.data());
        applicaTestata(o, dto);
        for (var r : dto.righe()) {
            o.aggiungiRiga(nuovaRiga(r));
        }
        ricalcola(o);
        o = repository.saveAndFlush(o);
        allineaImpegni(o);
        return toDto(o);
    }

    /** Ordine generato da un'offerta accettata: stesse righe, stessi prezzi. */
    OrdineCliente creaDaOfferta(Offerta offerta, DaOfferta req) {
        var o = new OrdineCliente();
        var data = req != null && req.data() != null ? req.data() : LocalDate.now();
        numera(o, data);
        o.setData(data);
        o.setCliente(offerta.getCliente());
        o.setOfferta(offerta);
        o.setCondizioniPagamento(offerta.getCondizioniPagamento());
        o.setModalitaPagamento(offerta.getModalitaPagamento());
        o.setNote(offerta.getNote());
        if (req != null) {
            o.setRiferimentoCliente(RigheVendita.blank(req.riferimentoCliente()) ? null : req.riferimentoCliente().trim());
            o.setDataRiferimentoCliente(req.dataRiferimentoCliente());
            o.setDataConsegna(req.dataConsegna());
            o.setDeposito(req.depositoId() == null ? null : magazzinoService.trovaDeposito(req.depositoId()));
        }
        if (o.getRiferimentoCliente() == null) {
            o.setRiferimentoCliente(offerta.getRiferimentoCliente());
        }
        for (var r : offerta.getRighe()) {
            var riga = new OrdineClienteRiga();
            riga.copiaDa(r);
            o.aggiungiRiga(riga);
        }
        ricalcola(o);
        o = repository.saveAndFlush(o);
        allineaImpegni(o);
        return o;
    }

    /**
     * Modifica l'ordine. Le righe si riconoscono dall'id: quelle senza id sono nuove, quelle non
     * rimandate si tolgono. Una riga già consegnata o fatturata non si toglie (si chiude a saldo),
     * non cambia articolo e non scende sotto la quantità evasa.
     */
    public Ordine aggiorna(Long id, Ordine dto) {
        var o = trova(id);
        BusinessException.check(o.getStato() != StatoOrdine.ANNULLATO, "L'ordine è annullato: riattivalo per modificarlo");
        BusinessException.check(dto.data().getYear() == o.getAnno(),
                "La data deve restare nell'anno " + o.getAnno() + " (anno di numerazione dell'ordine)");
        applicaTestata(o, dto);

        Map<Long, OrdineClienteRiga> esistenti = o.getRighe().stream()
                .collect(Collectors.toMap(OrdineClienteRiga::getId, Function.identity()));
        List<OrdineClienteRiga> nuove = new ArrayList<>();
        var trattate = new HashSet<Long>();
        for (var r : dto.righe()) {
            if (r.id() == null) {
                nuove.add(nuovaRiga(r));
                continue;
            }
            var riga = esistenti.get(r.id());
            BusinessException.check(riga != null, "La riga " + r.id() + " non appartiene all'ordine");
            BusinessException.check(trattate.add(r.id()), "La riga " + r.id() + " compare due volte");
            var articoloPrima = riga.getArticolo();
            var evasa = riga.getQuantitaEvasa();
            righeVendita.compila(riga, r);
            if (evasa.signum() > 0) {
                BusinessException.check(Objects.equals(id(articoloPrima), id(riga.getArticolo())),
                        "Riga " + riga.getNumeroLinea() + ": l'articolo non si cambia dopo una consegna");
                BusinessException.check(riga.getQuantita().compareTo(evasa) >= 0,
                        "Riga " + riga.getNumeroLinea() + ": la quantità non può scendere sotto quella già evasa ("
                                + evasa.stripTrailingZeros().toPlainString() + ")");
            }
            riga.setDataConsegna(r.dataConsegna());
            riga.setChiusa(Boolean.TRUE.equals(r.chiusa()));
            nuove.add(riga);
        }
        var tolte = esistenti.keySet().stream().filter(k -> !trattate.contains(k)).toList();
        BusinessException.check(!righeRepository.usate(tolte),
                "Una riga tolta è già in un DDT o in una fattura: non si può eliminare, chiudila a saldo");
        o.getRighe().clear();
        nuove.forEach(o::aggiungiRiga);
        ricalcola(o);
        o.aggiornaStato();
        o = repository.saveAndFlush(o);
        allineaImpegni(o);
        return toDto(o);
    }

    /** Elimina un ordine mai consegnato né fatturato; l'offerta d'origine torna "inviata". */
    public void elimina(Long id) {
        var o = trova(id);
        BusinessException.check(!righeRepository.usate(idRighe(o)),
                "L'ordine è già in un DDT o in una fattura: non si può eliminare (si può chiudere a saldo)");
        if (o.getOfferta() != null) {
            o.getOfferta().setStato(StatoOfferta.INVIATA);
        }
        magazzinoService.impegna(FonteImpegno.ORDINE_CLIENTE, o.getId(), null, List.of());
        repository.delete(o);
    }

    public Ordine annulla(Long id) {
        var o = trova(id);
        BusinessException.check(o.getStato().isEvadibile(), "Si possono annullare solo ordini aperti");
        BusinessException.check(!righeRepository.usate(idRighe(o)),
                "L'ordine è già in un DDT o in una fattura: chiudilo a saldo invece di annullarlo");
        o.setStato(StatoOrdine.ANNULLATO);
        allineaImpegni(o);
        return toDto(o);
    }

    /** Chiude a saldo tutte le righe con residuo: l'ordine risulta evaso. */
    public Ordine chiudi(Long id) {
        var o = trova(id);
        BusinessException.check(o.getStato().isEvadibile(), "L'ordine non ha residui da chiudere");
        o.getRighe().forEach(r -> r.setChiusa(true));
        o.aggiornaStato();
        allineaImpegni(o);
        return toDto(o);
    }

    /** Annulla la chiusura a saldo o l'annullamento dell'ordine. */
    public Ordine riattiva(Long id) {
        var o = trova(id);
        BusinessException.check(o.getStato() == StatoOrdine.ANNULLATO || o.getRighe().stream().anyMatch(OrdineClienteRiga::isChiusa),
                "L'ordine non è né annullato né chiuso a saldo");
        o.setStato(StatoOrdine.APERTO);
        o.getRighe().forEach(r -> r.setChiusa(false));
        o.aggiornaStato();
        allineaImpegni(o);
        return toDto(o);
    }

    // ------------------------------------------------------------------ evasione

    /**
     * Verifica che le quantità da consegnare o fatturare non superino il residuo delle righe
     * d'ordine (bloccate in scrittura fino alla fine della transazione).
     */
    void verificaResiduo(Map<Long, BigDecimal> quantita, String documento) {
        if (quantita.isEmpty()) {
            return;
        }
        var righe = righeRepository.perAggiornamento(quantita.keySet()).stream()
                .collect(Collectors.toMap(OrdineClienteRiga::getId, Function.identity()));
        for (var e : quantita.entrySet()) {
            var riga = righe.get(e.getKey());
            BusinessException.check(riga != null, "Riga d'ordine " + e.getKey() + " inesistente");
            var ordine = riga.getOrdine();
            BusinessException.check(ordine.getStato().isEvadibile(),
                    "L'ordine " + ordine.getNumeroCompleto() + " è " + ordine.getStato().name().toLowerCase()
                            + ": non si può più evadere");
            BusinessException.check(e.getValue().compareTo(riga.getQuantitaResidua()) <= 0,
                    documento + ": la riga \"" + riga.getDescrizione() + "\" dell'ordine " + ordine.getNumeroCompleto()
                            + " supera il residuo da evadere ("
                            + riga.getQuantitaResidua().stripTrailingZeros().toPlainString() + ")");
        }
    }

    /** Ricalcola quantità evasa e stato degli ordini delle righe indicate. */
    void ricalcolaEvasione(Collection<Long> idRighe) {
        var ids = new LinkedHashSet<Long>();
        idRighe.stream().filter(Objects::nonNull).forEach(ids::add);
        if (ids.isEmpty()) {
            return;
        }
        Map<Long, BigDecimal> evaso = new HashMap<>();
        for (Object[] r : righeRepository.consegnato(ids)) evaso.merge((Long) r[0], (BigDecimal) r[1], BigDecimal::add);
        for (Object[] r : righeRepository.fatturato(ids)) evaso.merge((Long) r[0], (BigDecimal) r[1], BigDecimal::add);
        var ordini = new LinkedHashSet<OrdineCliente>();
        for (var riga : righeRepository.perAggiornamento(ids)) {
            riga.setQuantitaEvasa(evaso.getOrDefault(riga.getId(), BigDecimal.ZERO));
            ordini.add(riga.getOrdine());
        }
        for (var o : ordini) {
            o.aggiornaStato();
            allineaImpegni(o);
        }
    }

    /** Righe d'ordine (con ordine e cliente) per id, per comporre DDT e fatture. */
    List<OrdineClienteRiga> righe(Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : righeRepository.conOrdine(ids);
    }

    OrdineCliente trova(Long id) {
        return Repositories.trova(repository, id, "Ordine cliente");
    }

    // ------------------------------------------------------------------ util

    /**
     * Allinea gli impegni di magazzino al residuo da consegnare dell'ordine (comando del magazzino):
     * un ordine annullato o evaso non impegna nulla. Le quantità sono nell'unità base dell'articolo.
     */
    private void allineaImpegni(OrdineCliente o) {
        var deposito = magazzinoService.depositoOPredefinito(o.getDeposito() == null ? null : o.getDeposito().getId());
        var richieste = !o.getStato().isEvadibile() ? List.<RichiestaImpegno>of() : o.getRighe().stream()
                .filter(r -> r.getArticolo() != null)
                .map(r -> new RichiestaImpegno(r.getId(), r.getArticolo(), deposito, r.getQuantitaResidua(),
                        r.getDataConsegna() != null ? r.getDataConsegna() : o.getDataConsegna()))
                .toList();
        magazzinoService.impegna(FonteImpegno.ORDINE_CLIENTE, o.getId(), "Ordine cliente " + o.getNumeroCompleto(), richieste);
    }

    private void numera(OrdineCliente o, LocalDate data) {
        o.setAnno(data.getYear());
        o.setNumero(numeratoreService.prossimo(NumeratoreService.ORDINE_CLIENTE, data.getYear()));
    }

    private void applicaTestata(OrdineCliente o, Ordine dto) {
        var cliente = soggettoService.trova(dto.clienteId());
        BusinessException.check(cliente.getTipo().isCliente(), cliente.getNomeVisualizzato() + " non è un cliente");
        BusinessException.check(o.getCliente() == null || o.getCliente().getId().equals(cliente.getId()) || !o.haEvasioni(),
                "Il cliente non si cambia dopo una consegna");
        o.setCliente(cliente);
        o.setData(dto.data());
        o.setRiferimentoCliente(RigheVendita.blank(dto.riferimentoCliente()) ? null : dto.riferimentoCliente().trim());
        o.setDataRiferimentoCliente(dto.dataRiferimentoCliente());
        o.setDataConsegna(dto.dataConsegna());
        o.setDeposito(dto.depositoId() == null ? null : magazzinoService.trovaDeposito(dto.depositoId()));
        o.setCondizioniPagamento(dto.condizioniPagamento() == null ? "TP02" : dto.condizioniPagamento());
        o.setModalitaPagamento(dto.modalitaPagamento() == null ? "MP05" : dto.modalitaPagamento());
        o.setNote(dto.note());
    }

    private OrdineClienteRiga nuovaRiga(Riga r) {
        var riga = new OrdineClienteRiga();
        righeVendita.compila(riga, r);
        riga.setDataConsegna(r.dataConsegna());
        riga.setChiusa(Boolean.TRUE.equals(r.chiusa()));
        return riga;
    }

    private static void ricalcola(OrdineCliente o) {
        o.applicaTotali(CalcoloFattura.ricalcolaRighe(o.getRighe()));
    }

    private static List<Long> idRighe(OrdineCliente o) {
        return o.getRighe().stream().map(OrdineClienteRiga::getId).filter(Objects::nonNull).toList();
    }

    private static Long id(it.sga.anagrafiche.Articolo a) {
        return a == null ? null : a.getId();
    }

    Ordine toDto(OrdineCliente o) {
        var righe = o.getRighe().stream()
                .map(r -> RigheVendita.dto(r, r.getDataConsegna(), r.isChiusa(), r.getQuantitaEvasa(),
                        r.getQuantitaResidua(), null, null))
                .toList();
        var offerta = o.getOfferta();
        return new Ordine(o.getId(), o.getAnno(), o.getNumero(), o.getNumeroCompleto(), o.getData(),
                o.getCliente().getId(), o.getCliente().getNomeVisualizzato(), o.getStato(),
                o.getRiferimentoCliente(), o.getDataRiferimentoCliente(), o.getDataConsegna(),
                o.getDeposito() == null ? null : o.getDeposito().getId(),
                offerta == null ? null : offerta.getId(), offerta == null ? null : offerta.getNumeroCompleto(),
                o.getCondizioniPagamento(), o.getModalitaPagamento(), o.getNote(), righe,
                RigheVendita.riepilogo(o.getRighe()), o.getImponibileTotale(), o.getIvaTotale(), o.getTotale(),
                o.getImponibileResiduo(), o.getCreatedAt(), o.getCreatedBy());
    }
}
