package it.sga.vendite;

import it.sga.anagrafiche.ArticoloService;
import it.sga.anagrafiche.Soggetto;
import it.sga.common.BusinessException;
import it.sga.common.Importi;
import it.sga.common.RigaDocumento;
import it.sga.fatturazione.CalcoloFattura;
import it.sga.fatturazione.FatturaDto.Riepilogo;
import it.sga.fatturazione.NaturaIva;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Regole comuni alle righe e alle ricerche di offerte, ordini e DDT. */
@Component
class RigheVendita {

    private final ArticoloService articoloService;

    RigheVendita(ArticoloService articoloService) {
        this.articoloService = articoloService;
    }

    /**
     * Compila una riga dai dati ricevuti. Con un articolo, i campi lasciati vuoti
     * prendono descrizione, unità di misura, prezzo di vendita e IVA dell'articolo.
     */
    void compila(RigaDocumento riga, VenditeDto.Riga dto) {
        var prezzo = dto.prezzoUnitario();
        var aliquota = dto.aliquotaIva();
        var natura = dto.natura();
        if (dto.articoloId() != null) {
            var articolo = articoloService.trova(dto.articoloId());
            riga.setArticolo(articolo);
            riga.setCodiceArticolo(articolo.getCodice());
            riga.setUnitaMisura(blank(dto.unitaMisura()) ? articolo.getUnitaMisura() : dto.unitaMisura().trim());
            riga.setDescrizione(blank(dto.descrizione()) ? articolo.getDescrizione() : dto.descrizione().trim());
            if (prezzo == null) prezzo = articolo.getPrezzoVendita();
            if (aliquota == null) {
                aliquota = articolo.getAliquotaIva();
                natura = articolo.getNaturaIva();
            }
        } else {
            riga.setArticolo(null);
            riga.setCodiceArticolo(blank(dto.codiceArticolo()) ? null : dto.codiceArticolo().trim());
            riga.setUnitaMisura(blank(dto.unitaMisura()) ? null : dto.unitaMisura().trim());
            BusinessException.check(!blank(dto.descrizione()), "Ogni riga senza articolo deve avere una descrizione");
            riga.setDescrizione(dto.descrizione().trim());
        }
        riga.setQuantita(dto.quantita());
        riga.setPrezzoUnitario(Importi.nz(prezzo));
        riga.setScontoPercentuale(Importi.nz(dto.scontoPercentuale()));
        riga.setAliquotaIva(aliquota == null ? BigDecimal.valueOf(22) : aliquota);
        if (riga.getAliquotaIva().signum() > 0) {
            riga.setNatura(null);
        } else {
            BusinessException.check(NaturaIva.valida(natura), "Riga \"" + riga.getDescrizione()
                    + "\": con aliquota 0% indicare una natura IVA valida (es. N2.2, N3.1, N4)");
            riga.setNatura(natura);
        }
    }

    static VenditeDto.Riga dto(RigaDocumento r) {
        return dto(r, null, null, null, null, null, null);
    }

    static VenditeDto.Riga dto(RigaDocumento r, java.time.LocalDate dataConsegna, Boolean chiusa,
                               BigDecimal evasa, BigDecimal residua, Long ordineRigaId, String riferimentoOrdine) {
        return new VenditeDto.Riga(r.getId(), r.getNumeroLinea(),
                r.getArticolo() == null ? null : r.getArticolo().getId(), r.getCodiceArticolo(), r.getDescrizione(),
                r.getQuantita(), r.getUnitaMisura(), r.getPrezzoUnitario(), r.getScontoPercentuale(),
                r.getAliquotaIva(), r.getNatura(), r.getPrezzoTotale(), dataConsegna, chiusa, evasa, residua,
                ordineRigaId, riferimentoOrdine);
    }

    static List<Riepilogo> riepilogo(List<? extends RigaDocumento> righe) {
        return CalcoloFattura.totali(righe).riepiloghi().stream()
                .map(r -> new Riepilogo(r.aliquota(), r.natura(), r.imponibile(), r.imposta()))
                .toList();
    }

    /** Stesso articolo (o entrambe le righe senza articolo). */
    static boolean stessoArticolo(RigaDocumento a, RigaDocumento b) {
        return Objects.equals(a.getArticolo() == null ? null : a.getArticolo().getId(),
                b.getArticolo() == null ? null : b.getArticolo().getId());
    }

    /** Filtro di ricerca libera sul nome del soggetto e su campi di testo del documento. */
    static Predicate testo(CriteriaBuilder cb, Path<Soggetto> soggetto, String testo, List<Expression<String>> altri) {
        String like = "%" + testo.trim().toLowerCase(Locale.ROOT) + "%";
        Expression<String> nome = cb.coalesce(soggetto.get("nome"), "");
        Expression<String> cognome = cb.coalesce(soggetto.get("cognome"), "");
        List<Predicate> alternative = new ArrayList<>();
        alternative.add(cb.like(cb.lower(cb.coalesce(soggetto.get("denominazione"), "")), like));
        alternative.add(cb.like(cb.lower(cb.concat(cb.concat(nome, " "), cognome)), like));
        alternative.add(cb.like(cb.lower(cb.concat(cb.concat(cognome, " "), nome)), like));
        for (var campo : altri) {
            alternative.add(cb.like(cb.lower(cb.coalesce(campo, "")), like));
        }
        return cb.or(alternative.toArray(Predicate[]::new));
    }

    /** Se il testo è un numero di documento ("12" o "12/2026") cerca anche per numero (e anno). */
    static Predicate oNumero(CriteriaBuilder cb, Path<?> documento, String testo, Predicate altro) {
        var m = java.util.regex.Pattern.compile("^(\\d{1,9})(?:/(\\d{4}))?$").matcher(testo.trim());
        if (!m.matches()) {
            return altro;
        }
        Predicate numero = cb.equal(documento.get("numero"), Integer.valueOf(m.group(1)));
        if (m.group(2) != null) {
            numero = cb.and(numero, cb.equal(documento.get("anno"), Integer.valueOf(m.group(2))));
        }
        return cb.or(altro, numero);
    }

    static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
