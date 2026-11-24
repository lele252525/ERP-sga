package it.sga.sicurezza;

import it.sga.sicurezza.RegistroAttivita.Azione;
import it.sga.sicurezza.RegistroAttivita.Evento;
import it.sga.tenant.TenantContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Registra ogni richiesta di modifica (POST, PUT, PATCH, DELETE) di un utente autenticato:
 * chi, su quale azienda, cosa e con quale esito HTTP, anche se rifiutata per permessi.
 * Le richieste di sola lettura non vengono registrate; login e logout li registra il servizio.
 */
public class RegistroOperazioniFilter extends OncePerRequestFilter {

    private final RegistroAttivita registro;

    public RegistroOperazioniFilter(RegistroAttivita registro) {
        this.registro = registro;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = AutenticazioneFilter.percorso(request);
        String metodo = request.getMethod();
        return !path.startsWith("/api/")
                || path.startsWith("/api/auth/")
                || "GET".equalsIgnoreCase(metodo)
                || "HEAD".equalsIgnoreCase(metodo)
                || "OPTIONS".equalsIgnoreCase(metodo);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            chain.doFilter(request, response);
        } finally {
            Sicurezza.utenteCorrente().ifPresent(u -> registro.registra(new Evento(TenantContext.get(), u.id(),
                    u.username(), Azione.OPERAZIONE, request.getMethod(), AutenticazioneFilter.percorso(request),
                    response.getStatus(), null, request.getRemoteAddr())));
        }
    }
}
