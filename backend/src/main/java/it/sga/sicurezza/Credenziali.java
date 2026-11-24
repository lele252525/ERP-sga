package it.sga.sicurezza;

import it.sga.common.BusinessException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.regex.Pattern;

/** Regole su nomi utente e password, generazione di password provvisorie e token di sessione. */
public final class Credenziali {

    public static final int LUNGHEZZA_MINIMA_PASSWORD = 10;
    public static final int LUNGHEZZA_MASSIMA_PASSWORD = 128;

    /** Lettere, cifre e . _ @ - ; da 3 a 100 caratteri; si salva sempre in minuscolo. */
    public static final String FORMATO_USERNAME = "^[A-Za-z0-9][A-Za-z0-9._@-]{2,99}$";
    private static final Pattern USERNAME = Pattern.compile(FORMATO_USERNAME);

    /** Senza caratteri facili da confondere (0/O, 1/l/I) per le password da dettare o copiare. */
    private static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private Credenziali() {
    }

    /** Nome utente normalizzato (senza spazi, minuscolo), {@code null} se vuoto. */
    public static String normalizzaUsername(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        return username.trim().toLowerCase(Locale.ROOT);
    }

    public static String validaUsername(String username) {
        var normalizzato = normalizzaUsername(username);
        BusinessException.check(normalizzato != null && USERNAME.matcher(normalizzato).matches(),
                "Nome utente non valido: da 3 a 100 caratteri tra lettere, cifre e . _ @ -, iniziando con una lettera o una cifra.");
        return normalizzato;
    }

    /** Verifica i requisiti minimi della password; in caso contrario {@link BusinessException} (422). */
    public static void validaPassword(String password, String username) {
        BusinessException.check(password != null && password.length() >= LUNGHEZZA_MINIMA_PASSWORD,
                "La password deve avere almeno " + LUNGHEZZA_MINIMA_PASSWORD + " caratteri.");
        BusinessException.check(password.length() <= LUNGHEZZA_MASSIMA_PASSWORD,
                "La password può avere al massimo " + LUNGHEZZA_MASSIMA_PASSWORD + " caratteri.");
        BusinessException.check(password.chars().anyMatch(Character::isLetter)
                        && password.chars().anyMatch(Character::isDigit),
                "La password deve contenere almeno una lettera e almeno una cifra.");
        var nome = normalizzaUsername(username);
        BusinessException.check(nome == null || !password.toLowerCase(Locale.ROOT).contains(nome),
                "La password non può contenere il nome utente.");
    }

    /** Password provvisoria casuale di 14 caratteri, con almeno una lettera e una cifra. */
    public static String passwordProvvisoria() {
        while (true) {
            var sb = new StringBuilder(14);
            for (int i = 0; i < 14; i++) {
                sb.append(ALFABETO.charAt(RANDOM.nextInt(ALFABETO.length())));
            }
            var password = sb.toString();
            if (password.chars().anyMatch(Character::isLetter) && password.chars().anyMatch(Character::isDigit)) {
                return password;
            }
        }
    }

    /** Token di sessione: 256 bit casuali in Base64 URL-safe. */
    public static String nuovoToken() {
        var bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Hash SHA-256 esadecimale del token: è l'unica cosa salvata nel database. */
    public static String hashToken(String token) {
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 non disponibile", e);
        }
    }
}
