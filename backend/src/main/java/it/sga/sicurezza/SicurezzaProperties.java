package it.sga.sicurezza;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Proprietà "sga.sicurezza.*".
 *
 * @param durataMassimaSessione  oltre questo tempo dal login la sessione scade comunque
 * @param inattivitaMassima      la sessione scade se non viene usata per questo tempo
 * @param maxTentativiFalliti    tentativi di login errati consecutivi prima del blocco
 * @param durataBlocco           durata del blocco dell'account dopo troppi tentativi errati
 * @param amministratoreIniziale account creato al primo avvio, se non esiste nessun utente
 */
@ConfigurationProperties(prefix = "sga.sicurezza")
public record SicurezzaProperties(Duration durataMassimaSessione, Duration inattivitaMassima,
                                  Integer maxTentativiFalliti, Duration durataBlocco,
                                  AmministratoreIniziale amministratoreIniziale) {

    public SicurezzaProperties {
        if (durataMassimaSessione == null) durataMassimaSessione = Duration.ofHours(12);
        if (inattivitaMassima == null) inattivitaMassima = Duration.ofHours(2);
        if (maxTentativiFalliti == null) maxTentativiFalliti = 5;
        if (durataBlocco == null) durataBlocco = Duration.ofMinutes(15);
        if (amministratoreIniziale == null) amministratoreIniziale = new AmministratoreIniziale(null, null);
    }

    /** Valori predefiniti, usati anche nei test. */
    public static SicurezzaProperties predefinite() {
        return new SicurezzaProperties(null, null, null, null, null);
    }

    /**
     * @param username nome utente (predefinito "admin")
     * @param password password iniziale; se vuota ne viene generata una casuale, scritta una sola volta nel log
     */
    public record AmministratoreIniziale(String username, String password) {
        public AmministratoreIniziale {
            if (username == null || username.isBlank()) username = "admin";
        }
    }
}
