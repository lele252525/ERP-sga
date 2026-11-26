package it.sga.distintabase;

import it.sga.anagrafiche.Articolo;

import java.math.BigDecimal;
import java.util.List;

/**
 * Materiale da prelevare da magazzino per produrre una quantità: componenti gestiti a magazzino del
 * primo livello e, attraverso i fantasmi, quelli dei livelli sottostanti.
 *
 * @param rigaId    riga di distinta da cui deriva (anche di un fantasma)
 * @param posizione posizione della riga di primo livello
 * @param quantita  unità base del componente, scarto e parametri inclusi
 */
public record Prelievo(Long rigaId, Articolo articolo, int posizione, BigDecimal quantita) {

    /** Prelievi e descrizione delle scelte di configurazione applicate. */
    public record Elenco(List<Prelievo> righe, String configurazione) {
    }
}
