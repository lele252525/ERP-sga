package it.sga.tenant;

import it.sga.common.CodiceErrore;
import it.sga.common.RispostaProblema;
import it.sga.config.SgaProperties;
import it.sga.sicurezza.Sicurezza;
import it.sga.sicurezza.UtenteAutenticato;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Determina l'azienda (tenant) di ogni richiesta alle API di dominio e verifica che
 * l'utente autenticato vi sia abilitato. Gira nella catena di Spring Security, dopo
 * {@link it.sga.sicurezza.AutenticazioneFilter} e prima dell'autorizzazione.
 * <p>
 * L'azienda è quella dell'header {@code X-Tenant-ID}; senza header si usa l'unica azienda
 * dell'utente, oppure l'azienda predefinita configurata (solo sviluppo) se l'utente vi è abilitato.
 * Non si applica a {@code /api/auth/**} e {@code /api/admin/**}, che non riguardano un'azienda.
 */
public class TenantFilter extends OncePerRequestFilter {

    private final SgaProperties properties;
    private final TenantRepository tenantRepository;

    public TenantFilter(SgaProperties properties, TenantRepository tenantRepository) {
        this.properties = properties;
        this.tenantRepository = tenantRepository;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !path.startsWith("/api/")
                || path.startsWith("/api/admin/")
                || path.startsWith("/api/auth/")
                || "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var utente = Sicurezza.utenteCorrente();
        if (utente.isEmpty()) {
            // Richiesta anonima: la rifiuterà l'autorizzazione con 401
            chain.doFilter(request, response);
            return;
        }
        String tenant = risolviTenant(request, utente.get());
        if (tenant == null) {
            errore(response, 400, CodiceErrore.AZIENDA_MANCANTE,
                    "Header " + properties.tenant().header() + " mancante: specificare l'azienda su cui operare.");
            return;
        }
        // Prima l'abilitazione, poi l'esistenza: chi non è abilitato non scopre quali aziende esistono
        if (utente.get().ruoloIn(tenant) == null) {
            errore(response, 403, CodiceErrore.AZIENDA_NON_ABILITATA,
                    "Non sei abilitato a lavorare sull'azienda '" + tenant + "'.");
            return;
        }
        if (!tenantRepository.existsByIdAndAttivoTrue(tenant)) {
            errore(response, 403, CodiceErrore.AZIENDA_NON_VALIDA, "Azienda '" + tenant + "' inesistente o disattivata.");
            return;
        }
        TenantContext.set(tenant);
        try {
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private String risolviTenant(HttpServletRequest request, UtenteAutenticato utente) {
        String header = request.getHeader(properties.tenant().header());
        if (header != null && !header.isBlank()) {
            return header.trim();
        }
        if (!utente.superAmministratore() && utente.aziende().size() == 1) {
            return utente.aziende().keySet().iterator().next();
        }
        if (properties.tenant().hasDefault() && utente.ruoloIn(properties.tenant().defaultTenant()) != null) {
            return properties.tenant().defaultTenant();
        }
        return null;
    }

    private static void errore(HttpServletResponse response, int status, CodiceErrore codice, String messaggio)
            throws IOException {
        RispostaProblema.scrivi(response, status, codice, "Azienda non valida", messaggio);
    }
}
