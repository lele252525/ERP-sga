package it.sga.fatturazione;

import it.sga.contabilita.ContabilitaDto.Incasso;
import it.sga.contabilita.ContabilitaDto.RegistrazioneDto;
import it.sga.fatturazione.FatturaDto.Dettaglio;
import it.sga.fatturazione.FatturaDto.EsitoSdi;
import it.sga.fatturazione.FatturaDto.Sintesi;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/fatture")
public class FatturaController {

    private final FatturaService service;
    private final it.sga.contabilita.ContabilitaService contabilitaService;

    public FatturaController(FatturaService service, it.sga.contabilita.ContabilitaService contabilitaService) {
        this.service = service;
        this.contabilitaService = contabilitaService;
    }

    /** Conti di cassa e banca su cui registrare gli incassi (anche per chi non vede la contabilità). */
    @GetMapping("/conti-incasso")
    public List<it.sga.contabilita.ContabilitaDto.ContoDto> contiIncasso() {
        return contabilitaService.contiLiquidita();
    }

    @GetMapping
    public List<Sintesi> elenco(@RequestParam(required = false) Integer anno,
                                @RequestParam(required = false) StatoFattura stato,
                                @RequestParam(required = false) Long clienteId,
                                @RequestParam(required = false) String q) {
        return service.elenco(anno, stato, clienteId, q);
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

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(@PathVariable Long id) {
        service.elimina(id);
    }

    @PostMapping("/{id}/emetti")
    public Dettaglio emetti(@PathVariable Long id) {
        return service.emetti(id);
    }

    @PostMapping("/{id}/riapri")
    public Dettaglio riapri(@PathVariable Long id) {
        return service.riapri(id);
    }

    @PostMapping("/{id}/invia")
    public Dettaglio invia(@PathVariable Long id) {
        return service.invia(id);
    }

    @PostMapping("/{id}/esito-sdi")
    public Dettaglio esito(@PathVariable Long id, @Valid @RequestBody EsitoSdi esito) {
        return service.registraEsito(id, esito);
    }

    @GetMapping("/{id}/xml")
    public ResponseEntity<byte[]> xml(@PathVariable Long id) {
        var file = service.xml(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_XML)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.nome()).build().toString())
                .body(file.contenuto().getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping("/{id}/incassi")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrazioneDto incasso(@PathVariable Long id, @Valid @RequestBody Incasso incasso) {
        return service.registraIncasso(id, incasso);
    }

    @GetMapping("/{id}/registrazioni")
    public List<RegistrazioneDto> registrazioni(@PathVariable Long id) {
        return service.registrazioni(id);
    }
}
