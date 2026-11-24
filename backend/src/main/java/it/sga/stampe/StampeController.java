package it.sga.stampe;

import it.sga.stampe.StampeService.FilePdf;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/**
 * Stampe PDF dei documenti. Ogni percorso sta sotto quello del documento, quindi vale lo stesso
 * permesso di consultazione (es. chi vede i DDT ne può stampare il PDF).
 * <p>
 * Il PDF si apre nel browser ({@code inline}); con {@code ?scarica=true} si scarica come file.
 */
@RestController
public class StampeController {

    private final StampeService service;

    public StampeController(StampeService service) {
        this.service = service;
    }

    @GetMapping("/api/offerte/{id}/pdf")
    public ResponseEntity<byte[]> offerta(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean scarica) {
        return risposta(service.offerta(id), scarica);
    }

    @GetMapping("/api/ordini-clienti/{id}/pdf")
    public ResponseEntity<byte[]> ordine(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean scarica) {
        return risposta(service.ordine(id), scarica);
    }

    @GetMapping("/api/ddt/{id}/pdf")
    public ResponseEntity<byte[]> ddt(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean scarica) {
        return risposta(service.ddt(id), scarica);
    }

    @GetMapping("/api/fatture/{id}/pdf")
    public ResponseEntity<byte[]> fattura(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean scarica) {
        return risposta(service.fattura(id), scarica);
    }

    private static ResponseEntity<byte[]> risposta(FilePdf file, boolean scarica) {
        var disposizione = (scarica ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(file.nome(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposizione.toString())
                .cacheControl(CacheControl.noStore())
                .body(file.contenuto());
    }
}
