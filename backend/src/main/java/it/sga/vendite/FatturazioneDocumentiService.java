package it.sga.vendite;

import it.sga.common.BusinessException;
import it.sga.fatturazione.FatturaDto;
import it.sga.fatturazione.FatturaService;
import it.sga.fatturazione.TipoDocumento;
import it.sga.vendite.VenditeDto.DaDdt;
import it.sga.vendite.VenditeDto.DaOrdini;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Genera le bozze di fattura dai DDT (fattura differita TD24) o dagli ordini (fattura immediata TD01). */
@Service
@Transactional
public class FatturazioneDocumentiService {

    private final FatturaService fatturaService;
    private final DdtService ddtService;
    private final OrdineClienteService ordineService;
    private final Clock clock;

    public FatturazioneDocumentiService(FatturaService fatturaService, DdtService ddtService,
                                        OrdineClienteService ordineService, Clock clock) {
        this.fatturaService = fatturaService;
        this.ddtService = ddtService;
        this.ordineService = ordineService;
        this.clock = clock;
    }

    /**
     * Fattura differita dai DDT di vendita emessi dello stesso cliente e dello stesso mese.
     * Data predefinita: oggi (mai prima del DDT più recente). Il magazzino non si scarica di nuovo.
     */
    public FatturaDto.Dettaglio daDdt(DaDdt req) {
        var ddt = req.ddtIds().stream().distinct().map(ddtService::trova)
                .sorted(Comparator.comparing(Ddt::getData).thenComparing(Ddt::getNumero, Comparator.nullsLast(Integer::compare)))
                .toList();
        var primo = ddt.getFirst();
        for (var d : ddt) {
            String nome = "DDT " + (d.getNumeroCompleto() == null ? "in bozza" : d.getNumeroCompleto());
            BusinessException.check(d.getStato() == StatoDdt.EMESSO,
                    d.getStato() == StatoDdt.BOZZA ? nome + " non è ancora emesso" : nome + " è già in una fattura");
            BusinessException.check(d.getDestinatario().getId().equals(primo.getDestinatario().getId()),
                    "I DDT devono essere dello stesso cliente");
        }
        var ultimo = ddt.getLast().getData();
        var oggi = LocalDate.now(clock);
        var data = req.data() != null ? req.data() : oggi.isBefore(ultimo) ? ultimo : oggi;

        List<FatturaDto.Riga> righe = new ArrayList<>();
        for (var d : ddt) {
            for (var r : d.getRighe()) {
                righe.add(new FatturaDto.Riga(null, null, r.getArticolo() == null ? null : r.getArticolo().getId(),
                        r.getCodiceArticolo(), r.getDescrizione(), r.getQuantita(), r.getUnitaMisura(),
                        r.getPrezzoUnitario(), r.getScontoPercentuale(), r.getAliquotaIva(), r.getNatura(), null,
                        r.getOrdineRiga() == null ? null : r.getOrdineRiga().getId(), r.getId(), null, null));
            }
        }
        return fatturaService.crea(bozza(TipoDocumento.TD24, data, primo.getDestinatario().getId(),
                primo.getCondizioniPagamento(), primo.getModalitaPagamento(), null, righe));
    }

    /** Fattura immediata (accompagnatoria) del residuo degli ordini: scarica il magazzino all'emissione. */
    public FatturaDto.Dettaglio daOrdini(DaOrdini req) {
        var ordini = req.ordineIds().stream().distinct().map(ordineService::trova).toList();
        var primo = ordini.getFirst();
        List<FatturaDto.Riga> righe = new ArrayList<>();
        for (var o : ordini) {
            BusinessException.check(o.getCliente().getId().equals(primo.getCliente().getId()),
                    "Gli ordini devono essere dello stesso cliente");
            BusinessException.check(o.getStato().isEvadibile(), "L'ordine " + o.getNumeroCompleto() + " non è da evadere");
            for (var r : o.getRighe()) {
                if (r.getQuantitaResidua().signum() == 0) continue;
                righe.add(new FatturaDto.Riga(null, null, r.getArticolo() == null ? null : r.getArticolo().getId(),
                        r.getCodiceArticolo(), r.getDescrizione(), r.getQuantitaResidua(), r.getUnitaMisura(),
                        r.getPrezzoUnitario(), r.getScontoPercentuale(), r.getAliquotaIva(), r.getNatura(), null,
                        r.getId(), null, null, null));
            }
        }
        BusinessException.check(!righe.isEmpty(), "Gli ordini indicati non hanno nulla da fatturare");
        var deposito = req.depositoId() != null ? req.depositoId()
                : primo.getDeposito() == null ? null : primo.getDeposito().getId();
        return fatturaService.crea(bozza(TipoDocumento.TD01, req.data() != null ? req.data() : LocalDate.now(clock),
                primo.getCliente().getId(), primo.getCondizioniPagamento(), primo.getModalitaPagamento(), deposito, righe));
    }

    private static FatturaDto.Dettaglio bozza(TipoDocumento tipo, LocalDate data, Long clienteId, String condizioni,
                                              String modalita, Long depositoId, List<FatturaDto.Riga> righe) {
        return new FatturaDto.Dettaglio(null, tipo, null, null, null, data, clienteId, null, null, null,
                condizioni, modalita, null, true, depositoId, null, righe, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null);
    }
}
