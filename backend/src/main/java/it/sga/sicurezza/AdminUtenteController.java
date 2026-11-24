package it.sga.sicurezza;

import it.sga.common.Pagina;
import it.sga.sicurezza.SicurezzaDto.CredenzialiProvvisorie;
import it.sga.sicurezza.SicurezzaDto.ModificaUtenteAdmin;
import it.sga.sicurezza.SicurezzaDto.NuovoUtenteAdmin;
import it.sga.sicurezza.SicurezzaDto.UtenteAdmin;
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

/** Gestione di tutti gli utenti e dei loro accessi alle aziende: solo super-amministratore. */
@RestController
@RequestMapping("/api/admin")
public class AdminUtenteController {

    private final UtenteService service;
    private final RegistroAttivita registro;

    public AdminUtenteController(UtenteService service, RegistroAttivita registro) {
        this.service = service;
        this.registro = registro;
    }

    @GetMapping("/utenti")
    public List<UtenteAdmin> elenco() {
        return service.elencoAdmin();
    }

    @GetMapping("/utenti/{id}")
    public UtenteAdmin dettaglio(@PathVariable Long id) {
        return service.dettaglioAdmin(id);
    }

    @PostMapping("/utenti")
    @ResponseStatus(HttpStatus.CREATED)
    public CredenzialiProvvisorie<UtenteAdmin> crea(@Valid @RequestBody NuovoUtenteAdmin dto) {
        return service.creaAdmin(dto);
    }

    @PutMapping("/utenti/{id}")
    public UtenteAdmin aggiorna(@PathVariable Long id, @Valid @RequestBody ModificaUtenteAdmin dto) {
        return service.aggiornaAdmin(id, dto);
    }

    @PostMapping("/utenti/{id}/reset-password")
    public CredenzialiProvvisorie<UtenteAdmin> resetPassword(@PathVariable Long id) {
        return service.reimpostaPasswordAdmin(id);
    }

    @PostMapping("/utenti/{id}/sblocca")
    public UtenteAdmin sblocca(@PathVariable Long id) {
        return service.sbloccaAdmin(id);
    }

    @DeleteMapping("/utenti/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(@PathVariable Long id) {
        service.eliminaAdmin(id);
    }

    /** Registro di tutte le aziende, compresi i login (che non appartengono a un'azienda). */
    @GetMapping("/registro-attivita")
    public Pagina<RegistroAttivita.Voce> registro(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) RegistroAttivita.Azione azione,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate da,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate a,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "50") int dimensione) {
        return registro.cerca(null, username, azione, da, a, pagina, dimensione);
    }
}
