package it.sga.vendite;

import it.sga.vendite.VenditeDto.Ordine;
import it.sga.vendite.VenditeDto.OrdineSintesi;
import it.sga.vendite.VenditeDto.RigaDaEvadere;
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
@RequestMapping("/api/ordini-clienti")
public class OrdineClienteController {

    private final OrdineClienteService service;

    public OrdineClienteController(OrdineClienteService service) {
        this.service = service;
    }

    @GetMapping
    public List<OrdineSintesi> elenco(@RequestParam(required = false) Integer anno,
                                      @RequestParam(required = false) StatoOrdine stato,
                                      @RequestParam(required = false) Long clienteId,
                                      @RequestParam(required = false) String q,
                                      @RequestParam(defaultValue = "false") boolean daEvadere) {
        return service.elenco(anno, stato, clienteId, q, daEvadere);
    }

    /** Righe con residuo da consegnare (portafoglio ordini), per data di consegna. */
    @GetMapping("/righe-da-evadere")
    public List<RigaDaEvadere> righeDaEvadere(@RequestParam(required = false) Long clienteId) {
        return service.righeDaEvadere(clienteId);
    }

    @GetMapping("/{id}")
    public Ordine dettaglio(@PathVariable Long id) {
        return service.dettaglio(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Ordine crea(@Valid @RequestBody Ordine dto) {
        return service.crea(dto);
    }

    @PutMapping("/{id}")
    public Ordine aggiorna(@PathVariable Long id, @Valid @RequestBody Ordine dto) {
        return service.aggiorna(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(@PathVariable Long id) {
        service.elimina(id);
    }

    @PostMapping("/{id}/annulla")
    public Ordine annulla(@PathVariable Long id) {
        return service.annulla(id);
    }

    /** Chiude a saldo il residuo di tutte le righe. */
    @PostMapping("/{id}/chiudi")
    public Ordine chiudi(@PathVariable Long id) {
        return service.chiudi(id);
    }

    /** Annulla una chiusura a saldo o un annullamento. */
    @PostMapping("/{id}/riattiva")
    public Ordine riattiva(@PathVariable Long id) {
        return service.riattiva(id);
    }
}
