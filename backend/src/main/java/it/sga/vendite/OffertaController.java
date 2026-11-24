package it.sga.vendite;

import it.sga.vendite.VenditeDto.CambioStatoOfferta;
import it.sga.vendite.VenditeDto.DaOfferta;
import it.sga.vendite.VenditeDto.Offerta;
import it.sga.vendite.VenditeDto.OffertaSintesi;
import it.sga.vendite.VenditeDto.Ordine;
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
@RequestMapping("/api/offerte")
public class OffertaController {

    private final OffertaService service;

    public OffertaController(OffertaService service) {
        this.service = service;
    }

    @GetMapping
    public List<OffertaSintesi> elenco(@RequestParam(required = false) Integer anno,
                                       @RequestParam(required = false) StatoOfferta stato,
                                       @RequestParam(required = false) Long clienteId,
                                       @RequestParam(required = false) String q,
                                       @RequestParam(defaultValue = "false") boolean scadute) {
        return service.elenco(anno, stato, clienteId, q, scadute);
    }

    @GetMapping("/{id}")
    public Offerta dettaglio(@PathVariable Long id) {
        return service.dettaglio(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Offerta crea(@Valid @RequestBody Offerta dto) {
        return service.crea(dto);
    }

    @PutMapping("/{id}")
    public Offerta aggiorna(@PathVariable Long id, @Valid @RequestBody Offerta dto) {
        return service.aggiorna(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(@PathVariable Long id) {
        service.elimina(id);
    }

    @PostMapping("/{id}/stato")
    public Offerta cambiaStato(@PathVariable Long id, @Valid @RequestBody CambioStatoOfferta req) {
        return service.cambiaStato(id, req);
    }

    /** Accetta l'offerta e genera l'ordine cliente (corpo facoltativo). */
    @PostMapping("/{id}/ordine")
    @ResponseStatus(HttpStatus.CREATED)
    public Ordine creaOrdine(@PathVariable Long id, @Valid @RequestBody(required = false) DaOfferta req) {
        return service.creaOrdine(id, req);
    }
}
