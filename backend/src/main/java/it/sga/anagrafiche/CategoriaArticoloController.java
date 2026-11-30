package it.sga.anagrafiche;

import it.sga.anagrafiche.CategoriaArticoloDto.Categoria;
import it.sga.anagrafiche.CategoriaArticoloDto.Nodo;
import it.sga.anagrafiche.CategoriaArticoloDto.Voce;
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

/** Categorie degli articoli ad albero: macro categorie e categorie. Permessi del modulo Articoli. */
@RestController
@RequestMapping("/api/categorie-articoli")
public class CategoriaArticoloController {

    private final CategoriaArticoloService service;

    public CategoriaArticoloController(CategoriaArticoloService service) {
        this.service = service;
    }

    /** Albero: macro categorie con le loro sottocategorie e il numero di articoli. */
    @GetMapping
    public List<Nodo> albero(@RequestParam(defaultValue = "false") boolean soloAttive) {
        return service.albero(soloAttive);
    }

    /** Elenco piatto in ordine di albero, con il percorso: per scegliere la categoria di un articolo. */
    @GetMapping("/elenco")
    public List<Voce> elenco(@RequestParam(defaultValue = "false") boolean soloAttive) {
        return service.elenco(soloAttive);
    }

    @GetMapping("/{id}")
    public Categoria dettaglio(@PathVariable Long id) {
        return service.dettaglio(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Categoria crea(@Valid @RequestBody Categoria dto) {
        return service.crea(dto);
    }

    /** Modifica; cambiando {@code padreId} si sposta la categoria con tutto il suo ramo. */
    @PutMapping("/{id}")
    public Categoria aggiorna(@PathVariable Long id, @Valid @RequestBody Categoria dto) {
        return service.aggiorna(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(@PathVariable Long id) {
        service.elimina(id);
    }
}
