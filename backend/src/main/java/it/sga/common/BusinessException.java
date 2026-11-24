package it.sga.common;

/** Violazione di una regola di business: HTTP 422. */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }

    public static void check(boolean condizione, String messaggio) {
        if (!condizione) {
            throw new BusinessException(messaggio);
        }
    }
}
