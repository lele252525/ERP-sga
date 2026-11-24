package it.sga.vendite;

import it.sga.fatturazione.FatturaDto;
import it.sga.vendite.VenditeDto.DaDdt;
import it.sga.vendite.VenditeDto.DaOrdini;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Bozze di fattura generate da DDT e ordini: appartengono al modulo Fatturazione. */
@RestController
@RequestMapping("/api/fatture")
public class FatturaDaDocumentiController {

    private final FatturazioneDocumentiService service;

    public FatturaDaDocumentiController(FatturazioneDocumentiService service) {
        this.service = service;
    }

    /** Fattura differita (TD24) dai DDT emessi dello stesso cliente e dello stesso mese. */
    @PostMapping("/da-ddt")
    @ResponseStatus(HttpStatus.CREATED)
    public FatturaDto.Dettaglio daDdt(@Valid @RequestBody DaDdt req) {
        return service.daDdt(req);
    }

    /** Fattura immediata (TD01) con il residuo degli ordini indicati (stesso cliente). */
    @PostMapping("/da-ordini")
    @ResponseStatus(HttpStatus.CREATED)
    public FatturaDto.Dettaglio daOrdini(@Valid @RequestBody DaOrdini req) {
        return service.daOrdini(req);
    }
}
