package it.sga.common;

/** L'utente è autenticato ma non può eseguire l'operazione richiesta: HTTP 403. */
public class PermessoNegatoException extends RuntimeException {

    public PermessoNegatoException(String message) {
        super(message);
    }
}
