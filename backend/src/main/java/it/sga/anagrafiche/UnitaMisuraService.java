package it.sga.anagrafiche;

import it.sga.anagrafiche.UnitaMisuraDto.Conversione;
import it.sga.anagrafiche.UnitaMisuraDto.ConversioneArticolo;
import it.sga.anagrafiche.UnitaMisuraDto.ConversioniArticolo;
import it.sga.anagrafiche.UnitaMisuraDto.Unita;
import it.sga.common.BusinessException;
import it.sga.common.CodiceErrore;
import it.sga.common.Repositories;
import it.sga.tenant.TenantContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Unità di misura e conversioni (RB-01).
 * <p>
 * Ogni articolo ha un'unità base, in cui sono espresse giacenze e movimenti. Una quantità in un'altra
 * unità si converte con, nell'ordine: la conversione propria dell'articolo (es. 1 CF = 12 PZ), una
 * conversione generale diretta (1 KG = 1000 G) o la stessa al contrario. Non si concatenano conversioni.
 */
@Service
@Transactional
public class UnitaMisuraService {

    /** Precisione dei fattori di conversione (colonne NUMERIC(18,8)). */
    private static final int SCALA_FATTORE = 8;

    private final UnitaMisuraRepository repository;
    private final JdbcTemplate jdbc;

    public UnitaMisuraService(UnitaMisuraRepository repository, JdbcTemplate jdbc) {
        this.repository = repository;
        this.jdbc = jdbc;
    }

    // ------------------------------------------------------------------ unità

    @Transactional(readOnly = true)
    public List<Unita> elenco() {
        return repository.findAllByOrderByCodiceAsc().stream().map(Unita::from).toList();
    }

    public Unita salva(Long id, Unita dto) {
        var codice = normalizza(dto.codice());
        var u = id == null ? new UnitaMisura() : Repositories.trova(repository, id, "Unità di misura");
        BusinessException.check(id == null ? !repository.existsByCodice(codice) : !repository.existsByCodiceAndIdNot(codice, id),
                "Esiste già l'unità di misura " + codice);
        if (id != null && u.getDimensione() != (dto.dimensione() == null ? DimensioneUnita.ALTRO : dto.dimensione())) {
            BusinessException.check(conteggio("SELECT count(*) FROM unita_conversione WHERE tenant_id = ? AND (da_codice = ? OR a_codice = ?)",
                            u.getCodice(), u.getCodice()) == 0,
                    "L'unità " + u.getCodice() + " ha conversioni generali: toglile prima di cambiarne la dimensione");
        }
        if (id != null && !u.getCodice().equals(codice)) {
            BusinessException.check(conteggio("SELECT count(*) FROM distinta_base_riga WHERE tenant_id = ? AND unita_misura = ?", u.getCodice()) == 0,
                    "L'unità " + u.getCodice() + " è usata nelle righe delle distinte: il codice non si può cambiare");
        }
        u.setCodice(codice);
        u.setDescrizione(dto.descrizione().trim());
        u.setDimensione(dto.dimensione() == null ? DimensioneUnita.ALTRO : dto.dimensione());
        u.setDecimali((short) (dto.decimali() == null ? 2 : dto.decimali()));
        u.setAttivo(dto.attivo() == null || dto.attivo());
        // Il cambio di codice si propaga ad articoli e distinte (FK ON UPDATE CASCADE)
        return Unita.from(repository.saveAndFlush(u));
    }

    public void elimina(Long id) {
        var u = Repositories.trova(repository, id, "Unità di misura");
        var c = u.getCodice();
        BusinessException.check(conteggio("SELECT count(*) FROM articolo WHERE tenant_id = ? AND unita_misura = ?", c) == 0,
                "L'unità " + c + " è l'unità base di uno o più articoli: si può solo disattivare");
        BusinessException.check(conteggio("SELECT count(*) FROM distinta_base_riga WHERE tenant_id = ? AND unita_misura = ?", c) == 0
                        && conteggio("SELECT count(*) FROM articolo_conversione WHERE tenant_id = ? AND unita = ?", c) == 0,
                "L'unità " + c + " è usata in distinte o conversioni degli articoli: si può solo disattivare");
        repository.delete(u);
        repository.flush();
    }

    /** Vero se l'unità esiste nell'elenco dell'azienda. */
    @Transactional(readOnly = true)
    public boolean esiste(String codice) {
        return codice != null && repository.existsByCodice(normalizza(codice));
    }

    // ------------------------------------------------------------------ conversioni generali

    @Transactional(readOnly = true)
    public List<Conversione> conversioni() {
        return jdbc.query("SELECT da_codice, a_codice, fattore FROM unita_conversione WHERE tenant_id = ? ORDER BY 1, 2",
                (rs, i) -> new Conversione(rs.getString(1), rs.getString(2), rs.getBigDecimal(3).stripTrailingZeros()),
                tenant());
    }

    /** Sostituisce tutte le conversioni generali dell'azienda. */
    public List<Conversione> salvaConversioni(List<Conversione> conversioni) {
        var coppie = new HashSet<String>();
        for (var c : conversioni) {
            var da = trovaUnita(c.da());
            var a = trovaUnita(c.a());
            BusinessException.check(!da.getCodice().equals(a.getCodice()), "Una conversione collega due unità diverse");
            BusinessException.check(da.getDimensione() == a.getDimensione(),
                    da.getCodice() + " e " + a.getCodice() + " misurano grandezze diverse: la conversione va indicata sul singolo articolo");
            BusinessException.check(coppie.add(da.getCodice() + ">" + a.getCodice()) && coppie.add(a.getCodice() + ">" + da.getCodice()),
                    "La conversione tra " + da.getCodice() + " e " + a.getCodice() + " è indicata più volte");
        }
        jdbc.update("DELETE FROM unita_conversione WHERE tenant_id = ?", tenant());
        for (var c : conversioni) {
            jdbc.update("INSERT INTO unita_conversione (tenant_id, da_codice, a_codice, fattore) VALUES (?, ?, ?, ?)",
                    tenant(), normalizza(c.da()), normalizza(c.a()), fattore(c.fattore()));
        }
        return conversioni();
    }

