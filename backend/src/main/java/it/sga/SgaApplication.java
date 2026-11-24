package it.sga;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

/**
 * Gli utenti sono gestiti da SGA (tabella utente): si esclude l'utente in memoria
 * con password generata che Spring Boot creerebbe altrimenti.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class SgaApplication {

    public static void main(String[] args) {
        SpringApplication.run(SgaApplication.class, args);
    }
}
