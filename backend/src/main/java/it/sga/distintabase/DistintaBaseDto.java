package it.sga.distintabase;

import it.sga.anagrafiche.TipoArticolo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** DTO del modulo distinta base. */
public final class DistintaBaseDto {

    private DistintaBaseDto() {
    }

    public record Sintesi(Long id, Long articoloId, String articoloCodice, String articoloDescrizione,
                          TipoArticolo articoloTipo, int versione, String descrizione, boolean attiva,
                          long numeroComponenti, long numeroFasi, StatoDistinta stato,
                          /** Distinta di un codice fittizio (famiglia, prodotto medio, modulo). */
                          boolean pianificazione,
                          /** Ha varianti, accessori facoltativi o parametri. */
                          boolean configurabile,
                          /** Categoria dell'articolo della distinta (null = senza categoria). */
                          Long categoriaId,
                          /** Percorso della categoria, es. "Prodotti finiti › Tavoli". */
                          String categoria,
                          Long macroCategoriaId) {
    }

    public record Riga(
            Long id,
            @NotNull Long componenteId,
            String componenteCodice,
            String componenteDescrizione,
            TipoArticolo componenteTipo,
            /** Unità della quantità (in scrittura: vuota = unità base del componente). */
            @Size(max = 10) String unitaMisura,
            Integer posizione,
            @NotNull @Positive BigDecimal quantita,
            @DecimalMin("0") @DecimalMax("99.99") BigDecimal scartoPercentuale,
            @Size(max = 500) String note,
            BigDecimal costoUnitario,
            Boolean haDistinta,
            /** Unità base del componente per 1 unità della riga (sola lettura). */
            BigDecimal fattoreConversione,
            /** Quantità nell'unità base del componente, senza scarto (sola lettura). */
            BigDecimal quantitaBase,
            /** Unità base del componente (sola lettura). */
            String unitaBase,
            /** Distinta combinata: TUTTE (default), TECNICA o PRODUZIONE. */
            VistaDistinta vista,
            /** Gruppo di alternative (es. COLORE): si sceglie una sola riga del gruppo. */
            @Size(max = 50) String variante,
            /** Accessorio facoltativo: si accetta o si rifiuta. */
            Boolean opzionale,
            /** Scelta proposta di default (alternativa del gruppo o accessorio incluso). */
            Boolean predefinita,
            /** Codice del parametro che moltiplica la quantità. */
            @Size(max = 20) String parametro,
            /** Il componente è un fantasma: non va a magazzino, si preleva ciò che contiene (sola lettura). */
            Boolean fantasma,
            /** Categoria del componente (sola lettura). */
            Long componenteCategoriaId,
            /** Percorso della categoria del componente (sola lettura). */
            String componenteCategoria) {
    }

    /** Fase del ciclo di lavorazione. Tempi in minuti: attrezzaggio per lotto, ciclo per pezzo. */
    public record Fase(
            Long id,
            Integer posizione,
            @NotNull Long processoId,
            String processoCodice,
            String processoDescrizione,
            String reparto,
            Boolean esterno,
            @Size(max = 500) String descrizione,
            @DecimalMin("0") @Digits(integer = 8, fraction = 2) BigDecimal tempoAttrezzaggio,
            @DecimalMin("0") @Digits(integer = 8, fraction = 4) BigDecimal tempoCiclo,
            @Size(max = 500) String note,
            /** Materiali accessori: attrezzature, utensili, maschere. */
            @Size(max = 500) String attrezzature) {
    }

