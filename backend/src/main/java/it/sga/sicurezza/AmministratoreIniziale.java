package it.sga.sicurezza;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/**
 * Al primo avvio, se non esiste nessun utente, crea il super-amministratore
 * ({@code sga.sicurezza.amministratore-iniziale.*}, variabili {@code SGA_ADMIN_USERNAME} e
 * {@code SGA_ADMIN_PASSWORD}). Senza password ne genera una casuale e la scrive una sola volta nel log.
 * Al primo accesso la password va comunque cambiata.
 */
@Slf4j
@Component
public class AmministratoreIniziale implements ApplicationRunner {

    private final UtenteRepository utenti;
    private final PasswordEncoder encoder;
    private final SicurezzaProperties properties;
    private final Clock clock;

    public AmministratoreIniziale(UtenteRepository utenti, PasswordEncoder encoder, SicurezzaProperties properties,
                                  Clock clock) {
        this.utenti = utenti;
        this.encoder = encoder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (utenti.count() > 0) {
            return;
        }
        var config = properties.amministratoreIniziale();
        var username = Credenziali.validaUsername(config.username());
        boolean generata = config.password() == null || config.password().isBlank();
        var password = generata ? Credenziali.passwordProvvisoria() : config.password();

        var admin = new Utente();
        admin.setUsername(username);
        admin.setNome("Amministratore");
        admin.setSuperAmministratore(true);
        admin.setDeveCambiarePassword(true);
        admin.setPasswordHash(encoder.encode(password));
        admin.setPasswordModificataIl(clock.instant());
        utenti.save(admin);

        if (generata) {
            log.warn("""

                    ===================================================================
                     Creato il super-amministratore iniziale
                       nome utente: {}
                       password provvisoria: {}
                     Va cambiata al primo accesso. Questo messaggio non verrà ripetuto.
                    ===================================================================""", username, password);
        } else {
            log.warn("Creato il super-amministratore iniziale '{}' con la password di SGA_ADMIN_PASSWORD:"
                    + " va cambiata al primo accesso.", username);
        }
    }
}
