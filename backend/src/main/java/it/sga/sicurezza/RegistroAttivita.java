package it.sga.sicurezza;

import it.sga.common.BusinessException;
import it.sga.common.Pagina;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Registro di accessi e operazioni di modifica.
 * <p>
 * La scrittura non deve mai far fallire l'operazione principale: gli errori finiscono solo nel log.
 */
@Slf4j
@Service
public class RegistroAttivita {

    public enum Azione {
        ACCESSO, ACCESSO_FALLITO, USCITA, CAMBIO_PASSWORD, OPERAZIONE
    }

    public record Evento(String tenantId, Long utenteId, String username, Azione azione, String metodo,
                         String percorso, Integer esito, String dettaglio, String indirizzoIp) {
    }

    public record Voce(Long id, Instant dataOra, String aziendaId, Long utenteId, String username, Azione azione,
                       String metodo, String percorso, Integer esito, String dettaglio, String indirizzoIp) {
    }

    private static final ZoneId FUSO = ZoneId.of("Europe/Rome");
    private static final int DIMENSIONE_MASSIMA = 200;

    private final JdbcTemplate jdbc;

    public RegistroAttivita(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void registra(Evento e) {
        try {
            jdbc.update("""
                            INSERT INTO registro_attivita
                                (tenant_id, utente_id, username, azione, metodo, percorso, esito, dettaglio, indirizzo_ip)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                    e.tenantId(), e.utenteId(), tronca(e.username(), 100), e.azione().name(), e.metodo(),
                    tronca(e.percorso(), 500), e.esito(), tronca(e.dettaglio(), 500), tronca(e.indirizzoIp(), 64));
        } catch (RuntimeException ex) {
            log.error("Impossibile scrivere nel registro attività: {}", e, ex);
        }
    }

    /**
     * Ricerca nel registro, dal più recente.
     *
     * @param tenantId azienda; {@code null} = tutte (solo per il super-amministratore)
     * @param da       data iniziale compresa (fuso Europa/Roma)
     * @param a        data finale compresa
     */
    public Pagina<Voce> cerca(String tenantId, String username, Azione azione, LocalDate da, LocalDate a,
                              int pagina, int dimensione) {
        BusinessException.check(pagina >= 0, "Il numero di pagina non può essere negativo.");
        BusinessException.check(dimensione >= 1 && dimensione <= DIMENSIONE_MASSIMA,
                "La dimensione della pagina deve essere tra 1 e " + DIMENSIONE_MASSIMA + ".");
        var where = new StringBuilder(" WHERE 1 = 1");
        var parametri = new ArrayList<>();
        if (tenantId != null) {
            // Accessi, uscite e cambi password non hanno azienda: si mostrano quelli degli utenti abilitati
            where.append(" AND (tenant_id = ? OR (tenant_id IS NULL AND utente_id IN"
                    + " (SELECT ua.utente_id FROM utente_azienda ua WHERE ua.tenant_id = ?)))");
            parametri.add(tenantId);
            parametri.add(tenantId);
        }
        var nome = Credenziali.normalizzaUsername(username);
        if (nome != null) {
            where.append(" AND username = ?");
            parametri.add(nome);
        }
        if (azione != null) {
            where.append(" AND azione = ?");
            parametri.add(azione.name());
        }
        if (da != null) {
            where.append(" AND data_ora >= ?");
            parametri.add(Timestamp.from(da.atStartOfDay(FUSO).toInstant()));
        }
        if (a != null) {
            where.append(" AND data_ora < ?");
            parametri.add(Timestamp.from(a.plusDays(1).atStartOfDay(FUSO).toInstant()));
        }
        Long totale = jdbc.queryForObject("SELECT count(*) FROM registro_attivita" + where, Long.class,
                parametri.toArray());
        var parametriPagina = new ArrayList<>(parametri);
        parametriPagina.add(dimensione);
        parametriPagina.add((long) pagina * dimensione);
        List<Voce> voci = jdbc.query("""
                        SELECT id, data_ora, tenant_id, utente_id, username, azione, metodo, percorso, esito,
                               dettaglio, indirizzo_ip
                        FROM registro_attivita""" + where + " ORDER BY data_ora DESC, id DESC LIMIT ? OFFSET ?",
                (rs, i) -> new Voce(rs.getLong("id"), rs.getTimestamp("data_ora").toInstant(),
                        rs.getString("tenant_id"), (Long) rs.getObject("utente_id", Long.class),
                        rs.getString("username"), Azione.valueOf(rs.getString("azione")), rs.getString("metodo"),
                        rs.getString("percorso"), (Integer) rs.getObject("esito", Integer.class),
                        rs.getString("dettaglio"), rs.getString("indirizzo_ip")),
                parametriPagina.toArray());
        return Pagina.di(voci, pagina, dimensione, totale == null ? 0 : totale);
    }

    private static String tronca(String valore, int max) {
        return valore == null || valore.length() <= max ? valore : valore.substring(0, max);
    }
}
