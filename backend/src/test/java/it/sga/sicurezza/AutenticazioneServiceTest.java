package it.sga.sicurezza;

import it.sga.common.AutenticazioneException;
import it.sga.common.BusinessException;
import it.sga.common.CodiceErrore;
import it.sga.sicurezza.RegistroAttivita.Azione;
import it.sga.sicurezza.RegistroAttivita.Evento;
import it.sga.tenant.Tenant;
import it.sga.tenant.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AutenticazioneServiceTest {

    private static final Instant INIZIO = Instant.parse("2026-11-23T08:00:00Z");
    private static final String PASSWORD = "Corretta2026";

    private final OrologioMobile clock = new OrologioMobile(INIZIO);
    private final UtenteRepository utenti = mock(UtenteRepository.class);
    private final SessioneRepository sessioni = mock(SessioneRepository.class);
    private final TenantRepository aziende = mock(TenantRepository.class);
    private final RegistroAttivita registro = mock(RegistroAttivita.class);
    private final org.springframework.security.crypto.password.PasswordEncoder encoder =
            PasswordEncoderFactories.createDelegatingPasswordEncoder();

    private AutenticazioneService service;
    private Utente mario;

    @BeforeEach
    void setUp() {
        var licenze = mock(Licenze.class);
        when(licenze.permessi(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenAnswer(i -> Permessi.di(i.getArgument(1)));
        service = new AutenticazioneService(utenti, sessioni, aziende, encoder, SicurezzaProperties.predefinite(),
                registro, licenze, clock);
        mario = new Utente();
        ReflectionTestUtils.setField(mario, "id", 5L);
        mario.setUsername("mario");
        mario.setPasswordHash(encoder.encode(PASSWORD));
        mario.setDeveCambiarePassword(false);
        mario.abilita("demo", Ruolo.COMMERCIALE);
        mario.abilita("chiusa", Ruolo.LETTURA);
        when(utenti.findByUsername("mario")).thenReturn(Optional.of(mario));
        when(utenti.findByUsername(anyString())).thenAnswer(i ->
                "mario".equals(i.getArgument(0)) ? Optional.of(mario) : Optional.empty());
        when(utenti.conAccessi(5L)).thenReturn(Optional.of(mario));
        when(sessioni.save(any())).thenAnswer(i -> i.getArgument(0));
        when(aziende.findAllByOrderByRagioneSocialeAsc())
                .thenReturn(List.of(azienda("demo", "Demo S.r.l.", true), azienda("chiusa", "Chiusa", false)));
    }

    @Test
    void loginRiuscitoCreaUnaSessioneConIlSoloHashDelToken() {
        var esito = service.login(" Mario ", PASSWORD, "10.0.0.1", "browser");

        assertThat(esito.tipoToken()).isEqualTo("Bearer");
        assertThat(esito.token()).hasSizeGreaterThan(40);
        assertThat(esito.scadeIl()).isEqualTo(INIZIO.plus(Duration.ofHours(2)));
        var sessione = ArgumentCaptor.forClass(Sessione.class);
        verify(sessioni).save(sessione.capture());
        assertThat(sessione.getValue().getTokenHash()).isEqualTo(Credenziali.hashToken(esito.token()))
                .isNotEqualTo(esito.token());
        assertThat(mario.getUltimoAccesso()).isEqualTo(INIZIO);
        // L'azienda disattivata non compare; i permessi arrivano con il profilo
        assertThat(esito.utente().aziende()).singleElement().satisfies(a -> {
            assertThat(a.id()).isEqualTo("demo");
            assertThat(a.ruolo()).isEqualTo(Ruolo.COMMERCIALE);
            assertThat(a.permessi().get(Modulo.CONTABILITA)).isEqualTo(Livello.NESSUNO);
            assertThat(a.permessi().get(Modulo.FATTURAZIONE)).isEqualTo(Livello.SCRITTURA);
        });
    }

    @Test
    void cinqueTentativiErratiBloccanoLAccountPerQuindiciMinuti() {
        for (int i = 1; i <= 4; i++) {
            assertThatThrownBy(() -> service.login("mario", "sbagliata1", null, null))
                    .isInstanceOf(AutenticazioneException.class)
                    .extracting(e -> ((AutenticazioneException) e).getCodice())
                    .isEqualTo(CodiceErrore.CREDENZIALI_NON_VALIDE);
        }
        assertThat(mario.getTentativiFalliti()).isEqualTo(4);
        assertThatThrownBy(() -> service.login("mario", "sbagliata1", null, null))
                .extracting(e -> ((AutenticazioneException) e).getCodice())
                .isEqualTo(CodiceErrore.ACCOUNT_BLOCCATO);
        assertThat(mario.getBloccatoFino()).isEqualTo(INIZIO.plus(Duration.ofMinutes(15)));

        // Bloccato anche con la password giusta
        assertThatThrownBy(() -> service.login("mario", PASSWORD, null, null))
                .extracting(e -> ((AutenticazioneException) e).getCodice())
                .isEqualTo(CodiceErrore.ACCOUNT_BLOCCATO);

        clock.avanza(Duration.ofMinutes(16));
        service.login("mario", PASSWORD, null, null);
        assertThat(mario.getBloccatoFino()).isNull();
        assertThat(mario.getTentativiFalliti()).isZero();
    }

    @Test
    void utenteInesistenteStessoMessaggioDellaPasswordErrata() {
        assertThatThrownBy(() -> service.login("nessuno", PASSWORD, "10.0.0.9", null))
                .isInstanceOf(AutenticazioneException.class)
                .hasMessage("Nome utente o password non corretti.");
        var evento = ArgumentCaptor.forClass(Evento.class);
        verify(registro).registra(evento.capture());
        assertThat(evento.getValue().azione()).isEqualTo(Azione.ACCESSO_FALLITO);
        assertThat(evento.getValue().indirizzoIp()).isEqualTo("10.0.0.9");
    }

    @Test
    void accountDisattivato() {
        mario.setAttivo(false);
        assertThatThrownBy(() -> service.login("mario", PASSWORD, null, null))
                .extracting(e -> ((AutenticazioneException) e).getCodice())
                .isEqualTo(CodiceErrore.ACCOUNT_DISATTIVATO);
    }

    @Test
    void sessioneValidaScadutaORevocata() {
        var sessione = sessione(INIZIO.plus(Duration.ofHours(2)));
        when(sessioni.perToken(Credenziali.hashToken("tok"))).thenReturn(Optional.of(sessione));

        var utente = service.autentica("tok").orElseThrow();
        assertThat(utente.username()).isEqualTo("mario");
        assertThat(utente.ruoloIn("demo")).isEqualTo(Ruolo.COMMERCIALE);
        assertThat(utente.ruoloIn("altra")).isNull();
        assertThat(utente.sessioneId()).isEqualTo(9L);

        clock.avanza(Duration.ofHours(3));
        assertThat(service.autentica("tok")).isEmpty();

        sessione.setScadeIl(clock.instant().plus(Duration.ofHours(1)));
        sessione.setRevocataIl(clock.instant());
        assertThat(service.autentica("tok")).isEmpty();

        assertThat(service.autentica("altro")).isEmpty();
    }

    @Test
    void lUsoRinnovaLaScadenzaMaNonOltreLaDurataMassima() {
        var sessione = sessione(INIZIO.plus(Duration.ofHours(2)));
        when(sessioni.perToken(Credenziali.hashToken("tok"))).thenReturn(Optional.of(sessione));

        clock.avanza(Duration.ofHours(1));
        service.autentica("tok");
        verify(sessioni).rinnova(9L, clock.instant(), clock.instant().plus(Duration.ofHours(2)));

        clock.avanza(Duration.ofHours(10).plusMinutes(30)); // 11h30 dal login
        sessione.setScadeIl(clock.instant().plus(Duration.ofMinutes(1)));
        sessione.setUltimoUso(clock.instant().minus(Duration.ofMinutes(5)));
        service.autentica("tok");
        verify(sessioni).rinnova(9L, clock.instant(), INIZIO.plus(Duration.ofHours(12)));
    }

    @Test
    void cambioPasswordChiudeLeAltreSessioni() {
        var utente = new UtenteAutenticato(5L, "mario", "mario", false, true, java.util.Map.of(), 9L);

        assertThatThrownBy(() -> service.cambiaPassword(utente, "sbagliata1", "NuovaPassword9", null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("La password attuale non è corretta.");
        assertThatThrownBy(() -> service.cambiaPassword(utente, PASSWORD, "corta1", null))
                .isInstanceOf(BusinessException.class);

        mario.setDeveCambiarePassword(true);
        var profilo = service.cambiaPassword(utente, PASSWORD, "NuovaPassword9", null);
        assertThat(profilo.deveCambiarePassword()).isFalse();
        assertThat(encoder.matches("NuovaPassword9", mario.getPasswordHash())).isTrue();
        verify(sessioni).revocaAltre(5L, 9L, clock.instant());
        verify(registro, atLeastOnce()).registra(any());
    }

    // ------------------------------------------------------------------ supporto

    private Sessione sessione(Instant scadenza) {
        var s = new Sessione();
        ReflectionTestUtils.setField(s, "id", 9L);
        s.setUtente(mario);
        s.setCreataIl(INIZIO);
        s.setUltimoUso(INIZIO);
        s.setScadeIl(scadenza);
        return s;
    }

    private static Tenant azienda(String id, String nome, boolean attiva) {
        var t = new Tenant();
        t.setId(id);
        t.setRagioneSociale(nome);
        t.setAttivo(attiva);
        return t;
    }

    private static final class OrologioMobile extends Clock {
        private Instant adesso;

        OrologioMobile(Instant inizio) {
            this.adesso = inizio;
        }

        void avanza(Duration durata) {
            adesso = adesso.plus(durata);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return adesso;
        }
    }
}
