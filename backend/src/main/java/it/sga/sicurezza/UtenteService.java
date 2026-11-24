package it.sga.sicurezza;

import it.sga.common.BusinessException;
import it.sga.common.NotFoundException;
import it.sga.common.PermessoNegatoException;
import it.sga.sicurezza.SicurezzaDto.Accesso;
import it.sga.sicurezza.SicurezzaDto.CatalogoRuoli;
import it.sga.sicurezza.SicurezzaDto.CredenzialiProvvisorie;
import it.sga.sicurezza.SicurezzaDto.DescrizioneModulo;
import it.sga.sicurezza.SicurezzaDto.DescrizioneRuolo;
import it.sga.sicurezza.SicurezzaDto.ModificaUtente;
import it.sga.sicurezza.SicurezzaDto.ModificaUtenteAdmin;
import it.sga.sicurezza.SicurezzaDto.NuovoUtente;
import it.sga.sicurezza.SicurezzaDto.NuovoUtenteAdmin;
import it.sga.sicurezza.SicurezzaDto.UtenteAdmin;
import it.sga.sicurezza.SicurezzaDto.UtenteAziendale;
import it.sga.tenant.TenantContext;
import it.sga.tenant.TenantRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * Gestione degli utenti.
 * <ul>
 *   <li>L'<b>amministratore di un'azienda</b> gestisce gli utenti di quell'azienda e il loro ruolo.
 *       Può modificare i dati dell'account (nome, email, attivo, password) solo degli utenti che
 *       lavorano esclusivamente in aziende di cui è amministratore.</li>
 *   <li>Il <b>super-amministratore</b> gestisce tutti gli utenti e i loro accessi a tutte le aziende.</li>
 * </ul>
 * In ogni azienda deve restare almeno un amministratore attivo, e nel sistema almeno un
 * super-amministratore attivo.
 */
@Service
public class UtenteService {

    private final UtenteRepository utenti;
    private final SessioneRepository sessioni;
    private final TenantRepository aziende;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public UtenteService(UtenteRepository utenti, SessioneRepository sessioni, TenantRepository aziende,
                         PasswordEncoder encoder, Clock clock) {
        this.utenti = utenti;
        this.sessioni = sessioni;
        this.aziende = aziende;
        this.encoder = encoder;
        this.clock = clock;
    }

    public CatalogoRuoli catalogo() {
        return new CatalogoRuoli(
                Arrays.stream(Ruolo.values())
                        .map(r -> new DescrizioneRuolo(r, r.getDescrizione(), Permessi.di(r))).toList(),
                Arrays.stream(Modulo.values()).map(m -> new DescrizioneModulo(m, m.getDescrizione())).toList());
    }

    // ================================================================== utenti dell'azienda corrente

    @Transactional(readOnly = true)
    public List<UtenteAziendale> elenco() {
        var tenant = TenantContext.require();
        var richiedente = Sicurezza.richiediUtente();
        return utenti.abilitatiA(tenant).stream().map(u -> vista(u, tenant, richiedente)).toList();
    }

    @Transactional(readOnly = true)
    public UtenteAziendale dettaglio(Long id) {
        var tenant = TenantContext.require();
        return vista(dellAzienda(id, tenant), tenant, Sicurezza.richiediUtente());
    }

    @Transactional
    public CredenzialiProvvisorie<UtenteAziendale> crea(NuovoUtente dto) {
        var tenant = TenantContext.require();
        var richiedente = Sicurezza.richiediUtente();
        var username = Credenziali.validaUsername(dto.username());
        var esistente = utenti.findByUsername(username);
        if (esistente.isPresent()) {
            // Solo il super-amministratore può abilitare un utente esistente di un'altra azienda
            var utente = esistente.get();
            BusinessException.check(utente.accesso(tenant).isEmpty(),
                    "L'utente " + username + " è già abilitato a questa azienda.");
            if (!richiedente.superAmministratore()) {
                throw new BusinessException("Il nome utente " + username + " è già in uso: scegline un altro.");
            }
            utente.abilita(tenant, dto.ruolo());
            return new CredenzialiProvvisorie<>(vista(utente, tenant, richiedente), null);
        }
        var utente = new Utente();
        utente.setUsername(username);
        applicaAnagrafica(utente, dto.nome(), dto.cognome(), dto.email());
        var password = impostaPasswordIniziale(utente, dto.password());
        utente.abilita(tenant, dto.ruolo());
        utenti.save(utente);
        return new CredenzialiProvvisorie<>(vista(utente, tenant, richiedente), password);
    }

