package it.sga.vendite;

import it.sga.anagrafiche.SoggettoService;
import it.sga.common.BusinessException;
import it.sga.common.NumeratoreService;
import it.sga.common.Repositories;
import it.sga.fatturazione.CalcoloFattura;
import it.sga.vendite.VenditeDto.CambioStatoOfferta;
import it.sga.vendite.VenditeDto.DaOfferta;
import it.sga.vendite.VenditeDto.OffertaSintesi;
import it.sga.vendite.VenditeDto.Ordine;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Offerte ai clienti: bozza, invio, accettazione (genera l'ordine) o rifiuto. */
@Service
@Transactional
public class OffertaService {

    private final OffertaRepository repository;
    private final OrdineClienteRepository ordineRepository;
    private final OrdineClienteService ordineService;
    private final SoggettoService soggettoService;
    private final NumeratoreService numeratoreService;
    private final RigheVendita righeVendita;
    private final Clock clock;

    public OffertaService(OffertaRepository repository, OrdineClienteRepository ordineRepository,
                          OrdineClienteService ordineService, SoggettoService soggettoService,
                          NumeratoreService numeratoreService, RigheVendita righeVendita, Clock clock) {
        this.repository = repository;
        this.ordineRepository = ordineRepository;
        this.ordineService = ordineService;
        this.soggettoService = soggettoService;
        this.numeratoreService = numeratoreService;
        this.righeVendita = righeVendita;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ consultazione

    /** Elenco; {@code scadute} = solo offerte inviate oltre la data di validità. */
    @Transactional(readOnly = true)
    public List<OffertaSintesi> elenco(Integer anno, StatoOfferta stato, Long clienteId, String testo, boolean scadute) {
        var oggi = LocalDate.now(clock);
        Specification<Offerta> spec = (root, query, cb) -> {
            List<Predicate> filtri = new ArrayList<>();
            if (anno != null) filtri.add(cb.equal(root.get("anno"), anno));
            if (stato != null) filtri.add(cb.equal(root.get("stato"), stato));
            if (scadute) {
                filtri.add(cb.equal(root.get("stato"), StatoOfferta.INVIATA));
                filtri.add(cb.lessThan(root.get("validaFino"), oggi));
            }
            if (clienteId != null) filtri.add(cb.equal(root.get("cliente").get("id"), clienteId));
            if (testo != null && !testo.isBlank()) {
                filtri.add(RigheVendita.oNumero(cb, root, testo, RigheVendita.testo(cb, root.join("cliente"), testo,
                        List.of(root.get("riferimentoCliente"), root.get("note")))));
            }
            return cb.and(filtri.toArray(Predicate[]::new));
        };
        var offerte = repository.findAll(spec, Sort.by(Sort.Order.desc("anno"), Sort.Order.desc("numero")));
        Map<Long, Object[]> ordini = new HashMap<>();
        var accettate = offerte.stream().filter(o -> o.getStato() == StatoOfferta.ACCETTATA).map(Offerta::getId).toList();
        if (!accettate.isEmpty()) {
            for (Object[] r : ordineRepository.perOfferte(accettate)) ordini.put((Long) r[0], r);
        }
        return offerte.stream()
                .map(o -> {
                    var ordine = ordini.get(o.getId());
                    return new OffertaSintesi(o.getId(), o.getNumeroCompleto(), o.getData(), o.getCliente().getId(),
                            o.getCliente().getNomeVisualizzato(), o.getStato(), o.getValidaFino(), o.isScaduta(oggi),
                            o.getRiferimentoCliente(), o.getImponibileTotale(), o.getTotale(),
                            ordine == null ? null : (Long) ordine[1],
                            ordine == null ? null : ordine[2] + "/" + ordine[3]);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public VenditeDto.Offerta dettaglio(Long id) {
        return toDto(trova(id));
    }

    // ------------------------------------------------------------------ inserimento e modifica

    public VenditeDto.Offerta crea(VenditeDto.Offerta dto) {
        var o = new Offerta();
        o.setAnno(dto.data().getYear());
        o.setNumero(numeratoreService.prossimo(NumeratoreService.OFFERTA, dto.data().getYear()));
        applica(o, dto);
        return toDto(repository.saveAndFlush(o));
    }

    public VenditeDto.Offerta aggiorna(Long id, VenditeDto.Offerta dto) {
        var o = trova(id);
        BusinessException.check(o.getStato().isModificabile(),
                "L'offerta è " + o.getStato().name().toLowerCase() + ": non si modifica più");
        BusinessException.check(dto.data().getYear() == o.getAnno(),
                "La data deve restare nell'anno " + o.getAnno() + " (anno di numerazione dell'offerta)");
        o.getRighe().clear();
        repository.flush();
        applica(o, dto);
        return toDto(repository.saveAndFlush(o));
    }

    public void elimina(Long id) {
        var o = trova(id);
        BusinessException.check(o.getStato() != StatoOfferta.ACCETTATA,
                "L'offerta accettata ha generato un ordine: elimina prima l'ordine");
        repository.delete(o);
    }

    /** Passaggi manuali: BOZZA ↔ INVIATA, BOZZA/INVIATA → RIFIUTATA, RIFIUTATA → BOZZA o INVIATA. */
    public VenditeDto.Offerta cambiaStato(Long id, CambioStatoOfferta req) {
        var o = trova(id);
        var da = o.getStato();
        var a = req.stato();
        boolean ammesso = switch (a) {
            case BOZZA -> da == StatoOfferta.INVIATA || da == StatoOfferta.RIFIUTATA;
            case INVIATA -> da == StatoOfferta.BOZZA || da == StatoOfferta.RIFIUTATA;
            case RIFIUTATA -> da == StatoOfferta.BOZZA || da == StatoOfferta.INVIATA;
            case ACCETTATA -> false;
        };
        BusinessException.check(a != StatoOfferta.ACCETTATA,
                "Un'offerta si accetta generando l'ordine (POST /api/offerte/{id}/ordine)");
        BusinessException.check(ammesso, "Passaggio non ammesso: da " + da + " a " + a);
        o.setStato(a);
        o.setMotivoRifiuto(a == StatoOfferta.RIFIUTATA && !RigheVendita.blank(req.motivo()) ? req.motivo().trim() : null);
        return toDto(o);
    }

    /** Accetta l'offerta e genera l'ordine cliente con le stesse righe. */
    public Ordine creaOrdine(Long id, DaOfferta req) {
        var o = trova(id);
        BusinessException.check(o.getStato().isModificabile(),
                "Si accettano solo offerte in bozza o inviate (questa è " + o.getStato().name().toLowerCase() + ")");
        BusinessException.check(ordineRepository.findByOffertaId(id).isEmpty(), "L'offerta ha già generato un ordine");
        BusinessException.check(o.getCliente().isAttivo(), "Il cliente " + o.getCliente().getNomeVisualizzato() + " non è attivo");
        var ordine = ordineService.creaDaOfferta(o, req);
        o.setStato(StatoOfferta.ACCETTATA);
        o.setMotivoRifiuto(null);
        return ordineService.toDto(ordine);
    }

    // ------------------------------------------------------------------ util

    private void applica(Offerta o, VenditeDto.Offerta dto) {
        var cliente = soggettoService.trova(dto.clienteId());
        BusinessException.check(cliente.getTipo().isCliente(), cliente.getNomeVisualizzato() + " non è un cliente");
        BusinessException.check(dto.validaFino() == null || !dto.validaFino().isBefore(dto.data()),
                "La validità non può terminare prima della data dell'offerta");
        o.setCliente(cliente);
        o.setData(dto.data());
        o.setValidaFino(dto.validaFino());
        o.setRiferimentoCliente(RigheVendita.blank(dto.riferimentoCliente()) ? null : dto.riferimentoCliente().trim());
        o.setCondizioniPagamento(dto.condizioniPagamento() == null ? "TP02" : dto.condizioniPagamento());
        o.setModalitaPagamento(dto.modalitaPagamento() == null ? "MP05" : dto.modalitaPagamento());
        o.setTerminiConsegna(RigheVendita.blank(dto.terminiConsegna()) ? null : dto.terminiConsegna().trim());
        o.setNote(dto.note());
        for (var r : dto.righe()) {
            var riga = new OffertaRiga();
            righeVendita.compila(riga, r);
            o.aggiungiRiga(riga);
        }
        o.applicaTotali(CalcoloFattura.ricalcolaRighe(o.getRighe()));
    }

    private Offerta trova(Long id) {
        return Repositories.trova(repository, id, "Offerta");
    }

    private VenditeDto.Offerta toDto(Offerta o) {
        var ordine = o.getId() == null ? null : ordineRepository.findByOffertaId(o.getId()).orElse(null);
        return new VenditeDto.Offerta(o.getId(), o.getAnno(), o.getNumero(), o.getNumeroCompleto(), o.getData(),
                o.getCliente().getId(), o.getCliente().getNomeVisualizzato(), o.getStato(), o.getValidaFino(),
                o.isScaduta(LocalDate.now(clock)), o.getRiferimentoCliente(), o.getCondizioniPagamento(),
                o.getModalitaPagamento(), o.getTerminiConsegna(), o.getMotivoRifiuto(), o.getNote(),
                o.getRighe().stream().map(RigheVendita::dto).toList(), RigheVendita.riepilogo(o.getRighe()),
                o.getImponibileTotale(), o.getIvaTotale(), o.getTotale(),
                ordine == null ? null : ordine.getId(), ordine == null ? null : ordine.getNumeroCompleto(),
                o.getCreatedAt(), o.getCreatedBy());
    }
}
