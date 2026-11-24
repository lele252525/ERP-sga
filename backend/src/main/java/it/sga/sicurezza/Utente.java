package it.sga.sicurezza;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Account di accesso. Non appartiene a un'azienda: le aziende a cui è abilitato,
 * con il ruolo in ciascuna, sono in {@link #getAccessi()}.
 */
@Getter
@Setter
@Entity
@Table(name = "utente")
public class Utente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private String username;
    private String nome;
    private String cognome;
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    private boolean superAmministratore;
    private boolean attivo = true;
    private boolean deveCambiarePassword = true;
    private Instant passwordModificataIl;
    private int tentativiFalliti;
    private Instant bloccatoFino;
    private Instant ultimoAccesso;

    @OneToMany(mappedBy = "utente", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("tenantId")
    private List<UtenteAzienda> accessi = new ArrayList<>();

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    @Column(updatable = false)
    private String createdBy;
    private String updatedBy;

    @Version
    @Column(nullable = false)
    private Integer version;

    public Optional<UtenteAzienda> accesso(String tenantId) {
        return accessi.stream().filter(a -> a.getTenantId().equals(tenantId)).findFirst();
    }

    public void abilita(String tenantId, Ruolo ruolo) {
        accesso(tenantId).ifPresentOrElse(a -> a.setRuolo(ruolo), () -> {
            var a = new UtenteAzienda();
            a.setUtente(this);
            a.setTenantId(tenantId);
            a.setRuolo(ruolo);
            accessi.add(a);
        });
    }

    public void revoca(String tenantId) {
        accessi.removeIf(a -> a.getTenantId().equals(tenantId));
    }

    public boolean isBloccato(Instant adesso) {
        return bloccatoFino != null && bloccatoFino.isAfter(adesso);
    }

    public String getNomeCompleto() {
        var completo = ((nome == null ? "" : nome) + " " + (cognome == null ? "" : cognome)).trim();
        return completo.isEmpty() ? username : completo;
    }

    @PrePersist
    void allaCreazione() {
        createdBy = Sicurezza.usernameCorrente();
        updatedBy = createdBy;
    }

    @PreUpdate
    void allaModifica() {
        updatedBy = Sicurezza.usernameCorrente();
    }
}
