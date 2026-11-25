package it.sga.anagrafiche;

import it.sga.anagrafiche.UnitaMisuraDto.Conversione;
import it.sga.anagrafiche.UnitaMisuraDto.ConversioneArticolo;
import it.sga.anagrafiche.UnitaMisuraDto.ConversioniArticolo;
import it.sga.anagrafiche.UnitaMisuraDto.Unita;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Unità di misura, conversioni generali e conversioni proprie degli articoli. */
@RestController
public class UnitaMisuraController {

    private final UnitaMisuraService service;
    private final ArticoloService articoli;

    public UnitaMisuraController(UnitaMisuraService service, ArticoloService articoli) {
        this.service = service;
        this.articoli = articoli;
    }

    @GetMapping("/api/unita-misura")
    public List<Unita> elenco() {
        return service.elenco();
    }

    @PostMapping("/api/unita-misura")
    @ResponseStatus(HttpStatus.CREATED)
    public Unita crea(@Valid @RequestBody Unita dto) {
        return service.salva(null, dto);
    }

    @PutMapping("/api/unita-misura/{id}")
    public Unita aggiorna(@PathVariable Long id, @Valid @RequestBody Unita dto) {
        return service.salva(id, dto);
    }

    @DeleteMapping("/api/unita-misura/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(@PathVariable Long id) {
        service.elimina(id);
    }

    @GetMapping("/api/unita-misura/conversioni")
    public List<Conversione> conversioni() {
        return service.conversioni();
    }

    /** Sostituisce tutte le conversioni generali. */
    @PutMapping("/api/unita-misura/conversioni")
    public List<Conversione> salvaConversioni(@RequestBody List<@Valid Conversione> conversioni) {
        return service.salvaConversioni(conversioni);
    }

    @GetMapping("/api/articoli/{id}/conversioni")
    public ConversioniArticolo conversioniArticolo(@PathVariable Long id) {
        return service.conversioniArticolo(articoli.trova(id));
    }

    /** Sostituisce le conversioni proprie dell'articolo. */
    @PutMapping("/api/articoli/{id}/conversioni")
    public ConversioniArticolo salvaConversioniArticolo(@PathVariable Long id,
                                                        @RequestBody List<@Valid ConversioneArticolo> conversioni) {
        return service.salvaConversioniArticolo(articoli.trova(id), conversioni);
    }
}
