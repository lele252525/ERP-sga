package it.sga.anagrafiche;

import it.sga.common.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Cliente e/o fornitore. */
@Getter
@Setter
@Entity
@Table(name = "soggetto")
public class Soggetto extends AuditedEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoSoggetto tipo;

    /** Ragione sociale (persone giuridiche). */
    private String denominazione;
    /** Nome e cognome (persone fisiche, in alternativa alla denominazione). */
    private String nome;
    private String cognome;

    private String partitaIva;
    private String codiceFiscale;
    private String indirizzo;
    private String numeroCivico;
    private String cap;
    private String comune;
    private String provincia;
    @Column(nullable = false)
    private String nazione = "IT";

    /** Codice destinatario SDI (7 caratteri); "0000000" se si usa la PEC o per privati. */
    @Column(nullable = false)
    private String codiceDestinatario = "0000000";
    private String pec;
    private String email;
    private String telefono;
    private String iban;
    private boolean attivo = true;
    private String note;

    public String getNomeVisualizzato() {
        return denominazione != null && !denominazione.isBlank() ? denominazione : (cognome + " " + nome);
    }
}
