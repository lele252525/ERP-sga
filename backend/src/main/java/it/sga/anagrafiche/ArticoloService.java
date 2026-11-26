package it.sga.anagrafiche;

import it.sga.common.BusinessException;
import it.sga.common.Repositories;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class ArticoloService {

    private final ArticoloRepository repository;
    private final UnitaMisuraRepository unita;
    private final List<UsoArticolo> usi;
    private final SoggettoRepository soggetti;

    public ArticoloService(ArticoloRepository repository, UnitaMisuraRepository unita, List<UsoArticolo> usi,
                           SoggettoRepository soggetti) {
        this.repository = repository;
        this.unita = unita;
        this.usi = usi;
        this.soggetti = soggetti;
    }

    @Transactional(readOnly = true)
    public List<ArticoloDto> cerca(String testo, TipoArticolo tipo, boolean soloAttivi) {
        Specification<Articolo> spec = (root, query, cb) -> {
            List<Predicate> filtri = new ArrayList<>();
            if (testo != null && !testo.isBlank()) {
                String like = "%" + testo.trim().toLowerCase() + "%";
                filtri.add(cb.or(cb.like(cb.lower(root.get("codice")), like),
                        cb.like(cb.lower(root.get("descrizione")), like)));
            }
            if (tipo != null) {
                filtri.add(cb.equal(root.get("tipo"), tipo));
            }
            if (soloAttivi) {
                filtri.add(cb.isTrue(root.get("attivo")));
            }
            return cb.and(filtri.toArray(Predicate[]::new));
        };
        return repository.findAll(spec, Sort.by("codice")).stream().map(ArticoloDto::from).toList();
    }

    @Transactional(readOnly = true)
    public ArticoloDto dettaglio(Long id) {
        return ArticoloDto.from(trova(id));
    }

    public ArticoloDto crea(ArticoloDto dto) {
        BusinessException.check(!repository.existsByCodice(dto.codice().trim().toUpperCase()),
                "Esiste già un articolo con codice " + dto.codice());
        var articolo = new Articolo();
        dto.applyTo(articolo);
        applicaFornitore(articolo, dto.fornitoreId());
        valida(articolo);
        validaUnita(articolo);
        return ArticoloDto.from(repository.save(articolo));
    }

    public ArticoloDto aggiorna(Long id, ArticoloDto dto) {
        var articolo = trova(id);
        BusinessException.check(!repository.existsByCodiceAndIdNot(dto.codice().trim().toUpperCase(), id),
                "Esiste già un articolo con codice " + dto.codice());
        var unitaPrima = articolo.getUnitaMisura();
        var gestitoPrima = articolo.isGestitoAMagazzino();
        dto.applyTo(articolo);
        applicaFornitore(articolo, dto.fornitoreId());
        valida(articolo);
        validaUnita(articolo);
        if (gestitoPrima && !articolo.isGestitoAMagazzino()) {
            for (var uso : usi) {
                uso.bloccaGestioneMagazzino(id).ifPresent(motivo -> {
                    throw new BusinessException(articolo.getCodice() + " non può diventare "
                            + (articolo.getTipo() == TipoArticolo.FITTIZIO ? "fittizio" : "non gestito a magazzino")
                            + ": " + motivo);
                });
            }
        }
        if (!unitaPrima.equals(articolo.getUnitaMisura())) {
            for (var uso : usi) {
                uso.bloccaCambioUnita(id).ifPresent(motivo -> {
                    throw new BusinessException("L'unità base di " + articolo.getCodice() + " non si può più cambiare da "
                            + unitaPrima + " a " + articolo.getUnitaMisura() + ": " + motivo);
                });
            }
        }
        return ArticoloDto.from(articolo);
    }

    public void elimina(Long id) {
        repository.delete(trova(id));
        repository.flush();
    }

    public Articolo trova(Long id) {
        return Repositories.trova(repository, id, "Articolo");
    }

    private void applicaFornitore(Articolo a, Long fornitoreId) {
        if (fornitoreId == null) {
            a.setFornitore(null);
            return;
        }
        var fornitore = Repositories.trova(soggetti, fornitoreId, "Fornitore");
        BusinessException.check(fornitore.getTipo() != TipoSoggetto.CLIENTE,
                fornitore.getNomeVisualizzato() + " è un cliente, non un fornitore");
        a.setFornitore(fornitore);
    }

    private void validaUnita(Articolo a) {
        var u = unita.findByCodice(a.getUnitaMisura());
        BusinessException.check(u.isPresent(),
                "L'unità di misura " + a.getUnitaMisura() + " non esiste: aggiungila in Unità di misura");
        BusinessException.check(u.get().isAttivo() || a.getId() != null,
                "L'unità di misura " + a.getUnitaMisura() + " è disattivata");
    }

    private static void valida(Articolo a) {
        BusinessException.check(a.getAliquotaIva().compareTo(BigDecimal.ZERO) > 0 || a.getNaturaIva() != null,
                "Per gli articoli con aliquota IVA 0% è obbligatoria la natura (N1..N7)");
        BusinessException.check(a.getTipo() != TipoArticolo.SERVIZIO || !a.isGestitoAMagazzino(),
                "I servizi non possono essere gestiti a magazzino");
    }
}
