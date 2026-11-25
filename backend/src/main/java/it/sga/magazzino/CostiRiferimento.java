package it.sga.magazzino;

import it.sga.anagrafiche.Articolo;
import it.sga.tenant.PoliticaCosto;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Costo di riferimento dei materiali secondo la politica di costo dell'azienda (COS-01):
 * prezzo d'acquisto in anagrafica, ultimo costo d'acquisto o costo medio ponderato.
 * In mancanza del dato richiesto vale il prezzo d'acquisto in anagrafica.
 * È una fotografia: si crea all'inizio di un calcolo e non si conserva.
 */
public final class CostiRiferimento {

    private final PoliticaCosto politica;
    private final Map<Long, RegistroMagazzino.Valore> valori;

    CostiRiferimento(PoliticaCosto politica, Map<Long, RegistroMagazzino.Valore> valori) {
        this.politica = politica;
        this.valori = valori;
    }

    /** Costi dal solo prezzo d'acquisto in anagrafica (calcoli senza dati di magazzino, prove). */
    public static CostiRiferimento soloAnagrafica() {
        return new CostiRiferimento(PoliticaCosto.ANAGRAFICA, Map.of());
    }

    public PoliticaCosto politica() {
        return politica;
    }

    public BigDecimal costo(Articolo articolo) {
        var v = valori.get(articolo.getId());
        BigDecimal costo = switch (politica) {
            case ANAGRAFICA -> null;
            case ULTIMO_ACQUISTO -> v == null ? null : v.ultimoCostoAcquisto();
            case MEDIO_PONDERATO -> v == null || v.costoMedio() == null || v.costoMedio().signum() <= 0 ? null
                    : v.costoMedio().setScale(4, java.math.RoundingMode.HALF_UP);
        };
        return costo != null ? costo : articolo.getPrezzoAcquisto();
    }

    /** Costo medio ponderato di magazzino, se l'articolo ha movimenti valorizzati. */
    public BigDecimal costoMedio(Articolo articolo) {
        var v = valori.get(articolo.getId());
        return v == null ? null : v.costoMedio();
    }
}
