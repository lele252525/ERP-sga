package it.sga.anagrafiche;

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

/** Anagrafica dei processi (lavorazioni). */
@RestController
@RequestMapping("/api/processi")
public class ProcessoController {

    private final ProcessoService service;

    public ProcessoController(ProcessoService service) {
        this.service = service;
    }

    @GetMapping
    public List<ProcessoDto> cerca(@RequestParam(required = false) String q,
                                   @RequestParam(required = false) String reparto,
                                   @RequestParam(required = false) Boolean esterno,
                                   @RequestParam(defaultValue = "false") boolean soloAttivi) {
        return service.cerca(q, reparto, esterno, soloAttivi);
    }

    /** Reparti già usati, per i suggerimenti nel form. */
    @GetMapping("/reparti")
    public List<String> reparti() {
        return service.reparti();
    }

    @GetMapping("/{id}")
    public ProcessoDto dettaglio(@PathVariable Long id) {
        return service.dettaglio(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProcessoDto crea(@Valid @RequestBody ProcessoDto dto) {
        return service.crea(dto);
    }

    @PutMapping("/{id}")
    public ProcessoDto aggiorna(@PathVariable Long id, @Valid @RequestBody ProcessoDto dto) {
        return service.aggiorna(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(@PathVariable Long id) {
        service.elimina(id);
    }
}
