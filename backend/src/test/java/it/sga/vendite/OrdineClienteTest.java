package it.sga.vendite;

import it.sga.sicurezza.Livello;
import it.sga.sicurezza.Modulo;
import it.sga.sicurezza.Permessi;
import it.sga.sicurezza.Ruolo;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class OrdineClienteTest {

    @Test
    void residuoDellaRiga() {
        var riga = riga("10", "4");
        assertThat(riga.getQuantitaResidua()).isEqualByComparingTo("6");

        riga.setQuantitaEvasa(new BigDecimal("12")); // consegnato più dell'ordinato
        assertThat(riga.getQuantitaResidua()).isEqualByComparingTo("0");

        var chiusa = riga("10", "4");
        chiusa.setChiusa(true);
        assertThat(chiusa.getQuantitaResidua()).isEqualByComparingTo("0");
    }

    @Test
    void statoDallEvasioneDelleRighe() {
        var ordine = new OrdineCliente();
        var a = riga("10", "0");
        var b = riga("5", "0");
        ordine.aggiungiRiga(a);
        ordine.aggiungiRiga(b);

        ordine.aggiornaStato();
        assertThat(ordine.getStato()).isEqualTo(StatoOrdine.APERTO);

        a.setQuantitaEvasa(new BigDecimal("10"));
        ordine.aggiornaStato();
        assertThat(ordine.getStato()).isEqualTo(StatoOrdine.PARZIALE);

        b.setChiusa(true); // il residuo di b non si consegna più
        ordine.aggiornaStato();
        assertThat(ordine.getStato()).isEqualTo(StatoOrdine.EVASO);

        b.setChiusa(false);
        a.setQuantitaEvasa(BigDecimal.ZERO);
        ordine.aggiornaStato();
        assertThat(ordine.getStato()).isEqualTo(StatoOrdine.APERTO);

        ordine.setStato(StatoOrdine.ANNULLATO);
        a.setQuantitaEvasa(new BigDecimal("10"));
        ordine.aggiornaStato();
        assertThat(ordine.getStato()).as("un ordine annullato resta annullato").isEqualTo(StatoOrdine.ANNULLATO);
    }

    @Test
    void imponibileResiduoAiPrezziDellOrdine() {
        var ordine = new OrdineCliente();
        var a = riga("10", "4");
        a.setPrezzoUnitario(new BigDecimal("12.50"));
        a.setScontoPercentuale(new BigDecimal("10"));
        ordine.aggiungiRiga(a);
        // 6 x 12,50 - 10% = 67,50
        assertThat(ordine.getImponibileResiduo()).isEqualByComparingTo("67.50");
    }

    @Test
    void offertaScadutaSoloSeInviata() {
        var offerta = new Offerta();
        offerta.setValidaFino(LocalDate.of(2026, 11, 30));
        offerta.setStato(StatoOfferta.INVIATA);
        assertThat(offerta.isScaduta(LocalDate.of(2026, 11, 30))).isFalse();
        assertThat(offerta.isScaduta(LocalDate.of(2026, 12, 1))).isTrue();
        offerta.setStato(StatoOfferta.ACCETTATA);
        assertThat(offerta.isScaduta(LocalDate.of(2026, 12, 1))).isFalse();
    }

    @Test
    void soloLaVenditaSiFattura() {
        assertThat(CausaleTrasporto.VENDITA.isFatturabile()).isTrue();
        for (var c : CausaleTrasporto.values()) {
            if (c != CausaleTrasporto.VENDITA) assertThat(c.isFatturabile()).as(c.name()).isFalse();
        }
    }

    @Test
    void permessiDelleVendite() {
        assertThat(Modulo.daPercorso("/api/offerte/3/ordine")).contains(Modulo.VENDITE);
        assertThat(Modulo.daPercorso("/api/ordini-clienti/righe-da-evadere")).contains(Modulo.VENDITE);
        assertThat(Modulo.daPercorso("/api/ddt/da-ordini")).contains(Modulo.DDT);
        // La fattura dai DDT è un'operazione di fatturazione
        assertThat(Modulo.daPercorso("/api/fatture/da-ddt")).contains(Modulo.FATTURAZIONE);

        assertThat(Permessi.livello(Ruolo.COMMERCIALE, Modulo.VENDITE)).isEqualTo(Livello.SCRITTURA);
        assertThat(Permessi.livello(Ruolo.PRODUZIONE, Modulo.VENDITE)).isEqualTo(Livello.LETTURA);
        assertThat(Permessi.livello(Ruolo.PRODUZIONE, Modulo.DDT)).isEqualTo(Livello.SCRITTURA);
        assertThat(Permessi.livello(Ruolo.LETTURA, Modulo.DDT)).isEqualTo(Livello.LETTURA);
    }

    private static OrdineClienteRiga riga(String quantita, String evasa) {
        var r = new OrdineClienteRiga();
        r.setDescrizione("Articolo");
        r.setQuantita(new BigDecimal(quantita));
        r.setQuantitaEvasa(new BigDecimal(evasa));
        return r;
    }
}
