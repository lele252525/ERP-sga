package it.sga.common;

/** Login non riuscito (credenziali errate, account bloccato o disattivato): HTTP 401. */
public class AutenticazioneException extends RuntimeException {

    private final CodiceErrore codice;

    public AutenticazioneException(CodiceErrore codice, String message) {
        super(message);
        this.codice = codice;
    }

    public CodiceErrore getCodice() {
        return codice;
    }
}
