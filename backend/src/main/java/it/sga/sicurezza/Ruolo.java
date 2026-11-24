package it.sga.sicurezza;

/** Ruolo di un utente in un'azienda. I permessi di ciascun ruolo sono in {@link Permessi}. */
public enum Ruolo {

    AMMINISTRATORE("Amministratore"),
    AMMINISTRAZIONE("Amministrazione e contabilità"),
    COMMERCIALE("Commerciale"),
    PRODUZIONE("Produzione e magazzino"),
    LETTURA("Sola lettura");

    private final String descrizione;

    Ruolo(String descrizione) {
        this.descrizione = descrizione;
    }

    public String getDescrizione() {
        return descrizione;
    }
}
