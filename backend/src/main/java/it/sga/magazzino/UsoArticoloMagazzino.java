package it.sga.magazzino;

import it.sga.anagrafiche.UsoArticolo;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** L'unità base di un articolo con movimenti non si cambia: le quantità registrate sono in quell'unità. */
@Component
class UsoArticoloMagazzino implements UsoArticolo {

    private final MovimentoMagazzinoRepository movimenti;

    UsoArticoloMagazzino(MovimentoMagazzinoRepository movimenti) {
        this.movimenti = movimenti;
    }

    @Override
    public Optional<String> bloccaCambioUnita(Long articoloId) {
        return movimenti.existsByArticoloId(articoloId)
                ? Optional.of("ha già movimenti di magazzino")
                : Optional.empty();
    }
}
