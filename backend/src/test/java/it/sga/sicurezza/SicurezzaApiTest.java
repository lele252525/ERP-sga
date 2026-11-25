package it.sga.sicurezza;

import it.sga.common.GlobalExceptionHandler;
import it.sga.config.SgaProperties;
import it.sga.sicurezza.RegistroAttivita.Azione;
import it.sga.sicurezza.RegistroAttivita.Evento;
import it.sga.tenant.TenantContext;
import it.sga.tenant.TenantRepository;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Catena di sicurezza reale ({@link SecurityConfig}) su un contesto Spring minimo, senza database:
 * autenticazione con token, scelta e verifica dell'azienda, permessi per ruolo e registro operazioni.
 */
@SpringJUnitWebConfig(SicurezzaApiTest.Config.class)
class SicurezzaApiTest {

    private static final UtenteAutenticato PRODUZIONE = utente(2L, "produzione", false, false,
            Map.of("demo", Ruolo.PRODUZIONE));
    private static final UtenteAutenticato LETTURA = utente(3L, "lettura", false, false,
            Map.of("demo", Ruolo.LETTURA, "seconda", Ruolo.LETTURA));
    private static final UtenteAutenticato SUPER = utente(1L, "admin", true, false, Map.of());
    private static final UtenteAutenticato DA_CAMBIARE = utente(4L, "nuovo", false, true,
            Map.of("demo", Ruolo.AMMINISTRATORE));

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private AutenticazioneService autenticazione;
    @Autowired
    private TenantRepository tenantRepository;
    @Autowired
    private RegistroAttivita registro;
    @Autowired
    private Licenze licenze;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        reset(autenticazione, tenantRepository, registro, licenze);
        // In "seconda" la fatturazione non è attiva
        when(licenze.utilizzabile(any(), any()))
                .thenAnswer(i -> !("seconda".equals(i.getArgument(0)) && i.getArgument(1) == Modulo.FATTURAZIONE));
        when(autenticazione.autentica(anyString())).thenReturn(Optional.empty());
        when(autenticazione.autentica("t-produzione")).thenReturn(Optional.of(PRODUZIONE));
        when(autenticazione.autentica("t-lettura")).thenReturn(Optional.of(LETTURA));
        when(autenticazione.autentica("t-super")).thenReturn(Optional.of(SUPER));
        when(autenticazione.autentica("t-cambiare")).thenReturn(Optional.of(DA_CAMBIARE));
        when(tenantRepository.existsByIdAndAttivoTrue(anyString()))
                .thenAnswer(i -> List.of("demo", "seconda").contains(i.<String>getArgument(0)));
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .build();
    }

    // ------------------------------------------------------------------ autenticazione

    @Test
    void senzaTokenRisponde401() throws Exception {
        mvc.perform(get("/api/articoli"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.codice").value("NON_AUTENTICATO"));
    }

    @Test
    void tokenNonValidoRispondeSessioneScaduta() throws Exception {
        mvc.perform(get("/api/articoli").header("Authorization", "Bearer sconosciuto"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codice").value("SESSIONE_SCADUTA"));
        mvc.perform(get("/api/articoli").header("Authorization", "Basic YWJj"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codice").value("NON_AUTENTICATO"));
    }

    @Test
    void loginAccessibileSenzaTokenEAncheConTokenScaduto() throws Exception {
        mvc.perform(post("/api/auth/login")).andExpect(status().isOk());
        mvc.perform(post("/api/auth/login").header("Authorization", "Bearer scaduto")).andExpect(status().isOk());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void passwordDaCambiareBloccaTuttoTranneAuth() throws Exception {
        mvc.perform(get("/api/articoli").header("Authorization", "Bearer t-cambiare"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codice").value("CAMBIO_PASSWORD_RICHIESTO"));
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer t-cambiare"))
                .andExpect(status().isOk());
    }

    // ------------------------------------------------------------------ azienda

    @Test
    void conUnaSolaAziendaLHeaderEFacoltativo() throws Exception {
        mvc.perform(get("/api/articoli").header("Authorization", "Bearer t-produzione"))
                .andExpect(status().isOk())
                .andExpect(content().string("demo"));
    }

    @Test
    void conPiuAziendeLHeaderEObbligatorio() throws Exception {
        mvc.perform(get("/api/articoli").header("Authorization", "Bearer t-lettura"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("AZIENDA_MANCANTE"));
        mvc.perform(get("/api/articoli").header("Authorization", "Bearer t-lettura").header("X-Tenant-ID", "seconda"))
                .andExpect(status().isOk())
                .andExpect(content().string("seconda"));
    }

    @Test
    void aziendaNonAbilitataRifiutataSenzaRivelareSeEsiste() throws Exception {
        mvc.perform(get("/api/articoli").header("Authorization", "Bearer t-produzione")
                        .header("X-Tenant-ID", "seconda"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codice").value("AZIENDA_NON_ABILITATA"));
        mvc.perform(get("/api/articoli").header("Authorization", "Bearer t-produzione")
                        .header("X-Tenant-ID", "inesistente"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codice").value("AZIENDA_NON_ABILITATA"));
    }

    @Test
    void ilSuperAmministratoreEntraInOgniAziendaEsistente() throws Exception {
        mvc.perform(post("/api/contabilita/registrazioni").header("Authorization", "Bearer t-super")
                        .header("X-Tenant-ID", "seconda"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/articoli").header("Authorization", "Bearer t-super")
                        .header("X-Tenant-ID", "inesistente"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codice").value("AZIENDA_NON_VALIDA"));
    }

    // ------------------------------------------------------------------ permessi per ruolo

    @Test
    void produzioneLavoraSuArticoliMaNonVedeFattureEContabilita() throws Exception {
        mvc.perform(post("/api/articoli").header("Authorization", "Bearer t-produzione"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/fatture").header("Authorization", "Bearer t-produzione"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codice").value("PERMESSO_NEGATO"))
                .andExpect(jsonPath("$.detail").value(containsString("non dà accesso a: Fatturazione")));
        mvc.perform(get("/api/prima-nota").header("Authorization", "Bearer t-produzione"))
                .andExpect(status().isForbidden());
    }

    @Test
    void solaLetturaConsultaMaNonModifica() throws Exception {
        mvc.perform(get("/api/fatture/7").header("Authorization", "Bearer t-lettura").header("X-Tenant-ID", "demo"))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/articoli/7").header("Authorization", "Bearer t-lettura").header("X-Tenant-ID", "demo"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value(containsString("consente solo la consultazione di: Articoli")));
    }

    @Test
    void moduloNonAttivoPerLAzienda() throws Exception {
        mvc.perform(get("/api/fatture/7").header("Authorization", "Bearer t-lettura").header("X-Tenant-ID", "seconda"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codice").value("MODULO_NON_ATTIVO"))
                .andExpect(jsonPath("$.detail").value(containsString("Fatturazione elettronica")));
        mvc.perform(get("/api/articoli/7").header("Authorization", "Bearer t-lettura").header("X-Tenant-ID", "seconda"))
                .andExpect(status().isOk());
    }

    @Test
    void apiAdminSoloPerSuperAmministratore() throws Exception {
        mvc.perform(get("/api/admin/utenti").header("Authorization", "Bearer t-produzione"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Operazione riservata al super-amministratore."));
        mvc.perform(get("/api/admin/utenti").header("Authorization", "Bearer t-super"))
                .andExpect(status().isOk());
    }

    @Test
    void percorsoSenzaModuloRifiutato() throws Exception {
        mvc.perform(get("/api/sconosciuto").header("Authorization", "Bearer t-super").header("X-Tenant-ID", "demo"))
                .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ registro

    @Test
    void leModificheFiniscononelRegistroAncheSeRifiutate() throws Exception {
        mvc.perform(post("/api/articoli").header("Authorization", "Bearer t-produzione"));
        mvc.perform(post("/api/fatture").header("Authorization", "Bearer t-produzione"));
        mvc.perform(get("/api/articoli").header("Authorization", "Bearer t-produzione"));

        var eventi = ArgumentCaptor.forClass(Evento.class);
        verify(registro, atLeastOnce()).registra(eventi.capture());
        assertThat(eventi.getAllValues())
                .extracting(e -> e.metodo() + " " + e.percorso() + " " + e.esito() + " " + e.tenantId())
                .containsExactly("POST /api/articoli 200 demo", "POST /api/fatture 403 demo");
        assertThat(eventi.getAllValues()).allMatch(e -> e.azione() == Azione.OPERAZIONE
                && e.username().equals("produzione"));
    }

    @Test
    void richiesteAnonimeNonRegistrate() throws Exception {
        mvc.perform(post("/api/articoli")).andExpect(status().isUnauthorized());
        verify(registro, never()).registra(any());
    }

    // ------------------------------------------------------------------ supporto

    private static UtenteAutenticato utente(Long id, String username, boolean superAmministratore,
                                            boolean deveCambiare, Map<String, Ruolo> aziende) {
        return new UtenteAutenticato(id, username, username, superAmministratore, deveCambiare, aziende, id * 10);
    }

    /** Risponde con l'azienda della richiesta: verifica anche quale azienda è stata scelta. */
    @RestController
    static class ProvaController {

        @RequestMapping({"/api/articoli/**", "/api/fatture/**", "/api/contabilita/**", "/api/prima-nota/**",
                "/api/admin/**", "/api/sconosciuto", "/api/auth/**"})
        String risposta() {
            var tenant = TenantContext.get();
            return tenant == null ? "ok" : tenant;
        }
    }

    @Configuration
    @EnableWebMvc
    @Import(SecurityConfig.class)
    static class Config {

        @Bean
        AutenticazioneService autenticazioneService() {
            return mock(AutenticazioneService.class);
        }

        @Bean
        Licenze licenze() {
            return mock(Licenze.class);
        }

        @Bean
        TenantRepository tenantRepository() {
            return mock(TenantRepository.class);
        }

        @Bean
        RegistroAttivita registroAttivita() {
            return mock(RegistroAttivita.class);
        }

        @Bean
        SgaProperties sgaProperties() {
            return new SgaProperties(new SgaProperties.Tenant("X-Tenant-ID", ""), new SgaProperties.Cors(List.of()),
                    new SgaProperties.Magazzino(false), new SgaProperties.Sdi("filesystem", "./sdi-out", ""));
        }

        @Bean
        ProvaController provaController() {
            return new ProvaController();
        }

        @Bean
        GlobalExceptionHandler globalExceptionHandler() {
            return new GlobalExceptionHandler();
        }
    }
}
