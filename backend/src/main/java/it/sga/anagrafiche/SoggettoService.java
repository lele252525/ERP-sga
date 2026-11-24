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

@Service
@Transactional
public class SoggettoService {

    private final SoggettoRepository repository;

    public SoggettoService(SoggettoRepository repository) {
        this.repository = repository;
    }

    /**
     * @param ruolo CLIENTE restituisce clienti e clienti/fornitori; FORNITORE analogamente.
     */
    @Transactional(readOnly = true)
    public List<SoggettoDto> cerca(String testo, TipoSoggetto ruolo) {
        Specification<Soggetto> spec = (root, query, cb) -> {
            List<Predicate> filtri = new ArrayList<>();
            if (testo != null && !testo.isBlank()) {
                String like = "%" + testo.trim().toLowerCase() + "%";
                filtri.add(cb.or(
                        cb.like(cb.lower(cb.coalesce(root.get("denominazione"), "")), like),
                        cb.like(cb.lower(cb.coalesce(root.get("cognome"), "")), like),
                        cb.like(cb.lower(cb.coalesce(root.get("nome"), "")), like),
                        cb.like(cb.coalesce(root.get("partitaIva"), ""), like),
                        cb.like(cb.lower(cb.coalesce(root.get("codiceFiscale"), "")), like)));
            }
            if (ruolo != null && ruolo != TipoSoggetto.CLIENTE_FORNITORE) {
                filtri.add(root.get("tipo").in(ruolo, TipoSoggetto.CLIENTE_FORNITORE));
            }
            return cb.and(filtri.toArray(Predicate[]::new));
        };
        return repository.findAll(spec, Sort.by("denominazione", "cognome")).stream().map(SoggettoDto::from).toList();
    }

    @Transactional(readOnly = true)
    public SoggettoDto dettaglio(Long id) {
        return SoggettoDto.from(trova(id));
    }

    public SoggettoDto crea(SoggettoDto dto) {
        var soggetto = new Soggetto();
        dto.applyTo(soggetto);
        valida(soggetto);
        return SoggettoDto.from(repository.save(soggetto));
    }

    public SoggettoDto aggiorna(Long id, SoggettoDto dto) {
        var soggetto = trova(id);
        dto.applyTo(soggetto);
        valida(soggetto);
        return SoggettoDto.from(soggetto);
    }

    public void elimina(Long id) {
        repository.delete(trova(id));
        repository.flush();
    }

    public Soggetto trova(Long id) {
        return Repositories.trova(repository, id, "Soggetto");
    }

    private static void valida(Soggetto s) {
        boolean personaGiuridica = s.getDenominazione() != null;
        BusinessException.check(personaGiuridica || (s.getNome() != null && s.getCognome() != null),
                "Indicare la ragione sociale oppure nome e cognome");
        if ("IT".equals(s.getNazione()) && s.getPartitaIva() != null) {
            BusinessException.check(PartitaIva.valida(s.getPartitaIva()),
                    "Partita IVA " + s.getPartitaIva() + " non valida");
        }
        BusinessException.check(s.getPartitaIva() != null || s.getCodiceFiscale() != null,
                "Indicare almeno partita IVA o codice fiscale (obbligatori per la fattura elettronica)");
    }
}
