package it.sga.distintabase;

import it.sga.anagrafiche.Articolo;
import it.sga.common.AuditedEntity;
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

/**
 * Distinta base (BOM) di un articolo prodotto: componenti necessari per 1 unità
 * e ciclo di lavorazione (fasi con processi e tempi).
 * <p>
 * Le versioni rilasciate e obsolete sono immutabili (servizio e trigger del database).
 */
@Getter
@Setter
@Entity
@Table(name = "distinta_base")
public class DistintaBase extends AuditedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "articolo_id")
    private Articolo articolo;

    @Column(nullable = false)
    private Integer versione = 1;

    private String descrizione;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatoDistinta stato = StatoDistinta.BOZZA;

    private Instant rilasciataIl;

    private String rilasciataDa;

    private String note;

    /** Quantità di riferimento su cui si ripartisce l'attrezzaggio nel costo standard. */
    @Column(nullable = false)
    private BigDecimal lottoStandard = BigDecimal.ONE;

    @OneToMany(mappedBy = "distinta", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("posizione ASC, id ASC")
    private List<DistintaBaseRiga> righe = new ArrayList<>();

    /** Ciclo di lavorazione: fasi in ordine di esecuzione. */
    @OneToMany(mappedBy = "distinta", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("posizione ASC, id ASC")
    private List<DistintaBaseFase> fasi = new ArrayList<>();

    /** Parametri numerici del configuratore (es. lunghezza e larghezza di una finestra). */
    @OneToMany(mappedBy = "distinta", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("codice ASC")
    private List<DistintaParametro> parametri = new ArrayList<>();

    /** Vincoli tra le scelte di configurazione (esclusioni e inclusioni automatiche). */
    @OneToMany(mappedBy = "distinta", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<DistintaVincolo> vincoli = new ArrayList<>();

    /** Distinta di pianificazione: appartiene a un codice fittizio (famiglia, prodotto medio, modulo). */
    public boolean isPianificazione() {
        return articolo.getTipo() == it.sga.anagrafiche.TipoArticolo.FITTIZIO;
    }

    /** Distinta configurabile: ha varianti, righe facoltative o parametri. */
    public boolean isConfigurabile() {
        return !parametri.isEmpty() || righe.stream().anyMatch(DistintaBaseRiga::isCondizionata);
    }

    public void aggiungiParametro(DistintaParametro parametro) {
        parametro.setDistinta(this);
        parametri.add(parametro);
    }

    public void aggiungiVincolo(DistintaVincolo vincolo) {
        vincolo.setDistinta(this);
        vincoli.add(vincolo);
    }

    /** La versione rilasciata è quella in uso (compatibilità con il vecchio flag "attiva"). */
    public boolean isAttiva() {
        return stato == StatoDistinta.RILASCIATA;
    }

    public boolean isModificabile() {
        return stato == StatoDistinta.BOZZA;
    }

    public void aggiungiRiga(DistintaBaseRiga riga) {
        riga.setDistinta(this);
        righe.add(riga);
    }

    public void aggiungiFase(DistintaBaseFase fase) {
        fase.setDistinta(this);
        fasi.add(fase);
    }
}
