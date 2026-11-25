package it.sga.distintabase;

import it.sga.distintabase.DistintaBaseDto.AnalisiCosti;
import it.sga.distintabase.DistintaBaseDto.AnalisiFabbisogni;
import it.sga.distintabase.DistintaBaseDto.AnalisiTempi;
import it.sga.distintabase.DistintaBaseDto.Dettaglio;
import it.sga.distintabase.DistintaBaseDto.Esplosione;
import it.sga.distintabase.DistintaBaseDto.Impiego;
import it.sga.distintabase.DistintaBaseDto.Sintesi;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/distinte-base")
public class DistintaBaseController {

    private final DistintaBaseService service;

    public DistintaBaseController(DistintaBaseService service) {
        this.service = service;
    }

    @GetMapping
    public List<Sintesi> elenco() {
        return service.elenco();
    }

    @GetMapping("/{id}")
    public Dettaglio dettaglio(@PathVariable Long id) {
        return service.dettaglio(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Dettaglio crea(@Valid @RequestBody Dettaglio dto) {
        return service.crea(dto);
    }

    @PutMapping("/{id}")
    public Dettaglio aggiorna(@PathVariable Long id, @Valid @RequestBody Dettaglio dto) {
        return service.aggiorna(id, dto);
    }

    /** Rilascia la bozza (o rimette in uso una versione obsoleta): la versione in uso diventa obsoleta. */
    @PostMapping("/{id}/rilascia")
    public Dettaglio rilascia(@PathVariable Long id) {
        return service.rilascia(id);
    }

    /** Compatibilità: equivale a {@code /rilascia}. */
    @PostMapping("/{id}/attiva")
    public Dettaglio attiva(@PathVariable Long id) {
        return service.rilascia(id);
    }

    /** Nuova versione in bozza, copia di quella indicata. */
    @PostMapping("/{id}/nuova-versione")
    @ResponseStatus(HttpStatus.CREATED)
    public Dettaglio nuovaVersione(@PathVariable Long id) {
        return service.nuovaVersione(id);
    }

    /** Toglie dall'uso la versione rilasciata senza sostituirla. */
    @PostMapping("/{id}/obsoleta")
    public Dettaglio obsoleta(@PathVariable Long id) {
        return service.rendiObsoleta(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(@PathVariable Long id) {
        service.elimina(id);
    }

    @GetMapping("/{id}/esplosione")
    public Esplosione esplosione(@PathVariable Long id, @RequestParam(defaultValue = "1") BigDecimal quantita) {
        return service.esplodi(id, quantita);
    }

    /** Tab "Costi": materiali + lavorazioni. Senza quantità si usa il lotto standard della distinta. */
    @GetMapping("/{id}/costi")
    public AnalisiCosti costi(@PathVariable Long id, @RequestParam(required = false) BigDecimal quantita) {
        return service.costi(id, quantita);
    }

    /** Tab "Tempi": contenuto di lavoro in minuti. Senza quantità si usa il lotto standard della distinta. */
    @GetMapping("/{id}/tempi")
    public AnalisiTempi tempi(@PathVariable Long id, @RequestParam(required = false) BigDecimal quantita) {
        return service.tempi(id, quantita);
    }

    @GetMapping("/{id}/fabbisogni")
    public AnalisiFabbisogni fabbisogni(@PathVariable Long id,
                                        @RequestParam(defaultValue = "1") BigDecimal quantita,
                                        @RequestParam(required = false) Long depositoId) {
        return service.fabbisogni(id, quantita, depositoId);
    }

    @GetMapping("/dove-usato/{articoloId}")
    public List<Impiego> doveUsato(@PathVariable Long articoloId) {
        return service.doveUsato(articoloId);
    }
}