    /** Parametro numerico del configuratore (es. lunghezza), con intervallo ammesso e valore proposto. */
    public record Parametro(
            Long id,
            @NotBlank @Size(max = 20) @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]*$", message = "solo lettere, cifre e _") String codice,
            @Size(max = 200) String descrizione,
            @Size(max = 10) String unitaMisura,
            BigDecimal minimo,
            BigDecimal massimo,
            BigDecimal predefinito) {
    }

    /** Vincolo tra due componenti condizionati: ESCLUDE (non insieme) o RICHIEDE (il primo porta il secondo). */
    public record Vincolo(
            Long id,
            @NotNull TipoVincolo tipo,
            @NotNull Long seComponenteId,
            String seCodice,
            @NotNull Long alloraComponenteId,
            String alloraCodice,
            @Size(max = 500) String note) {
    }

    /**
     * Dettaglio della distinta.
     * <p>
     * In scrittura {@code fasi = null} lascia invariato il ciclo di lavorazione
     * (compatibilità con i client che non lo gestiscono); {@code fasi = []} lo svuota.
     * I costi (sola lettura) sono per 1 unità, calcolati sul lotto standard.
     */
    public record Dettaglio(
            Long id,
            @NotNull Long articoloId,
            String articoloCodice,
            String articoloDescrizione,
            Integer versione,
            @Size(max = 500) String descrizione,
            Boolean attiva,
            String note,
            @Positive @Digits(integer = 11, fraction = 4) BigDecimal lottoStandard,
            @NotEmpty List<@Valid Riga> righe,
            List<@Valid Fase> fasi,
            BigDecimal costoMateriali,
            BigDecimal costoLavorazioni,
            BigDecimal costoStandard,
            BigDecimal tempoPerPezzo,
            /** Sola lettura: si cambia con rilascio e nuova versione. */
            StatoDistinta stato,
            Instant rilasciataIl,
            String rilasciataDa,
            /** In scrittura {@code null} lascia invariati i parametri. */
            List<@Valid Parametro> parametri,
            /** In scrittura {@code null} lascia invariati i vincoli. */
            List<@Valid Vincolo> vincoli,
            /** Sola lettura. */
            Boolean pianificazione,
            Boolean configurabile) {
    }

    /**
     * Nodo dell'albero di esplosione multilivello. {@code costoUnitario} comprende materiali
     * e lavorazioni dei livelli sottostanti; {@code costoLavorazioni} e {@code tempoLavorazioni}
     * (minuti) si riferiscono alle sole fasi di questo nodo, per la sua quantità totale.
     */
    public record Nodo(Long articoloId, String codice, String descrizione, TipoArticolo tipo, String unitaMisura,
                       int livello, BigDecimal quantitaPerPadre, BigDecimal quantitaTotale,
                       BigDecimal costoUnitario, BigDecimal costoTotale,
                       BigDecimal costoLavorazioni, BigDecimal tempoLavorazioni, List<Nodo> componenti,
                       /** Riga di distinta da cui deriva il nodo (null per la radice). */
                       Long rigaId,
                       /** Non va a magazzino: in produzione si prelevano i suoi componenti. */
                       boolean fantasma,
                       /** Dipende da una scelta di configurazione. */
                       boolean condizionata,
                       String variante,
                       VistaDistinta vista,
                       /** Giorni di approvvigionamento o produzione del codice. */
                       int leadTimeGiorni,
                       /** Giorni prima della consegna del prodotto in cui il codice va avviato o ordinato. */
                       int inizioGiorni,
                       Long categoriaId,
                       /** Percorso della categoria del codice. */
                       String categoria) {
    }

    /**
     * Fase calcolata per una quantità: una riga delle tab Costi e Tempi.
     * {@code livello} 0 = articolo della distinta, 1+ = semilavorati dei livelli inferiori.
     * Tempi in minuti, costi in euro.
     */
    public record Lavorazione(int livello, Long articoloId, String articoloCodice, String articoloDescrizione,
                              Long faseId, int posizione, Long processoId, String processoCodice,
                              String processoDescrizione, String reparto, boolean esterno, String descrizione,
                              BigDecimal quantita, BigDecimal tempoAttrezzaggio, BigDecimal tempoCiclo,
                              BigDecimal tempoTotale, BigDecimal costoOrario, BigDecimal costoPezzo,
                              BigDecimal costo) {
    }

    /** Materiale d'acquisto (foglia dell'esplosione), aggregato su tutti i livelli. */
    public record VoceMateriale(Long articoloId, String codice, String descrizione, String unitaMisura,
                                BigDecimal quantita, BigDecimal costoUnitario, BigDecimal costoTotale,
                                Long categoriaId,
                                /** Percorso della categoria del materiale. */
                                String categoria,
                                Long macroCategoriaId,
                                String macroCategoria) {
    }

    /**
     * Costo dei materiali per categoria (tab "Costi"): una voce per macro categoria, con il dettaglio
     * per la categoria assegnata ai materiali. {@code categoriaId} null = materiali senza categoria.
     * Percentuale sul costo totale dei materiali.
     */
    public record CostoCategoria(Long categoriaId, String codice, String descrizione, int numeroMateriali,
                                 BigDecimal costo, BigDecimal percentuale, List<CostoCategoria> dettaglio) {
    }

    /** Tab "Costi": per la quantità indicata (default: lotto standard). */
    public record AnalisiCosti(Long distintaId, BigDecimal quantita, BigDecimal lottoStandard,
                               BigDecimal costoMateriali, BigDecimal costoLavorazioniInterne,
                               BigDecimal costoLavorazioniEsterne, BigDecimal costoLavorazioni,
                               BigDecimal costoTotale, BigDecimal costoUnitario,
                               List<VoceMateriale> materiali, List<Lavorazione> lavorazioni,
                               /** Costo dei materiali raggruppato per macro categoria e categoria. */
                               List<CostoCategoria> categorie) {
    }

    /** Tempi raggruppati per reparto (reparto null = processi senza reparto). */
    public record TempoReparto(String reparto, BigDecimal tempoAttrezzaggio, BigDecimal tempoCiclo,
                               BigDecimal tempoTotale) {
    }

    /**
     * Tab "Tempi": contenuto di lavoro (minuti) per la quantità indicata, somma di tutte
     * le fasi di tutti i livelli. Non è il tempo di attraversamento (le fasi non sono in parallelo).
     */
    public record AnalisiTempi(Long distintaId, BigDecimal quantita, BigDecimal lottoStandard,
                               BigDecimal tempoAttrezzaggio, BigDecimal tempoCiclo, BigDecimal tempoTotale,
                               BigDecimal tempoPerPezzo, List<TempoReparto> reparti,
                               List<Lavorazione> lavorazioni) {
    }

    public record Esplosione(Long distintaId, BigDecimal quantita, Nodo radice,
                             VistaDistinta vista,
                             /** Scelte applicate (vuota se la distinta non è configurabile). */
                             String configurazione,
                             /** Lead time cumulativo: giorni dal primo ordine alla consegna. */
                             int leadTimeCumulativo,
                             /** Struttura con tutte le alternative (solo consultazione). */
                             boolean completa) {
    }

    /** Richiesta di configurazione: righe scelte ed escluse, valori dei parametri. */
    public record RichiestaConfigurazione(
            @Positive BigDecimal quantita,
            VistaDistinta vista,
            List<Long> scelte,
            List<Long> escluse,
            Map<String, BigDecimal> parametri) {

        public Configurazione configurazione() {
            return new Configurazione(vista, scelte == null ? null : new java.util.HashSet<>(scelte),
                    escluse == null ? null : new java.util.HashSet<>(escluse), parametri, false);
        }
    }

    /** Esito del configuratore: descrizione, struttura e costo del prodotto configurato. */
    public record Configurato(Long distintaId, BigDecimal quantita, String descrizione, Nodo radice,
                              BigDecimal costoMateriali, BigDecimal costoLavorazioni, BigDecimal costoUnitario,
                              BigDecimal costoTotale, int leadTimeCumulativo) {
    }

    /** Alternativa o accessorio proposto dal configuratore. */
    public record Opzione(Long rigaId, Long componenteId, String codice, String descrizione, BigDecimal quantita,
                          String unitaMisura, boolean predefinita) {
    }

    /** Domanda a scelta singola: un gruppo di varianti di una distinta. */
    public record GruppoOpzioni(Long distintaId, String articoloCodice, String nome, List<Opzione> alternative) {
    }

    /** Domanda sì/no: accessorio facoltativo di una distinta. */
    public record Facoltativa(Long distintaId, String articoloCodice, Opzione opzione) {
    }

    /** Parametro numerico chiesto dal configuratore (con l'articolo che lo definisce). */
    public record DomandaParametro(Long distintaId, String articoloCodice, Parametro parametro) {
    }

    /** Questionario del configuratore su tutti i livelli della distinta (versioni rilasciate dei semilavorati). */
    public record Opzioni(Long distintaId, List<GruppoOpzioni> gruppi, List<Facoltativa> facoltative,
                          List<DomandaParametro> parametri, List<Vincolo> vincoli) {
    }

    /** Cosa fare di un codice nella pianificazione dei fabbisogni. */
    public enum Azione {
        /** Ha una distinta: si produce. */
        PRODURRE,
        /** Senza distinta: si acquista. */
        ACQUISTARE,
        /** Non va a magazzino: si esplode nei componenti. */
        FANTASMA,
        /** Codice fittizio di pianificazione: si esplode con i coefficienti d'uso. */
        PIANIFICAZIONE
    }

    /** Codice dell'esplosione riepilogativa: quantità totale su tutti i livelli. */
    public record VoceRiepilogo(Long articoloId, String codice, String descrizione, TipoArticolo tipo,
                                String unitaMisura, int livello, BigDecimal quantita, Azione azione,
                                int leadTimeGiorni, int inizioGiorni, Long categoriaId, String categoria) {
    }

    /** Profilo di numerosità: quanti codici diversi a ogni livello. */
    public record ProfiloLivello(int livello, int numeroCodici) {
    }

    /**
     * Esplosione riepilogativa: ogni codice una volta, con la quantità totale e il livello più basso
     * (low-level code nella struttura); profondità, tipo di struttura (a pettine se un solo livello),
     * profilo di numerosità e lead time cumulativo.
     */
    public record Riepilogo(Long distintaId, Long articoloId, String articoloCodice, BigDecimal quantita,
                            VistaDistinta vista, int profondita, String struttura, int leadTimeCumulativo,
                            List<VoceRiepilogo> codici, List<ProfiloLivello> profilo) {
    }

    /** Implosione: quantità del componente contenuta in 1 unità di ogni padre, a tutti i livelli. */
    public record VoceImplosione(Long articoloId, String codice, String descrizione, TipoArticolo tipo, int livello,
                                 BigDecimal quantita, boolean diretto, boolean condizionata, Long distintaId,
                                 int versione) {
    }

    public record Implosione(Long articoloId, String codice, String descrizione, int livello,
                             List<VoceImplosione> impieghi) {
    }

    /** Livello di un codice (low-level coding): 0 = radice, il più basso tra tutti i suoi impieghi. */
    public record LivelloArticolo(Long articoloId, String codice, String descrizione, TipoArticolo tipo,
                                  int livello, boolean haDistinta, boolean fantasma, int numeroPadri) {
    }

    /** Componente usato solo nella struttura dell'articolo da eliminare (con la sua giacenza). */
    public record Esclusivo(Long articoloId, String codice, String descrizione, TipoArticolo tipo, String unitaMisura,
                            int livello, BigDecimal quantita, BigDecimal giacenza, boolean haDistinta) {
    }

    public record AnalisiEliminazione(Long articoloId, String codice, String descrizione, List<Impiego> impieghi,
                                      List<Esclusivo> esclusivi) {
    }

    /** Versione rilasciata coinvolta in un gruppo di distinte uguali. */
    public record DistintaDuplicata(Long distintaId, Long articoloId, String codice, String descrizione, int versione) {
    }

    /** Distinte con gli stessi componenti e le stesse quantità (candidati alla standardizzazione). */
    public record GruppoDuplicati(int numeroComponenti, List<DistintaDuplicata> distinte) {
    }

    /** Domanda indipendente del piano dei fabbisogni. */
    public record VocePiano(@NotNull Long articoloId, @NotNull @Positive BigDecimal quantita) {
    }

    /**
     * Piano dei fabbisogni per più prodotti: {@code netto} sottrae la disponibilità a ogni livello
     * (giacenza meno impegnato e scorta di sicurezza, se richiesti) prima di esplodere.
     */
    public record RichiestaPiano(@NotEmpty List<@Valid VocePiano> righe, Long depositoId, Boolean netto,
                                 Boolean considerareImpegni, Boolean considerareScorta) {
    }

    public record FabbisognoPiano(Long articoloId, String codice, String descrizione, TipoArticolo tipo,
                                  String unitaMisura, String famiglia, int livello, BigDecimal lordo,
                                  BigDecimal giacenza, BigDecimal impegnato, BigDecimal scorta,
                                  BigDecimal disponibile, BigDecimal netto, BigDecimal lotto,
                                  BigDecimal ordineSuggerito, Azione azione, int leadTimeGiorni,
                                  Long fornitoreId, String fornitoreNome, Long categoriaId, String categoria) {
    }

    public record PianoFabbisogni(Long depositoId, boolean netto, List<FabbisognoPiano> righe) {
    }

    public record Fabbisogno(Long articoloId, String codice, String descrizione, String unitaMisura,
                             BigDecimal fabbisogno, BigDecimal giacenza, BigDecimal mancante,
                             /** Già impegnato da ordini clienti e di produzione nello stesso ambito. */
                             BigDecimal impegnato) {
    }

    public record AnalisiFabbisogni(BigDecimal quantita, Long depositoId, boolean producibile,
                                    List<Fabbisogno> componentiDiretti, List<Fabbisogno> materiePrime) {
    }

    public record Produzione(@NotNull @Positive BigDecimal quantita, Long depositoId, LocalDate data,
                             @Size(max = 500) String note,
                             /** Scelte per una distinta configurabile (null = predefinite). */
                             @Valid RichiestaConfigurazione configurazione) {
    }

    public record EsitoProduzione(Long articoloId, String articoloCodice, BigDecimal quantitaProdotta,
                                  BigDecimal costoUnitario, int movimentiGenerati, Long ordineProduzioneId,
                                  String numeroOrdine) {
    }

    public record Impiego(Long distintaId, Long articoloId, String articoloCodice, String articoloDescrizione,
                          int versione, boolean attiva, BigDecimal quantita, StatoDistinta stato) {
    }
}
