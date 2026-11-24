package it.sga.sicurezza;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/** Abilitazione di un utente a un'azienda, con il ruolo che vi ricopre. */
@Getter
@Setter
@Entity
@Table(name = "utente_azienda")
public class UtenteAzienda {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "utente_id", nullable = false, updatable = false)
    private Utente utente;

    /** Codice dell'azienda (tenant). Non è un @TenantId: la tabella si legge per tutte le aziende. */
    @Column(nullable = false, updatable = false)
    private String tenantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Ruolo ruolo;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
