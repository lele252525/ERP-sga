package it.sga.vendite;

import it.sga.common.BusinessException;
import it.sga.fatturazione.CollegamentiFattura;
import it.sga.fatturazione.Fattura;
import it.sga.fatturazione.FatturaRiga;
import it.sga.fatturazione.TipoDocumento;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Collega le fatture a ordini clienti e DDT (vedi {@link CollegamentiFattura}). */
@Component
class CollegamentiVendite implements CollegamentiFattura {

    private final DdtRepository ddtRepository;
    private final DdtRigaRepository ddtRigaRepository;
    private final OrdineClienteService ordineService;

    CollegamentiVendite(DdtRepository ddtRepository, DdtRigaRepository ddtRigaRepository,
                        OrdineClienteService ordineService) {
        this.ddtRepository = ddtRepository;
        this.ddtRigaRepository = ddtRigaRepository;
        this.ordineService = ordineService;
    }

    @Override
    public void completaRighe(Fattura f) {
        var clienteId = f.getCliente().getId();
        var idRigheDdt = f.getRighe().stream().map(FatturaRiga::getDdtRigaId).filter(Objects::nonNull).toList();
        Map<Long, DdtRiga> righeDdt = idRigheDdt.isEmpty() ? Map.of()
                : ddtRigaRepository.conDdt(idRigheDdt).stream().collect(Collectors.toMap(DdtRiga::getId, Function.identity()));
        var idRigheOrdine = f.getRighe().stream()
                .filter(r -> r.getDdtRigaId() == null && r.getOrdineRigaId() != null)
                .map(FatturaRiga::getOrdineRigaId).distinct().toList();
        Map<Long, OrdineClienteRiga> righeOrdine = ordineService.righe(idRigheOrdine).stream()
                .collect(Collectors.toMap(OrdineClienteRiga::getId, Function.identity()));

        Map<Long, Ddt> ddtInclusi = new LinkedHashMap<>();
        Set<Long> visti = new HashSet<>();
        for (var riga : f.getRighe()) {
            if (riga.getDdtRigaId() != null) {
                var dr = righeDdt.get(riga.getDdtRigaId());
                BusinessException.check(dr != null, "Riga di DDT " + riga.getDdtRigaId() + " inesistente");
                BusinessException.check(visti.add(dr.getId()), "Una riga di DDT compare due volte nella fattura");
                var ddt = dr.getDdt();
                String nome = "DDT " + ddt.getNumeroCompleto();
                BusinessException.check(ddt.getDestinatario().getId().equals(clienteId), nome + " è intestato a un altro cliente");
                BusinessException.check(ddt.getCausaleTrasporto().isFatturabile(),
                        nome + " ha causale " + ddt.getCausaleTrasporto().getDescrizione().toLowerCase() + ": non si fattura");
                boolean libero = ddt.getStato() == StatoDdt.EMESSO
                        || (ddt.getStato() == StatoDdt.FATTURATO && Objects.equals(ddt.getFatturaId(), f.getId()));
                BusinessException.check(libero, ddt.getStato() == StatoDdt.BOZZA
                        ? nome + " non è ancora emesso" : nome + " è già in un'altra fattura");
                BusinessException.check(riga.getQuantita().compareTo(dr.getQuantita()) == 0,
                        "La riga \"" + riga.getDescrizione() + "\" deve avere la quantità del " + nome);
                BusinessException.check(RigheVendita.stessoArticolo(riga, dr),
                        "La riga \"" + riga.getDescrizione() + "\" deve avere l'articolo del " + nome);
                riga.setRiferimentoDdt(ddt.getNumeroCompleto());
                riga.setDataDdt(ddt.getData());
                riga.setOrdineRigaId(dr.getOrdineRiga() == null ? null : dr.getOrdineRiga().getId());
                ddtInclusi.put(ddt.getId(), ddt);
            } else {
                riga.setRiferimentoDdt(null);
                riga.setDataDdt(null);
                if (riga.getOrdineRigaId() != null) {
                    var ro = righeOrdine.get(riga.getOrdineRigaId());
                    BusinessException.check(ro != null, "Riga d'ordine " + riga.getOrdineRigaId() + " inesistente");
                    var ordine = ro.getOrdine();
                    BusinessException.check(ordine.getCliente().getId().equals(clienteId),
                            "L'ordine " + ordine.getNumeroCompleto() + " è di un altro cliente");
                    BusinessException.check(RigheVendita.stessoArticolo(riga, ro),
                            "La riga \"" + riga.getDescrizione() + "\" deve avere l'articolo della riga d'ordine");
                }
            }
        }

        // Un DDT si fattura per intero, e una fattura differita raccoglie DDT dello stesso mese
        for (var ddt : ddtInclusi.values()) {
            var mancanti = ddt.getRighe().stream().map(DdtRiga::getId).filter(id -> !visti.contains(id)).count();
            BusinessException.check(mancanti == 0, "Il DDT " + ddt.getNumeroCompleto() + " va fatturato per intero");
        }
        if (!ddtInclusi.isEmpty()) {
            var mesi = ddtInclusi.values().stream().map(d -> YearMonth.from(d.getData())).collect(Collectors.toSet());
            BusinessException.check(mesi.size() == 1,
                    "Una fattura differita raccoglie i DDT di un solo mese: qui ce ne sono di " + mesi.size() + " mesi diversi");
            var ultimo = ddtInclusi.values().stream().map(Ddt::getData).max(java.time.LocalDate::compareTo).orElseThrow();
            BusinessException.check(!f.getData().isBefore(ultimo),
                    "La fattura non può avere data precedente al DDT più recente (" + ultimo + ")");
            BusinessException.check(f.getTipoDocumento() == TipoDocumento.TD24,
                    "Una fattura che raccoglie DDT è una fattura differita: tipo documento TD24");
        }
    }

