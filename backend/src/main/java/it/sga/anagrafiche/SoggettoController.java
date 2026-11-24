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

@RestController
@RequestMapping("/api/soggetti")
public class SoggettoController {

    private final SoggettoService service;

    public SoggettoController(SoggettoService service) {
        this.service = service;
    }

    @GetMapping
    public List<SoggettoDto> cerca(@RequestParam(required = false) String q,
                                   @RequestParam(required = false) TipoSoggetto ruolo) {
        return service.cerca(q, ruolo);
    }

    @GetMapping("/{id}")
    public SoggettoDto dettaglio(@PathVariable Long id) {
        return service.dettaglio(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SoggettoDto crea(@Valid @RequestBody SoggettoDto dto) {
        return service.crea(dto);
    }

    @PutMapping("/{id}")
    public SoggettoDto aggiorna(@PathVariable Long id, @Valid @RequestBody SoggettoDto dto) {
        return service.aggiorna(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(@PathVariable Long id) {
        service.elimina(id);
    }
}
