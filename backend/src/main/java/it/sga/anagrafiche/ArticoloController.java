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
@RequestMapping("/api/articoli")
public class ArticoloController {

    private final ArticoloService service;

    public ArticoloController(ArticoloService service) {
        this.service = service;
    }

    @GetMapping
    public List<ArticoloDto> cerca(@RequestParam(required = false) String q,
                                   @RequestParam(required = false) TipoArticolo tipo,
                                   @RequestParam(defaultValue = "false") boolean soloAttivi,
                                   /* categoria con tutte le sue sottocategorie */
                                   @RequestParam(required = false) Long categoriaId,
                                   @RequestParam(defaultValue = "false") boolean senzaCategoria) {
        return service.cerca(q, tipo, soloAttivi, categoriaId, senzaCategoria);
    }

    @GetMapping("/{id}")
    public ArticoloDto dettaglio(@PathVariable Long id) {
        return service.dettaglio(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ArticoloDto crea(@Valid @RequestBody ArticoloDto dto) {
        return service.crea(dto);
    }

    @PutMapping("/{id}")
    public ArticoloDto aggiorna(@PathVariable Long id, @Valid @RequestBody ArticoloDto dto) {
        return service.aggiorna(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(@PathVariable Long id) {
        service.elimina(id);
    }
}
