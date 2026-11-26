package it.sga.distintabase;

import it.sga.anagrafiche.Articolo;
import it.sga.anagrafiche.ArticoloService;
import it.sga.anagrafiche.Processo;
import it.sga.anagrafiche.ProcessoService;
import it.sga.anagrafiche.TipoArticolo;
import it.sga.anagrafiche.UnitaMisuraService;
import it.sga.common.BusinessException;
import it.sga.distintabase.DistintaBaseDto.Azione;
import it.sga.distintabase.DistintaBaseDto.FabbisognoPiano;
import it.sga.distintabase.DistintaBaseDto.RichiestaPiano;
import it.sga.distintabase.DistintaBaseDto.VoceImplosione;
import it.sga.distintabase.DistintaBaseDto.VocePiano;
import it.sga.distintabase.DistintaBaseDto.VoceRiepilogo;
import it.sga.magazzino.CostiRiferimento;
import it.sga.magazzino.MagazzinoService;
import it.sga.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Funzioni della dispensa "La distinta base": esplosione e implosione, low-level coding, profilo di
 * numerosità, piano dei fabbisogni lordi e netti, distinta di pianificazione (famiglia), distinta per
 * opzioni con vincoli e parametri, fantasmi, distinta combinata, profilo temporale, eliminazione.
 */
class DistintaAvanzataTest {

    private final AtomicLong sequenza = new AtomicLong(1000);
    private final Map<Long, Articolo> articoli = new HashMap<>();
    private final Map<Long, DistintaBase> perId = new HashMap<>();
    private final Map<Long, DistintaBase> perArticolo = new HashMap<>();
    private final Map<Long, BigDecimal> giacenze = new HashMap<>();

    private DistintaBaseService service;
    private AnalisiStrutturaService analisi;

