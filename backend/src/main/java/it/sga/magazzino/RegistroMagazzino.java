package it.sga.magazzino;

import it.sga.tenant.TenantContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.Array;
import java.sql.Date;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Accesso SQL a saldi, valori e impegni (tabelle derivate dal registro dei movimenti).
 * Le query sono native: il filtro sull'azienda è sempre esplicito.
 */
@Component
class RegistroMagazzino {

    /** Valore di un articolo: quantità e valore su tutti i depositi, costo medio, ultimo acquisto. */
    record Valore(BigDecimal quantita, BigDecimal valore, BigDecimal costoMedio, BigDecimal ultimoCostoAcquisto,
                  LocalDate dataUltimoAcquisto) {
    }

    /** Impegno da registrare per una riga del documento fonte. */
    record RigaImpegno(Long fonteRigaId, Long articoloId, Long depositoId, BigDecimal quantita, LocalDate dataPrevista,
                       String riferimento) {
    }

    private final JdbcTemplate jdbc;

    RegistroMagazzino(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ------------------------------------------------------------------ saldi e lock

    /**
     * Blocca in scrittura i saldi degli articoli nel deposito fino alla fine della transazione,
     * sempre nello stesso ordine (id crescente) per evitare stalli tra transazioni concorrenti.
     */
    void blocca(Long depositoId, Collection<Long> articoli) {
        var ordinati = new TreeSet<>(articoli);
        if (ordinati.isEmpty()) {
            return;
        }
        var tenant = TenantContext.require();
        for (var articoloId : ordinati) {
            jdbc.update("INSERT INTO saldo_magazzino (tenant_id, articolo_id, deposito_id) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                    tenant, articoloId, depositoId);
        }
        jdbc.query(con -> {
            var ps = con.prepareStatement("SELECT articolo_id FROM saldo_magazzino WHERE tenant_id = ? AND deposito_id = ?"
                    + " AND articolo_id = ANY (?) ORDER BY articolo_id FOR UPDATE");
            Array ids = con.createArrayOf("bigint", ordinati.toArray());
            ps.setString(1, tenant);
            ps.setLong(2, depositoId);
            ps.setArray(3, ids);
            return ps;
        }, rs -> {
        });
    }

    /** Giacenza dell'articolo nel deposito, bloccando il saldo fino alla fine della transazione. */
    BigDecimal saldoBloccato(Long articoloId, Long depositoId) {
        var tenant = TenantContext.require();
        jdbc.update("INSERT INTO saldo_magazzino (tenant_id, articolo_id, deposito_id) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                tenant, articoloId, depositoId);
        return jdbc.queryForObject("SELECT quantita FROM saldo_magazzino WHERE tenant_id = ? AND articolo_id = ? AND deposito_id = ? FOR UPDATE",
                BigDecimal.class, tenant, articoloId, depositoId);
    }

    /** Giacenza dell'articolo in un deposito o, con deposito nullo, in tutti. */
    BigDecimal saldo(Long articoloId, Long depositoId) {
        var tenant = TenantContext.require();
        var q = depositoId == null
                ? jdbc.queryForObject("SELECT coalesce(sum(quantita), 0) FROM saldo_magazzino WHERE tenant_id = ? AND articolo_id = ?",
                        BigDecimal.class, tenant, articoloId)
                : jdbc.queryForObject("SELECT coalesce(sum(quantita), 0) FROM saldo_magazzino WHERE tenant_id = ? AND articolo_id = ? AND deposito_id = ?",
                        BigDecimal.class, tenant, articoloId, depositoId);
        return q == null ? BigDecimal.ZERO : q;
    }

    /** Giacenza per articolo in un deposito o, con deposito nullo, in tutti. */
    Map<Long, BigDecimal> saldi(Long depositoId) {
        var tenant = TenantContext.require();
        Map<Long, BigDecimal> mappa = new HashMap<>();
        if (depositoId == null) {
            jdbc.query("SELECT articolo_id, sum(quantita) FROM saldo_magazzino WHERE tenant_id = ? GROUP BY articolo_id",
                    rs -> {
                        mappa.put(rs.getLong(1), rs.getBigDecimal(2));
                    }, tenant);
        } else {
            jdbc.query("SELECT articolo_id, quantita FROM saldo_magazzino WHERE tenant_id = ? AND deposito_id = ?",
                    rs -> {
                        mappa.put(rs.getLong(1), rs.getBigDecimal(2));
                    }, tenant, depositoId);
        }
        return mappa;
    }

    // ------------------------------------------------------------------ valore

    Map<Long, Valore> valori() {
        Map<Long, Valore> mappa = new HashMap<>();
        jdbc.query("SELECT articolo_id, quantita, valore, costo_medio, ultimo_costo_acquisto, data_ultimo_acquisto"
                        + " FROM valore_articolo WHERE tenant_id = ?",
                rs -> {
                    mappa.put(rs.getLong(1), valore(rs));
                }, TenantContext.require());
        return mappa;
    }

    Valore valore(Long articoloId) {
        return jdbc.query("SELECT articolo_id, quantita, valore, costo_medio, ultimo_costo_acquisto, data_ultimo_acquisto"
                                + " FROM valore_articolo WHERE tenant_id = ? AND articolo_id = ?",
                        (rs, i) -> valore(rs), TenantContext.require(), articoloId)
                .stream().findFirst().orElse(null);
    }

    private static Valore valore(java.sql.ResultSet rs) throws java.sql.SQLException {
        var data = rs.getDate(6);
        return new Valore(rs.getBigDecimal(2), rs.getBigDecimal(3), rs.getBigDecimal(4), rs.getBigDecimal(5),
                data == null ? null : data.toLocalDate());
    }

    // ------------------------------------------------------------------ impegni

    /** Sostituisce gli impegni di un documento fonte con quelli indicati (quantità positive). */
    void sostituisciImpegni(FonteImpegno fonte, Long fonteId, List<RigaImpegno> righe) {
        var tenant = TenantContext.require();
        jdbc.update("DELETE FROM impegno WHERE tenant_id = ? AND fonte_tipo = ? AND fonte_id = ?", tenant, fonte.name(), fonteId);
        for (var r : righe) {
            if (r.quantita() == null || r.quantita().signum() <= 0) {
                continue;
            }
            jdbc.update("""
                            INSERT INTO impegno (tenant_id, articolo_id, deposito_id, quantita, fonte_tipo, fonte_id, fonte_riga_id,
                                                 data_prevista, riferimento)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                    tenant, r.articoloId(), r.depositoId(), r.quantita(), fonte.name(), fonteId, r.fonteRigaId(),
                    r.dataPrevista() == null ? null : Date.valueOf(r.dataPrevista()), r.riferimento());
        }
    }

    /** Quantità impegnata per articolo in un deposito o, con deposito nullo, in tutti. */
    Map<Long, BigDecimal> impegnato(Long depositoId) {
        var tenant = TenantContext.require();
        Map<Long, BigDecimal> mappa = new HashMap<>();
        if (depositoId == null) {
            jdbc.query("SELECT articolo_id, sum(quantita) FROM impegno WHERE tenant_id = ? GROUP BY articolo_id",
                    rs -> {
                        mappa.put(rs.getLong(1), rs.getBigDecimal(2));
                    }, tenant);
        } else {
            jdbc.query("SELECT articolo_id, sum(quantita) FROM impegno WHERE tenant_id = ? AND deposito_id = ? GROUP BY articolo_id",
                    rs -> {
                        mappa.put(rs.getLong(1), rs.getBigDecimal(2));
                    }, tenant, depositoId);
        }
        return mappa;
    }

    List<MagazzinoDto.Impegno> impegni(Long articoloId, Long depositoId) {
        var sql = new StringBuilder("""
                SELECT i.id, i.articolo_id, a.codice, a.descrizione, a.unita_misura, i.deposito_id, d.codice,
                       i.quantita, i.fonte_tipo, i.fonte_id, i.fonte_riga_id, i.data_prevista, i.riferimento
                FROM impegno i
                JOIN articolo a ON a.tenant_id = i.tenant_id AND a.id = i.articolo_id
                JOIN deposito d ON d.tenant_id = i.tenant_id AND d.id = i.deposito_id
                WHERE i.tenant_id = ?""");
        var parametri = new java.util.ArrayList<Object>();
        parametri.add(TenantContext.require());
        if (articoloId != null) {
            sql.append(" AND i.articolo_id = ?");
            parametri.add(articoloId);
        }
        if (depositoId != null) {
            sql.append(" AND i.deposito_id = ?");
            parametri.add(depositoId);
        }
        sql.append(" ORDER BY a.codice, i.data_prevista NULLS LAST, i.id");
        return jdbc.query(sql.toString(), (rs, i) -> {
            var data = rs.getDate(12);
            return new MagazzinoDto.Impegno(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                    rs.getString(5), rs.getLong(6), rs.getString(7), rs.getBigDecimal(8),
                    FonteImpegno.valueOf(rs.getString(9)), rs.getLong(10), rs.getLong(11),
                    data == null ? null : data.toLocalDate(), rs.getString(13));
        }, parametri.toArray());
    }

    // ------------------------------------------------------------------ riconciliazione

    /** Saldi e valori che non coincidono con la somma dei movimenti (attese: nessuna riga). */
    List<MagazzinoDto.Differenza> differenze() {
        var tenant = TenantContext.require();
        return jdbc.query("""
                WITH mov AS (
                    SELECT articolo_id, deposito_id,
                           sum(CASE WHEN tipo = 'CARICO' THEN quantita ELSE -quantita END) AS quantita
                    FROM movimento_magazzino WHERE tenant_id = ? GROUP BY articolo_id, deposito_id),
                saldi AS (
                    SELECT coalesce(s.articolo_id, m.articolo_id) AS articolo_id, coalesce(s.deposito_id, m.deposito_id) AS deposito_id,
                           coalesce(s.quantita, 0) AS registrato, coalesce(m.quantita, 0) AS calcolato
                    FROM (SELECT * FROM saldo_magazzino WHERE tenant_id = ?) s
                    FULL JOIN mov m ON m.articolo_id = s.articolo_id AND m.deposito_id = s.deposito_id),
                valori AS (
                    SELECT coalesce(v.articolo_id, m.articolo_id) AS articolo_id, NULL::bigint AS deposito_id,
                           coalesce(v.quantita, 0) AS registrato, coalesce(m.quantita, 0) AS calcolato
                    FROM (SELECT * FROM valore_articolo WHERE tenant_id = ?) v
                    FULL JOIN (SELECT articolo_id, sum(quantita) AS quantita FROM mov GROUP BY articolo_id) m
                           ON m.articolo_id = v.articolo_id)
                SELECT x.articolo_id, a.codice, x.deposito_id, x.registrato, x.calcolato
                FROM (SELECT * FROM saldi UNION ALL SELECT * FROM valori) x
                JOIN articolo a ON a.tenant_id = ? AND a.id = x.articolo_id
                WHERE x.registrato <> x.calcolato
                ORDER BY a.codice, x.deposito_id NULLS FIRST""",
                (rs, i) -> new MagazzinoDto.Differenza(rs.getLong(1), rs.getString(2),
                        rs.getObject(3) == null ? null : rs.getLong(3), rs.getBigDecimal(4), rs.getBigDecimal(5)),
                tenant, tenant, tenant, tenant);
    }
}
