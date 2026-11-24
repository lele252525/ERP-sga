package it.sga.contabilita;

import it.sga.contabilita.ContabilitaDto.FatturaAcquisto;
import it.sga.contabilita.ContabilitaDto.NuovaFatturaAcquisto;
import it.sga.contabilita.ContabilitaDto.NuovoMovimentoPrimaNota;
import it.sga.contabilita.ContabilitaDto.Pagamento;
import it.sga.contabilita.ContabilitaDto.PrimaNota;
import it.sga.contabilita.ContabilitaDto.RegistrazioneDto;
import it.sga.contabilita.ContabilitaDto.SaldoLiquidita;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

import static org.springframework.format.annotation.DateTimeFormat.ISO.DATE;

@RestController
@RequestMapping("/api/prima-nota")
public class PrimaNotaController {

    private final PrimaNotaService service;

    public PrimaNotaController(PrimaNotaService service) {
        this.service = service;
    }

    @GetMapping
    public PrimaNota primaNota(@RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate dal,
                               @RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate al,
                               @RequestParam(required = false) Long contoId) {
        return service.primaNota(dal, al, contoId);
    }

    @PostMapping("/movimenti")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrazioneDto movimento(@Valid @RequestBody NuovoMovimentoPrimaNota req) {
        return service.registraMovimento(req);
    }

    @GetMapping("/saldi")
    public List<SaldoLiquidita> saldi() {
        return service.saldiLiquidita();
    }

    @GetMapping("/fatture-acquisto")
    public List<FatturaAcquisto> fattureAcquisto(@RequestParam(defaultValue = "false") boolean soloDaPagare) {
        return service.fattureAcquisto(soloDaPagare);
    }

    @PostMapping("/fatture-acquisto")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrazioneDto registraFatturaAcquisto(@Valid @RequestBody NuovaFatturaAcquisto req) {
        return service.registraFatturaAcquisto(req);
    }

    @PostMapping("/fatture-acquisto/{registrazioneId}/pagamenti")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrazioneDto pagamento(@PathVariable Long registrazioneId, @Valid @RequestBody Pagamento req) {
        return service.registraPagamento(registrazioneId, req);
    }
}
