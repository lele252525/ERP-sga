package it.sga.common;

import it.sga.tenant.TenantContext;
import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import org.hibernate.annotations.TenantId;

/**
 * Base di tutte le entità di dominio appartenenti a un tenant.
 * <p>
 * {@link TenantId} fa sì che Hibernate:
 * <ul>
 *   <li>valorizzi automaticamente {@code tenant_id} in inserimento con il tenant corrente;</li>
 *   <li>aggiunga il filtro {@code tenant_id = ?} a tutte le query JPQL/Criteria.</li>
 * </ul>
 * Le query native NON sono filtrate: vanno evitate o filtrate a mano.
 */
@Getter
@MappedSuperclass
public abstract class TenantOwnedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private String tenantId;

    /** Difesa in profondità: verifica che l'entità caricata appartenga al tenant corrente. */
    public boolean isDelTenantCorrente() {
        return tenantId != null && tenantId.equals(TenantContext.get());
    }
}
