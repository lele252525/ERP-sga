package it.sga.distintabase;

import it.sga.anagrafiche.Articolo;
import it.sga.anagrafiche.ArticoloService;
import it.sga.anagrafiche.CategoriaArticolo;
import it.sga.anagrafiche.ProcessoService;
import it.sga.anagrafiche.TipoArticolo;
import it.sga.anagrafiche.UnitaMisuraService;
import it.sga.distintabase.DistintaBaseDto.CostoCategoria;
import it.sga.distintabase.DistintaBaseDto.Sintesi;
import it.sga.distintabase.DistintaBaseDto.VoceMateriale;
import it.sga.magazzino.MagazzinoService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Categorie degli articoli nella distinta base: filtro dell'elenco e costo dei materiali per categoria. */
class CategorieDistintaTest {

    private final AtomicLong sequenza = new AtomicLong(500);

    private final CategoriaArticolo materiePrime = categoria("MP", "Materie prime", null);
    private final CategoriaArticolo legno = categoria("LEGNO", "Legno", materiePrime);
    private final CategoriaArticolo ferramenta = categoria("FERR", "Ferramenta", materiePrime);
    private final CategoriaArticolo finiture = categoria("FIN", "Finiture", null);
    private final CategoriaArticolo prodotti = categoria("PF", "Prodotti finiti", null);
    private final CategoriaArticolo tavoli = categoria("TAVOLI", "Tavoli", prodotti);

    @Test
    void costoDeiMaterialiPerMacroCategoriaECategoria() {
        var tavola = articolo("TAVOLA", legno);
        var vite = articolo("VITE", ferramenta);
        var vernice = articolo("VERNICE", finiture);
        var etichetta = articolo("ETICHETTA", null);
        var materiali = List.of(
                voce(tavola, "60.00"), voce(vite, "10.00"), voce(vernice, "20.00"), voce(etichetta, "10.00"));

        var categorie = DistintaBaseService.costiPerCategoria(List.of(tavola, vite, vernice, etichetta), materiali);

        assertThat(categorie).extracting(CostoCategoria::descrizione)
                .containsExactly("Materie prime", "Finiture", "Senza categoria");
        var mp = categorie.getFirst();
        assertThat(mp.costo()).isEqualByComparingTo("70.00");
        assertThat(mp.percentuale()).isEqualByComparingTo("70.00");
        assertThat(mp.numeroMateriali()).isEqualTo(2);
        assertThat(mp.dettaglio()).extracting(CostoCategoria::descrizione)
                .containsExactly("Materie prime › Legno", "Materie prime › Ferramenta");
        assertThat(mp.dettaglio().getFirst().percentuale()).isEqualByComparingTo("60.00");
        var senza = categorie.getLast();
        assertThat(senza.categoriaId()).isNull();
        assertThat(senza.percentuale()).isEqualByComparingTo("10.00");
        assertThat(senza.dettaglio()).isEmpty();
    }

    @Test
    void elencoFiltratoPerRamoDiCategoria() {
        var tavolo = articolo("TAVOLO", tavoli);
        var piano = articolo("PIANO", legno);
        var kit = articolo("KIT", null);
        var repository = mock(DistintaBaseRepository.class);
        when(repository.elenco()).thenReturn(List.of(distinta(tavolo), distinta(piano), distinta(kit)));
        var service = new DistintaBaseService(repository, mock(ArticoloService.class), mock(ProcessoService.class),
                mock(MagazzinoService.class), mock(UnitaMisuraService.class), Clock.systemUTC());

        assertThat(service.elenco(prodotti.getId(), false)).extracting(Sintesi::articoloCodice).containsExactly("TAVOLO");
        assertThat(service.elenco(materiePrime.getId(), false)).extracting(Sintesi::articoloCodice).containsExactly("PIANO");
        assertThat(service.elenco(null, true)).extracting(Sintesi::articoloCodice).containsExactly("KIT");
        var sintesi = service.elenco().getFirst();
        assertThat(sintesi.categoria()).isEqualTo("Prodotti finiti › Tavoli");
        assertThat(sintesi.macroCategoriaId()).isEqualTo(prodotti.getId());
    }

    // ------------------------------------------------------------------ dati

    private CategoriaArticolo categoria(String codice, String descrizione, CategoriaArticolo padre) {
        var c = new CategoriaArticolo();
        ReflectionTestUtils.setField(c, "id", sequenza.incrementAndGet());
        c.setCodice(codice);
        c.setDescrizione(descrizione);
        c.setPadre(padre);
        return c;
    }

    private Articolo articolo(String codice, CategoriaArticolo categoria) {
        var a = new Articolo();
        ReflectionTestUtils.setField(a, "id", sequenza.incrementAndGet());
        a.setCodice(codice);
        a.setDescrizione(codice);
        a.setTipo(TipoArticolo.MATERIA_PRIMA);
        a.setCategoria(categoria);
        return a;
    }

    private static VoceMateriale voce(Articolo a, String costo) {
        var macro = a.getMacroCategoria();
        return new VoceMateriale(a.getId(), a.getCodice(), a.getDescrizione(), "PZ", BigDecimal.ONE,
                new BigDecimal(costo), new BigDecimal(costo), a.getCategoriaId(), a.getCategoriaPercorso(),
                macro == null ? null : macro.getId(), macro == null ? null : macro.getDescrizione());
    }

    private DistintaBase distinta(Articolo articolo) {
        var d = new DistintaBase();
        ReflectionTestUtils.setField(d, "id", sequenza.incrementAndGet());
        d.setArticolo(articolo);
        d.setStato(StatoDistinta.RILASCIATA);
        return d;
    }
}
