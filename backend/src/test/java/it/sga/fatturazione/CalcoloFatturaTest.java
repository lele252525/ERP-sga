package it.sga.fatturazione;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CalcoloFatturaTest {

    @Test
    void prezzoTotaleConSconto() {
        assertThat(CalcoloFattura.prezzoTotale(new BigDecimal("3"), new BigDecimal("10.00"), new BigDecimal("10")))
                .isEqualByComparingTo("27.00");
        assertThat(CalcoloFattura.prezzoTotale(new BigDecimal("1.5"), new BigDecimal("3.333"), BigDecimal.ZERO))
                .isEqualByComparingTo("5.00");
    }

    @Test
    void riepilogoPerAliquotaENatura() {
        var f = new Fattura();
        f.aggiungiRiga(riga("100", "22", null));
        f.aggiungiRiga(riga("50", "22", null));
        f.aggiungiRiga(riga("200", "10", null));
        f.aggiungiRiga(riga("80", "0", "N4"));

        var totali = CalcoloFattura.ricalcola(f);

        assertThat(totali.riepiloghi()).hasSize(3);
        assertThat(totali.imponibile()).isEqualByComparingTo("430.00");
        assertThat(totali.imposta()).isEqualByComparingTo("53.00"); // 33 + 20 + 0
        assertThat(totali.totale()).isEqualByComparingTo("483.00");
        assertThat(f.getTotale()).isEqualByComparingTo("483.00");
        assertThat(f.getRighe()).extracting(FatturaRiga::getNumeroLinea).containsExactly(1, 2, 3, 4);
        assertThat(totali.riepiloghi().getLast().natura()).isEqualTo("N4");
    }

    @Test
    void progressivoInvioInBase36() {
        assertThat(FatturaService.progressivoInvio(1)).isEqualTo("00001");
        assertThat(FatturaService.progressivoInvio(36)).isEqualTo("00010");
        assertThat(FatturaService.progressivoInvio(60_466_175)).isEqualTo("ZZZZZ");
    }

    static FatturaRiga riga(String prezzo, String aliquota, String natura) {
        var r = new FatturaRiga();
        r.setDescrizione("Riga di prova");
        r.setQuantita(BigDecimal.ONE);
        r.setPrezzoUnitario(new BigDecimal(prezzo));
        r.setAliquotaIva(new BigDecimal(aliquota));
        r.setNatura(natura);
        return r;
    }
}
