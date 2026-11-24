package it.sga.vendite;

import it.sga.anagrafiche.Soggetto;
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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Offerta (preventivo) al cliente. È numerata alla creazione. */
@Getter
@Setter
@Entity
@Table(name = "offerta")
public class Offerta extends TestataVendita {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id")
    private Soggetto cliente;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatoOfferta stato = StatoOfferta.BOZZA;

    private LocalDate validaFino;
    private String riferimentoCliente;
    private String terminiConsegna;
    private String motivoRifiuto;

    @OneToMany(mappedBy = "offerta", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numeroLinea ASC")
    private List<OffertaRiga> righe = new ArrayList<>();

    public void aggiungiRiga(OffertaRiga riga) {
        riga.setOfferta(this);
        righe.add(riga);
    }

    /** Inviata e non più valida alla data indicata. */
    public boolean isScaduta(LocalDate oggi) {
        return stato == StatoOfferta.INVIATA && validaFino != null && validaFino.isBefore(oggi);
    }
}