    @Transactional
    public UtenteAziendale aggiorna(Long id, ModificaUtente dto) {
        var tenant = TenantContext.require();
        var richiedente = Sicurezza.richiediUtente();
        var utente = dellAzienda(id, tenant);
        var accesso = utente.accesso(tenant).orElseThrow();

        boolean cambiaAccount = !Objects.equals(vuotoANull(dto.nome()), utente.getNome())
                || !Objects.equals(vuotoANull(dto.cognome()), utente.getCognome())
                || !Objects.equals(vuotoANull(dto.email()), utente.getEmail())
                || dto.attivo() != utente.isAttivo();
        if (cambiaAccount) {
            verificaAccountGestibile(utente, richiedente);
        }
        if (utente.getId().equals(richiedente.id())) {
            BusinessException.check(dto.attivo(), "Non puoi disattivare il tuo account.");
        }
        boolean perdeAmministratore = accesso.getRuolo() == Ruolo.AMMINISTRATORE
                && (dto.ruolo() != Ruolo.AMMINISTRATORE || !dto.attivo());
        if (perdeAmministratore) {
            verificaAltroAmministratore(tenant, utente);
        }

        accesso.setRuolo(dto.ruolo());
        if (cambiaAccount) {
            applicaAnagrafica(utente, dto.nome(), dto.cognome(), dto.email());
            if (utente.isAttivo() && !dto.attivo()) {
                sessioni.revocaTutte(utente.getId(), clock.instant());
            }
            utente.setAttivo(dto.attivo());
        }
        return vista(utente, tenant, richiedente);
    }

    @Transactional
    public CredenzialiProvvisorie<UtenteAziendale> reimpostaPassword(Long id) {
        var tenant = TenantContext.require();
        var richiedente = Sicurezza.richiediUtente();
        var utente = dellAzienda(id, tenant);
        verificaAccountGestibile(utente, richiedente);
        var password = reimposta(utente);
        return new CredenzialiProvvisorie<>(vista(utente, tenant, richiedente), password);
    }

    @Transactional
    public UtenteAziendale sblocca(Long id) {
        var tenant = TenantContext.require();
        var utente = dellAzienda(id, tenant);
        utente.setTentativiFalliti(0);
        utente.setBloccatoFino(null);
        return vista(utente, tenant, Sicurezza.richiediUtente());
    }

    /**
     * Toglie all'utente l'accesso all'azienda corrente. Se non gli resta nessuna azienda e il
     * richiedente può gestirne l'account, l'account viene eliminato.
     */
    @Transactional
    public void rimuovi(Long id) {
        var tenant = TenantContext.require();
        var richiedente = Sicurezza.richiediUtente();
        var utente = dellAzienda(id, tenant);
        BusinessException.check(!utente.getId().equals(richiedente.id()),
                "Non puoi togliere a te stesso l'accesso all'azienda.");
        if (utente.accesso(tenant).orElseThrow().getRuolo() == Ruolo.AMMINISTRATORE) {
            verificaAltroAmministratore(tenant, utente);
        }
        boolean gestibile = accountGestibile(utente, richiedente);
        utente.revoca(tenant);
        if (utente.getAccessi().isEmpty() && !utente.isSuperAmministratore() && gestibile) {
            utenti.delete(utente);
        }
    }

    // ================================================================== tutti gli utenti (super-amministratore)

    @Transactional(readOnly = true)
    public List<UtenteAdmin> elencoAdmin() {
        return utenti.tuttiConAccessi().stream().map(this::vistaAdmin).toList();
    }

