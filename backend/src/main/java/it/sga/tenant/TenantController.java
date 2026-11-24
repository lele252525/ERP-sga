package it.sga.tenant;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

/**
 * API di amministrazione dei tenant e profilo dell'azienda corrente.
 * <p>
 * Le API {@code /api/admin/**} sono riservate al super-amministratore
 * (vedi {@link it.sga.sicurezza.AutorizzazioneRichieste}).
 */
@RestController
public class TenantController {

    private final TenantService service;
    private final LogoAzienda logo;

    public TenantController(TenantService service, LogoAzienda logo) {
        this.logo = logo;
        this.service = service;
    }

    @GetMapping("/api/admin/tenants")
    public List<TenantDto> elenco() {
        return service.elenco();
    }

    @PostMapping("/api/admin/tenants")
    @ResponseStatus(HttpStatus.CREATED)
    public TenantDto crea(@Valid @RequestBody TenantDto dto) {
        return service.crea(dto);
    }

    @PutMapping("/api/admin/tenants/{id}")
    public TenantDto aggiorna(@PathVariable String id, @Valid @RequestBody TenantDto dto) {
        return service.aggiorna(id, dto);
    }

    /** Profilo dell'azienda su cui si sta operando (header X-Tenant-ID). */
    @GetMapping("/api/azienda")
    public TenantDto azienda() {
        return TenantDto.from(service.corrente());
    }

    @PutMapping("/api/azienda")
    public TenantDto aggiornaAzienda(@Valid @RequestBody TenantDto dto) {
        return service.aggiorna(TenantContext.require(), dto);
    }

    /** Logo per le stampe: l'immagine (PNG o JPEG), oppure 204 se non è stato caricato. */
    @GetMapping("/api/azienda/logo")
    public ResponseEntity<byte[]> logo() {
        return logo.leggi()
                .map(l -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(l.tipo()))
                        .cacheControl(CacheControl.noCache())
                        .body(l.contenuto()))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    /** Carica o sostituisce il logo: corpo della richiesta = file PNG o JPEG (max 1 MB). */
    @PutMapping(value = "/api/azienda/logo", consumes = {MediaType.IMAGE_PNG_VALUE, MediaType.IMAGE_JPEG_VALUE})
    public InfoLogo caricaLogo(HttpServletRequest request) throws IOException {
        var l = logo.salva(request.getInputStream());
        return new InfoLogo(l.tipo(), l.contenuto().length, l.larghezza(), l.altezza());
    }

    @DeleteMapping("/api/azienda/logo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminaLogo() {
        logo.elimina();
    }

    /** Dimensione in byte, misure in pixel. */
    public record InfoLogo(String tipo, int dimensione, int larghezza, int altezza) {
    }
}
