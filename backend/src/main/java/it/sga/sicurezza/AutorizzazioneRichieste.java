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
 * Autorizza le richieste {@code /api/**} con la matrice {@link Permessi} e le {@link Licenze}:
 * <ul>
 *   <li>{@code /api/auth/**}: qualunque utente autenticato;</li>
 *   <li>{@code /api/admin/**}: solo super-amministratore;</li>
 *   <li>tutto il resto: il modulo deve essere attivo per l'azienda della richiesta e il ruolo
 *       dell'utente deve concedere almeno LETTURA (GET, HEAD) o SCRITTURA (altri metodi).
 *       Un percorso senza modulo è rifiutato.</li>
 * </ul>
 */
public class AutorizzazioneRichieste implements AuthorizationManager<RequestAuthorizationContext> {

    /** Attributo della richiesta valorizzato quando il rifiuto dipende dalla licenza del modulo. */
    static final String MODULO_NON_ATTIVO = "sga.moduloNonAttivo";

    private static final AuthorizationDecision CONCESSO = new AuthorizationDecision(true);
    private static final AuthorizationDecision NEGATO = new AuthorizationDecision(false);

    private final Licenze licenze;

    public AutorizzazioneRichieste(Licenze licenze) {
        this.licenze = licenze;
    }

    @Override
    public AuthorizationResult authorize(Supplier<? extends Authentication> autenticazione,
                                         RequestAuthorizationContext contesto) {
        var auth = autenticazione.get();
        if (auth == null || !(auth.getPrincipal() instanceof UtenteAutenticato utente)) {
            return NEGATO;
        }
        return consentito(utente, contesto.getRequest(), TenantContext.get()) ? CONCESSO : NEGATO;
    }

    boolean consentito(UtenteAutenticato utente, HttpServletRequest request, String tenant) {
        String path = AutenticazioneFilter.percorso(request);
        if (path.startsWith("/api/auth/")) {
            return true;
        }
        if (path.startsWith("/api/admin/")) {
            return utente.superAmministratore();
        }
        var modulo = Modulo.daPercorso(path);
        if (modulo.isEmpty()) {
            return false;
        }
        if (!licenze.utilizzabile(tenant, modulo.get())) {
            request.setAttribute(MODULO_NON_ATTIVO, modulo.get());
            return false;
        }
        return Permessi.consente(utente.ruoloIn(tenant), modulo.get(), livelloRichiesto(request));
    }

    static Livello livelloRichiesto(HttpServletRequest request) {
        String metodo = request.getMethod();
        return "GET".equalsIgnoreCase(metodo) || "HEAD".equalsIgnoreCase(metodo) ? Livello.LETTURA : Livello.SCRITTURA;
    }
}
