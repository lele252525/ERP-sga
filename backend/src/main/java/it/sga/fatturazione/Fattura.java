package it.sga.fatturazione;

import it.sga.anagrafiche.Soggetto;
import it.sga.common.AuditedEntity;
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

/** Fattura di vendita (attiva) in formato elettronico FatturaPA. */
@Getter
@Setter
@Entity
@Table(name = "fattura")
public class Fattura extends AuditedEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoDocumento tipoDocumento = TipoDocumento.TD01;

    /** Anno e numero sono assegnati all'emissione (le bozze non sono numerate). */
    private Integer anno;
    private Integer numero;

    @Column(nullable = false)
    private LocalDate data;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id")
    private Soggetto cliente;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatoFattura stato = StatoFattura.BOZZA;

    private String causale;

    /** TP01 a rate, TP02 pagamento completo, TP03 anticipo. */
    @Column(nullable = false)
    private String condizioniPagamento = "TP02";

    /** MP01 contanti, MP02 assegno, MP05 bonifico, MP08 carta, MP12 RIBA, ... */
    @Column(nullable = false)
    private String modalitaPagamento = "MP05";

    private LocalDate dataScadenza;

    @Column(nullable = false)
    private BigDecimal imponibileTotale = BigDecimal.ZERO;

    @Column(nullable = false)
    private BigDecimal ivaTotale = BigDecimal.ZERO;

    @Column(nullable = false)
    private BigDecimal totale = BigDecimal.ZERO;

    private boolean scaricaMagazzino = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deposito_id")
    private Deposito deposito;

    private String progressivoInvio;
    private String nomeFileXml;
    private String xmlContent;
    private Instant dataEmissione;
    private Instant dataInvio;
    private String identificativoSdi;
    private String esitoSdi;
    private String note;

    /**
     * Note di credito e di debito: fattura a cui si riferiscono (DatiFattureCollegate).
     * L'id è valorizzato se la fattura è nel gestionale; numero e data ci sono sempre.
     */
    private Long fatturaCollegataId;
    private String fatturaCollegataNumero;
    private LocalDate fatturaCollegataData;

    @OneToMany(mappedBy = "fattura", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numeroLinea ASC")
    private List<FatturaRiga> righe = new ArrayList<>();

    public void aggiungiRiga(FatturaRiga riga) {
        riga.setFattura(this);
        righe.add(riga);
    }

    public String getNumeroCompleto() {
        return numero == null ? null : numero + "/" + anno;
    }
}
