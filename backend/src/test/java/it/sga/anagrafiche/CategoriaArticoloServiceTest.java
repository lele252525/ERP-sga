package it.sga.anagrafiche;

import it.sga.anagrafiche.CategoriaArticoloDto.Categoria;
import it.sga.common.BusinessException;
import it.sga.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Albero delle categorie degli articoli: struttura, percorsi, cicli, profondità, rami disattivati, eliminazione. */
class CategoriaArticoloServiceTest {

    private final AtomicLong sequenza = new AtomicLong(100);
    private final List<CategoriaArticolo> tutte = new ArrayList<>();
    private final List<Object[]> conteggi = new ArrayList<>();
    private CategoriaArticoloRepository repository;
    private CategoriaArticoloService service;

    @BeforeEach
    void setUp() {
        TenantContext.set("t");
        repository = mock(CategoriaArticoloRepository.class);
        when(repository.findAll()).thenAnswer(i -> List.copyOf(tutte));
        when(repository.contaArticoli()).thenAnswer(i -> List.copyOf(conteggi));
        when(repository.findById(anyLong())).thenAnswer(i -> tutte.stream()
                .filter(c -> c.getId().equals(i.<Long>getArgument(0))).findFirst());
        when(repository.existsByCodice(anyString())).thenAnswer(i -> tutte.stream()
                .anyMatch(c -> c.getCodice().equals(i.<String>getArgument(0))));
        when(repository.save(any())).thenAnswer(i -> {
            CategoriaArticolo c = i.getArgument(0);
            if (c.getId() == null) {
                ReflectionTestUtils.setField(c, "id", sequenza.incrementAndGet());
                ReflectionTestUtils.setField(c, "tenantId", "t");
                tutte.add(c);
            }
            return c;
        });
        service = new CategoriaArticoloService(repository);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void alberoConPercorsiLivelliEConteggi() {
        var mp = categoria("MP", "Materie prime", null);
        var legno = categoria("LEGNO", "Legno", mp);
        var tavole = categoria("TAVOLE", "Tavole", legno);
        var ferr = categoria("FERR", "Ferramenta", mp);
        var pf = categoria("PF", "Prodotti finiti", null);
        conteggi.add(new Object[]{tavole.getId(), 3L});
        conteggi.add(new Object[]{legno.getId(), 1L});
        conteggi.add(new Object[]{ferr.getId(), 2L});

        var albero = service.albero(false);
        assertThat(albero).extracting(CategoriaArticoloDto.Nodo::codice).containsExactly("MP", "PF");
        var nodoMp = albero.getFirst();
        assertThat(nodoMp.numeroArticoli()).isZero();
        assertThat(nodoMp.numeroArticoliTotali()).isEqualTo(6);
        assertThat(nodoMp.figli()).extracting(CategoriaArticoloDto.Nodo::codice).containsExactly("FERR", "LEGNO");
        assertThat(nodoMp.figli().get(1).numeroArticoliTotali()).isEqualTo(4);
        assertThat(nodoMp.figli().get(1).figli().getFirst().livello()).isEqualTo(3);

        var elenco = service.elenco(false);
        assertThat(elenco).extracting(CategoriaArticoloDto.Voce::percorso).containsExactly(
                "Materie prime", "Materie prime › Ferramenta", "Materie prime › Legno",
                "Materie prime › Legno › Tavole", "Prodotti finiti");
        assertThat(elenco.get(3).macroCategoriaId()).isEqualTo(mp.getId());

        assertThat(service.ramo(legno.getId())).containsExactlyInAnyOrder(legno.getId(), tavole.getId());
        assertThat(service.ramo(pf.getId())).containsExactly(pf.getId());
        assertThat(tavole.getPercorso()).isEqualTo("Materie prime › Legno › Tavole");
        assertThat(tavole.getMacroCategoria()).isSameAs(mp);
        assertThat(tavole.appartieneA(mp.getId())).isTrue();
        assertThat(ferr.appartieneA(legno.getId())).isFalse();
    }

    @Test
    void creaMacroCategoriaECategoria() {
        var macro = service.crea(dto("mp", "Materie prime", null));
        assertThat(macro.codice()).isEqualTo("MP");
        assertThat(macro.livello()).isEqualTo(1);
        var sotto = service.crea(dto("legno", "Legno", macro.id()));
        assertThat(sotto.livello()).isEqualTo(2);
        assertThat(sotto.percorso()).isEqualTo("Materie prime › Legno");
        assertThat(sotto.macroCategoriaId()).isEqualTo(macro.id());
        assertThatThrownBy(() -> service.crea(dto("LEGNO", "Altro", null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Esiste già una categoria con codice LEGNO");
    }

    @Test
    void nonSiMetteUnaCategoriaSottoSeStessaOSottoUnaSuaSottocategoria() {
        var mp = categoria("MP", "Materie prime", null);
        var legno = categoria("LEGNO", "Legno", mp);
        var tavole = categoria("TAVOLE", "Tavole", legno);
        assertThatThrownBy(() -> service.aggiorna(mp.getId(), dto("MP", "Materie prime", tavole.getId())))
                .isInstanceOf(BusinessException.class).hasMessageContaining("che è una sua sottocategoria");
        assertThatThrownBy(() -> service.aggiorna(legno.getId(), dto("LEGNO", "Legno", legno.getId())))
                .isInstanceOf(BusinessException.class).hasMessageContaining("sotto se stessa");
        // Spostare un ramo in un'altra macro categoria è permesso
        var pf = categoria("PF", "Prodotti finiti", null);
        var spostata = service.aggiorna(legno.getId(), dto("LEGNO", "Legno", pf.getId()));
        assertThat(spostata.percorso()).isEqualTo("Prodotti finiti › Legno");
        assertThat(tavole.getPercorso()).isEqualTo("Prodotti finiti › Legno › Tavole");
    }

    @Test
    void alPiuCinqueLivelliAncheSpostandoUnRamo() {
        var l1 = categoria("L1", "Uno", null);
        var l2 = categoria("L2", "Due", l1);
        var l3 = categoria("L3", "Tre", l2);
        var l4 = categoria("L4", "Quattro", l3);
        var l5 = service.crea(dto("L5", "Cinque", l4.getId()));
        assertThat(l5.livello()).isEqualTo(5);
        assertThatThrownBy(() -> service.crea(dto("L6", "Sei", l5.id())))
                .isInstanceOf(BusinessException.class).hasMessageContaining("supererebbe i 5 livelli");
        // Un ramo di due livelli non può andare sotto il livello 4
        var ramo = categoria("R", "Ramo", null);
        categoria("R2", "Ramo figlio", ramo);
        assertThatThrownBy(() -> service.aggiorna(ramo.getId(), dto("R", "Ramo", l4.getId())))
                .isInstanceOf(BusinessException.class).hasMessageContaining("con le sue sottocategorie");
        assertThat(service.aggiorna(ramo.getId(), dto("R", "Ramo", l3.getId())).livello()).isEqualTo(4);
    }

    @Test
    void sottoUnRamoDisattivatoNonSiAggiungeNulla() {
        var mp = categoria("MP", "Materie prime", null);
        var legno = categoria("LEGNO", "Legno", mp);
        mp.setAttiva(false);
        assertThat(legno.isUsabile()).isFalse();
        assertThatThrownBy(() -> service.crea(dto("TAVOLE", "Tavole", legno.getId())))
                .isInstanceOf(BusinessException.class).hasMessageContaining("La categoria LEGNO è disattivata");
        assertThat(service.elenco(true)).isEmpty();
        assertThat(service.albero(true)).isEmpty();
        var nodo = service.albero(false).getFirst().figli().getFirst();
        assertThat(nodo.attiva()).isTrue();
        assertThat(nodo.usabile()).isFalse();
    }

    @Test
    void siEliminaSoloUnaCategoriaVuota() {
        var mp = categoria("MP", "Materie prime", null);
        var legno = categoria("LEGNO", "Legno", mp);
        var ferr = categoria("FERR", "Ferramenta", mp);
        conteggi.add(new Object[]{ferr.getId(), 2L});
        assertThatThrownBy(() -> service.elimina(mp.getId()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("ha 2 sottocategorie");
        assertThatThrownBy(() -> service.elimina(ferr.getId()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("è assegnata a 2 articoli");
        verify(repository, never()).delete(any());
        service.elimina(legno.getId());
        verify(repository).delete(legno);
    }

    @Test
    void articoloConCategoria() {
        var mp = categoria("MP", "Materie prime", null);
        var legno = categoria("LEGNO", "Legno", mp);
        var a = new Articolo();
        assertThat(a.getCategoriaPercorso()).isNull();
        assertThat(a.getMacroCategoria()).isNull();
        a.setCategoria(legno);
        assertThat(a.getCategoriaId()).isEqualTo(legno.getId());
        assertThat(a.getCategoriaPercorso()).isEqualTo("Materie prime › Legno");
        assertThat(a.getMacroCategoria()).isSameAs(mp);
        assertThat(repository.findById(legno.getId())).isEqualTo(Optional.of(legno));
    }

    // ------------------------------------------------------------------ dati

    private CategoriaArticolo categoria(String codice, String descrizione, CategoriaArticolo padre) {
        var c = new CategoriaArticolo();
        ReflectionTestUtils.setField(c, "id", sequenza.incrementAndGet());
        ReflectionTestUtils.setField(c, "tenantId", "t");
        c.setCodice(codice);
        c.setDescrizione(descrizione);
        c.setPadre(padre);
        tutte.add(c);
        return c;
    }

    private static Categoria dto(String codice, String descrizione, Long padreId) {
        return new Categoria(null, codice, descrizione, padreId, null, null, null, null, null, null, null, null,
                null, null, null);
    }
}