    @Transactional(readOnly = true)
    public UtenteAdmin dettaglioAdmin(Long id) {
        return vistaAdmin(trova(id));
    }

    @Transactional
    public CredenzialiProvvisorie<UtenteAdmin> creaAdmin(NuovoUtenteAdmin dto) {
        var username = Credenziali.validaUsername(dto.username());
        BusinessException.check(!utenti.existsByUsername(username),
                "Il nome utente " + username + " è già in uso: scegline un altro.");
        var utente = new Utente();
        utente.setUsername(username);
        applicaAnagrafica(utente, dto.nome(), dto.cognome(), dto.email());
        utente.setSuperAmministratore(dto.superAmministratore());
        var password = impostaPasswordIniziale(utente, dto.password());
        applicaAccessi(utente, dto.accessi() == null ? List.of() : dto.accessi());
        utenti.save(utente);
        return new CredenzialiProvvisorie<>(vistaAdmin(utente), password);
    }

    @Transactional
    public UtenteAdmin aggiornaAdmin(Long id, ModificaUtenteAdmin dto) {
        var richiedente = Sicurezza.richiediUtente();
        var utente = trova(id);
        boolean perdeSuper = utente.isSuperAmministratore() && (!dto.superAmministratore() || !dto.attivo());
        if (utente.getId().equals(richiedente.id())) {
            BusinessException.check(dto.attivo(), "Non puoi disattivare il tuo account.");
            BusinessException.check(dto.superAmministratore(),
                    "Non puoi togliere a te stesso il ruolo di super-amministratore.");
        }
        if (perdeSuper) {
            BusinessException.check(utenti.altriSuperAmministratoriAttivi(utente.getId()) > 0,
                    "Deve restare almeno un super-amministratore attivo.");
        }
        applicaAnagrafica(utente, dto.nome(), dto.cognome(), dto.email());
        utente.setSuperAmministratore(dto.superAmministratore());
        if (utente.isAttivo() && !dto.attivo()) {
            sessioni.revocaTutte(utente.getId(), clock.instant());
        }
        utente.setAttivo(dto.attivo());
        applicaAccessi(utente, dto.accessi());
        return vistaAdmin(utente);
    }

    @Transactional
    public CredenzialiProvvisorie<UtenteAdmin> reimpostaPasswordAdmin(Long id) {
        var utente = trova(id);
        var password = reimposta(utente);
        return new CredenzialiProvvisorie<>(vistaAdmin(utente), password);
    }

    @Transactional
    public UtenteAdmin sbloccaAdmin(Long id) {
        var utente = trova(id);
        utente.setTentativiFalliti(0);
        utente.setBloccatoFino(null);
        return vistaAdmin(utente);
    }

    @Transactional
    public void eliminaAdmin(Long id) {
        var richiedente = Sicurezza.richiediUtente();
        var utente = trova(id);
        BusinessException.check(!utente.getId().equals(richiedente.id()), "Non puoi eliminare il tuo account.");
        if (utente.isSuperAmministratore()) {
            BusinessException.check(utenti.altriSuperAmministratoriAttivi(utente.getId()) > 0,
                    "Deve restare almeno un super-amministratore attivo.");
        }
        utenti.delete(utente);
    }

    // ================================================================== supporto

    private Utente trova(Long id) {
        return utenti.conAccessi(id).orElseThrow(() -> NotFoundException.of("Utente", id));
    }

    /** Utente abilitato all'azienda; gli altri risultano inesistenti (404). */
    private Utente dellAzienda(Long id, String tenant) {
        return utenti.conAccessi(id)
                .filter(u -> u.accesso(tenant).isPresent())
                .orElseThrow(() -> NotFoundException.of("Utente", id));
    }

    /**
     * L'account è gestibile se chi chiede è super-amministratore, oppure se l'utente non è
     * super-amministratore e lavora solo in aziende in cui chi chiede è amministratore.
     */
    static boolean accountGestibile(Utente utente, UtenteAutenticato richiedente) {
        if (richiedente.superAmministratore()) {
            return true;
        }
        return !utente.isSuperAmministratore() && utente.getAccessi().stream()
                .allMatch(a -> richiedente.ruoloIn(a.getTenantId()) == Ruolo.AMMINISTRATORE);
    }