    // ------------------------------------------------------------------ conversioni dell'articolo

    @Transactional(readOnly = true)
    public ConversioniArticolo conversioniArticolo(Articolo articolo) {
        var righe = jdbc.query("SELECT unita, fattore, note FROM articolo_conversione WHERE tenant_id = ? AND articolo_id = ? ORDER BY unita",
                (rs, i) -> new ConversioneArticolo(rs.getString(1), rs.getBigDecimal(2).stripTrailingZeros(), rs.getString(3)),
                tenant(), articolo.getId());
        return new ConversioniArticolo(articolo.getId(), articolo.getUnitaMisura(), righe);
    }

    /**
     * Sostituisce le conversioni proprie dell'articolo. Le distinte già salvate conservano il fattore
     * con cui sono state scritte: la modifica vale per i nuovi salvataggi.
     */
    public ConversioniArticolo salvaConversioniArticolo(Articolo articolo, List<ConversioneArticolo> conversioni) {
        var unita = new HashSet<String>();
        for (var c : conversioni) {
            var u = trovaUnita(c.unita());
            BusinessException.check(!u.getCodice().equals(articolo.getUnitaMisura()),
                    u.getCodice() + " è già l'unità base dell'articolo");
            BusinessException.check(unita.add(u.getCodice()), "L'unità " + u.getCodice() + " è indicata più volte");
        }
        jdbc.update("DELETE FROM articolo_conversione WHERE tenant_id = ? AND articolo_id = ?", tenant(), articolo.getId());
        for (var c : conversioni) {
            jdbc.update("INSERT INTO articolo_conversione (tenant_id, articolo_id, unita, fattore, note) VALUES (?, ?, ?, ?, ?)",
                    tenant(), articolo.getId(), normalizza(c.unita()), fattore(c.fattore()),
                    c.note() == null || c.note().isBlank() ? null : c.note().trim());
        }
        return conversioniArticolo(articolo);
    }

    // ------------------------------------------------------------------ calcolo

    /**
     * Quante unità base dell'articolo vale 1 unità indicata. Senza unità (o con l'unità base) vale 1.
     *
     * @throws BusinessException con codice {@link CodiceErrore#CONVERSIONE_MANCANTE} se non c'è conversione
     */
    @Transactional(readOnly = true)
    public BigDecimal fattore(Articolo articolo, String unita) {
        if (unita == null || unita.isBlank() || normalizza(unita).equals(articolo.getUnitaMisura())) {
            return BigDecimal.ONE;
        }
        var u = normalizza(unita);
        var base = articolo.getUnitaMisura();
        return primo("SELECT fattore FROM articolo_conversione WHERE tenant_id = ? AND articolo_id = ? AND unita = ?",
                tenant(), articolo.getId(), u)
                .or(() -> primo("SELECT fattore FROM unita_conversione WHERE tenant_id = ? AND da_codice = ? AND a_codice = ?",
                        tenant(), u, base))
                .or(() -> primo("SELECT fattore FROM unita_conversione WHERE tenant_id = ? AND da_codice = ? AND a_codice = ?",
                        tenant(), base, u)
                        .map(f -> BigDecimal.ONE.divide(f, new MathContext(16, RoundingMode.HALF_UP))
                                .setScale(SCALA_FATTORE, RoundingMode.HALF_UP)))
                .orElseThrow(() -> new BusinessException(CodiceErrore.CONVERSIONE_MANCANTE,
                        "Manca la conversione da " + u + " a " + base + " (unità base) per l'articolo "
                                + articolo.getCodice() + ": indicala nell'articolo o nelle unità di misura"));
    }

    // ------------------------------------------------------------------ supporto

    UnitaMisura trovaUnita(String codice) {
        var c = normalizza(codice);
        return repository.findByCodice(c)
                .orElseThrow(() -> new BusinessException("L'unità di misura " + c + " non esiste: aggiungila in Unità di misura"));
    }

    static String normalizza(String codice) {
        return codice == null ? null : codice.trim().toUpperCase(Locale.ROOT);
    }

    private static BigDecimal fattore(BigDecimal f) {
        var scalato = f.setScale(SCALA_FATTORE, RoundingMode.HALF_UP);
        BusinessException.check(scalato.signum() > 0, "Il fattore di conversione è troppo piccolo");
        return scalato;
    }

    private Optional<BigDecimal> primo(String sql, Object... parametri) {
        return jdbc.query(sql, (rs, i) -> rs.getBigDecimal(1), parametri).stream().findFirst();
    }

    private long conteggio(String sql, Object... parametri) {
        var argomenti = new Object[parametri.length + 1];
        argomenti[0] = tenant();
        System.arraycopy(parametri, 0, argomenti, 1, parametri.length);
        Long n = jdbc.queryForObject(sql, Long.class, argomenti);
        return n == null ? 0 : n;
    }

    private static String tenant() {
        return TenantContext.require();
    }
}
