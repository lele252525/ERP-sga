package it.sga.sicurezza;

import it.sga.common.CodiceErrore;
import it.sga.common.RispostaProblema;
import it.sga.tenant.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;

import java.io.IOException;

/** Risposte 401 e 403 della catena di sicurezza, con messaggi che spiegano cosa manca. */
final class RisposteSicurezza {

    private RisposteSicurezza() {
    }

    static void nonAutenticato(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex)
            throws IOException {
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        RispostaProblema.scrivi(response, 401, CodiceErrore.NON_AUTENTICATO, "Accesso richiesto",
                "Devi accedere per usare questa funzione.");
    }

    static void permessoNegato(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex)
            throws IOException {
        if (request.getAttribute(AutorizzazioneRichieste.MODULO_NON_ATTIVO) instanceof Modulo modulo) {
            RispostaProblema.scrivi(response, 403, CodiceErrore.MODULO_NON_ATTIVO, "Modulo non attivo",
                    "Il modulo " + modulo.getDescrizione() + " non è attivo per questa azienda.");
            return;
        }
        RispostaProblema.scrivi(response, 403, CodiceErrore.PERMESSO_NEGATO, "Permesso negato", motivo(request));
    }

    static String motivo(HttpServletRequest request) {
        String path = AutenticazioneFilter.percorso(request);
        if (path.startsWith("/api/admin/")) {
            return "Operazione riservata al super-amministratore.";
        }
        var modulo = Modulo.daPercorso(path);
        if (modulo.isEmpty()) {
            return "Operazione non consentita.";
        }
        var ruolo = Sicurezza.utenteCorrente().map(u -> u.ruoloIn(TenantContext.get())).orElse(null);
        if (ruolo == null) {
            return "Non hai accesso a questa sezione.";
        }
        var livello = Permessi.livello(ruolo, modulo.get());
        return livello == Livello.LETTURA
                ? "Il ruolo " + ruolo.getDescrizione() + " consente solo la consultazione di: "
                        + modulo.get().getDescrizione() + "."
                : "Il ruolo " + ruolo.getDescrizione() + " non dà accesso a: " + modulo.get().getDescrizione() + ".";
    }
}
