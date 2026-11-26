package it.sga.produzione;

import it.sga.anagrafiche.Articolo;
import it.sga.common.AuditedEntity;
import it.sga.distintabase.DistintaBase;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Ordine di produzione: produce un articolo da una versione precisa della sua distinta. */
@Getter
@Setter
@Entity
@Table(name = "ordine_produzione")
public class OrdineProduzione extends AuditedEntity {

    @Column(nullable = false)
    private Integer anno;

    @Column(nullable = false)
    private Integer numero;

    @Column(nullable = false)
    private LocalDate data;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "articolo_id")
    private Articolo articolo;

    /** Versione di distinta usata: le righe ne sono la copia al momento della bozza. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "distinta_id")
    private DistintaBase distinta;

    @Column(nullable = false)
    private Integer distintaVersione;

    @Column(nullable = false)
    private BigDecimal quantita;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "deposito_id")
    private Deposito deposito;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatoOrdineProduzione stato = StatoOrdineProduzione.BOZZA;

    /** Costo standard unitario della distinta alla creazione della bozza. */
    private BigDecimal costoStandard;

    /** Consuntivo alla conferma: materiali prelevati al costo di magazzino. */
    private BigDecimal costoMateriali;

    /** Consuntivo alla conferma: fasi del ciclo della distinta per la quantità prodotta. */
    private BigDecimal costoLavorazioni;

    /** Costo unitario di carico del prodotto. */
    private BigDecimal costoUnitario;

    private Instant confermatoIl;
    private String confermatoDa;
    private Instant stornatoIl;
    private String stornatoDa;
    private String motivoStorno;
    private String note;

    /** Scelte di configurazione in forma compatta (distinta per opzioni), per ricalcolare i materiali. */
    private String configurazione;

    /** Scelte di configurazione leggibili (es. "COLORE: BLU; L = 1,2 M"). */
    private String configurazioneDescrizione;

    @OneToMany(mappedBy = "ordine", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("posizione ASC, id ASC")
    private List<OrdineProduzioneRiga> righe = new ArrayList<>();

    public String getNumeroCompleto() {
        return numero + "/" + anno;
    }

    public void aggiungiRiga(OrdineProduzioneRiga riga) {
        riga.setOrdine(this);
        righe.add(riga);
    }
}
