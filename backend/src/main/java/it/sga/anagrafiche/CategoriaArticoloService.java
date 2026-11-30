package it.sga.anagrafiche;

import it.sga.anagrafiche.CategoriaArticoloDto.Categoria;
import it.sga.anagrafiche.CategoriaArticoloDto.Nodo;
import it.sga.anagrafiche.CategoriaArticoloDto.Voce;
import it.sga.common.BusinessException;
import it.sga.common.Repositories;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Albero delle categorie degli articoli: macro categorie (livello 1) e categorie sotto di esse,
 * fino a {@link CategoriaArticolo#PROFONDITA_MASSIMA} livelli.
 * <ul>
 *   <li>una categoria non può stare sotto se stessa o sotto una sua sottocategoria;</li>
 *   <li>spostando una categoria si sposta tutto il suo ramo, che deve restare entro i livelli ammessi;</li>
 *   <li>sotto una categoria disattivata non si aggiungono sottocategorie e non si assegnano articoli;</li>
 *   <li>si elimina solo una categoria senza sottocategorie e senza articoli: le altre si disattivano.</li>
 * </ul>
 */
@Service
@Transactional
public class CategoriaArticoloService {

    private static final Comparator<CategoriaArticolo> ORDINE =
            Comparator.comparingInt(CategoriaArticolo::getOrdine).thenComparing(CategoriaArticolo::getCodice);

    private final CategoriaArticoloRepository repository;

    public CategoriaArticoloService(CategoriaArticoloRepository repository) {
        this.repository = repository;
    }

    // ------------------------------------------------------------------ lettura

    /** Albero completo; con {@code soloUsabili} si escludono i rami disattivati. */
    @Transactional(readOnly = true)
    public List<Nodo> albero(boolean soloUsabili) {
        var a = new Albero();
        return a.radici.stream()
                .filter(c -> !soloUsabili || c.isAttiva())
                .map(c -> nodo(a, c, 1, true, soloUsabili))
                .toList();
    }

    /** Elenco piatto in ordine di albero, con percorso e livello (per le tendine). */
    @Transactional(readOnly = true)
    public List<Voce> elenco(boolean soloUsabili) {
        var a = new Albero();
        List<Voce> voci = new ArrayList<>();
        for (var radice : a.radici) {
            aggiungiVoci(a, radice, 1, "", radice.getId(), true, soloUsabili, voci);
        }
        return voci;
    }

    @Transactional(readOnly = true)
    public Categoria dettaglio(Long id) {
        return toDto(trova(id), new Albero());
    }

    /** La categoria e tutte le sue sottocategorie, per filtrare gli articoli di un ramo. */
    @Transactional(readOnly = true)
    public Set<Long> ramo(Long id) {
        trova(id);
        Set<Long> ids = new LinkedHashSet<>();
        new Albero().ramo(id, ids);
        return ids;
    }

    // ------------------------------------------------------------------ scrittura

    public Categoria crea(Categoria dto) {
        var codice = dto.codice().trim().toUpperCase();
        BusinessException.check(!repository.existsByCodice(codice), "Esiste già una categoria con codice " + codice);
        var albero = new Albero();
        var categoria = new CategoriaArticolo();
        applica(categoria, dto, albero);
        return toDto(repository.save(categoria), albero);
    }

    public Categoria aggiorna(Long id, Categoria dto) {
        var categoria = trova(id);
        var codice = dto.codice().trim().toUpperCase();
        BusinessException.check(!repository.existsByCodiceAndIdNot(codice, id),
                "Esiste già una categoria con codice " + codice);
        var albero = new Albero();
        applica(categoria, dto, albero);
        repository.flush();
        return toDto(categoria, albero);
    }

    public void elimina(Long id) {
        var categoria = trova(id);
        var albero = new Albero();
        int sotto = albero.figliDi(id).size();
        BusinessException.check(sotto == 0, "La categoria " + categoria.getCodice() + " ha " + sotto
                + (sotto == 1 ? " sottocategoria" : " sottocategorie")
                + ": spostale o eliminale prima, oppure disattiva la categoria");
        long articoli = albero.diretti.getOrDefault(id, 0L);
        BusinessException.check(articoli == 0, "La categoria " + categoria.getCodice() + " è assegnata a " + articoli
                + (articoli == 1 ? " articolo" : " articoli")
                + ": spostali in un'altra categoria oppure disattiva la categoria");
        repository.delete(categoria);
        repository.flush();
    }

    public CategoriaArticolo trova(Long id) {
        return Repositories.trova(repository, id, "Categoria");
    }

    // ------------------------------------------------------------------ regole

    private void applica(CategoriaArticolo c, Categoria dto, Albero albero) {
        c.setCodice(dto.codice().trim().toUpperCase());
        c.setDescrizione(dto.descrizione().trim());
        c.setOrdine(dto.ordine() == null ? 0 : dto.ordine());
        c.setAttiva(dto.attiva() == null || dto.attiva());
        c.setNote(dto.note() == null || dto.note().isBlank() ? null : dto.note().trim());
        if (dto.padreId() == null) {
            c.setPadre(null);
            return;
        }
        var padre = trova(dto.padreId());
        if (c.getId() != null) {
            BusinessException.check(!c.getId().equals(padre.getId()),
                    "La categoria " + c.getCodice() + " non può stare sotto se stessa");
            BusinessException.check(!padre.appartieneA(c.getId()),
                    "La categoria " + c.getCodice() + " non può stare sotto " + padre.getCodice()
                            + ", che è una sua sottocategoria");
        }
        int altezza = c.getId() == null ? 1 : albero.altezza(c.getId());
        BusinessException.check(padre.getLivello() + altezza <= CategoriaArticolo.PROFONDITA_MASSIMA,
                "Sotto " + padre.getCodice() + " la categoria " + c.getCodice()
                        + (altezza > 1 ? " con le sue sottocategorie" : "")
                        + " supererebbe i " + CategoriaArticolo.PROFONDITA_MASSIMA + " livelli dell'albero");
        boolean nuovoPadre = c.getPadre() == null || !Objects.equals(c.getPadre().getId(), padre.getId());
        BusinessException.check(!nuovoPadre || padre.isUsabile(),
                "La categoria " + padre.getCodice() + " è disattivata: riattivala prima di metterci sottocategorie");
        c.setPadre(padre);
    }

    // ------------------------------------------------------------------ mapping

    private Nodo nodo(Albero a, CategoriaArticolo c, int livello, boolean padreUsabile, boolean soloUsabili) {
        boolean usabile = padreUsabile && c.isAttiva();
        var figli = a.figliDi(c.getId()).stream()
                .filter(f -> !soloUsabili || f.isAttiva())
                .map(f -> nodo(a, f, livello + 1, usabile, soloUsabili))
                .toList();
        return new Nodo(c.getId(), c.getCodice(), c.getDescrizione(), padreId(c), livello, c.getOrdine(),
                c.isAttiva(), usabile, c.getNote(), a.diretti.getOrDefault(c.getId(), 0L), a.totali(c.getId()), figli);
    }

    private void aggiungiVoci(Albero a, CategoriaArticolo c, int livello, String prefisso, Long macroId,
                              boolean padreUsabile, boolean soloUsabili, List<Voce> voci) {
        boolean usabile = padreUsabile && c.isAttiva();
        if (soloUsabili && !usabile) {
            return;
        }
        var percorso = prefisso.isEmpty() ? c.getDescrizione() : prefisso + CategoriaArticolo.SEPARATORE + c.getDescrizione();
        voci.add(new Voce(c.getId(), c.getCodice(), c.getDescrizione(), padreId(c), livello, percorso, macroId,
                c.isAttiva(), usabile));
        for (var f : a.figliDi(c.getId())) {
            aggiungiVoci(a, f, livello + 1, percorso, macroId, usabile, soloUsabili, voci);
        }
    }

    private Categoria toDto(CategoriaArticolo c, Albero a) {
        var padre = c.getPadre();
        return new Categoria(c.getId(), c.getCodice(), c.getDescrizione(), padreId(c), c.getOrdine(), c.isAttiva(),
                c.getNote(), padre == null ? null : padre.getDescrizione(), c.getLivello(), c.getPercorso(),
                c.getMacroCategoria().getId(), c.isUsabile(), a.diretti.getOrDefault(c.getId(), 0L),
                a.totali(c.getId()), a.figliDi(c.getId()).size());
    }

    private static Long padreId(CategoriaArticolo c) {
        return c.getPadre() == null ? null : c.getPadre().getId();
    }

    /** Fotografia dell'albero dell'azienda: categorie per padre e articoli assegnati a ognuna. */
    private final class Albero {

        final List<CategoriaArticolo> radici = new ArrayList<>();
        final Map<Long, List<CategoriaArticolo>> figli = new HashMap<>();
        final Map<Long, Long> diretti = new HashMap<>();

        Albero() {
            var tutte = new ArrayList<>(repository.findAll());
            tutte.sort(ORDINE);
            for (var c : tutte) {
                if (c.getPadre() == null) {
                    radici.add(c);
                } else {
                    figli.computeIfAbsent(c.getPadre().getId(), k -> new ArrayList<>()).add(c);
                }
            }
            for (Object[] r : repository.contaArticoli()) {
                diretti.put((Long) r[0], ((Number) r[1]).longValue());
            }
        }

        List<CategoriaArticolo> figliDi(Long id) {
            return id == null ? List.of() : figli.getOrDefault(id, List.of());
        }

        long totali(Long id) {
            long n = diretti.getOrDefault(id, 0L);
            for (var f : figliDi(id)) {
                n += totali(f.getId());
            }
            return n;
        }

        /** Livelli del ramo che parte da {@code id} (1 = nessuna sottocategoria). */
        int altezza(Long id) {
            int h = 0;
            for (var f : figliDi(id)) {
                h = Math.max(h, altezza(f.getId()));
            }
            return h + 1;
        }

        void ramo(Long id, Set<Long> ids) {
            if (ids.add(id)) {
                for (var f : figliDi(id)) {
                    ramo(f.getId(), ids);
                }
            }
        }
    }
}
