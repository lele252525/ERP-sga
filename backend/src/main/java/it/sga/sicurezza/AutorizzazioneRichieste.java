package it.sga.sicurezza;

import it.sga.tenant.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import java.util.function.Supplier;

/**
 * Autorizza le richieste {@code /api/**} con la matrice {@link Permessi}:
 * <ul>
 *   <li>{@code /api/auth/**}: qualunque utente autenticato;</li>
 *   <li>{@code /api/admin/**}: solo super-amministratore;</li>
 *   <li>tutto il resto: il ruolo dell'utente nell'azienda della richiesta deve concedere sul modulo
 *       almeno LETTURA (GET, HEAD) o SCRITTURA (altri metodi). Un percorso senza modulo è rifiutato.</li>
 * </ul>
 */
public class AutorizzazioneRichieste implements AuthorizationManager<RequestAuthorizationContext> {

    private static final AuthorizationDecision CONCESSO = new AuthorizationDecision(true);
    private static final AuthorizationDecision NEGATO = new AuthorizationDecision(false);

    @Override
    public AuthorizationResult authorize(Supplier<? extends Authentication> autenticazione,
                                         RequestAuthorizationContext contesto) {
        var auth = autenticazione.get();
        if (auth == null || !(auth.getPrincipal() instanceof UtenteAutenticato utente)) {
            return NEGATO;
        }
        return consentito(utente, contesto.getRequest(), TenantContext.get()) ? CONCESSO : NEGATO;
    }

    static boolean consentito(UtenteAutenticato utente, HttpServletRequest request, String tenant) {
        String path = AutenticazioneFilter.percorso(request);
        if (path.startsWith("/api/auth/")) {
            return true;
        }
        if (path.startsWith("/api/admin/")) {
            return utente.superAmministratore();
        }
        var modulo = Modulo.daPercorso(path);
        return modulo.isPresent()
                && Permessi.consente(utente.ruoloIn(tenant), modulo.get(), livelloRichiesto(request));
    }

    static Livello livelloRichiesto(HttpServletRequest request) {
        String metodo = request.getMethod();
        return "GET".equalsIgnoreCase(metodo) || "HEAD".equalsIgnoreCase(metodo) ? Livello.LETTURA : Livello.SCRITTURA;
    }
}