    @Override
    public void dopoSalvataggio(Fattura f) {
        var idRigheDdt = f.getRighe().stream().map(FatturaRiga::getDdtRigaId).filter(Objects::nonNull).toList();
        Set<Long> inclusi = idRigheDdt.isEmpty() ? Set.of()
                : ddtRigaRepository.conDdt(idRigheDdt).stream().map(r -> r.getDdt().getId()).collect(Collectors.toSet());
        for (var ddt : ddtRepository.findByFatturaId(f.getId())) {
            if (!inclusi.contains(ddt.getId())) {
                ddt.setFatturaId(null);
                ddt.setStato(StatoDdt.EMESSO);
            }
        }
        for (var id : inclusi) {
            var ddt = ddtRepository.getReferenceById(id);
            ddt.setFatturaId(f.getId());
            ddt.setStato(StatoDdt.FATTURATO);
        }
    }

    @Override
    public void primaDellEmissione(Fattura f) {
        if (f.getTipoDocumento().isNotaCredito()) {
            return;
        }
        Map<Long, BigDecimal> quantita = new LinkedHashMap<>();
        for (var r : f.getRighe()) {
            if (r.getDdtRigaId() == null && r.getOrdineRigaId() != null) {
                quantita.merge(r.getOrdineRigaId(), r.getQuantita(), BigDecimal::add);
            }
        }
        ordineService.verificaResiduo(quantita, "Fattura");
    }

    @Override
    public void dopoCambioStato(Fattura f) {
        List<Long> righe = f.getRighe().stream().map(FatturaRiga::getOrdineRigaId).filter(Objects::nonNull).toList();
        ordineService.ricalcolaEvasione(righe);
    }

    @Override
    public void primaDellEliminazione(Fattura f) {
        for (var ddt : ddtRepository.findByFatturaId(f.getId())) {
            ddt.setFatturaId(null);
            ddt.setStato(StatoDdt.EMESSO);
        }
        ddtRepository.flush();
    }
}
