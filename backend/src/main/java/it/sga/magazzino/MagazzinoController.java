package it.sga.magazzino;

import it.sga.magazzino.MagazzinoDto.DepositoDto;
import it.sga.magazzino.MagazzinoDto.Differenza;
import it.sga.magazzino.MagazzinoDto.Giacenza;
import it.sga.magazzino.MagazzinoDto.Impegno;
import it.sga.magazzino.MagazzinoDto.Inventario;
import it.sga.magazzino.MagazzinoDto.Movimento;
import it.sga.magazzino.MagazzinoDto.NuovoMovimento;
import it.sga.magazzino.MagazzinoDto.Storno;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/magazzino")
public class MagazzinoController {

    private final MagazzinoService service;

    public MagazzinoController(MagazzinoService service) {
        this.service = service;
    }

    @GetMapping("/depositi")
    public List<DepositoDto> depositi() {
        return service.depositi();
    }

    @PostMapping("/depositi")
    @ResponseStatus(HttpStatus.CREATED)
    public DepositoDto creaDeposito(@Valid @RequestBody DepositoDto dto) {
        return service.salvaDeposito(null, dto);
    }

    @PutMapping("/depositi/{id}")
    public DepositoDto aggiornaDeposito(@PathVariable Long id, @Valid @RequestBody DepositoDto dto) {
        return service.salvaDeposito(id, dto);
    }

    @GetMapping("/movimenti")
    public List<Movimento> movimenti(@RequestParam(required = false) Long articoloId,
                                     @RequestParam(required = false) Long depositoId,
                                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dal,
                                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate al) {
        return service.movimenti(articoloId, depositoId, dal, al);
    }

    @PostMapping("/movimenti")
    @ResponseStatus(HttpStatus.CREATED)
    public Movimento registra(@Valid @RequestBody NuovoMovimento req) {
        return service.registraManuale(req);
    }

    /** Storna un movimento manuale: restituisce il movimento di storno. */
    @PostMapping("/movimenti/{id}/storno")
    @ResponseStatus(HttpStatus.CREATED)
    public Movimento storna(@PathVariable Long id, @Valid @RequestBody(required = false) Storno req) {
        return service.stornaManuale(id, req == null ? null : req.note());
    }

    /**
     * Compatibilità: i movimenti non si cancellano più, questa chiamata registra lo storno.
     * Usare {@code POST /movimenti/{id}/storno}.
     */
    @Deprecated
    @DeleteMapping("/movimenti/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(@PathVariable Long id) {
        service.stornaManuale(id, null);
    }

    @GetMapping("/giacenze")
    public List<Giacenza> giacenze(@RequestParam(required = false) Long depositoId,
                                   @RequestParam(defaultValue = "false") boolean soloSottoScorta,
                                   @RequestParam(required = false) String q) {
        return service.giacenze(depositoId, soloSottoScorta, q);
    }

    /** Impegni per articolo e deposito (ordini clienti aperti, ordini di produzione in bozza). */
    @GetMapping("/impegni")
    public List<Impegno> impegni(@RequestParam(required = false) Long articoloId,
                                 @RequestParam(required = false) Long depositoId) {
        return service.impegni(articoloId, depositoId);
    }

    /** Controllo di coerenza: saldi e valori che non coincidono con i movimenti (attesa: lista vuota). */
    @GetMapping("/riconciliazione")
    public List<Differenza> riconciliazione() {
        return service.riconciliazione();
    }

    @PostMapping("/inventario")
    public List<Movimento> inventario(@Valid @RequestBody Inventario req) {
        return service.registraInventario(req);
    }
}
