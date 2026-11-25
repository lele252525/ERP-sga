package it.sga.sicurezza;

import it.sga.common.BusinessException;
import it.sga.common.NotFoundException;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Attivazione commerciale dei moduli per azienda (tabella {@code azienda_modulo}).
 * <p>
 * Un modulo licenziabile è utilizzabile se la riga esiste, è attiva e non è scaduta. Il controllo
 * avviene sul server per ogni richiesta (vedi {@link AutorizzazioneRichieste}): nascondere un menu
 * nel client non basta. Le licenze sono in cache e si ricaricano a ogni modifica.
 */
@Service
public class Licenze {

    /** Licenza di un modulo per un'azienda. */
    public record Licenza(Modulo modulo, String descrizione, boolean licenziabile, boolean attivo,
                          LocalDate attivoDal, LocalDate scadenza, String note, boolean utilizzabile) {
    }

    /** Modifica di una licenza (solo moduli licenziabili). */
    public record ModificaLicenza(@NotNull Modulo modulo, @NotNull Boolean attivo, LocalDate attivoDal,
                                  LocalDate scadenza, @Size(max = 200) String note) {
    }

    private record Riga(boolean attivo, LocalDate attivoDal, LocalDate scadenza, String note) {
    }

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final Map<String, Map<Modulo, Riga>> cache = new ConcurrentHashMap<>();

    public Licenze(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** Vero se il modulo è utilizzabile dall'azienda (sempre vero per i moduli di base). */
    public boolean utilizzabile(String tenant, Modulo modulo) {
        if (!modulo.isLicenziabile()) {
            return true;
        }
        if (tenant == null) {
            return false;
        }
        var riga = righe(tenant).get(modulo);
        return riga != null && valida(riga);
    }

    /** Livelli del ruolo ridotti a NESSUNO sui moduli non attivi per l'azienda. */
    public Map<Modulo, Livello> permessi(String tenant, Ruolo ruolo) {
        var permessi = new EnumMap<Modulo, Livello>(Modulo.class);
        Permessi.di(ruolo).forEach((m, l) -> permessi.put(m, utilizzabile(tenant, m) ? l : Livello.NESSUNO));
        return Collections.unmodifiableMap(permessi);
    }

    @Transactional(readOnly = true)
    public List<Licenza> elenco(String tenant) {
        verificaAzienda(tenant);
        var righe = righe(tenant);
        return Arrays.stream(Modulo.values())
                .map(m -> {
                    if (!m.isLicenziabile()) {
                        return new Licenza(m, m.getDescrizione(), false, true, null, null, null, true);
                    }
                    var r = righe.get(m);
                    return r == null
                            ? new Licenza(m, m.getDescrizione(), true, false, null, null, null, false)
                            : new Licenza(m, m.getDescrizione(), true, r.attivo(), r.attivoDal(), r.scadenza(), r.note(),
                                    valida(r));
                })
                .toList();
    }

    @Transactional
    public List<Licenza> aggiorna(String tenant, List<ModificaLicenza> modifiche) {
        verificaAzienda(tenant);
        for (var m : modifiche) {
            BusinessException.check(m.modulo().isLicenziabile(),
                    m.modulo().getDescrizione() + " fa parte della base e non ha licenza");
            var dal = m.attivoDal() == null ? LocalDate.now(clock) : m.attivoDal();
            BusinessException.check(m.scadenza() == null || !m.scadenza().isBefore(dal),
                    m.modulo().getDescrizione() + ": la scadenza precede la data di attivazione");
            jdbc.update("""
                            INSERT INTO azienda_modulo (tenant_id, modulo, attivo, attivo_dal, scadenza, note, updated_at, updated_by)
                            VALUES (?, ?, ?, ?, ?, ?, now(), ?)
                            ON CONFLICT (tenant_id, modulo) DO UPDATE
                            SET attivo = EXCLUDED.attivo, attivo_dal = EXCLUDED.attivo_dal, scadenza = EXCLUDED.scadenza,
                                note = EXCLUDED.note, updated_at = now(), updated_by = EXCLUDED.updated_by""",
                    tenant, m.modulo().name(), m.attivo(), Date.valueOf(dal),
                    m.scadenza() == null ? null : Date.valueOf(m.scadenza()),
                    m.note() == null || m.note().isBlank() ? null : m.note().trim(), Sicurezza.usernameCorrente());
        }
        cache.remove(tenant);
        return elenco(tenant);
    }

    /** Svuota la cache (per esempio dopo la creazione di un'azienda). */
    public void ricarica(String tenant) {
        cache.remove(tenant);
    }

    private boolean valida(Riga r) {
        var oggi = LocalDate.now(clock);
        return r.attivo() && !oggi.isBefore(r.attivoDal()) && (r.scadenza() == null || !oggi.isAfter(r.scadenza()));
    }

    private Map<Modulo, Riga> righe(String tenant) {
        return cache.computeIfAbsent(tenant, t -> {
            var mappa = new EnumMap<Modulo, Riga>(Modulo.class);
            jdbc.query("SELECT modulo, attivo, attivo_dal, scadenza, note FROM azienda_modulo WHERE tenant_id = ?",
                    rs -> {
                        Modulo modulo;
                        try {
                            modulo = Modulo.valueOf(rs.getString("modulo"));
                        } catch (IllegalArgumentException e) {
                            return; // modulo non più previsto dal codice
                        }
                        var scadenza = rs.getDate("scadenza");
                        mappa.put(modulo, new Riga(rs.getBoolean("attivo"), rs.getDate("attivo_dal").toLocalDate(),
                                scadenza == null ? null : scadenza.toLocalDate(), rs.getString("note")));
                    }, t);
            return Collections.unmodifiableMap(mappa);
        });
    }

    private void verificaAzienda(String tenant) {
        Integer n = jdbc.queryForObject("SELECT count(*) FROM tenant WHERE id = ?", Integer.class, tenant);
        if (n == null || n == 0) {
            throw NotFoundException.of("Azienda", tenant);
        }
    }
}
