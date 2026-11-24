package it.sga.sicurezza;

import it.sga.sicurezza.SicurezzaDto.CambioPassword;
import it.sga.sicurezza.SicurezzaDto.EsitoLogin;
import it.sga.sicurezza.SicurezzaDto.Login;
import it.sga.sicurezza.SicurezzaDto.Profilo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Accesso. Non richiede l'header dell'azienda.
 * <p>
 * Flusso per qualunque client: {@code POST /api/auth/login} → token; poi ogni richiesta con
 * {@code Authorization: Bearer <token>} e, per i dati di un'azienda, {@code X-Tenant-ID}.
 * Se {@code deveCambiarePassword} è vero, tutte le altre API rispondono 403
 * {@code CAMBIO_PASSWORD_RICHIESTO} finché non si chiama {@code /api/auth/cambio-password}.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AutenticazioneService service;

    public AuthController(AutenticazioneService service) {
        this.service = service;
    }

    @PostMapping("/login")
    public EsitoLogin login(@Valid @RequestBody Login login, HttpServletRequest request) {
        return service.login(login.username(), login.password(), request.getRemoteAddr(),
                request.getHeader(HttpHeaders.USER_AGENT));
    }

    /** Chiude la sessione corrente: il token non è più valido. */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request) {
        service.logout(Sicurezza.richiediUtente(), request.getRemoteAddr());
    }

    /** Profilo dell'utente collegato, con le aziende accessibili e i permessi per modulo. */
    @GetMapping("/me")
    public Profilo me() {
        return service.profilo(Sicurezza.richiediUtente().id());
    }

    /** Cambia la password; le altre sessioni dell'utente vengono chiuse, quella in uso resta valida. */
    @PostMapping("/cambio-password")
    public Profilo cambioPassword(@Valid @RequestBody CambioPassword dto, HttpServletRequest request) {
        return service.cambiaPassword(Sicurezza.richiediUtente(), dto.passwordAttuale(), dto.nuovaPassword(),
                request.getRemoteAddr());
    }
}
