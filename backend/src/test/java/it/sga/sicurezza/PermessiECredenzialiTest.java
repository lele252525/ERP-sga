package it.sga.sicurezza;

import it.sga.common.BusinessException;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PermessiECredenzialiTest {

    // ------------------------------------------------------------------ permessi

    @Test
    void ogniRuoloHaUnLivelloPerOgniModulo() {
        for (var ruolo : Ruolo.values()) {
            assertThat(Permessi.di(ruolo)).hasSize(Modulo.values().length);
        }
    }

    @Test
    void lAmministratorePuoTuttoESoloLuiGestisceGliUtenti() {
        for (var modulo : Modulo.values()) {
            assertThat(Permessi.consente(Ruolo.AMMINISTRATORE, modulo, Livello.LETTURA)).isTrue();
        }
        for (var ruolo : Ruolo.values()) {
            assertThat(Permessi.livello(ruolo, Modulo.UTENTI))
                    .isEqualTo(ruolo == Ruolo.AMMINISTRATORE ? Livello.SCRITTURA : Livello.NESSUNO);
        }
    }

    @Test
    void laSolaLetturaNonModificaNulla() {
        assertThat(Permessi.di(Ruolo.LETTURA).values()).doesNotContain(Livello.SCRITTURA);
    }

    @Test
    void separazioneDeiCompiti() {
        assertThat(Permessi.livello(Ruolo.PRODUZIONE, Modulo.FATTURAZIONE)).isEqualTo(Livello.NESSUNO);
        assertThat(Permessi.livello(Ruolo.PRODUZIONE, Modulo.CONTABILITA)).isEqualTo(Livello.NESSUNO);
        assertThat(Permessi.livello(Ruolo.COMMERCIALE, Modulo.CONTABILITA)).isEqualTo(Livello.NESSUNO);
        assertThat(Permessi.livello(Ruolo.AMMINISTRAZIONE, Modulo.DISTINTA_BASE)).isEqualTo(Livello.LETTURA);
        assertThat(Permessi.consente(null, Modulo.DASHBOARD, Livello.LETTURA)).isFalse();
    }

    @Test
    void moduloDalPercorso() {
        assertThat(Modulo.daPercorso("/api/articoli")).contains(Modulo.ARTICOLI);
        assertThat(Modulo.daPercorso("/api/articoli/12")).contains(Modulo.ARTICOLI);
        assertThat(Modulo.daPercorso("/api/prima-nota/movimenti")).contains(Modulo.CONTABILITA);
        assertThat(Modulo.daPercorso("/api/registro-attivita")).contains(Modulo.UTENTI);
        assertThat(Modulo.daPercorso("/api/articolix")).isEmpty();
        assertThat(Modulo.daPercorso("/api/nuovo-modulo")).isEmpty();
    }

    @Test
    void superAmministratoreEAmministratoreOvunque() {
        var admin = new UtenteAutenticato(1L, "admin", "admin", true, false, Map.of(), 1L);
        assertThat(admin.ruoloIn("qualsiasi")).isEqualTo(Ruolo.AMMINISTRATORE);
        assertThat(admin.ruoloIn(null)).isNull();
    }

    // ------------------------------------------------------------------ credenziali

    @Test
    void regoleDellaPassword() {
        assertThatThrownBy(() -> Credenziali.validaPassword("Breve1", "mario"))
                .isInstanceOf(BusinessException.class).hasMessageContaining("almeno 10 caratteri");
        assertThatThrownBy(() -> Credenziali.validaPassword("solamentelettere", "mario"))
                .hasMessageContaining("almeno una lettera e almeno una cifra");
        assertThatThrownBy(() -> Credenziali.validaPassword("Mario2026xyz", "mario"))
                .hasMessageContaining("nome utente");
        assertThatCode(() -> Credenziali.validaPassword("Tavolo-Faggio-42", "mario")).doesNotThrowAnyException();
    }

    @Test
    void passwordProvvisoriaRispettaLeRegole() {
        for (int i = 0; i < 50; i++) {
            var password = Credenziali.passwordProvvisoria();
            assertThat(password).hasSize(14).doesNotContain("0", "O", "1", "l", "I");
            assertThatCode(() -> Credenziali.validaPassword(password, "utente")).doesNotThrowAnyException();
        }
    }

    @Test
    void nomeUtente() {
        assertThat(Credenziali.validaUsername("  Mario.Rossi ")).isEqualTo("mario.rossi");
        assertThatThrownBy(() -> Credenziali.validaUsername("ab")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> Credenziali.validaUsername("mario rossi")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> Credenziali.validaUsername(".mario")).isInstanceOf(BusinessException.class);
    }

    @Test
    void tokenCasualiEHashStabile() {
        var a = Credenziali.nuovoToken();
        assertThat(a).isNotEqualTo(Credenziali.nuovoToken()).hasSize(43);
        assertThat(Credenziali.hashToken(a)).hasSize(64).isEqualTo(Credenziali.hashToken(a));
    }
}
