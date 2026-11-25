package it.sga.sicurezza;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

import static it.sga.sicurezza.Livello.LETTURA;
import static it.sga.sicurezza.Livello.NESSUNO;
import static it.sga.sicurezza.Livello.SCRITTURA;

/**
 * Matrice dei permessi dei ruoli fissi: per ogni ruolo, il livello di accesso a ogni modulo.
 * <p>
 * È l'unica fonte dei permessi: la usa il backend per autorizzare le richieste e viene
 * restituita ai client (profilo utente) perché possano mostrare solo le funzioni ammesse.
 */
public final class Permessi {

    private static final Map<Ruolo, Map<Modulo, Livello>> MATRICE = new EnumMap<>(Ruolo.class);

    static {
        //                          AMMIN.     AMMINISTR. COMMERC.   PRODUZ.    LETTURA
        riga(Modulo.DASHBOARD,         LETTURA,   LETTURA,   LETTURA,   LETTURA,   LETTURA);
        riga(Modulo.ARTICOLI,          SCRITTURA, LETTURA,   LETTURA,   SCRITTURA, LETTURA);
        riga(Modulo.CLIENTI_FORNITORI, SCRITTURA, SCRITTURA, SCRITTURA, LETTURA,   LETTURA);
        riga(Modulo.PROCESSI,          SCRITTURA, LETTURA,   LETTURA,   SCRITTURA, LETTURA);
        riga(Modulo.DISTINTA_BASE,     SCRITTURA, LETTURA,   LETTURA,   SCRITTURA, LETTURA);
        riga(Modulo.PRODUZIONE,        SCRITTURA, LETTURA,   LETTURA,   SCRITTURA, LETTURA);
        riga(Modulo.MAGAZZINO,         SCRITTURA, LETTURA,   LETTURA,   SCRITTURA, LETTURA);
        riga(Modulo.VENDITE,           SCRITTURA, SCRITTURA, SCRITTURA, LETTURA,   LETTURA);
        riga(Modulo.DDT,               SCRITTURA, SCRITTURA, SCRITTURA, SCRITTURA, LETTURA);
        riga(Modulo.FATTURAZIONE,      SCRITTURA, SCRITTURA, SCRITTURA, NESSUNO,   LETTURA);
        riga(Modulo.CONTABILITA,       SCRITTURA, SCRITTURA, NESSUNO,   NESSUNO,   LETTURA);
        riga(Modulo.AZIENDA,           SCRITTURA, LETTURA,   LETTURA,   LETTURA,   LETTURA);
        riga(Modulo.UTENTI,            SCRITTURA, NESSUNO,   NESSUNO,   NESSUNO,   NESSUNO);
    }

    private Permessi() {
    }

    private static void riga(Modulo modulo, Livello amministratore, Livello amministrazione,
                             Livello commerciale, Livello produzione, Livello lettura) {
        imposta(Ruolo.AMMINISTRATORE, modulo, amministratore);
        imposta(Ruolo.AMMINISTRAZIONE, modulo, amministrazione);
        imposta(Ruolo.COMMERCIALE, modulo, commerciale);
        imposta(Ruolo.PRODUZIONE, modulo, produzione);
        imposta(Ruolo.LETTURA, modulo, lettura);
    }

    private static void imposta(Ruolo ruolo, Modulo modulo, Livello livello) {
        MATRICE.computeIfAbsent(ruolo, r -> new EnumMap<>(Modulo.class)).put(modulo, livello);
    }

    public static Livello livello(Ruolo ruolo, Modulo modulo) {
        if (ruolo == null || modulo == null) {
            return NESSUNO;
        }
        return MATRICE.get(ruolo).getOrDefault(modulo, NESSUNO);
    }

    public static boolean consente(Ruolo ruolo, Modulo modulo, Livello richiesto) {
        return livello(ruolo, modulo).comprende(richiesto);
    }

    /** Tutti i moduli con il livello concesso al ruolo (anche NESSUNO), nell'ordine dell'enum. */
    public static Map<Modulo, Livello> di(Ruolo ruolo) {
        var permessi = new EnumMap<Modulo, Livello>(Modulo.class);
        for (var modulo : Modulo.values()) {
            permessi.put(modulo, livello(ruolo, modulo));
        }
        return Collections.unmodifiableMap(permessi);
    }
}
