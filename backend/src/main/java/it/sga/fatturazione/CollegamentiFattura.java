package it.sga.fatturazione;

/**
 * Collegamenti della fattura con i documenti che la precedono (ordini clienti e DDT).
 * <p>
 * La fatturazione non conosce il modulo vendite: lo avvisa attraverso questa interfaccia
 * nei passaggi del ciclo di vita della fattura. Tutti i metodi girano nella transazione
 * della fattura, quindi un errore annulla l'intera operazione.
 */
public interface CollegamentiFattura {

    /**
     * Verifica le righe collegate a ordini e DDT e completa i dati copiati
     * (riferimento e data del DDT, riga d'ordine della riga di DDT).
     * Chiamato prima del salvataggio di una bozza.
     */
    void completaRighe(Fattura fattura);

    /** Dopo il salvataggio di una bozza: assegna alla fattura i DDT inclusi e libera quelli tolti. */
    void dopoSalvataggio(Fattura fattura);

    /** Prima dell'emissione: verifica che le quantità non superino il residuo da evadere degli ordini. */
    void primaDellEmissione(Fattura fattura);

    /** Dopo emissione o riapertura: ricalcola l'evasione degli ordini collegati. */
    void dopoCambioStato(Fattura fattura);

    /** Prima dell'eliminazione di una bozza: libera i DDT inclusi. */
    void primaDellEliminazione(Fattura fattura);
}
