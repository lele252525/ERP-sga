package it.sga.sicurezza;

import it.sga.common.Pagina;
import it.sga.sicurezza.SicurezzaDto.CatalogoRuoli;
import it.sga.sicurezza.SicurezzaDto.CredenzialiProvvisorie;
import it.sga.sicurezza.SicurezzaDto.ModificaUtente;
import it.sga.sicurezza.SicurezzaDto.NuovoUtente;
import it.sga.sicurezza.SicurezzaDto.UtenteAziendale;
import it.sga.tenant.TenantContext;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** Utenti e registro attività dell'azienda corrente (modulo UTENTI: solo amministratori). */
@RestController
public class UtenteController {

    private final UtenteService service;
    private final RegistroAttivita registro;

    public UtenteController(UtenteService service, RegistroAttivita registro) {
        this.service = service;
        this.registro = registro;
    }

    /** Ruoli disponibili con i permessi per modulo. */
    @GetMapping("/api/utenti/ruoli")
    public CatalogoRuoli ruoli() {
        return service.catalogo();
    }

    @GetMapping("/api/utenti")
    public List<UtenteAziendale> elenco() {
        return service.elenco();
    }

    @GetMapping("/api/utenti/{id}")
    public UtenteAziendale dettaglio(@PathVariable Long id) {
        return service.dettaglio(id);
    }

    @PostMapping("/api/utenti")
    @ResponseStatus(HttpStatus.CREATED)
    public CredenzialiProvvisorie<UtenteAziendale> crea(@Valid @RequestBody NuovoUtente dto) {
        return service.crea(dto);
    }

    @PutMapping("/api/utenti/{id}")
    public UtenteAziendale aggiorna(@PathVariable Long id, @Valid @RequestBody ModificaUtente dto) {
        return service.aggiorna(id, dto);
    }

    @PostMapping("/api/utenti/{id}/reset-password")
    public CredenzialiProvvisorie<UtenteAziendale> resetPassword(@PathVariable Long id) {
        return service.reimpostaPassword(id);
    }

    @PostMapping("/api/utenti/{id}/sblocca")
    public UtenteAziendale sblocca(@PathVariable Long id) {
        return service.sblocca(id);
    }

    /** Toglie l'accesso all'azienda corrente (l'account resta se lavora anche altrove). */
    @DeleteMapping("/api/utenti/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rimuovi(@PathVariable Long id) {
        service.rimuovi(id);
    }

    /** Accessi e operazioni di modifica nell'azienda corrente, dal più recente. */
    @GetMapping("/api/registro-attivita")
    public Pagina<RegistroAttivita.Voce> registro(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) RegistroAttivita.Azione azione,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate da,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate a,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "50") int dimensione) {
        return registro.cerca(TenantContext.require(), username, azione, da, a, pagina, dimensione);
    }
}
