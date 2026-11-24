package it.sga.vendite;

import it.sga.anagrafiche.Soggetto;
import it.sga.magazzino.Deposito;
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
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Documento di trasporto. È numerato all'emissione, che scarica anche il magazzino. */
@Getter
@Setter
@Entity
@Table(name = "ddt")
public class Ddt extends TestataVendita {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destinatario_id")
    private Soggetto destinatario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CausaleTrasporto causaleTrasporto = CausaleTrasporto.VENDITA;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatoDdt stato = StatoDdt.BOZZA;

    private String destinazioneDenominazione;
    private String destinazioneIndirizzo;
    private String destinazioneCap;
    private String destinazioneComune;
    private String destinazioneProvincia;
    private String destinazioneNazione;

    @Enumerated(EnumType.STRING)
    @Column(name = "trasporto_a_cura", nullable = false)
    private TrasportoACura trasportoACura = TrasportoACura.MITTENTE;

    private String vettore;

    @Enumerated(EnumType.STRING)
    private Porto porto;

    private String aspettoBeni;
    private Integer numeroColli;
    private BigDecimal pesoLordo;
    private BigDecimal pesoNetto;
    private Instant dataOraTrasporto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deposito_id")
    private Deposito deposito;

    /** Fattura (anche in bozza) che include il DDT. */
    private Long fatturaId;

    private Instant dataEmissione;

    @OneToMany(mappedBy = "ddt", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numeroLinea ASC")
    private List<DdtRiga> righe = new ArrayList<>();

    public void aggiungiRiga(DdtRiga riga) {
        riga.setDdt(this);
        righe.add(riga);
    }
}
