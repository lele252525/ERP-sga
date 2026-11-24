package it.sga.anagrafiche;

import it.sga.common.BusinessException;
import it.sga.common.Repositories;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Anagrafica dei processi (lavorazioni) usati nei cicli delle distinte base. */
@Service
@Transactional
public class ProcessoService {

    private final ProcessoRepository repository;

    public ProcessoService(ProcessoRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<ProcessoDto> cerca(String testo, String reparto, Boolean esterno, boolean soloAttivi) {
        Specification<Processo> spec = (root, query, cb) -> {
            List<Predicate> filtri = new ArrayList<>();
            if (testo != null && !testo.isBlank()) {
                String like = "%" + testo.trim().toLowerCase(Locale.ROOT) + "%";
                filtri.add(cb.or(cb.like(cb.lower(root.get("codice")), like),
                        cb.like(cb.lower(root.get("descrizione")), like)));
            }
            if (reparto != null && !reparto.isBlank()) {
                filtri.add(cb.equal(cb.lower(root.get("reparto")), reparto.trim().toLowerCase(Locale.ROOT)));
            }
            if (esterno != null) {
                filtri.add(cb.equal(root.get("esterno"), esterno));
            }
            if (soloAttivi) {
                filtri.add(cb.isTrue(root.get("attivo")));
            }
            return cb.and(filtri.toArray(Predicate[]::new));
        };
        return repository.findAll(spec, Sort.by("codice")).stream().map(ProcessoDto::from).toList();
    }

    @Transactional(readOnly = true)
    public ProcessoDto dettaglio(Long id) {
        return ProcessoDto.from(trova(id));
    }

    @Transactional(readOnly = true)
    public List<String> reparti() {
        return repository.reparti();
    }

    public ProcessoDto crea(ProcessoDto dto) {
        BusinessException.check(!repository.existsByCodice(dto.codice().trim().toUpperCase()),
                "Esiste già un processo con codice " + dto.codice());
        var processo = new Processo();
        dto.applyTo(processo);
        return ProcessoDto.from(repository.save(processo));
    }

    public ProcessoDto aggiorna(Long id, ProcessoDto dto) {
        var processo = trova(id);
        BusinessException.check(!repository.existsByCodiceAndIdNot(dto.codice().trim().toUpperCase(), id),
                "Esiste già un processo con codice " + dto.codice());
        dto.applyTo(processo);
        return ProcessoDto.from(processo);
    }

    public void elimina(Long id) {
        var processo = trova(id);
        long distinte = repository.contaDistinte(id);
        BusinessException.check(distinte == 0,
                "Il processo " + processo.getCodice() + " è usato nel ciclo di " + distinte
                        + (distinte == 1 ? " distinta base" : " distinte base")
                        + ": non si può eliminare, ma si può disattivare.");
        repository.delete(processo);
        repository.flush();
    }

    public Processo trova(Long id) {
        return Repositories.trova(repository, id, "Processo");
    }
}
