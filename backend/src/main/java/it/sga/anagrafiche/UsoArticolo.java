package it.sga.anagrafiche;

import java.util.Optional;

/**
 * Verifica fornita dagli altri moduli (magazzino, distinta) prima di cambiare l'unità base di un
 * articolo: le quantità già registrate sono espresse in quell'unità e cambierebbero significato.
 * Le anagrafiche non dipendono così dai moduli che le usano.
 */
public interface UsoArticolo {

    /** Motivo per cui l'unità base dell'articolo non si può più cambiare, se c'è. */
    Optional<String> bloccaCambioUnita(Long articoloId);

    /** Motivo per cui l'articolo non può smettere di essere gestito a magazzino, se c'è. */
    default Optional<String> bloccaGestioneMagazzino(Long articoloId) {
        return Optional.empty();
    }
}
