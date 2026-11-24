package it.sga.vendite;

import it.sga.anagrafiche.Soggetto;
import it.sga.fatturazione.CalcoloFattura;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Ordine del cliente. È numerato alla creazione; lo stato segue l'evasione delle righe. */
@Getter
@Setter
@Entity
@Table(name = "ordine_cliente")
public class OrdineCliente extends TestataVendita {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id")
    private Soggetto cliente;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatoOrdine stato = StatoOrdine.APERTO;

    /** Numero e data dell'ordine d'acquisto del cliente. */
    private String riferimentoCliente;
    private LocalDate dataRiferimentoCliente;

    /** Data di consegna richiesta (predefinita per le righe). */
    private LocalDate dataConsegna;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deposito_id")
    private Deposito deposito;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "offerta_id")
    private Offerta offerta;

    @OneToMany(mappedBy = "ordine", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numeroLinea ASC")
    private List<OrdineClienteRiga> righe = new ArrayList<>();

    public void aggiungiRiga(OrdineClienteRiga riga) {
        riga.setOrdine(this);
        righe.add(riga);
    }

    /** Ricava lo stato dall'evasione delle righe (un ordine annullato resta annullato). */
    public void aggiornaStato() {
        if (stato == StatoOrdine.ANNULLATO) {
            return;
        }
        boolean tutteEvase = !righe.isEmpty() && righe.stream().allMatch(r -> r.getQuantitaResidua().signum() == 0);
        boolean qualcosaEvaso = righe.stream().anyMatch(r -> r.getQuantitaEvasa().signum() > 0 || r.isChiusa());
        stato = tutteEvase ? StatoOrdine.EVASO : qualcosaEvaso ? StatoOrdine.PARZIALE : StatoOrdine.APERTO;
    }

    public boolean haEvasioni() {
        return righe.stream().anyMatch(r -> r.getQuantitaEvasa().signum() > 0);
    }

    /** Imponibile ancora da evadere, ai prezzi dell'ordine. */
    public BigDecimal getImponibileResiduo() {
        return righe.stream()
                .map(r -> CalcoloFattura.prezzoTotale(r.getQuantitaResidua(), r.getPrezzoUnitario(), r.getScontoPercentuale()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
