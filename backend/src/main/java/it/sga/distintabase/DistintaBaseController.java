package it.sga.distintabase;

import it.sga.distintabase.DistintaBaseDto.AnalisiCosti;
import it.sga.distintabase.DistintaBaseDto.AnalisiFabbisogni;
import it.sga.distintabase.DistintaBaseDto.AnalisiTempi;
import it.sga.distintabase.DistintaBaseDto.Dettaglio;
import it.sga.distintabase.DistintaBaseDto.Esplosione;
import it.sga.distintabase.DistintaBaseDto.Impiego;
import it.sga.distintabase.DistintaBaseDto.AnalisiEliminazione;
import it.sga.distintabase.DistintaBaseDto.Configurato;
import it.sga.distintabase.DistintaBaseDto.GruppoDuplicati;
import it.sga.distintabase.DistintaBaseDto.Implosione;
import it.sga.distintabase.DistintaBaseDto.LivelloArticolo;
import it.sga.distintabase.DistintaBaseDto.Opzioni;
import it.sga.distintabase.DistintaBaseDto.PianoFabbisogni;
import it.sga.distintabase.DistintaBaseDto.RichiestaConfigurazione;
import it.sga.distintabase.DistintaBaseDto.RichiestaPiano;
import it.sga.distintabase.DistintaBaseDto.Riepilogo;
import it.sga.distintabase.DistintaBaseDto.Sintesi;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/distinte-base")
public class DistintaBaseController {

    private final DistintaBaseService service;
    private final AnalisiStrutturaService analisi;

    public DistintaBaseController(DistintaBaseService service, AnalisiStrutturaService analisi) {
        this.service = service;
        this.analisi = analisi;
    }

    @GetMapping
    public List<Sintesi> elenco(@RequestParam(required = false) Long categoriaId,
                                @RequestParam(defaultValue = "false") boolean senzaCategoria) {
        return service.elenco(categoriaId, senzaCategoria);
    }

