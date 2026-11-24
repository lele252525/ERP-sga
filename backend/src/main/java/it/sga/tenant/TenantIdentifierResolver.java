package it.sga.tenant;

import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.hibernate.cfg.MultiTenancySettings;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Collega Hibernate al {@link TenantContext}: ogni sessione JPA viene aperta
 * con il tenant corrente, che Hibernate usa per filtrare/valorizzare le colonne {@code @TenantId}.
 * <p>
 * Senza tenant (es. API di amministrazione) viene restituito un identificativo
 * fittizio: qualunque scrittura su tabelle di tenant fallirebbe per vincolo di FK,
 * e le letture non restituirebbero nulla (fail-safe).
 */
@Component
public class TenantIdentifierResolver implements CurrentTenantIdentifierResolver<String>, HibernatePropertiesCustomizer {

    public static final String NESSUN_TENANT = "__nessun_tenant__";

    @Override
    public String resolveCurrentTenantIdentifier() {
        String tenant = TenantContext.get();
        return tenant != null ? tenant : NESSUN_TENANT;
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return true;
    }

    @Override
    public void customize(Map<String, Object> hibernateProperties) {
        hibernateProperties.put(MultiTenancySettings.MULTI_TENANT_IDENTIFIER_RESOLVER, this);
    }
}
