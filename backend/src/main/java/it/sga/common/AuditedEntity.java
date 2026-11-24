package it.sga.common;

import it.sga.sicurezza.Sicurezza;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Version;
import lombok.Getter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/**
 * Entità di tenant con data e autore di creazione/modifica e versione per il lock ottimistico.
 * L'autore è il nome utente collegato ({@code "sistema"} per le operazioni senza utente).
 */
@Getter
@MappedSuperclass
public abstract class AuditedEntity extends TenantOwnedEntity {

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "created_by", updatable = false)
    private String createdBy;

    @Column(name = "updated_by")
    private String updatedBy;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    @PrePersist
    void registraCreazione() {
        createdBy = Sicurezza.usernameCorrente();
        updatedBy = createdBy;
    }

    @PreUpdate
    void registraModifica() {
        updatedBy = Sicurezza.usernameCorrente();
    }
}
