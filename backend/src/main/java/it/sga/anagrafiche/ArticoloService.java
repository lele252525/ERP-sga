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

    public ArticoloService(ArticoloRepository repository) {
        this.repository = repository;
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
        valida(articolo);
        return ArticoloDto.from(repository.save(articolo));
    }

    public ArticoloDto aggiorna(Long id, ArticoloDto dto) {
        var articolo = trova(id);
        BusinessException.check(!repository.existsByCodiceAndIdNot(dto.codice().trim().toUpperCase(), id),
                "Esiste già un articolo con codice " + dto.codice());
        dto.applyTo(articolo);
        valida(articolo);
        return ArticoloDto.from(articolo);
    }

    public void elimina(Long id) {
        repository.delete(trova(id));
        repository.flush();
    }

    public Articolo trova(Long id) {
        return Repositories.trova(repository, id, "Articolo");
    }

    private static void valida(Articolo a) {
        BusinessException.check(a.getAliquotaIva().compareTo(BigDecimal.ZERO) > 0 || a.getNaturaIva() != null,
                "Per gli articoli con aliquota IVA 0% è obbligatoria la natura (N1..N7)");
        BusinessException.check(a.getTipo() != TipoArticolo.SERVIZIO || !a.isGestitoAMagazzino(),
                "I servizi non possono essere gestiti a magazzino");
    }
}
