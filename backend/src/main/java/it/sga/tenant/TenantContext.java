package it.sga.tenant;

import java.util.function.Supplier;

/**
 * Tenant della richiesta corrente.
 * Valorizzato da {@link TenantFilter} e letto da Hibernate tramite {@link TenantIdentifierResolver}.
 */
public final class TenantContext {

    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static String get() {
        return CURRENT.get();
    }

    public static String require() {
        String tenant = CURRENT.get();
        if (tenant == null) {
            throw new IllegalStateException("Nessun tenant associato alla richiesta corrente");
        }
        return tenant;
    }

    public static void set(String tenant) {
        CURRENT.set(tenant);
    }

    public static void clear() {
        CURRENT.remove();
    }

    /** Esegue un'operazione "come" un determinato tenant, ripristinando poi il precedente. */
    public static <T> T callAs(String tenant, Supplier<T> operazione) {
        String precedente = CURRENT.get();
        CURRENT.set(tenant);
        try {
            return operazione.get();
        } finally {
            if (precedente == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(precedente);
            }
        }
    }

    public static void runAs(String tenant, Runnable operazione) {
        callAs(tenant, () -> {
            operazione.run();
            return null;
        });
    }
}
