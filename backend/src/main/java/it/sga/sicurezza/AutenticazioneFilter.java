package it.sga.sicurezza;

import it.sga.common.CodiceErrore;
import it.sga.common.RispostaProblema;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Riconosce l'utente dal token {@code Authorization: Bearer <token>}.
 * <ul>
 *   <li>senza header la richiesta prosegue anonima: l'autorizzazione risponderà 401 {@code NON_AUTENTICATO};</li>
 *   <li>token scaduto, revocato o sconosciuto: 401 {@code SESSIONE_SCADUTA};</li>
 *   <li>password da cambiare: 403 {@code CAMBIO_PASSWORD_RICHIESTO} su tutto tranne {@code /api/auth/**}.</li>
 * </ul>
 */
public class AutenticazioneFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final AutenticazioneService service;

    public AutenticazioneFilter(AutenticazioneService service) {
        this.service = service;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = percorso(request);
        return !path.startsWith("/api/")
                || path.equals("/api/auth/login")
                || "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || header.isBlank()) {
            chain.doFilter(request, response);
            return;
        }
        if (!header.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            RispostaProblema.scrivi(response, 401, CodiceErrore.NON_AUTENTICATO, "Accesso richiesto",
                    "Intestazione Authorization non valida: usare 'Bearer <token>'.");
            return;
        }
        var utente = service.autentica(header.substring(BEARER.length()).trim());
        if (utente.isEmpty()) {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\"");
            RispostaProblema.scrivi(response, 401, CodiceErrore.SESSIONE_SCADUTA, "Sessione scaduta",
                    "La sessione è scaduta o non è più valida: accedi di nuovo.");
            return;
        }
        var autenticazione = UsernamePasswordAuthenticationToken.authenticated(utente.get(), null,
                List.of(new SimpleGrantedAuthority("ROLE_UTENTE")));
        var contesto = SecurityContextHolder.createEmptyContext();
        contesto.setAuthentication(autenticazione);
        SecurityContextHolder.setContext(contesto);

        if (utente.get().deveCambiarePassword() && !percorso(request).startsWith("/api/auth/")) {
            RispostaProblema.scrivi(response, 403, CodiceErrore.CAMBIO_PASSWORD_RICHIESTO, "Cambio password richiesto",
                    "Devi cambiare la password prima di continuare.");
            return;
        }
        chain.doFilter(request, response);
    }

    static String percorso(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }
}
