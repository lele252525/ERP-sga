package it.sga.distintabase;

import it.sga.anagrafiche.UsoArticolo;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** L'unità base di un componente usato nelle distinte non si cambia: le quantità sono in quell'unità. */
@Component
class UsoArticoloDistinta implements UsoArticolo {

    private final DistintaBaseRepository repository;

    UsoArticoloDistinta(DistintaBaseRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<String> bloccaCambioUnita(Long articoloId) {
        return repository.doveUsato(articoloId).isEmpty()
                ? Optional.empty()
                : Optional.of("è componente di una o più distinte");
    }
}
