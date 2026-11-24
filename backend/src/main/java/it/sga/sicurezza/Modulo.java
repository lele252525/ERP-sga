package it.sga.sicurezza;

import java.util.List;
import java.util.Optional;

/**
 * Area funzionale del gestionale, con i percorsi API che le appartengono.
 * <p>
 * Ogni percorso {@code /api/**} soggetto ad azienda deve appartenere a un modulo: un percorso
 * non elencato qui viene rifiutato (403), così un nuovo controller non resta mai aperto per errore.
 */
public enum Modulo {

    DASHBOARD("Dashboard", "/api/dashboard"),
    ARTICOLI("Articoli", "/api/articoli"),
    CLIENTI_FORNITORI("Clienti e fornitori", "/api/soggetti"),
    PROCESSI("Processi", "/api/processi"),
    DISTINTA_BASE("Distinta base e produzione", "/api/distinte-base"),
    MAGAZZINO("Controllo magazzino", "/api/magazzino"),
    VENDITE("Offerte e ordini clienti", "/api/offerte", "/api/ordini-clienti"),
    DDT("Documenti di trasporto (DDT)", "/api/ddt"),
    FATTURAZIONE("Fatturazione elettronica", "/api/fatture"),
    CONTABILITA("Contabilità e prima nota", "/api/contabilita", "/api/prima-nota"),
    AZIENDA("Impostazioni azienda", "/api/azienda"),
    UTENTI("Utenti e registro attività", "/api/utenti", "/api/registro-attivita");

    private final String descrizione;
    private final List<String> percorsi;

    Modulo(String descrizione, String... percorsi) {
        this.descrizione = descrizione;
        this.percorsi = List.of(percorsi);
    }

    public String getDescrizione() {
        return descrizione;
    }

    /** Modulo a cui appartiene un percorso API (senza context path), se esiste. */
    public static Optional<Modulo> daPercorso(String percorso) {
        for (var modulo : values()) {
            for (var prefisso : modulo.percorsi) {
                if (percorso.equals(prefisso) || percorso.startsWith(prefisso + "/")) {
                    return Optional.of(modulo);
                }
            }
        }
        return Optional.empty();
    }
}
