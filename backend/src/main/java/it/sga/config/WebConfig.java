package it.sga.config;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.util.List;

@Configuration
public class WebConfig {

    /**
     * CORS come filtro servlet con la precedenza più alta: viene eseguito prima di
     * {@link it.sga.tenant.TenantFilter}, quindi anche le risposte d'errore del filtro
     * (400/403 sul tenant) hanno gli header CORS e il browser può leggerle.
     * Origini ammesse: {@code sga.cors.allowed-origins} (vuoto = nessuna chiamata cross-origin).
     */
    @Bean
    public FilterRegistrationBean<CorsFilter> corsFilter(SgaProperties properties) {
        var source = new UrlBasedCorsConfigurationSource();
        var origins = originiAmmesse(properties);
        if (!origins.isEmpty()) {
            var config = new CorsConfiguration();
            config.setAllowedOrigins(origins);
            config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
            config.addAllowedHeader(CorsConfiguration.ALL);
            config.addExposedHeader("Content-Disposition");
            config.setMaxAge(3600L);
            source.registerCorsConfiguration("/api/**", config);
        }
        var registration = new FilterRegistrationBean<>(new CorsFilter(source));
        registration.setName("corsFilter");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    static List<String> originiAmmesse(SgaProperties properties) {
        var cors = properties.cors();
        if (cors == null || cors.allowedOrigins() == null) {
            return List.of();
        }
        return cors.allowedOrigins().stream()
                .map(String::trim)
                .filter(o -> !o.isEmpty())
                .toList();
    }
}
