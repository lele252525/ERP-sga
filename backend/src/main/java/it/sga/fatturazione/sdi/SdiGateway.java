package it.sga.fatturazione.sdi;

/**
 * Canale di trasmissione delle fatture al Sistema di Interscambio (SDI).
 * <p>
 * Implementazioni possibili:
 * <ul>
 *   <li>{@link FileSystemSdiGateway}: salva l'XML su disco (sviluppo/test, o caricamento manuale sul portale AdE);</li>
 *   <li>intermediario accreditato (Aruba, InfoCert, Namirial, ...) tramite le loro API REST;</li>
 *   <li>canale diretto SDICoop / SDIFTP (richiede accreditamento presso l'Agenzia delle Entrate).</li>
 * </ul>
 * Le notifiche di ritorno (RC ricevuta consegna, NS scarto, MC mancata consegna)
 * vanno inoltrate a {@code POST /api/fatture/{id}/esito-sdi}.
 */
public interface SdiGateway {

    EsitoInvio invia(String nomeFile, String xml);

    record EsitoInvio(boolean accettato, String identificativo, String messaggio) {
    }
}