    @GetMapping("/{id}")
    public Dettaglio dettaglio(@PathVariable Long id) {
        return service.dettaglio(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Dettaglio crea(@Valid @RequestBody Dettaglio dto) {
        return service.crea(dto);
    }

    @PutMapping("/{id}")
    public Dettaglio aggiorna(@PathVariable Long id, @Valid @RequestBody Dettaglio dto) {
        return service.aggiorna(id, dto);
    }

    /** Rilascia la bozza (o rimette in uso una versione obsoleta): la versione in uso diventa obsoleta. */
    @PostMapping("/{id}/rilascia")
    public Dettaglio rilascia(@PathVariable Long id) {
        return service.rilascia(id);
    }

    /** Compatibilità: equivale a {@code /rilascia}. */
    @PostMapping("/{id}/attiva")
    public Dettaglio attiva(@PathVariable Long id) {
        return service.rilascia(id);
    }

    /** Nuova versione in bozza, copia di quella indicata. */
    @PostMapping("/{id}/nuova-versione")
    @ResponseStatus(HttpStatus.CREATED)
    public Dettaglio nuovaVersione(@PathVariable Long id) {
        return service.nuovaVersione(id);
    }

    /** Toglie dall'uso la versione rilasciata senza sostituirla. */
    @PostMapping("/{id}/obsoleta")
    public Dettaglio obsoleta(@PathVariable Long id) {
        return service.rendiObsoleta(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(@PathVariable Long id) {
        service.elimina(id);
    }

    /**
     * Esplosione multilivello. {@code vista}: PRODUZIONE (default) o TECNICA; {@code completa=true}
     * mostra tutte le alternative e gli accessori (struttura "con tutte le opzioni").
     */
    @GetMapping("/{id}/esplosione")
    public Esplosione esplosione(@PathVariable Long id, @RequestParam(defaultValue = "1") BigDecimal quantita,
                                 @RequestParam(required = false) VistaDistinta vista,
                                 @RequestParam(defaultValue = "false") boolean completa) {
        return service.esplodi(id, quantita, vista, completa);
    }

    /** Esplosione riepilogativa: ogni codice una volta, livelli, profilo di numerosità, lead time cumulativo. */
    @GetMapping("/{id}/riepilogo")
    public Riepilogo riepilogo(@PathVariable Long id, @RequestParam(defaultValue = "1") BigDecimal quantita,
                               @RequestParam(required = false) VistaDistinta vista) {
        return analisi.riepilogo(id, quantita, vista);
    }

    /** Questionario del configuratore: gruppi di varianti, accessori, parametri e vincoli. */
    @GetMapping("/{id}/opzioni")
    public Opzioni opzioni(@PathVariable Long id) {
        return service.opzioni(id);
    }

    /**
     * Configuratore (calcolo, non salva nulla): {@code scelte} e {@code escluse} sono id di righe
     * separati da virgola, {@code parametri} coppie {@code CODICE:valore} separate da virgola.
     */
    @GetMapping("/{id}/configura")
    public Configurato configura(@PathVariable Long id, @RequestParam(defaultValue = "1") BigDecimal quantita,
                                 @RequestParam(required = false) String scelte,
                                 @RequestParam(required = false) String escluse,
                                 @RequestParam(required = false) String parametri) {
        return service.configura(id, new RichiestaConfigurazione(quantita, VistaDistinta.PRODUZIONE,
                Parametri.id(scelte), Parametri.id(escluse), Parametri.valori(parametri)));
    }

    /** Low-level code di tutti i codici delle distinte in uso. */
    @GetMapping("/livelli")
    public List<LivelloArticolo> livelli() {
        return analisi.livelli();
    }

    /** Implosione multilivello: quanto del componente c'è in ogni semilavorato e prodotto. */
    @GetMapping("/implosione/{articoloId}")
    public Implosione implosione(@PathVariable Long articoloId) {
        return analisi.implosione(articoloId);
    }

    /** Prima di eliminare un codice: dove è usato e componenti usati solo da lui. */
    @GetMapping("/eliminazione/{articoloId}")
    public AnalisiEliminazione eliminazione(@PathVariable Long articoloId) {
        return analisi.eliminazione(articoloId);
    }

    /** Distinte in uso uguali tra loro (standardizzazione). */
    @GetMapping("/duplicati")
    public List<GruppoDuplicati> duplicati() {
        return analisi.duplicati();
    }

    /**
     * Piano dei fabbisogni di più prodotti (calcolo, non salva nulla): {@code righe} coppie
     * {@code articoloId:quantità} separate da virgola. {@code netto=false} dà i fabbisogni lordi.
     */
    @GetMapping("/piano-fabbisogni")
    public PianoFabbisogni piano(@RequestParam String righe,
                                 @RequestParam(required = false) Long depositoId,
                                 @RequestParam(required = false) Boolean netto,
                                 @RequestParam(required = false) Boolean impegni,
                                 @RequestParam(required = false) Boolean scorta) {
        return analisi.piano(new RichiestaPiano(Parametri.voci(righe), depositoId, netto, impegni, scorta));
    }

    /** Tab "Costi": materiali + lavorazioni. Senza quantità si usa il lotto standard della distinta. */
    @GetMapping("/{id}/costi")
    public AnalisiCosti costi(@PathVariable Long id, @RequestParam(required = false) BigDecimal quantita) {
        return service.costi(id, quantita);
    }

    /** Tab "Tempi": contenuto di lavoro in minuti. Senza quantità si usa il lotto standard della distinta. */
    @GetMapping("/{id}/tempi")
    public AnalisiTempi tempi(@PathVariable Long id, @RequestParam(required = false) BigDecimal quantita) {
        return service.tempi(id, quantita);
    }

    @GetMapping("/{id}/fabbisogni")
    public AnalisiFabbisogni fabbisogni(@PathVariable Long id,
                                        @RequestParam(defaultValue = "1") BigDecimal quantita,
                                        @RequestParam(required = false) Long depositoId) {
        return service.fabbisogni(id, quantita, depositoId);
    }

    @GetMapping("/dove-usato/{articoloId}")
    public List<Impiego> doveUsato(@PathVariable Long articoloId) {
        return service.doveUsato(articoloId);
    }
}