    private static void verificaAccountGestibile(Utente utente, UtenteAutenticato richiedente) {
        if (!accountGestibile(utente, richiedente)) {
            throw new PermessoNegatoException("L'utente " + utente.getUsername()
                    + " lavora anche in aziende di cui non sei amministratore: nome, email, stato e password"
                    + " del suo account li può modificare solo un super-amministratore. Puoi cambiarne il ruolo"
                    + " in questa azienda.");
        }
    }

    private void verificaAltroAmministratore(String tenant, Utente utente) {
        BusinessException.check(utenti.altriAmministratoriAttivi(tenant, utente.getId()) > 0,
                "Deve restare almeno un amministratore attivo nell'azienda.");
    }

    private String impostaPasswordIniziale(Utente utente, String scelta) {
        String generata = null;
        String password = scelta;
        if (password == null || password.isEmpty()) {
            generata = Credenziali.passwordProvvisoria();
            password = generata;
        } else {
            Credenziali.validaPassword(password, utente.getUsername());
        }
        utente.setPasswordHash(encoder.encode(password));
        utente.setDeveCambiarePassword(true);
        utente.setPasswordModificataIl(clock.instant());
        return generata;
    }

    /** Nuova password provvisoria: sblocca l'account e chiude tutte le sue sessioni. */
    private String reimposta(Utente utente) {
        var password = Credenziali.passwordProvvisoria();
        utente.setPasswordHash(encoder.encode(password));
        utente.setDeveCambiarePassword(true);
        utente.setPasswordModificataIl(clock.instant());
        utente.setTentativiFalliti(0);
        utente.setBloccatoFino(null);
        sessioni.revocaTutte(utente.getId(), clock.instant());
        return password;
    }

    private void applicaAccessi(Utente utente, List<Accesso> accessi) {
        var visti = new HashSet<String>();
        for (var a : accessi) {
            BusinessException.check(visti.add(a.aziendaId()), "Azienda " + a.aziendaId() + " indicata più volte.");
            BusinessException.check(aziende.existsById(a.aziendaId()), "Azienda " + a.aziendaId() + " inesistente.");
        }
        utente.getAccessi().removeIf(a -> !visti.contains(a.getTenantId()));
        accessi.forEach(a -> utente.abilita(a.aziendaId(), a.ruolo()));
    }

    private static void applicaAnagrafica(Utente utente, String nome, String cognome, String email) {
        utente.setNome(vuotoANull(nome));
        utente.setCognome(vuotoANull(cognome));
        utente.setEmail(vuotoANull(email));
    }

    private static String vuotoANull(String valore) {
        return valore == null || valore.isBlank() ? null : valore.trim();
    }

    private UtenteAziendale vista(Utente u, String tenant, UtenteAutenticato richiedente) {
        return new UtenteAziendale(u.getId(), u.getUsername(), u.getNome(), u.getCognome(), u.getEmail(),
                u.accesso(tenant).map(UtenteAzienda::getRuolo).orElse(null),
                u.isAttivo(), u.isBloccato(clock.instant()), u.isDeveCambiarePassword(), u.isSuperAmministratore(),
                u.getUltimoAccesso(), (int) u.getAccessi().stream().filter(a -> !a.getTenantId().equals(tenant)).count(),
                accountGestibile(u, richiedente));
    }

    private UtenteAdmin vistaAdmin(Utente u) {
        return new UtenteAdmin(u.getId(), u.getUsername(), u.getNome(), u.getCognome(), u.getEmail(),
                u.isAttivo(), u.isBloccato(clock.instant()), u.isSuperAmministratore(), u.isDeveCambiarePassword(),
                u.getUltimoAccesso(),
                u.getAccessi().stream().map(a -> new Accesso(a.getTenantId(), a.getRuolo())).toList());
    }
}
