package it.sga.sicurezza;

import it.sga.common.AutenticazioneException;
import it.sga.common.BusinessException;
import it.sga.common.CodiceErrore;
import it.sga.sicurezza.RegistroAttivita.Azione;
import it.sga.sicurezza.RegistroAttivita.Evento;
import it.sga.sicurezza.SicurezzaDto.AziendaAbilitata;
import it.sga.sicurezza.SicurezzaDto.EsitoLogin;
import it.sga.sicurezza.SicurezzaDto.Profilo;
import it.sga.tenant.Tenant;
import it.sga.tenant.TenantRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Login, verifica delle sessioni, logout e cambio password. */
@Slf4j
@Service
public class AutenticazioneService {

    private static final String CREDENZIALI_ERRATE = "Nome utente o password non corretti.";
    /** Una sessione si rinnova al più una volta al minuto, per non scrivere a ogni richiesta. */
    private static final Duration INTERVALLO_RINNOVO = Duration.ofMinutes(1);
    private static final DateTimeFormatter ORA = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.of("Europe/Rome"));

    private final UtenteRepository utenti;
    private final SessioneRepository sessioni;
    private final TenantRepository aziende;
    private final PasswordEncoder encoder;
    private final SicurezzaProperties properties;
    private final RegistroAttivita registro;
    private final Licenze licenze;
    private final Clock clock;
    /** Hash di confronto quando l'utente non esiste: il tempo di risposta non rivela se il nome è valido. */
    private final String hashFittizio;

    public AutenticazioneService(UtenteRepository utenti, SessioneRepository sessioni, TenantRepository aziende,
                                 PasswordEncoder encoder, SicurezzaProperties properties,
                                 RegistroAttivita registro, Licenze licenze, Clock clock) {
        this.licenze = licenze;
        this.utenti = utenti;
        this.sessioni = sessioni;
        this.aziende = aziende;
        this.encoder = encoder;
        this.properties = properties;
        this.registro = registro;
        this.clock = clock;
        this.hashFittizio = encoder.encode(Credenziali.passwordProvvisoria());
    }

    // ------------------------------------------------------------------ login

    /** I tentativi falliti vanno salvati anche se il login è rifiutato: niente rollback. */
    @Transactional(noRollbackFor = AutenticazioneException.class)
    public EsitoLogin login(String username, String password, String ip, String userAgent) {
        var nome = Credenziali.normalizzaUsername(username);
        var adesso = clock.instant();
        var trovato = nome == null ? Optional.<Utente>empty() : utenti.findByUsername(nome);
        if (trovato.isEmpty()) {
            encoder.matches(password, hashFittizio);
            fallito(null, nome, "utente inesistente", ip);
            throw new AutenticazioneException(CodiceErrore.CREDENZIALI_NON_VALIDE, CREDENZIALI_ERRATE);
        }
        var utente = trovato.get();
        if (utente.isBloccato(adesso)) {
            fallito(utente.getId(), nome, "account bloccato", ip);
            throw bloccato(utente);
        }
        if (!encoder.matches(password, utente.getPasswordHash())) {
            utente.setTentativiFalliti(utente.getTentativiFalliti() + 1);
            if (utente.getTentativiFalliti() >= properties.maxTentativiFalliti()) {
                utente.setTentativiFalliti(0);
                utente.setBloccatoFino(adesso.plus(properties.durataBlocco()));
                fallito(utente.getId(), nome, "password errata: account bloccato fino alle "
                        + ORA.format(utente.getBloccatoFino()), ip);
                throw bloccato(utente);
            }
            fallito(utente.getId(), nome, "password errata", ip);
            throw new AutenticazioneException(CodiceErrore.CREDENZIALI_NON_VALIDE, CREDENZIALI_ERRATE);
        }
        if (!utente.isAttivo()) {
            fallito(utente.getId(), nome, "account disattivato", ip);
            throw new AutenticazioneException(CodiceErrore.ACCOUNT_DISATTIVATO,
                    "Il tuo account è disattivato: rivolgiti all'amministratore.");
        }

        utente.setTentativiFalliti(0);
        utente.setBloccatoFino(null);
        utente.setUltimoAccesso(adesso);
        if (encoder.upgradeEncoding(utente.getPasswordHash())) {
            utente.setPasswordHash(encoder.encode(password));
        }
        sessioni.eliminaVecchie(adesso.minus(Duration.ofDays(1)));

        var token = Credenziali.nuovoToken();
        var sessione = new Sessione();
        sessione.setUtente(utente);
        sessione.setTokenHash(Credenziali.hashToken(token));
        sessione.setCreataIl(adesso);
        sessione.setUltimoUso(adesso);
        sessione.setScadeIl(scadenza(adesso, adesso));
        sessione.setIndirizzoIp(ip);
        sessione.setUserAgent(userAgent == null || userAgent.length() <= 300 ? userAgent : userAgent.substring(0, 300));
        sessioni.save(sessione);

        registro.registra(new Evento(null, utente.getId(), nome, Azione.ACCESSO, "POST", "/api/auth/login",
                200, null, ip));
        return new EsitoLogin(token, "Bearer", sessione.getScadeIl(), profilo(utente));
    }

    // ------------------------------------------------------------------ verifica a ogni richiesta

    /** Utente collegato al token, se la sessione è valida e l'account attivo; rinnova la scadenza. */
    @Transactional
    public Optional<UtenteAutenticato> autentica(String token) {
        if (token == null || token.isBlank() || token.length() > 200) {
            return Optional.empty();
        }
        var adesso = clock.instant();
        return sessioni.perToken(Credenziali.hashToken(token))
                .filter(s -> s.isValida(adesso) && s.getUtente().isAttivo())
                .map(s -> {
                    if (Duration.between(s.getUltimoUso(), adesso).compareTo(INTERVALLO_RINNOVO) >= 0) {
                        sessioni.rinnova(s.getId(), adesso, scadenza(s.getCreataIl(), adesso));
                    }
                    var u = s.getUtente();
                    var ruoli = u.getAccessi().stream()
                            .collect(Collectors.toMap(UtenteAzienda::getTenantId, UtenteAzienda::getRuolo));
                    return new UtenteAutenticato(u.getId(), u.getUsername(), u.getNomeCompleto(),
                            u.isSuperAmministratore(), u.isDeveCambiarePassword(), ruoli, s.getId());
                });
    }

    // ------------------------------------------------------------------ sessione corrente

    @Transactional
    public void logout(UtenteAutenticato utente, String ip) {
        sessioni.findById(utente.sessioneId()).ifPresent(s -> {
            if (s.getRevocataIl() == null) {
                s.setRevocataIl(clock.instant());
            }
        });
        registro.registra(new Evento(null, utente.id(), utente.username(), Azione.USCITA, "POST",
                "/api/auth/logout", 204, null, ip));
    }

    /** Cambia la password e chiude le altre sessioni dell'utente; quella in uso resta valida. */
    @Transactional
    public Profilo cambiaPassword(UtenteAutenticato autenticato, String attuale, String nuova, String ip) {
        var utente = utenti.conAccessi(autenticato.id()).orElseThrow();
        BusinessException.check(encoder.matches(attuale, utente.getPasswordHash()),
                "La password attuale non è corretta.");
        Credenziali.validaPassword(nuova, utente.getUsername());
        BusinessException.check(!nuova.equals(attuale), "La nuova password deve essere diversa da quella attuale.");
        utente.setPasswordHash(encoder.encode(nuova));
        utente.setDeveCambiarePassword(false);
        utente.setPasswordModificataIl(clock.instant());
        sessioni.revocaAltre(utente.getId(), autenticato.sessioneId(), clock.instant());
        registro.registra(new Evento(null, utente.getId(), utente.getUsername(), Azione.CAMBIO_PASSWORD, "POST",
                "/api/auth/cambio-password", 200, null, ip));
        return profilo(utente);
    }

    @Transactional(readOnly = true)
    public Profilo profilo(Long utenteId) {
        return profilo(utenti.conAccessi(utenteId).orElseThrow());
    }

    // ------------------------------------------------------------------ supporto

    /** Profilo con le sole aziende attive; il super-amministratore le vede tutte, come amministratore. */
    Profilo profilo(Utente utente) {
        var attive = aziende.findAllByOrderByRagioneSocialeAsc().stream()
                .filter(Tenant::isAttivo)
                .collect(Collectors.toMap(Tenant::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        var abilitate = utente.isSuperAmministratore()
                ? attive.values().stream().map(t -> abilitata(t, Ruolo.AMMINISTRATORE)).toList()
                : utente.getAccessi().stream()
                        .filter(a -> attive.containsKey(a.getTenantId()))
                        .map(a -> abilitata(attive.get(a.getTenantId()), a.getRuolo()))
                        .sorted(Comparator.comparing(AziendaAbilitata::ragioneSociale, String.CASE_INSENSITIVE_ORDER))
                        .toList();
        return new Profilo(utente.getId(), utente.getUsername(), utente.getNome(), utente.getCognome(),
                utente.getEmail(), utente.isSuperAmministratore(), utente.isDeveCambiarePassword(), abilitate);
    }

    private AziendaAbilitata abilitata(Tenant tenant, Ruolo ruolo) {
        return new AziendaAbilitata(tenant.getId(), tenant.getRagioneSociale(), ruolo, ruolo.getDescrizione(),
                licenze.permessi(tenant.getId(), ruolo));
    }

    /** La sessione scade per inattività, ma mai oltre la durata massima dal login. */
    private Instant scadenza(Instant creataIl, Instant adesso) {
        var massima = creataIl.plus(properties.durataMassimaSessione());
        var perInattivita = adesso.plus(properties.inattivitaMassima());
        return perInattivita.isBefore(massima) ? perInattivita : massima;
    }

    private AutenticazioneException bloccato(Utente utente) {
        return new AutenticazioneException(CodiceErrore.ACCOUNT_BLOCCATO,
                "Troppi tentativi di accesso errati: account bloccato fino alle " + ORA.format(utente.getBloccatoFino())
                        + ". Riprova più tardi o chiedi all'amministratore di sbloccarlo.");
    }

    private void fallito(Long utenteId, String username, String motivo, String ip) {
        log.info("Accesso non riuscito per '{}' da {}: {}", username, ip, motivo);
        registro.registra(new Evento(null, utenteId, username, Azione.ACCESSO_FALLITO, "POST", "/api/auth/login",
                401, motivo, ip));
    }
}
