package it.sga.dashboard;

import it.sga.contabilita.ContabilitaDto.FatturaAcquisto;
import it.sga.contabilita.ContabilitaDto.SaldoLiquidita;
import it.sga.contabilita.PrimaNotaService;
import it.sga.fatturazione.FatturaDto.Sintesi;
import it.sga.fatturazione.FatturaService;
import it.sga.fatturazione.StatoFattura;
import it.sga.magazzino.MagazzinoDto.Giacenza;
import it.sga.magazzino.MagazzinoService;
import it.sga.sicurezza.Livello;
import it.sga.sicurezza.Modulo;
import it.sga.sicurezza.Sicurezza;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Indicatori sintetici per la home page.
 * <p>
 * Ogni sezione è presente solo se il ruolo dell'utente può leggere il modulo da cui proviene;
 * altrimenti i suoi campi sono {@code null}:
 * fatture (fatturato, numero fatture, crediti, ultime fatture) → FATTURAZIONE;
 * debiti verso fornitori e liquidità → CONTABILITA; articoli sottoscorta → MAGAZZINO.
 */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    public record Dashboard(int anno, BigDecimal fatturatoAnno, Long fattureEmesse, Long fattureInBozza,
                            BigDecimal creditiDaIncassare, BigDecimal debitiDaPagare, BigDecimal liquidita,
                            List<SaldoLiquidita> saldiLiquidita, List<Giacenza> sottoScorta,
                            List<Sintesi> ultimeFatture) {
    }

    private final FatturaService fatturaService;
    private final MagazzinoService magazzinoService;
    private final PrimaNotaService primaNotaService;

    public DashboardController(FatturaService fatturaService, MagazzinoService magazzinoService,
                               PrimaNotaService primaNotaService) {
        this.fatturaService = fatturaService;
        this.magazzinoService = magazzinoService;
        this.primaNotaService = primaNotaService;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public Dashboard dashboard() {
        int anno = LocalDate.now().getYear();

        BigDecimal fatturato = null;
        Long emesseN = null;
        Long bozzeN = null;
        BigDecimal crediti = null;
        List<Sintesi> ultime = null;
        if (Sicurezza.puo(Modulo.FATTURAZIONE, Livello.LETTURA)) {
            var fatture = fatturaService.elenco(anno, null, null, null);
            var emesse = fatture.stream().filter(f -> f.stato() != StatoFattura.BOZZA).toList();
            fatturato = emesse.stream()
                    .map(f -> f.tipoDocumento().isNotaCredito() ? f.imponibile().negate() : f.imponibile())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            emesseN = (long) emesse.size();
            bozzeN = (long) (fatture.size() - emesse.size());
            crediti = fatturaService.elenco(null, null, null, null).stream()
                    .filter(f -> f.stato() != StatoFattura.BOZZA && !f.tipoDocumento().isNotaCredito())
                    .map(Sintesi::residuo)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            ultime = fatture.stream().limit(8).toList();
        }

        BigDecimal debiti = null;
        BigDecimal liquidita = null;
        List<SaldoLiquidita> saldi = null;
        if (Sicurezza.puo(Modulo.CONTABILITA, Livello.LETTURA)) {
            debiti = primaNotaService.fattureAcquisto(true).stream()
                    .map(FatturaAcquisto::residuo)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            saldi = primaNotaService.saldiLiquidita();
            liquidita = saldi.stream().map(SaldoLiquidita::saldo).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        List<Giacenza> sottoScorta = Sicurezza.puo(Modulo.MAGAZZINO, Livello.LETTURA)
                ? magazzinoService.giacenze(null, true, null)
                : null;

        return new Dashboard(anno, fatturato, emesseN, bozzeN, crediti, debiti, liquidita, saldi, sottoScorta, ultime);
    }
}
