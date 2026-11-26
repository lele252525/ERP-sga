package it.sga.distintabase;

/** Vincoli tra le scelte di configurazione (tabella dei vincoli / matrice di fattibilità). */
public enum TipoVincolo {
    /** Le due scelte non possono stare nella stessa configurazione. */
    ESCLUDE,
    /** La prima scelta porta con sé la seconda (componente inserito automaticamente). */
    RICHIEDE
}
