package it.sga.distintabase;

import it.sga.anagrafiche.Articolo;
import it.sga.anagrafiche.ArticoloService;
import it.sga.anagrafiche.Processo;
import it.sga.anagrafiche.ProcessoService;
import it.sga.anagrafiche.TipoArticolo;
import it.sga.common.BusinessException;
import it.sga.anagrafiche.UnitaMisuraService;
import it.sga.magazzino.CostiRiferimento;
import it.sga.magazzino.MagazzinoService;
import it.sga.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Calcolo di costi e tempi su una struttura a due livelli:
 * <pre>
 * F (prodotto, lotto standard 10)
 * ├── 1 × S (semilavorato)
 * │     ├── 2 × MP-A (10 €)
 * │     └── fase P1 interno 60 €/h: attrezzaggio 30', ciclo 6'
 * ├── 1 × MP-B (5 €)
 * ├── fase P2 esterno 4 €/pz: ciclo 10'
 * └── fase P1: ciclo 3'
 * </pre>
 * Per 10 pezzi: S = 200 € materiali + (30 + 60)' = 90 € → 29 €/pz;
 * F = 29 + 5 + (40 € esterno + 30' = 30 €)/10 = 41 €/pz.
 */
class CostiTempiDistintaTest {

    private DistintaBaseService service;
    private DistintaBase distintaF;

    @BeforeEach
    void setUp() {
        TenantContext.set("t");
        var mpA = articolo(1L, "MP-A", TipoArticolo.MATERIA_PRIMA, "10");
        var mpB = articolo(2L, "MP-B", TipoArticolo.MATERIA_PRIMA, "5");
        var s = articolo(3L, "S", TipoArticolo.SEMILAVORATO, "0");
        var f = articolo(4L, "F", TipoArticolo.PRODOTTO_FINITO, "0");
        var p1 = processo(1L, "P1", "Officina", false, "60", "0");
        var p2 = processo(2L, "P2", "Terzisti", true, "0", "4");

        var distintaS = distinta(10L, s, "1");
        riga(distintaS, mpA, "2");
        fase(distintaS, p1, 10, "30", "6");

        distintaF = distinta(20L, f, "10");
        riga(distintaF, s, "1");
        riga(distintaF, mpB, "1");
        fase(distintaF, p2, 10, "0", "10");
        fase(distintaF, p1, 20, "0", "3");

        var repository = mock(DistintaBaseRepository.class);
        when(repository.findById(20L)).thenReturn(Optional.of(distintaF));
        when(repository.rilasciata(3L)).thenReturn(Optional.of(distintaS));
        var magazzino = mock(MagazzinoService.class);
        when(magazzino.costiRiferimento()).thenReturn(CostiRiferimento.soloAnagrafica());
        service = new DistintaBaseService(repository, mock(ArticoloService.class), mock(ProcessoService.class),
                magazzino, mock(UnitaMisuraService.class), Clock.systemUTC());
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void costiSulLottoStandard() {
        var c = service.costi(20L, null);

        assertThat(c.quantita()).isEqualByComparingTo("10");
        assertThat(c.costoMateriali()).isEqualByComparingTo("250.00");
        assertThat(c.costoLavorazioniInterne()).isEqualByComparingTo("120.00");
        assertThat(c.costoLavorazioniEsterne()).isEqualByComparingTo("40.00");
        assertThat(c.costoLavorazioni()).isEqualByComparingTo("160.00");
        assertThat(c.costoTotale()).isEqualByComparingTo("410.00");
        assertThat(c.costoUnitario()).isEqualByComparingTo("41");
        assertThat(c.materiali()).extracting(DistintaBaseDto.VoceMateriale::codice).containsExactly("MP-A", "MP-B");
        assertThat(c.materiali().get(0).quantita()).isEqualByComparingTo("20");
        // Prima le fasi del semilavorato (livello 1), poi quelle del prodotto
        assertThat(c.lavorazioni()).extracting(l -> l.articoloCodice() + "/" + l.processoCodice())
                .containsExactly("S/P1", "F/P2", "F/P1");
        assertThat(c.lavorazioni().get(0).livello()).isEqualTo(1);
        assertThat(c.lavorazioni().get(0).costo()).isEqualByComparingTo("90.00");
        assertThat(c.lavorazioni().get(1).costo()).isEqualByComparingTo("40.00");
    }

    @Test
    void attrezzaggioRipartitoSullaQuantita() {
        // Per 1 pezzo l'attrezzaggio di S (30' = 30 €) pesa tutto sull'unico pezzo
        var c = service.costi(20L, BigDecimal.ONE);
        assertThat(c.costoUnitario()).isEqualByComparingTo("68");
        assertThat(c.costoTotale()).isEqualByComparingTo("68.00");
    }

    @Test
    void tempiPerRepartoEPerPezzo() {
        var t = service.tempi(20L, null);

        assertThat(t.tempoAttrezzaggio()).isEqualByComparingTo("30");
        assertThat(t.tempoCiclo()).isEqualByComparingTo("190");
        assertThat(t.tempoTotale()).isEqualByComparingTo("220");
        assertThat(t.tempoPerPezzo()).isEqualByComparingTo("22");
        assertThat(t.reparti()).extracting(DistintaBaseDto.TempoReparto::reparto).containsExactly("Officina", "Terzisti");
        assertThat(t.reparti().get(0).tempoTotale()).isEqualByComparingTo("120");
        assertThat(t.reparti().get(1).tempoTotale()).isEqualByComparingTo("100");
    }

    @Test
    void costoStandardEDettaglio() {
        assertThat(service.costoStandard(distintaF)).isEqualByComparingTo("41");

        var d = service.dettaglio(20L);
        assertThat(d.lottoStandard()).isEqualByComparingTo("10");
        assertThat(d.costoMateriali()).isEqualByComparingTo("25");
        assertThat(d.costoLavorazioni()).isEqualByComparingTo("16");
        assertThat(d.costoStandard()).isEqualByComparingTo("41");
        assertThat(d.tempoPerPezzo()).isEqualByComparingTo("22");
        assertThat(d.fasi()).extracting(DistintaBaseDto.Fase::processoCodice).containsExactly("P2", "P1");
    }

    @Test
    void esplosioneConLavorazioniPerNodo() {
        var radice = service.esplodi(20L, BigDecimal.TEN).radice();
        assertThat(radice.costoUnitario()).isEqualByComparingTo("41");
        assertThat(radice.costoTotale()).isEqualByComparingTo("410.00");
        assertThat(radice.costoLavorazioni()).isEqualByComparingTo("70.00");
        assertThat(radice.tempoLavorazioni()).isEqualByComparingTo("130");
        var s = radice.componenti().get(0);
        assertThat(s.costoUnitario()).isEqualByComparingTo("29");
        assertThat(s.tempoLavorazioni()).isEqualByComparingTo("90");
    }

    @Test
    void quantitaNonPositivaRifiutata() {
        assertThatThrownBy(() -> service.costi(20L, BigDecimal.ZERO))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("maggiore di zero");
    }

    @Test
    void lavorazioniProprieSenzaLivelliInferiori() {
        // Solo le fasi di F per 10 pezzi: P2 esterno 4 € × 10 + P1 30' a 60 €/h
        assertThat(service.costoLavorazioniProprie(distintaF, BigDecimal.TEN)).isEqualByComparingTo("70");
    }

    @Test
    void quantitaDellaRigaConvertitaInUnitaBase() {
        // 2 confezioni da 12 pezzi con scarto 5%: 24 PZ di base, 25,2 effettivi
        var r = new DistintaBaseRiga();
        r.setQuantita(new BigDecimal("2"));
        r.setUnitaMisura("CF");
        r.setFattoreConversione(new BigDecimal("12"));
        r.setScartoPercentuale(new BigDecimal("5"));
        assertThat(r.getQuantitaBase()).isEqualByComparingTo("24");
        assertThat(r.getQuantitaEffettiva()).isEqualByComparingTo("25.2");
    }

    @Test
    void versioneRilasciataNonSiModificaNeSiElimina() {
        distintaF.setStato(StatoDistinta.RILASCIATA);
        var dto = service.dettaglio(20L);
        assertThatThrownBy(() -> service.aggiorna(20L, dto))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("nuova versione")
                .extracting(e -> ((BusinessException) e).getCodice())
                .isEqualTo(it.sga.common.CodiceErrore.DOCUMENTO_NON_MODIFICABILE);
        assertThatThrownBy(() -> service.elimina(20L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("storico");
    }

    // ------------------------------------------------------------------ costruzione dati

    private static Articolo articolo(Long id, String codice, TipoArticolo tipo, String prezzo) {
        var a = new Articolo();
        ReflectionTestUtils.setField(a, "id", id);
        ReflectionTestUtils.setField(a, "tenantId", "t");
        a.setCodice(codice);
        a.setDescrizione(codice);
        a.setTipo(tipo);
        a.setPrezzoAcquisto(new BigDecimal(prezzo));
        return a;
    }

    private static Processo processo(Long id, String codice, String reparto, boolean esterno,
                                     String costoOrario, String costoPezzo) {
        var p = new Processo();
        ReflectionTestUtils.setField(p, "id", id);
        p.setCodice(codice);
        p.setDescrizione(codice);
        p.setReparto(reparto);
        p.setEsterno(esterno);
        p.setCostoOrario(new BigDecimal(costoOrario));
        p.setCostoPezzo(new BigDecimal(costoPezzo));
        return p;
    }

    private static DistintaBase distinta(Long id, Articolo articolo, String lotto) {
        var d = new DistintaBase();
        ReflectionTestUtils.setField(d, "id", id);
        ReflectionTestUtils.setField(d, "tenantId", "t");
        d.setArticolo(articolo);
        d.setLottoStandard(new BigDecimal(lotto));
        return d;
    }

    private static void riga(DistintaBase d, Articolo componente, String quantita) {
        var r = new DistintaBaseRiga();
        r.setComponente(componente);
        r.setQuantita(new BigDecimal(quantita));
        d.aggiungiRiga(r);
    }

    private static void fase(DistintaBase d, Processo processo, int posizione, String attrezzaggio, String ciclo) {
        var f = new DistintaBaseFase();
        f.setProcesso(processo);
        f.setPosizione(posizione);
        f.setTempoAttrezzaggio(new BigDecimal(attrezzaggio));
        f.setTempoCiclo(new BigDecimal(ciclo));
        d.aggiungiFase(f);
    }
}
