package it.sga.sicurezza;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** Sessione aperta al login. Del token si conserva solo l'hash SHA-256. */
@Getter
@Setter
@Entity
@Table(name = "sessione")
public class Sessione {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "utente_id", nullable = false, updatable = false)
    private Utente utente;

    @Column(nullable = false, updatable = false, length = 64)
    private String tokenHash;

    @Column(nullable = false, updatable = false)
    private Instant creataIl;

    @Column(nullable = false)
    private Instant scadeIl;

    @Column(nullable = false)
    private Instant ultimoUso;

    private Instant revocataIl;
    private String indirizzoIp;
    private String userAgent;

    public boolean isValida(Instant adesso) {
        return revocataIl == null && scadeIl.isAfter(adesso);
    }
}
