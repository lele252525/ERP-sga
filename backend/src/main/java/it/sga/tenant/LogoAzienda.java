package it.sga.tenant;

import it.sga.common.BusinessException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.jdbc.core.JdbcTemplate;
import it.sga.sicurezza.Sicurezza;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

/**
 * Logo dell'azienda corrente, stampato nell'intestazione dei documenti PDF.
 * Accetta PNG o JPEG fino a 1 MB; l'immagine è verificata prima del salvataggio
 * (dimensioni lette dall'intestazione, prova di inserimento in un PDF).
 */
@Service
public class LogoAzienda {

    public static final int DIMENSIONE_MASSIMA = 1024 * 1024;
    private static final int LATO_MASSIMO = 5000;

    public record Logo(byte[] contenuto, String tipo, int larghezza, int altezza) {
    }

    private final JdbcTemplate jdbc;

    public LogoAzienda(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Logo> leggi() {
        return jdbc.query("SELECT contenuto, tipo, larghezza, altezza FROM azienda_logo WHERE tenant_id = ?",
                (rs, i) -> new Logo(rs.getBytes(1), rs.getString(2), rs.getInt(3), rs.getInt(4)),
                TenantContext.require()).stream().findFirst();
    }

    /** Legge il corpo della richiesta senza superare il limite, poi valida e salva. */
    public Logo salva(InputStream corpo) throws IOException {
        byte[] contenuto = corpo.readNBytes(DIMENSIONE_MASSIMA + 1);
        BusinessException.check(contenuto.length > 0, "Nessun file ricevuto: scegli un'immagine PNG o JPEG.");
        BusinessException.check(contenuto.length <= DIMENSIONE_MASSIMA,
                "Il logo supera 1 MB: riducilo (per la stampa bastano circa 600 pixel di larghezza).");
        String tipo = tipo(contenuto);
        BusinessException.check(tipo != null, "Il logo deve essere un'immagine PNG o JPEG.");
        int[] misure = misure(contenuto);
        verificaStampabile(contenuto);
        jdbc.update("""
                        INSERT INTO azienda_logo (tenant_id, contenuto, tipo, larghezza, altezza, updated_at, updated_by)
                        VALUES (?, ?, ?, ?, ?, now(), ?)
                        ON CONFLICT (tenant_id) DO UPDATE SET contenuto = EXCLUDED.contenuto, tipo = EXCLUDED.tipo,
                            larghezza = EXCLUDED.larghezza, altezza = EXCLUDED.altezza,
                            updated_at = now(), updated_by = EXCLUDED.updated_by""",
                TenantContext.require(), contenuto, tipo, misure[0], misure[1], Sicurezza.usernameCorrente());
        return new Logo(contenuto, tipo, misure[0], misure[1]);
    }

    public void elimina() {
        jdbc.update("DELETE FROM azienda_logo WHERE tenant_id = ?", TenantContext.require());
    }

    static String tipo(byte[] b) {
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "image/png";
        }
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        return null;
    }

    /** Larghezza e altezza lette dall'intestazione, senza decodificare l'immagine. */
    private static int[] misure(byte[] contenuto) throws IOException {
        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(contenuto))) {
            var lettori = ImageIO.getImageReaders(input);
            BusinessException.check(lettori.hasNext(), "Il file non è un'immagine leggibile.");
            var lettore = lettori.next();
            try {
                lettore.setInput(input);
                int w = lettore.getWidth(0);
                int h = lettore.getHeight(0);
                BusinessException.check(w > 0 && h > 0 && w <= LATO_MASSIMO && h <= LATO_MASSIMO,
                        "Il logo deve misurare al massimo " + LATO_MASSIMO + " × " + LATO_MASSIMO + " pixel.");
                return new int[]{w, h};
            } catch (IOException e) {
                throw new BusinessException("Il file non è un'immagine leggibile.");
            } finally {
                lettore.dispose();
            }
        }
    }

    private static void verificaStampabile(byte[] contenuto) {
        try (var prova = new PDDocument()) {
            PDImageXObject.createFromByteArray(prova, contenuto, "logo");
        } catch (IOException | RuntimeException e) {
            throw new BusinessException("Questa immagine non si può usare nelle stampe: salvala di nuovo come PNG e riprova.");
        }
    }

}
