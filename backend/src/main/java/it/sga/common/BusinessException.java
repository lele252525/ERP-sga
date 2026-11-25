package it.sga.common;

/**
 * Violazione di una regola di business: HTTP 422.
 * <p>
 * Il codice è {@link CodiceErrore#REGOLA_VIOLATA} salvo i casi che un client può voler
 * riconoscere senza leggere il testo (giacenza insufficiente, documento non modificabile, ...).
 */
public class BusinessException extends RuntimeException {

    private final CodiceErrore codice;

    public BusinessException(String message) {
        this(CodiceErrore.REGOLA_VIOLATA, message);
    }

    public BusinessException(CodiceErrore codice, String message) {
        super(message);
        this.codice = codice;
    }

    public CodiceErrore getCodice() {
        return codice;
    }

    public static void check(boolean condizione, String messaggio) {
        if (!condizione) {
            throw new BusinessException(messaggio);
        }
    }

    public static void check(boolean condizione, CodiceErrore codice, String messaggio) {
        if (!condizione) {
            throw new BusinessException(codice, messaggio);
        }
    }
}
