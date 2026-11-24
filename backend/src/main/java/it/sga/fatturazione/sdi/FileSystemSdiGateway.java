package it.sga.fatturazione.sdi;

import it.sga.config.SgaProperties;
import it.sga.tenant.TenantContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Canale "filesystem": scrive l'XML in {@code sga.sdi.cartella-output/<tenant>/}.
 * Utile in sviluppo e come ripiego per il caricamento manuale sul portale "Fatture e Corrispettivi".
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "sga.sdi", name = "canale", havingValue = "filesystem", matchIfMissing = true)
public class FileSystemSdiGateway implements SdiGateway {

    private final Path cartella;

    public FileSystemSdiGateway(SgaProperties properties) {
        this.cartella = Path.of(properties.sdi().cartellaOutput()).toAbsolutePath().normalize();
    }

    @Override
    public EsitoInvio invia(String nomeFile, String xml) {
        try {
            var dir = cartella.resolve(TenantContext.require());
            Files.createDirectories(dir);
            var file = dir.resolve(nomeFile);
            Files.writeString(file, xml, StandardCharsets.UTF_8);
            log.info("Fattura elettronica salvata in {}", file.toAbsolutePath());
            return new EsitoInvio(true, null, "File XML pronto per l'invio: caricalo sul portale Fatture e Corrispettivi "
                    + "dell'Agenzia delle Entrate e registra poi l'esito. Copia salvata in " + file.toAbsolutePath());
        } catch (IOException e) {
            throw new UncheckedIOException("Impossibile salvare il file " + nomeFile, e);
        }
    }
}
