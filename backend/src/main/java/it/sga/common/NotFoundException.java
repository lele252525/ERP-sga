package it.sga.common;

/** Risorsa inesistente (o appartenente a un altro tenant): HTTP 404. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }

    public static NotFoundException of(String entita, Object id) {
        return new NotFoundException(entita + " " + id + " non trovato/a");
    }
}
