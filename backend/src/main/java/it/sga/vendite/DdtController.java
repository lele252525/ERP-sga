package it.sga.vendite;

import it.sga.vendite.VenditeDto.Causale;
import it.sga.vendite.VenditeDto.DaOrdini;
import it.sga.vendite.VenditeDto.Ddt;
import it.sga.vendite.VenditeDto.DdtSintesi;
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

import java.util.List;

@RestController
@RequestMapping("/api/ddt")
public class DdtController {

    private final DdtService service;

    public DdtController(DdtService service) {
        this.service = service;
    }

    @GetMapping
    public List<DdtSintesi> elenco(@RequestParam(required = false) Integer anno,
                                   @RequestParam(required = false) StatoDdt stato,
                                   @RequestParam(required = false) Long destinatarioId,
                                   @RequestParam(required = false) String q,
                                   @RequestParam(defaultValue = "false") boolean daFatturare) {
        return service.elenco(anno, stato, destinatarioId, q, daFatturare);
    }

    @GetMapping("/causali")
    public List<Causale> causali() {
        return service.causali();
    }

    @GetMapping("/{id}")
    public Ddt dettaglio(@PathVariable Long id) {
        return service.dettaglio(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Ddt crea(@Valid @RequestBody Ddt dto) {
        return service.crea(dto);
    }

    /** Bozza di DDT con il residuo degli ordini indicati (stesso cliente). */
    @PostMapping("/da-ordini")
    @ResponseStatus(HttpStatus.CREATED)
    public Ddt daOrdini(@Valid @RequestBody DaOrdini req) {
        return service.creaDaOrdini(req);
    }

    @PutMapping("/{id}")
    public Ddt aggiorna(@PathVariable Long id, @Valid @RequestBody Ddt dto) {
        return service.aggiorna(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(@PathVariable Long id) {
        service.elimina(id);
    }

    @PostMapping("/{id}/emetti")
    public Ddt emetti(@PathVariable Long id) {
        return service.emetti(id);
    }

    @PostMapping("/{id}/riapri")
    public Ddt riapri(@PathVariable Long id) {
        return service.riapri(id);
    }
}
