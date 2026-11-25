package it.sga.produzione;

import it.sga.distintabase.DistintaBaseDto.EsitoProduzione;
import it.sga.distintabase.DistintaBaseDto.Produzione;
import it.sga.produzione.ProduzioneDto.Dettaglio;
import it.sga.produzione.ProduzioneDto.Modifica;
import it.sga.produzione.ProduzioneDto.NuovoOrdine;
import it.sga.produzione.ProduzioneDto.Sintesi;
import it.sga.produzione.ProduzioneDto.Storno;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Ordini di produzione: bozza, conferma, storno. */
@RestController
public class ProduzioneController {

    private final ProduzioneService service;

    public ProduzioneController(ProduzioneService service) {
        this.service = service;
    }

    @GetMapping("/api/produzione")
    public List<Sintesi> elenco(@RequestParam(required = false) Integer anno,
                                @RequestParam(required = false) StatoOrdineProduzione stato,
                                @RequestParam(required = false) Long articoloId) {
        return service.elenco(anno, stato, articoloId);
    }

    @GetMapping("/api/produzione/{id}")
    public Dettaglio dettaglio(@PathVariable Long id) {
        return service.dettaglio(id);
    }

    @PostMapping("/api/produzione")
    @ResponseStatus(HttpStatus.CREATED)
    public Dettaglio crea(@Valid @RequestBody NuovoOrdine req) {
        return service.crea(req);
    }

    @PutMapping("/api/produzione/{id}")
    public Dettaglio aggiorna(@PathVariable Long id, @Valid @RequestBody Modifica req) {
        return service.aggiorna(id, req);
    }

    @DeleteMapping("/api/produzione/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(@PathVariable Long id) {
        service.elimina(id);
    }

    @PostMapping("/api/produzione/{id}/conferma")
    public Dettaglio conferma(@PathVariable Long id) {
        return service.conferma(id);
    }

    @PostMapping("/api/produzione/{id}/storno")
    public Dettaglio storna(@PathVariable Long id, @Valid @RequestBody Storno req) {
        return service.storna(id, req.motivo());
    }

    /**
     * Produzione rapida dalla distinta (percorso storico, permessi del modulo Distinta base):
     * crea e conferma un ordine di produzione in un'unica operazione.
     */
    @PostMapping("/api/distinte-base/{id}/produzione")
    public EsitoProduzione produzioneRapida(@PathVariable Long id, @Valid @RequestBody Produzione req) {
        return service.produzioneRapida(id, req);
    }
}
