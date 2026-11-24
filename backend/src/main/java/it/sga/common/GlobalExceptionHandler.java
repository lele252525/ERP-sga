package it.sga.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.MismatchedInputException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Traduce le eccezioni in risposte RFC 9457 (application/problem+json)
 * con messaggi in italiano mostrabili direttamente all'utente.
 * <p>
 * Ogni risposta d'errore delle API ha sempre {@code title} e {@code detail}, anche in
 * produzione (dove {@code server.error.include-message=never} svuoterebbe il corpo predefinito).
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    public ProblemDetail notFound(NotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, CodiceErrore.NON_TROVATO, "Non trovato", ex.getMessage());
    }

    @ExceptionHandler(BusinessException.class)
    public ProblemDetail business(BusinessException ex) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, CodiceErrore.REGOLA_VIOLATA, "Operazione non consentita", ex.getMessage());
    }

    @ExceptionHandler(AutenticazioneException.class)
    public ProblemDetail autenticazione(AutenticazioneException ex) {
        return problem(HttpStatus.UNAUTHORIZED, ex.getCodice(), "Accesso non riuscito", ex.getMessage());
    }

    @ExceptionHandler(PermessoNegatoException.class)
    public ProblemDetail permessoNegato(PermessoNegatoException ex) {
        return problem(HttpStatus.FORBIDDEN, CodiceErrore.PERMESSO_NEGATO, "Permesso negato", ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail validation(MethodArgumentNotValidException ex) {
        Map<String, String> errori = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> errori.putIfAbsent(e.getField(), e.getDefaultMessage()));
        var pd = problem(HttpStatus.BAD_REQUEST, CodiceErrore.DATI_NON_VALIDI, "Dati non validi",
                "Controlla i campi evidenziati: " + String.join(", ", errori.keySet()));
        pd.setProperty("errori", errori);
        return pd;
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail integrity(DataIntegrityViolationException ex) {
        log.warn("Violazione di integrità: {}", ex.getMostSpecificCause().getMessage());
        String msg = ex.getMostSpecificCause().getMessage();
        String dettaglio = msg != null && msg.contains("duplicate key")
                ? "Esiste già un elemento con lo stesso codice/numero."
                : "Il dato è usato da altri documenti o movimenti (es. fatture, DDT, distinte, movimenti di magazzino): "
                + "non si può eliminare. Se non serve più, disattivalo.";
        return problem(HttpStatus.CONFLICT, CodiceErrore.CONFLITTO, "Conflitto sui dati", dettaglio);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ProblemDetail optimisticLock(ObjectOptimisticLockingFailureException ex) {
        return problem(HttpStatus.CONFLICT, CodiceErrore.MODIFICA_CONCORRENTE, "Modifica concorrente",
                "Il dato è stato modificato da un altro utente: ricarica la pagina e riprova.");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail illegalArgument(IllegalArgumentException ex) {
        return problem(HttpStatus.BAD_REQUEST, CodiceErrore.RICHIESTA_NON_VALIDA, "Richiesta non valida", ex.getMessage());
    }

    // ------------------------------------------------------------------ errori di formato della richiesta

    /** Corpo JSON assente, malformato o con valori del tipo sbagliato (enum, date, numeri). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail corpoNonLeggibile(HttpMessageNotReadableException ex) {
        JacksonException jackson = null;
        for (Throwable t = ex.getCause(); t != null && jackson == null; t = t.getCause()) {
            if (t instanceof JacksonException je) {
                jackson = je;
            }
        }
        String campo = jackson != null ? percorso(jackson) : "";
        if (campo.isEmpty()) {
            return problem(HttpStatus.BAD_REQUEST, CodiceErrore.RICHIESTA_NON_VALIDA, "Richiesta non valida",
                    "Il corpo della richiesta è mancante o non è un JSON valido.");
        }
        Class<?> tipo = jackson instanceof MismatchedInputException mie ? mie.getTargetType() : null;
        var pd = problem(HttpStatus.BAD_REQUEST, CodiceErrore.DATI_NON_VALIDI, "Dati non validi",
                "Valore non valido per il campo '" + campo + "'" + suggerimento(tipo) + ".");
        pd.setProperty("errori", Map.of(campo, "valore non valido" + suggerimento(tipo)));
        return pd;
    }

    /** Parametro di path o query del tipo sbagliato (es. id non numerico, stato inesistente). */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail tipoParametro(MethodArgumentTypeMismatchException ex) {
        return problem(HttpStatus.BAD_REQUEST, CodiceErrore.RICHIESTA_NON_VALIDA, "Richiesta non valida",
                "Valore '" + ex.getValue() + "' non valido per il parametro '" + ex.getName() + "'"
                        + suggerimento(ex.getRequiredType()) + ".");
    }

    /**
     * Ultima rete: le eccezioni standard di Spring MVC (parametro mancante, metodo non supportato,
     * risorsa inesistente, ...) mantengono il loro stato HTTP con un messaggio in italiano;
     * tutto il resto è un errore interno, registrato nel log e mai esposto al client.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> generico(Exception ex) {
        if (ex instanceof ErrorResponse er) {
            HttpStatusCode status = er.getStatusCode();
            ProblemDetail pd = er.getBody();
            pd.setTitle(titolo(status));
            pd.setProperty(CodiceErrore.PROPRIETA, codice(status));
            String dettaglio = dettaglio(ex);
            if (dettaglio != null) {
                pd.setDetail(dettaglio);
            }
            if (status.is5xxServerError()) {
                log.error("Errore nella richiesta", ex);
            }
            return ResponseEntity.status(status).headers(er.getHeaders()).body(pd);
        }
        log.error("Errore non gestito", ex);
        return ResponseEntity.internalServerError().body(problem(HttpStatus.INTERNAL_SERVER_ERROR, CodiceErrore.ERRORE_INTERNO, "Errore interno",
                "Si è verificato un errore imprevisto. Riprova; se il problema persiste contatta l'assistenza."));
    }

    // ------------------------------------------------------------------ supporto

    private static ProblemDetail problem(HttpStatus status, CodiceErrore codice, String titolo, String dettaglio) {
        var pd = ProblemDetail.forStatusAndDetail(status, dettaglio);
        pd.setTitle(titolo);
        pd.setProperty(CodiceErrore.PROPRIETA, codice);
        return pd;
    }

    private static CodiceErrore codice(HttpStatusCode status) {
        return switch (status.value()) {
            case 404 -> CodiceErrore.NON_TROVATO;
            case 405 -> CodiceErrore.METODO_NON_CONSENTITO;
            case 406, 415 -> CodiceErrore.FORMATO_NON_SUPPORTATO;
            default -> status.is5xxServerError() ? CodiceErrore.ERRORE_INTERNO : CodiceErrore.RICHIESTA_NON_VALIDA;
        };
    }

    /** Percorso del campo JSON in errore, es. {@code righe[0].quantita}. */
    private static String percorso(JacksonException ex) {
        var sb = new StringBuilder();
        for (var ref : ex.getPath()) {
            if (ref.getPropertyName() != null) {
                if (!sb.isEmpty()) sb.append('.');
                sb.append(ref.getPropertyName());
            } else if (ref.getIndex() >= 0) {
                sb.append('[').append(ref.getIndex()).append(']');
            }
        }
        return sb.toString();
    }

    /** Indicazione sul formato atteso per il tipo indicato (vuota se non utile). */
    private static String suggerimento(Class<?> tipo) {
        if (tipo == null) return "";
        if (tipo.isEnum()) {
            return ": valori ammessi " + Arrays.stream(tipo.getEnumConstants())
                    .map(c -> ((Enum<?>) c).name()).collect(Collectors.joining(", "));
        }
        if (tipo == LocalDate.class) return ": formato atteso AAAA-MM-GG";
        if (tipo == LocalDateTime.class || tipo == OffsetDateTime.class) return ": formato atteso AAAA-MM-GGThh:mm:ss";
        if (tipo == Boolean.class || tipo == boolean.class) return ": atteso true o false";
        if (Number.class.isAssignableFrom(tipo)
                || (tipo.isPrimitive() && tipo != char.class && tipo != void.class)) {
            return ": atteso un numero";
        }
        return "";
    }

    private static String titolo(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> "Richiesta non valida";
            case 404 -> "Non trovato";
            case 405 -> "Metodo non consentito";
            case 406, 415 -> "Formato non supportato";
            default -> status.is5xxServerError() ? "Errore interno" : "Richiesta non valida";
        };
    }

    private static String dettaglio(Exception ex) {
        return switch (ex) {
            case MissingServletRequestParameterException e ->
                    "Parametro obbligatorio '" + e.getParameterName() + "' mancante.";
            case HttpRequestMethodNotSupportedException e ->
                    "Il metodo " + e.getMethod() + " non è supportato per questo indirizzo.";
            case HttpMediaTypeNotSupportedException e ->
                    "Formato del contenuto non supportato: inviare application/json.";
            case NoResourceFoundException e -> "Indirizzo inesistente: /" + e.getResourcePath();
            default -> null;
        };
    }
}
