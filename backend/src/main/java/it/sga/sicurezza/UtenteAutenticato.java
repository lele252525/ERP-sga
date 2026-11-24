package it.sga.sicurezza;

import java.util.Map;

/**
 * Utente della richiesta corrente, ricostruito dalla sessione a ogni richiesta:
 * ruoli, disattivazione e revoche hanno effetto subito, senza attendere la scadenza del token.
 *
 * @param aziende aziende attive a cui l'utente è abilitato, con il ruolo in ciascuna
 */
public record UtenteAutenticato(Long id, String username, String nomeCompleto, boolean superAmministratore,
                                boolean deveCambiarePassword, Map<String, Ruolo> aziende, Long sessioneId) {

    public UtenteAutenticato {
        aziende = Map.copyOf(aziende);
    }

    /**
     * Ruolo nell'azienda indicata, {@code null} se non abilitato.
     * Il super-amministratore è amministratore di tutte le aziende.
     */
    public Ruolo ruoloIn(String tenantId) {
        if (tenantId == null) {
            return null;
        }
        return superAmministratore ? Ruolo.AMMINISTRATORE : aziende.get(tenantId);
    }
}
