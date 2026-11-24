package it.sga.contabilita;

import it.sga.anagrafiche.Soggetto;
import it.sga.common.AuditedEntity;
import it.sga.contabilita.Enums.CausaleContabile;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Registrazione contabile in partita doppia. */
@Getter
@Setter
@Entity
@Table(name = "registrazione")
public class Registrazione extends AuditedEntity {

    @Column(nullable = false)
    private Integer anno;

    /** Numero di protocollo progressivo nell'anno. */
    @Column(nullable = false)
    private Integer numero;

    @Column(nullable = false)
    private LocalDate dataRegistrazione;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CausaleContabile causale;

    @Column(nullable = false)
    private String descrizione;

    private String numeroDocumento;
    private LocalDate dataDocumento;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "soggetto_id")
    private Soggetto soggetto;

    /** Fattura di vendita collegata (registrazione della fattura o suo incasso). */
    private Long fatturaId;

    /** Registrazione collegata (es. pagamento -> fattura d'acquisto). */
    private Long riferimentoRegistrazioneId;

    private BigDecimal totaleDocumento;

    @OneToMany(mappedBy = "registrazione", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<RegistrazioneRiga> righe = new ArrayList<>();

    @OneToMany(mappedBy = "registrazione", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("aliquota DESC")
    private List<RegistrazioneIva> righeIva = new ArrayList<>();

    public void dare(Conto conto, BigDecimal importo, String descrizione) {
        aggiungi(conto, importo, BigDecimal.ZERO, descrizione);
    }

    public void avere(Conto conto, BigDecimal importo, String descrizione) {
        aggiungi(conto, BigDecimal.ZERO, importo, descrizione);
    }

    private void aggiungi(Conto conto, BigDecimal dare, BigDecimal avere, String descrizione) {
        if (dare.signum() == 0 && avere.signum() == 0) {
            return; // righe a zero non hanno significato contabile
        }
        var riga = new RegistrazioneRiga();
        riga.setRegistrazione(this);
        riga.setConto(conto);
        riga.setDare(dare);
        riga.setAvere(avere);
        riga.setDescrizione(descrizione);
        righe.add(riga);
    }

    public BigDecimal getTotaleDare() {
        return righe.stream().map(RegistrazioneRiga::getDare).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal getTotaleAvere() {
        return righe.stream().map(RegistrazioneRiga::getAvere).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
