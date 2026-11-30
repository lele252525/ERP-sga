package it.sga.sicurezza;

import java.util.List;
import java.util.Optional;

/**
 * Area funzionale del gestionale, con i percorsi API che le appartengono.
 * <p>
 * Ogni percorso {@code /api/**} soggetto ad azienda deve appartenere a un modulo: un percorso
 * non elencato qui viene rifiutato (403), così un nuovo controller non resta mai aperto per errore.
 * <p>
 * I moduli <b>licenziabili</b> si usano solo se attivi per l'azienda (tabella {@code azienda_modulo},
 * vedi {@link Licenze}); gli altri fanno parte della base e sono sempre disponibili. Un nuovo modulo
 * licenziabile va aggiunto anche al vincolo {@code ck_azienda_modulo} e a {@code inizializza_tenant}.
 */
public enum Modulo {

    DASHBOARD("Dashboard", false, "/api/dashboard"),
    ARTICOLI("Articoli, categorie e unità di misura", false, "/api/articoli", "/api/categorie-articoli",
            "/api/unita-misura"),
    CLIENTI_FORNITORI("Clienti e fornitori", false, "/api/soggetti"),
    PROCESSI("Processi", true, "/api/processi"),
    DISTINTA_BASE("Distinta base", true, "/api/distinte-base"),
    PRODUZIONE("Ordini di produzione", true, "/api/produzione"),
    MAGAZZINO("Controllo magazzino", true, "/api/magazzino"),
    VENDITE("Offerte e ordini clienti", true, "/api/offerte", "/api/ordini-clienti"),
    DDT("Documenti di trasporto (DDT)", true, "/api/ddt"),
    FATTURAZIONE("Fatturazione elettronica", true, "/api/fatture"),
    CONTABILITA("Contabilità e prima nota", true, "/api/contabilita", "/api/prima-nota"),
    AZIENDA("Impostazioni azienda", false, "/api/azienda"),
    UTENTI("Utenti e registro attività", false, "/api/utenti", "/api/registro-attivita");

    private final String descrizione;
    private final boolean licenziabile;
    private final List<String> percorsi;

    Modulo(String descrizione, boolean licenziabile, String... percorsi) {
        this.descrizione = descrizione;
        this.licenziabile = licenziabile;
        this.percorsi = List.of(percorsi);
    }

    public String getDescrizione() {
        return descrizione;
    }

    /** Se vero, il modulo si usa solo con la licenza attiva per l'azienda. */
    public boolean isLicenziabile() {
        return licenziabile;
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
