package it.sga.sicurezza;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** DTO di autenticazione, profilo e gestione utenti. */
public final class SicurezzaDto {

    private SicurezzaDto() {
    }

    // ------------------------------------------------------------------ autenticazione

    public record Login(@NotBlank @Size(max = 100) String username, @NotBlank @Size(max = 200) String password) {
    }

    /**
     * Esito del login. Il client invia il token in ogni richiesta: {@code Authorization: Bearer <token>}.
     * La sessione scade a {@code scadeIl} oppure dopo un periodo di inattività.
     */
    public record EsitoLogin(String token, String tipoToken, Instant scadeIl, Profilo utente) {
    }

    public record CambioPassword(@NotBlank String passwordAttuale, @NotBlank @Size(max = 128) String nuovaPassword) {
    }

    /** Azienda accessibile all'utente, con ruolo e permessi per modulo. */
    public record AziendaAbilitata(String id, String ragioneSociale, Ruolo ruolo, String ruoloDescrizione,
                                   Map<Modulo, Livello> permessi) {
    }

    /** Profilo dell'utente collegato: chi è, dove può lavorare e cosa può fare. */
    public record Profilo(Long id, String username, String nome, String cognome, String email,
                          boolean superAmministratore, boolean deveCambiarePassword,
                          List<AziendaAbilitata> aziende) {
    }

    // ------------------------------------------------------------------ catalogo ruoli

    public record DescrizioneModulo(Modulo modulo, String descrizione) {
    }

    public record DescrizioneRuolo(Ruolo ruolo, String descrizione, Map<Modulo, Livello> permessi) {
    }

    /** Ruoli disponibili e moduli, per costruire l'interfaccia di gestione utenti. */
    public record CatalogoRuoli(List<DescrizioneRuolo> ruoli, List<DescrizioneModulo> moduli) {
    }

    // ------------------------------------------------------------------ utenti dell'azienda

    /**
     * Utente abilitato all'azienda corrente.
     *
     * @param altreAziende       numero di altre aziende a cui l'utente è abilitato
     * @param accountGestibile   {@code true} se chi chiede può modificare i dati dell'account
     *                           (nome, email, attivo, password): non lo può se l'utente lavora
     *                           anche in aziende di cui non è amministratore
     */
    public record UtenteAziendale(Long id, String username, String nome, String cognome, String email,
                                Ruolo ruolo, boolean attivo, boolean bloccato, boolean deveCambiarePassword,
                                boolean superAmministratore, Instant ultimoAccesso, int altreAziende,
                                boolean accountGestibile) {
    }

    /** Nuovo utente nell'azienda corrente. Senza password ne viene generata una provvisoria. */
    public record NuovoUtente(
            @NotBlank @Pattern(regexp = Credenziali.FORMATO_USERNAME,
                    message = "da 3 a 100 caratteri tra lettere, cifre e . _ @ -") String username,
            @Size(max = 100) String nome,
            @Size(max = 100) String cognome,
            @Email @Size(max = 200) String email,
            @NotNull Ruolo ruolo,
            @Size(max = 128) String password) {
    }

    public record ModificaUtente(@Size(max = 100) String nome, @Size(max = 100) String cognome,
                                 @Email @Size(max = 200) String email, @NotNull Ruolo ruolo,
                                 @NotNull Boolean attivo) {
    }

    /**
     * Esito di creazione utente o reset della password. {@code passwordProvvisoria} è valorizzata
     * solo se generata dal sistema: va comunicata all'utente, che dovrà cambiarla al primo accesso.
     * Non viene salvata in chiaro e non sarà più visibile.
     */
    public record CredenzialiProvvisorie<T>(T utente, String passwordProvvisoria) {
    }

    // ------------------------------------------------------------------ amministrazione (super-amministratore)

    public record Accesso(@NotBlank String aziendaId, @NotNull Ruolo ruolo) {
    }

    public record UtenteAdmin(Long id, String username, String nome, String cognome, String email,
                              boolean attivo, boolean bloccato, boolean superAmministratore,
                              boolean deveCambiarePassword, Instant ultimoAccesso, List<Accesso> accessi) {
    }

    public record NuovoUtenteAdmin(
            @NotBlank @Pattern(regexp = Credenziali.FORMATO_USERNAME,
                    message = "da 3 a 100 caratteri tra lettere, cifre e . _ @ -") String username,
            @Size(max = 100) String nome,
            @Size(max = 100) String cognome,
            @Email @Size(max = 200) String email,
            boolean superAmministratore,
            List<@Valid Accesso> accessi,
            @Size(max = 128) String password) {
    }

    /** Sostituisce dati e accessi dell'utente; {@code accessi} è l'elenco completo. */
    public record ModificaUtenteAdmin(@Size(max = 100) String nome, @Size(max = 100) String cognome,
                                      @Email @Size(max = 200) String email, @NotNull Boolean attivo,
                                      @NotNull Boolean superAmministratore,
                                      @NotNull List<@Valid Accesso> accessi) {
    }
}
