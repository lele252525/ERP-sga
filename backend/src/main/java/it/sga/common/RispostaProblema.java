package it.sga.common;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;

import java.io.IOException;

/**
 * Scrive una risposta d'errore RFC 9457 dai filtri, dove il {@link GlobalExceptionHandler} non arriva.
 * Stesso formato delle altre API: {@code status}, {@code title}, {@code detail}, {@code codice}.
 */
public final class RispostaProblema {

    private RispostaProblema() {
    }

    public static void scrivi(HttpServletResponse response, int status, CodiceErrore codice, String titolo,
                              String dettaglio) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"type\":\"about:blank\",\"status\":" + status
                + ",\"title\":" + json(titolo)
                + ",\"detail\":" + json(dettaglio)
                + ",\"" + CodiceErrore.PROPRIETA + "\":" + json(codice.name()) + "}");
    }

    static String json(String valore) {
        if (valore == null) {
            return "null";
        }
        var sb = new StringBuilder(valore.length() + 2).append('"');
        for (int i = 0; i < valore.length(); i++) {
            char c = valore.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }
}
