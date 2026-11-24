package it.sga.common;

import it.sga.config.SgaProperties;
import it.sga.config.WebConfig;
import it.sga.sicurezza.UtenteAutenticato;
import it.sga.tenant.TenantFilter;
import it.sga.tenant.TenantRepository;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Formato degli errori delle API (ProblemDetail con title/detail in italiano)
 * e header CORS anche sulle risposte d'errore del {@link TenantFilter}.
 * Un filtro di prova autentica ogni richiesta come super-amministratore.
 */
class ErroriApiTest {

    private static final String FRONTEND = "http://localhost:5173";

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        var properties = new SgaProperties(
                new SgaProperties.Tenant("X-Tenant-ID", ""),
                new SgaProperties.Cors(List.of(FRONTEND, " ")),
                new SgaProperties.Magazzino(false),
                new SgaProperties.Sdi("filesystem", "./sdi-out", ""));
        var tenantRepository = mock(TenantRepository.class);
        when(tenantRepository.existsByIdAndAttivoTrue(anyString())).thenAnswer(i -> "demo".equals(i.getArgument(0)));

        mvc = MockMvcBuilders.standaloneSetup(new ProvaController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new WebConfig().corsFilter(properties).getFilter(),
                        superAmministratore(),
                        new TenantFilter(properties, tenantRepository))
                .build();
    }

    private static Filter superAmministratore() {
        var utente = new UtenteAutenticato(1L, "admin", "Admin", true, false, Map.of(), 1L);
        return (request, response, chain) -> {
            SecurityContextHolder.getContext().setAuthentication(
                    UsernamePasswordAuthenticationToken.authenticated(utente, null, List.of()));
            try {
                chain.doFilter(request, response);
            } finally {
                SecurityContextHolder.clearContext();
            }
        };
    }

    // ------------------------------------------------------------------ formato errori

    @Test
    void jsonMalformato() throws Exception {
        mvc.perform(post("/api/prova").header("X-Tenant-ID", "demo")
                        .contentType(MediaType.APPLICATION_JSON).content("{ non è json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Richiesta non valida"))
                .andExpect(jsonPath("$.detail").value("Il corpo della richiesta è mancante o non è un JSON valido."))
                .andExpect(jsonPath("$.codice").value("RICHIESTA_NON_VALIDA"));
    }

    @Test
    void enumNonValidoNelCorpoIndicaCampoEValoriAmmessi() throws Exception {
        mvc.perform(post("/api/prova").header("X-Tenant-ID", "demo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"righe\":[{\"quantita\":1,\"stato\":\"PIPPO\"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Dati non validi"))
                .andExpect(jsonPath("$.codice").value("DATI_NON_VALIDI"))
                .andExpect(jsonPath("$.detail").value(
                        "Valore non valido per il campo 'righe[0].stato': valori ammessi BOZZA, EMESSA."))
                .andExpect(jsonPath("$.errori['righe[0].stato']").exists());
    }

    @Test
    void dataNonValidaNelCorpo() throws Exception {
        mvc.perform(post("/api/prova").header("X-Tenant-ID", "demo")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"data\":\"31/12/2026\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(
                        "Valore non valido per il campo 'data': formato atteso AAAA-MM-GG."));
    }

    @Test
    void tipoErratoNelPathENellaQuery() throws Exception {
        mvc.perform(get("/api/prova/abc").header("X-Tenant-ID", "demo"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(
                        "Valore 'abc' non valido per il parametro 'id': atteso un numero."));
        mvc.perform(get("/api/prova/1").param("stato", "X").header("X-Tenant-ID", "demo"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(
                        "Valore 'X' non valido per il parametro 'stato': valori ammessi BOZZA, EMESSA."));
    }

    @Test
    void parametroMancanteEMetodoNonSupportato() throws Exception {
        mvc.perform(get("/api/prova/cerca").header("X-Tenant-ID", "demo"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Richiesta non valida"))
                .andExpect(jsonPath("$.detail").value("Parametro obbligatorio 'q' mancante."));
        mvc.perform(post("/api/prova/cerca").header("X-Tenant-ID", "demo"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().exists("Allow"))
                .andExpect(jsonPath("$.title").value("Metodo non consentito"))
                .andExpect(jsonPath("$.codice").value("METODO_NON_CONSENTITO"));
    }

    @Test
    void erroreInternoNonEsponeIlMessaggio() throws Exception {
        mvc.perform(get("/api/prova/esplodi").header("X-Tenant-ID", "demo"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.title").value("Errore interno"))
                .andExpect(jsonPath("$.codice").value("ERRORE_INTERNO"))
                .andExpect(jsonPath("$.detail", not(containsString("segreto"))));
    }

    // ------------------------------------------------------------------ CORS

    @Test
    void erroriDelTenantFilterHannoGliHeaderCors() throws Exception {
        mvc.perform(get("/api/prova/1").header("Origin", FRONTEND))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Access-Control-Allow-Origin", FRONTEND))
                .andExpect(jsonPath("$.title").value("Azienda non valida"))
                .andExpect(jsonPath("$.codice").value("AZIENDA_MANCANTE"));
        mvc.perform(get("/api/prova/1").header("Origin", FRONTEND).header("X-Tenant-ID", "inesistente\\x"))
                .andExpect(status().isForbidden())
                .andExpect(header().string("Access-Control-Allow-Origin", FRONTEND))
                .andExpect(jsonPath("$.codice").value("AZIENDA_NON_VALIDA"))
                .andExpect(jsonPath("$.detail").value(containsString("inesistente\\x")));
    }

    @Test
    void preflightERichiestaRiuscita() throws Exception {
        mvc.perform(options("/api/prova").header("Origin", FRONTEND)
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "x-tenant-id,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", FRONTEND));
        mvc.perform(get("/api/prova/1").header("Origin", FRONTEND).header("X-Tenant-ID", "demo"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", FRONTEND))
                .andExpect(header().string("Access-Control-Expose-Headers", "Content-Disposition"));
    }

    @Test
    void origineNonAmmessaRifiutata() throws Exception {
        mvc.perform(get("/api/prova/1").header("Origin", "https://altro.example").header("X-Tenant-ID", "demo"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    // ------------------------------------------------------------------ controller di prova

    enum Stato { BOZZA, EMESSA }

    record Riga(BigDecimal quantita, Stato stato) {
    }

    record Corpo(LocalDate data, List<Riga> righe) {
    }

    @RestController
    static class ProvaController {

        @GetMapping("/api/prova/{id:\\w+}")
        String perId(@PathVariable("id") Long id, @RequestParam(name = "stato", required = false) Stato stato) {
            return "ok";
        }

        @GetMapping("/api/prova/cerca")
        String cerca(@RequestParam("q") String q) {
            return q;
        }

        @PostMapping("/api/prova")
        String crea(@RequestBody Corpo corpo) {
            return "ok";
        }

        @GetMapping("/api/prova/esplodi")
        String esplodi() {
            throw new IllegalStateException("segreto interno");
        }
    }
}
