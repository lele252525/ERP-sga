package it.sga.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Proprietà applicative "sga.*" (vedi application*.yml).
 * Ogni ambiente (dev / test / prod) le sovrascrive nel proprio file di profilo.
 */
@ConfigurationProperties(prefix = "sga")
public record SgaProperties(Tenant tenant, Cors cors, Magazzino magazzino, Sdi sdi) {

    public record Tenant(String header, String defaultTenant) {
        public boolean hasDefault() {
            return defaultTenant != null && !defaultTenant.isBlank();
        }
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Magazzino(boolean consentiGiacenzaNegativa) {
    }

    public record Sdi(String canale, String cartellaOutput, String idTrasmittente) {
    }
}