    @BeforeEach
    void setUp() {
        TenantContext.set("t");
        var repository = mock(DistintaBaseRepository.class);
        when(repository.findById(anyLong())).thenAnswer(i -> Optional.ofNullable(perId.get(i.<Long>getArgument(0))));
        when(repository.rilasciata(anyLong())).thenAnswer(i -> Optional.ofNullable(perArticolo.get(i.<Long>getArgument(0))));
        when(repository.rilasciateConRighe()).thenAnswer(i -> List.copyOf(perArticolo.values()));
        when(repository.doveUsato(anyLong())).thenReturn(List.of());
        var magazzino = mock(MagazzinoService.class);
        when(magazzino.costiRiferimento()).thenReturn(CostiRiferimento.soloAnagrafica());
        when(magazzino.mappaGiacenze(any())).thenAnswer(i -> giacenze);
        when(magazzino.mappaImpegnato(any())).thenReturn(Map.of());
        var anagrafica = mock(ArticoloService.class);
        when(anagrafica.trova(anyLong())).thenAnswer(i -> articoli.get(i.<Long>getArgument(0)));
        service = new DistintaBaseService(repository, anagrafica, mock(ProcessoService.class), magazzino,
                mock(UnitaMisuraService.class), Clock.systemUTC());
        analisi = new AnalisiStrutturaService(repository, service, anagrafica, magazzino);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    // ------------------------------------------------------------------ pala da neve 1605

    /**
     * La pala da neve della dispensa: 1605 = 118 + 314 + 4×14127 + 048 + 13122 + 4×062;
     * 314 = 2142 + 019 + 6×14127; 13122 = 11495 + 457 + 2×082; 11495 = 1118 + 129.
     */
    private DistintaBase pala() {
        var p1605 = articolo("1605", TipoArticolo.PRODOTTO_FINITO);
        var p118 = articolo("118", TipoArticolo.MATERIA_PRIMA);
        var p314 = articolo("314", TipoArticolo.SEMILAVORATO);
        var p14127 = articolo("14127", TipoArticolo.MATERIA_PRIMA);
        var p048 = articolo("048", TipoArticolo.MATERIA_PRIMA);
        var p13122 = articolo("13122", TipoArticolo.SEMILAVORATO);
        var p062 = articolo("062", TipoArticolo.MATERIA_PRIMA);
        var p2142 = articolo("2142", TipoArticolo.MATERIA_PRIMA);
        var p019 = articolo("019", TipoArticolo.MATERIA_PRIMA);
        var p11495 = articolo("11495", TipoArticolo.SEMILAVORATO);
        var p457 = articolo("457", TipoArticolo.MATERIA_PRIMA);
        var p082 = articolo("082", TipoArticolo.MATERIA_PRIMA);
        var p1118 = articolo("1118", TipoArticolo.MATERIA_PRIMA);
        var p129 = articolo("129", TipoArticolo.MATERIA_PRIMA);

        var d11495 = distinta(p11495);
        riga(d11495, p1118, "1");
        riga(d11495, p129, "1");
        var d13122 = distinta(p13122);
        riga(d13122, p11495, "1");
        riga(d13122, p457, "1");
        riga(d13122, p082, "2");
        var d314 = distinta(p314);
        riga(d314, p2142, "1");
        riga(d314, p019, "1");
        riga(d314, p14127, "6");
        var d1605 = distinta(p1605);
        riga(d1605, p118, "1");
        riga(d1605, p314, "1");
        riga(d1605, p14127, "4");
        riga(d1605, p048, "1");
        riga(d1605, p13122, "1");
        riga(d1605, p062, "4");
        return d1605;
    }

    @Test
    void esplosioneRiepilogativaDellaPala() {
        var d = pala();
        var r = analisi.riepilogo(d.getId(), new BigDecimal("8"), null);

        // Esercizio: per 8 pale servono 8 × (4 + 6) = 80 rivetti
        assertThat(quantita(r.codici(), "14127")).isEqualByComparingTo("80");
        assertThat(quantita(r.codici(), "082")).isEqualByComparingTo("16");
        assertThat(r.profondita()).isEqualTo(3);
        assertThat(r.struttura()).isEqualTo("COMPLESSA");
        // Il rivetto è usato ai livelli 1 e 2: vale il più basso
        assertThat(voce(r.codici(), "14127").livello()).isEqualTo(2);
        assertThat(voce(r.codici(), "314").azione()).isEqualTo(Azione.PRODURRE);
        assertThat(voce(r.codici(), "019").azione()).isEqualTo(Azione.ACQUISTARE);
        assertThat(r.profilo()).extracting(DistintaBaseDto.ProfiloLivello::numeroCodici).containsExactly(5, 6, 2);
    }

    @Test
    void implosioneELivelliDellaPala() {
        pala();
        var rivetto = id("14127");
        var imp = analisi.implosione(rivetto);

        assertThat(imp.livello()).isEqualTo(2);
        assertThat(imp.impieghi()).extracting(VoceImplosione::codice).containsExactly("1605", "314");
        assertThat(imp.impieghi().get(0).quantita()).isEqualByComparingTo("10");
        assertThat(imp.impieghi().get(1).quantita()).isEqualByComparingTo("6");

        var chiodo = analisi.implosione(id("1118"));
        assertThat(chiodo.impieghi()).extracting(VoceImplosione::codice).containsExactly("1605", "13122", "11495");
        assertThat(chiodo.livello()).isEqualTo(3);

        var livelli = analisi.livelli();
        assertThat(livelli.stream().filter(l -> l.codice().equals("1605")).findFirst().orElseThrow().livello()).isZero();
        assertThat(livelli.stream().filter(l -> l.codice().equals("129")).findFirst().orElseThrow().livello()).isEqualTo(3);
    }

    @Test
    void eliminazioneTrovaIComponentiUsatiSoloDaLui() {
        var d = pala();
        // Un altro prodotto usa il rivetto: non è esclusivo della pala
        var altro = articolo("ALTRO", TipoArticolo.PRODOTTO_FINITO);
        riga(distinta(altro), articoli.get(id("14127")), "1");
        giacenze.put(id("457"), new BigDecimal("12"));

        var e = analisi.eliminazione(d.getArticolo().getId());
        assertThat(e.esclusivi()).extracting(DistintaBaseDto.Esclusivo::codice)
                .contains("118", "314", "13122", "11495", "1118", "129", "457")
                .doesNotContain("14127");
        assertThat(e.esclusivi().stream().filter(x -> x.codice().equals("457")).findFirst().orElseThrow().giacenza())
                .isEqualByComparingTo("12");
    }

    // ------------------------------------------------------------------ piano: MacRonald's

    @Test
    void pianoLordoENettoDegliHamburger() {
        var carne = articolo("POLPETTA", TipoArticolo.MATERIA_PRIMA);
        var panino = articolo("PANINO", TipoArticolo.MATERIA_PRIMA);
        var sesamo = articolo("SESAMO", TipoArticolo.MATERIA_PRIMA);
        var cetriolo = articolo("CETRIOLO", TipoArticolo.MATERIA_PRIMA);
        var regular = articolo("REGULAR", TipoArticolo.PRODOTTO_FINITO);
        var sup = articolo("SUPER", TipoArticolo.PRODOTTO_FINITO);
        var duper = articolo("DUPER", TipoArticolo.PRODOTTO_FINITO);
        var dr = distinta(regular);
        riga(dr, carne, "125");
        riga(dr, panino, "1");
        riga(dr, cetriolo, "1");
        var ds = distinta(sup);
        riga(ds, carne, "250");
        riga(ds, sesamo, "1");
        riga(ds, cetriolo, "2");
        var dd = distinta(duper);
        riga(dd, carne, "250");
        riga(dd, sesamo, "1");
        riga(dd, cetriolo, "4");
        giacenze.put(panino.getId(), new BigDecimal("25"));
        giacenze.put(sesamo.getId(), new BigDecimal("20"));

        // 200 hamburger al giorno: 20% regular, 45% super, 35% super-duper
        var piano = analisi.piano(new RichiestaPiano(List.of(new VocePiano(regular.getId(), new BigDecimal("40")),
                new VocePiano(sup.getId(), new BigDecimal("90")), new VocePiano(duper.getId(), new BigDecimal("70"))),
                null, true, true, true));

        assertThat(riga(piano.righe(), "POLPETTA").lordo()).isEqualByComparingTo("45000");
        assertThat(riga(piano.righe(), "CETRIOLO").lordo()).isEqualByComparingTo("500");
        assertThat(riga(piano.righe(), "PANINO").ordineSuggerito()).isEqualByComparingTo("15");
        assertThat(riga(piano.righe(), "SESAMO").ordineSuggerito()).isEqualByComparingTo("140");
        assertThat(riga(piano.righe(), "REGULAR").azione()).isEqualTo(Azione.PRODURRE);

        // Con un lotto di riordino di 50 panini l'ordine si arrotonda al multiplo
        panino.setLottoRiordino(new BigDecimal("50"));
        var conLotto = analisi.piano(new RichiestaPiano(List.of(new VocePiano(regular.getId(), new BigDecimal("40"))),
                null, true, true, true));
        assertThat(riga(conLotto.righe(), "PANINO").ordineSuggerito()).isEqualByComparingTo("50");
    }

    @Test
    void pianoNettoAncheSuiSemilavorati() {
        // 10 prodotti, 4 semilavorati già a magazzino: si producono 6 semilavorati e si esplodono solo quelli
        var mp = articolo("MP", TipoArticolo.MATERIA_PRIMA);
        var sl = articolo("SL", TipoArticolo.SEMILAVORATO);
        var pf = articolo("PF", TipoArticolo.PRODOTTO_FINITO);
        riga(distinta(sl), mp, "3");
        riga(distinta(pf), sl, "1");
        giacenze.put(sl.getId(), new BigDecimal("4"));
        var piano = analisi.piano(new RichiestaPiano(List.of(new VocePiano(pf.getId(), BigDecimal.TEN)), null, true, true, true));
        assertThat(riga(piano.righe(), "SL").netto()).isEqualByComparingTo("6");
        assertThat(riga(piano.righe(), "MP").lordo()).isEqualByComparingTo("18");

        var lordo = analisi.piano(new RichiestaPiano(List.of(new VocePiano(pf.getId(), BigDecimal.TEN)), null, false, true, true));
        assertThat(riga(lordo.righe(), "MP").lordo()).isEqualByComparingTo("30");
    }

    // ------------------------------------------------------------------ distinta per famiglia

    @Test
    void distintaDiPianificazionePerFamiglia() {
        var famiglia = articolo("AUTO", TipoArticolo.FITTIZIO);
        var coupe = articolo("COUPE", TipoArticolo.FITTIZIO);
        var benzina = articolo("COUPE-B", TipoArticolo.FITTIZIO);
        var m1400 = articolo("C-B-1400", TipoArticolo.PRODOTTO_FINITO);
        var m1600 = articolo("C-B-1600", TipoArticolo.PRODOTTO_FINITO);
        riga(distinta(famiglia), coupe, "0.25");
        riga(distinta(coupe), benzina, "0.45");
        var db = distinta(benzina);
        riga(db, m1400, "0.45");
        riga(db, m1600, "0.40");

        var piano = analisi.piano(new RichiestaPiano(List.of(new VocePiano(famiglia.getId(), new BigDecimal("200000"))),
                null, true, true, true));
        // 200.000 × 0,25 × 0,45 × 0,45
        assertThat(riga(piano.righe(), "C-B-1400").lordo()).isEqualByComparingTo("10125");
        assertThat(riga(piano.righe(), "C-B-1600").lordo()).isEqualByComparingTo("9000");
        assertThat(riga(piano.righe(), "COUPE").azione()).isEqualTo(Azione.PIANIFICAZIONE);
        assertThat(riga(piano.righe(), "COUPE").giacenza()).isNull();
    }

    // ------------------------------------------------------------------ distinta per opzioni

    private DistintaBase auto() {
        var auto = articolo("AUTO-A", TipoArticolo.PRODOTTO_FINITO);
        var telaio = articolo("TELAIO", TipoArticolo.MATERIA_PRIMA);
        var rosso = articolo("ROSSO", TipoArticolo.MATERIA_PRIMA);
        var blu = articolo("BLU", TipoArticolo.MATERIA_PRIMA);
        var m1200 = articolo("1200CC", TipoArticolo.MATERIA_PRIMA);
        var m2000 = articolo("2000CC", TipoArticolo.MATERIA_PRIMA);
        var tetto = articolo("TETTO", TipoArticolo.MATERIA_PRIMA);
        var cavo = articolo("CAVO", TipoArticolo.MATERIA_PRIMA);
        var d = distinta(auto);
        riga(d, telaio, "1");
        variante(riga(d, rosso, "1"), "COLORE", false);
        variante(riga(d, blu, "1"), "COLORE", true);
        variante(riga(d, m1200, "1"), "MOTORE", true);
        variante(riga(d, m2000, "1"), "MOTORE", false);
        var rt = riga(d, tetto, "1");
        rt.setOpzionale(true);
        var rc = riga(d, cavo, "2");
        rc.setParametro("L");
        var p = new DistintaParametro();
        p.setCodice("L");
        p.setDescrizione("Lunghezza");
        p.setUnitaMisura("M");
        p.setMinimo(new BigDecimal("1"));
        p.setMassimo(new BigDecimal("5"));
        p.setPredefinito(new BigDecimal("2"));
        d.aggiungiParametro(p);
        vincolo(d, TipoVincolo.ESCLUDE, rosso, m2000);
        vincolo(d, TipoVincolo.RICHIEDE, m2000, tetto);
        return d;
    }

    @Test
    void configurazionePredefinitaEScelte() {
        var d = auto();
        var predefinita = service.prelievi(d, BigDecimal.ONE, Configurazione.PRODUZIONE);
        assertThat(codici(predefinita.righe())).containsExactly("TELAIO", "BLU", "1200CC", "CAVO");
        // Cavo: 2 per metro × 2 m di default
        assertThat(predefinita.righe().getLast().quantita()).isEqualByComparingTo("4");
        assertThat(predefinita.configurazione()).contains("COLORE: BLU").contains("L = 2 M");

        // Blu 2000 cc: il vincolo inserisce il tetto; lunghezza 3 m
        var cfg = new Configurazione(VistaDistinta.PRODUZIONE, Set.of(rigaId(d, "2000CC")), Set.of(),
                Map.of("L", new BigDecimal("3")), false);
        var scelta = service.prelievi(d, BigDecimal.ONE, cfg);
        assertThat(codici(scelta.righe())).containsExactly("TELAIO", "BLU", "2000CC", "TETTO", "CAVO");
        assertThat(scelta.righe().getLast().quantita()).isEqualByComparingTo("6");
    }

    @Test
    void configurazioneNonAmmessa() {
        var d = auto();
        var rosso2000 = new Configurazione(VistaDistinta.PRODUZIONE, Set.of(rigaId(d, "ROSSO"), rigaId(d, "2000CC")),
                Set.of(), Map.of(), false);
        assertThatThrownBy(() -> service.prelievi(d, BigDecimal.ONE, rosso2000))
                .isInstanceOf(BusinessException.class).hasMessageContaining("ROSSO esclude 2000CC");

        var senzaTetto = new Configurazione(VistaDistinta.PRODUZIONE, Set.of(rigaId(d, "2000CC")),
                Set.of(rigaId(d, "TETTO")), Map.of(), false);
        assertThatThrownBy(() -> service.prelievi(d, BigDecimal.ONE, senzaTetto))
                .isInstanceOf(BusinessException.class).hasMessageContaining("richiede TETTO");

        var fuoriIntervallo = new Configurazione(VistaDistinta.PRODUZIONE, Set.of(), Set.of(),
                Map.of("L", new BigDecimal("9")), false);
        assertThatThrownBy(() -> service.prelievi(d, BigDecimal.ONE, fuoriIntervallo))
                .isInstanceOf(BusinessException.class).hasMessageContaining("al massimo 5");

        var dueColori = new Configurazione(VistaDistinta.PRODUZIONE, Set.of(rigaId(d, "ROSSO"), rigaId(d, "BLU")),
                Set.of(), Map.of(), false);
        assertThatThrownBy(() -> service.prelievi(d, BigDecimal.ONE, dueColori))
                .isInstanceOf(BusinessException.class).hasMessageContaining("una sola alternativa");
    }

    @Test
    void configurazioneCodificataSullOrdine() {
        var cfg = new Configurazione(VistaDistinta.PRODUZIONE, Set.of(3L, 1L), Set.of(7L),
                Map.of("L", new BigDecimal("1.25")), false);
        var letta = Configurazione.decodifica(cfg.codifica());
        assertThat(letta.scelte()).containsExactlyInAnyOrder(1L, 3L);
        assertThat(letta.escluse()).containsExactly(7L);
        assertThat(letta.parametri().get("L")).isEqualByComparingTo("1.25");
        assertThat(Configurazione.decodifica(null).isPredefinita()).isTrue();
    }

    @Test
    void opzioniDelConfiguratore() {
        var d = auto();
        var o = service.opzioni(d.getId());
        assertThat(o.gruppi()).extracting(DistintaBaseDto.GruppoOpzioni::nome).containsExactly("COLORE", "MOTORE");
        assertThat(o.facoltative()).extracting(f -> f.opzione().codice()).containsExactly("TETTO");
        assertThat(o.parametri()).extracting(p -> p.parametro().codice()).containsExactly("L");
        assertThat(o.vincoli()).hasSize(2);
    }

    // ------------------------------------------------------------------ fantasma, vista, lead time

    @Test
    void fantasmaSiAttraversa() {
        var mp = articolo("MP", TipoArticolo.MATERIA_PRIMA);
        var vite = articolo("VITE", TipoArticolo.MATERIA_PRIMA);
        var verniciato = articolo("VERNICIATO", TipoArticolo.SEMILAVORATO);
        verniciato.setGestitoAMagazzino(false);
        var pf = articolo("PF", TipoArticolo.PRODOTTO_FINITO);
        var dv = distinta(verniciato);
        riga(dv, mp, "2");
        var processo = new Processo();
        ReflectionTestUtils.setField(processo, "id", 1L);
        processo.setCodice("VERN");
        processo.setCostoOrario(new BigDecimal("60"));
        processo.setCostoPezzo(BigDecimal.ZERO);
        var fase = new DistintaBaseFase();
        fase.setProcesso(processo);
        fase.setTempoCiclo(BigDecimal.ONE);
        dv.aggiungiFase(fase);
        var dp = distinta(pf);
        riga(dp, verniciato, "1");
        riga(dp, vite, "4");

        var prelievi = service.prelievi(dp, BigDecimal.TEN, Configurazione.PRODUZIONE);
        assertThat(codici(prelievi.righe())).containsExactly("MP", "VITE");
        assertThat(prelievi.righe().getFirst().quantita()).isEqualByComparingTo("20");
        // La verniciatura del fantasma (1' a pezzo, 60 €/h) entra nelle lavorazioni del prodotto
        assertThat(service.costoLavorazioniProprie(dp, BigDecimal.TEN)).isEqualByComparingTo("10");
        assertThat(service.esplodi(dp.getId(), BigDecimal.ONE).radice().componenti().getFirst().fantasma()).isTrue();
    }

    @Test
    void distintaCombinataEProfiloTemporale() {
        var motore = articolo("MOTORE", TipoArticolo.MATERIA_PRIMA);
        motore.setLeadTimeGiorni(20);
        var cambio = articolo("CAMBIO", TipoArticolo.MATERIA_PRIMA);
        cambio.setLeadTimeGiorni(5);
        var gruppo = articolo("GRUPPO", TipoArticolo.SEMILAVORATO);
        gruppo.setLeadTimeGiorni(3);
        var auto = articolo("AUTO", TipoArticolo.PRODOTTO_FINITO);
        auto.setLeadTimeGiorni(2);
        var dg = distinta(gruppo);
        riga(dg, motore, "1");
        var da = distinta(auto);
        riga(da, gruppo, "1").setVista(VistaDistinta.TECNICA);
        riga(da, motore, "1").setVista(VistaDistinta.PRODUZIONE);
        riga(da, cambio, "1");

        var produzione = service.esplodi(da.getId(), BigDecimal.ONE, VistaDistinta.PRODUZIONE, false);
        assertThat(produzione.radice().componenti()).extracting(DistintaBaseDto.Nodo::codice).containsExactly("MOTORE", "CAMBIO");
        // Il motore va ordinato 2 + 20 giorni prima della consegna
        assertThat(produzione.leadTimeCumulativo()).isEqualTo(22);

        var tecnica = service.esplodi(da.getId(), BigDecimal.ONE, VistaDistinta.TECNICA, false);
        assertThat(tecnica.radice().componenti()).extracting(DistintaBaseDto.Nodo::codice).containsExactly("GRUPPO", "CAMBIO");
        assertThat(tecnica.leadTimeCumulativo()).isEqualTo(25);
        assertThat(codici(service.prelievi(da, BigDecimal.ONE, Configurazione.PRODUZIONE).righe()))
                .containsExactly("MOTORE", "CAMBIO");
    }

    @Test
    void distinteUguali() {
        var a = articolo("A", TipoArticolo.MATERIA_PRIMA);
        var b = articolo("B", TipoArticolo.MATERIA_PRIMA);
        var x = articolo("X", TipoArticolo.PRODOTTO_FINITO);
        var y = articolo("Y", TipoArticolo.PRODOTTO_FINITO);
        var z = articolo("Z", TipoArticolo.PRODOTTO_FINITO);
        var dx = distinta(x);
        riga(dx, a, "1");
        riga(dx, b, "2");
        var dy = distinta(y);
        riga(dy, b, "2");
        riga(dy, a, "1");
        var dz = distinta(z);
        riga(dz, a, "1");
        riga(dz, b, "3");
        var gruppi = analisi.duplicati();
        assertThat(gruppi).hasSize(1);
        assertThat(gruppi.getFirst().distinte()).extracting(DistintaBaseDto.DistintaDuplicata::codice).containsExactly("X", "Y");
    }

    // ------------------------------------------------------------------ costruzione dati

    private Articolo articolo(String codice, TipoArticolo tipo) {
        var a = new Articolo();
        long id = sequenza.incrementAndGet();
        ReflectionTestUtils.setField(a, "id", id);
        ReflectionTestUtils.setField(a, "tenantId", "t");
        a.setCodice(codice);
        a.setDescrizione(codice);
        a.setTipo(tipo);
        a.setGestitoAMagazzino(tipo != TipoArticolo.FITTIZIO);
        articoli.put(id, a);
        return a;
    }

    private Long id(String codice) {
        return articoli.values().stream().filter(a -> a.getCodice().equals(codice)).findFirst().orElseThrow().getId();
    }

    private DistintaBase distinta(Articolo articolo) {
        var d = new DistintaBase();
        long id = sequenza.incrementAndGet();
        ReflectionTestUtils.setField(d, "id", id);
        ReflectionTestUtils.setField(d, "tenantId", "t");
        d.setArticolo(articolo);
        d.setStato(StatoDistinta.RILASCIATA);
        perId.put(id, d);
        perArticolo.put(articolo.getId(), d);
        return d;
    }

    private DistintaBaseRiga riga(DistintaBase d, Articolo componente, String quantita) {
        var r = new DistintaBaseRiga();
        ReflectionTestUtils.setField(r, "id", sequenza.incrementAndGet());
        r.setComponente(componente);
        r.setQuantita(new BigDecimal(quantita));
        r.setPosizione((d.getRighe().size() + 1) * 10);
        d.aggiungiRiga(r);
        return r;
    }

    private static void variante(DistintaBaseRiga r, String gruppo, boolean predefinita) {
        r.setVariante(gruppo);
        r.setPredefinita(predefinita);
    }

    private static void vincolo(DistintaBase d, TipoVincolo tipo, Articolo se, Articolo allora) {
        var v = new DistintaVincolo();
        v.setTipo(tipo);
        v.setSe(se);
        v.setAllora(allora);
        d.aggiungiVincolo(v);
    }

    private static Long rigaId(DistintaBase d, String codice) {
        return d.getRighe().stream().filter(r -> r.getComponente().getCodice().equals(codice)).findFirst().orElseThrow().getId();
    }

    private static List<String> codici(List<Prelievo> prelievi) {
        List<String> codici = new ArrayList<>();
        prelievi.forEach(p -> codici.add(p.articolo().getCodice()));
        return codici;
    }

    private static VoceRiepilogo voce(List<VoceRiepilogo> voci, String codice) {
        return voci.stream().filter(v -> v.codice().equals(codice)).findFirst().orElseThrow();
    }

    private static BigDecimal quantita(List<VoceRiepilogo> voci, String codice) {
        return voce(voci, codice).quantita();
    }

    private static FabbisognoPiano riga(List<FabbisognoPiano> righe, String codice) {
        return righe.stream().filter(r -> r.codice().equals(codice)).findFirst().orElseThrow();
    }
}
