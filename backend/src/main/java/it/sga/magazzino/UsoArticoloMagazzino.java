package it.sga.magazzino;

import it.sga.anagrafiche.UsoArticolo;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** L'unità base di un articolo con movimenti non si cambia: le quantità registrate sono in quell'unità. */
@Component
class UsoArticoloMagazzino implements UsoArticolo {

    private final MovimentoMagazzinoRepository movimenti;
    private final RegistroMagazzino registro;

    UsoArticoloMagazzino(MovimentoMagazzinoRepository movimenti, RegistroMagazzino registro) {
        this.movimenti = movimenti;
        this.registro = registro;
    }

    @Override
    public Optional<String> bloccaCambioUnita(Long articoloId) {
        return movimenti.existsByArticoloId(articoloId)
                ? Optional.of("ha già movimenti di magazzino")
                : Optional.empty();
    }

    /** Con una giacenza diversa da zero l'articolo resta gestito a magazzino: la merce c'è. */
    @Override
    public Optional<String> bloccaGestioneMagazzino(Long articoloId) {
        return registro.saldo(articoloId, null).signum() != 0
                ? Optional.of("ha una giacenza diversa da zero")
                : Optional.empty();
    }
}
