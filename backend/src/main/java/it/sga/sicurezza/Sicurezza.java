package it.sga.sicurezza;

import it.sga.tenant.TenantContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/** Accesso all'utente della richiesta corrente. */
public final class Sicurezza {

    /** Autore registrato nei campi created_by / updated_by quando non c'è un utente (avvio, procedure). */
    public static final String SISTEMA = "sistema";

    private Sicurezza() {
    }

    public static Optional<UtenteAutenticato> utenteCorrente() {
        var autenticazione = SecurityContextHolder.getContext().getAuthentication();
        if (autenticazione != null && autenticazione.getPrincipal() instanceof UtenteAutenticato utente) {
            return Optional.of(utente);
        }
        return Optional.empty();
    }

    public static UtenteAutenticato richiediUtente() {
        return utenteCorrente().orElseThrow(() -> new IllegalStateException("Nessun utente autenticato"));
    }

    public static String usernameCorrente() {
        return utenteCorrente().map(UtenteAutenticato::username).orElse(SISTEMA);
    }

    /** Ruolo dell'utente corrente nell'azienda corrente, {@code null} se assente. */
    public static Ruolo ruoloCorrente() {
        return utenteCorrente().map(u -> u.ruoloIn(TenantContext.get())).orElse(null);
    }

    /** {@code true} se l'utente corrente, nell'azienda corrente, ha almeno il livello indicato sul modulo. */
    public static boolean puo(Modulo modulo, Livello livello) {
        return Permessi.consente(ruoloCorrente(), modulo, livello);
    }
}
