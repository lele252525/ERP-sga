package it.sga.magazzino;

import it.sga.anagrafiche.Articolo;
import it.sga.tenant.PoliticaCosto;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Costo di riferimento dei materiali secondo la politica di costo dell'azienda. */
class CostiRiferimentoTest {

    private static final Articolo CON_STORIA = articolo(1L, "10");
    private static final Articolo SENZA_STORIA = articolo(2L, "7");

    private static final Map<Long, RegistroMagazzino.Valore> VALORI = Map.of(1L, new RegistroMagazzino.Valore(
            new BigDecimal("30"), new BigDecimal("360"), new BigDecimal("12.123456"), new BigDecimal("13.5"),
            LocalDate.of(2026, 11, 20)));

    @Test
    void anagraficaUsaSempreIlPrezzoDAcquisto() {
        var costi = new CostiRiferimento(PoliticaCosto.ANAGRAFICA, VALORI);
        assertThat(costi.costo(CON_STORIA)).isEqualByComparingTo("10");
    }

    @Test
    void ultimoAcquisto() {
        var costi = new CostiRiferimento(PoliticaCosto.ULTIMO_ACQUISTO, VALORI);
        assertThat(costi.costo(CON_STORIA)).isEqualByComparingTo("13.5");
    }

    @Test
    void medioPonderatoArrotondatoAQuattroDecimali() {
        var costi = new CostiRiferimento(PoliticaCosto.MEDIO_PONDERATO, VALORI);
        assertThat(costi.costo(CON_STORIA)).isEqualByComparingTo("12.1235");
        assertThat(costi.costoMedio(CON_STORIA)).isEqualByComparingTo("12.123456");
    }

    @Test
    void senzaDatiDiMagazzinoValeLAnagrafica() {
        for (var politica : PoliticaCosto.values()) {
            assertThat(new CostiRiferimento(politica, VALORI).costo(SENZA_STORIA)).isEqualByComparingTo("7");
        }
        assertThat(CostiRiferimento.soloAnagrafica().costoMedio(SENZA_STORIA)).isNull();
    }

    private static Articolo articolo(Long id, String prezzo) {
        var a = new Articolo();
        ReflectionTestUtils.setField(a, "id", id);
        a.setCodice("A" + id);
        a.setPrezzoAcquisto(new BigDecimal(prezzo));
        return a;
    }
}
