package it.sga.tenant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/**
 * Azienda gestita dalla piattaforma. Contiene anche i dati del
 * cedente/prestatore riportati nella fattura elettronica.
 */
@Getter
@Setter
@Entity
@Table(name = "tenant")
public class Tenant {

    @Id
    private String id;

    @Column(nullable = false)
    private String ragioneSociale;
    private String partitaIva;
    private String codiceFiscale;
    @Column(nullable = false)
    private String regimeFiscale = "RF01";
    private String indirizzo;
    private String numeroCivico;
    private String cap;
    private String comune;
    private String provincia;
    @Column(nullable = false)
    private String nazione = "IT";
    private String email;
    private String pec;
    private String telefono;
    private String iban;
    private boolean attivo = true;

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(nullable = false)
    private PoliticaCosto politicaCosto = PoliticaCosto.ANAGRAFICA;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;
}
