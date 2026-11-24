package it.sga.contabilita;

import it.sga.contabilita.ContabilitaDto.BilancioVerifica;
import it.sga.contabilita.ContabilitaDto.ContoDto;
import it.sga.contabilita.ContabilitaDto.LiquidazioneIva;
import it.sga.contabilita.ContabilitaDto.NuovaRegistrazione;
import it.sga.contabilita.ContabilitaDto.RegistrazioneDto;
import it.sga.contabilita.ContabilitaDto.RegistroIvaDto;
import it.sga.contabilita.Enums.CausaleContabile;
import it.sga.contabilita.Enums.Periodicita;
import it.sga.contabilita.Enums.RegistroIva;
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

import static org.springframework.format.annotation.DateTimeFormat.ISO.DATE;

@RestController
@RequestMapping("/api/contabilita")
public class ContabilitaController {

    private final ContabilitaService service;

    public ContabilitaController(ContabilitaService service) {
        this.service = service;
    }

    @GetMapping("/conti")
    public List<ContoDto> conti() {
        return service.conti();
    }

    @PostMapping("/conti")
    @ResponseStatus(HttpStatus.CREATED)
    public ContoDto creaConto(@Valid @RequestBody ContoDto dto) {
        return service.salvaConto(null, dto);
    }

    @PutMapping("/conti/{id}")
    public ContoDto aggiornaConto(@PathVariable Long id, @Valid @RequestBody ContoDto dto) {
        return service.salvaConto(id, dto);
    }

    @GetMapping("/registrazioni")
    public List<RegistrazioneDto> registrazioni(@RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate dal,
                                                @RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate al,
                                                @RequestParam(required = false) CausaleContabile causale) {
        return service.registrazioni(dal, al, causale);
    }

    @GetMapping("/registrazioni/{id}")
    public RegistrazioneDto registrazione(@PathVariable Long id) {
        return service.dettaglio(id);
    }

    @PostMapping("/registrazioni")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrazioneDto registra(@Valid @RequestBody NuovaRegistrazione req) {
        return service.registraLibera(req);
    }

    @DeleteMapping("/registrazioni/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(@PathVariable Long id) {
        service.elimina(id);
    }

    @GetMapping("/bilancio-verifica")
    public BilancioVerifica bilancio(@RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate dal,
                                     @RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate al) {
        return service.bilancioVerifica(dal, al);
    }

    @GetMapping("/registri-iva/{registro}")
    public RegistroIvaDto registroIva(@PathVariable RegistroIva registro,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate dal,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate al) {
        return service.registroIva(registro, dal, al);
    }

    @GetMapping("/liquidazione-iva")
    public LiquidazioneIva liquidazione(@RequestParam int anno,
                                        @RequestParam(defaultValue = "MENSILE") Periodicita periodicita) {
        return service.liquidazioneIva(anno, periodicita);
    }
}
