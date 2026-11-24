package it.sga.stampe;

import it.sga.anagrafiche.Soggetto;
import it.sga.anagrafiche.SoggettoService;
import it.sga.fatturazione.FatturaDto;
import it.sga.fatturazione.FatturaService;
import it.sga.fatturazione.NaturaIva;
import it.sga.fatturazione.StatoFattura;
import it.sga.stampe.Stampa.Campo;
import it.sga.stampe.Stampa.Indirizzo;
import it.sga.stampe.Stampa.Intestazione;
import it.sga.stampe.Stampa.RigaIva;
import it.sga.stampe.Stampa.Sezione;
import it.sga.stampe.Stampa.Totali;
import it.sga.tenant.LogoAzienda;
import it.sga.tenant.Tenant;
import it.sga.tenant.TenantService;
import it.sga.vendite.DdtService;
import it.sga.vendite.OffertaService;
import it.sga.vendite.OrdineClienteService;
import it.sga.vendite.Porto;
import it.sga.vendite.StatoDdt;
import it.sga.vendite.StatoOrdine;
import it.sga.vendite.TrasportoACura;
import it.sga.vendite.VenditeDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Stampe PDF dei documenti di vendita: offerta, conferma d'ordine, DDT e copia di cortesia della fattura.
 * Il contenuto si prende dagli stessi dati restituiti dalle API di dettaglio, così la stampa
 * coincide con quello che l'utente vede a schermo.
 */
@Service
@Transactional(readOnly = true)
public class StampeService {

    public record FilePdf(String nome, byte[] contenuto) {
    }

    private static final ZoneId FUSO = ZoneId.of("Europe/Rome");
    private static final DateTimeFormatter DATA_ORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final BigDecimal SOGLIA_BOLLO = new BigDecimal("77.47");

    private final OffertaService offertaService;
    private final OrdineClienteService ordineService;
    private final DdtService ddtService;
    private final FatturaService fatturaService;
    private final SoggettoService soggettoService;
    private final TenantService tenantService;
    private final LogoAzienda logoAzienda;

    public StampeService(OffertaService offertaService, OrdineClienteService ordineService, DdtService ddtService,
                         FatturaService fatturaService, SoggettoService soggettoService,
                         TenantService tenantService, LogoAzienda logoAzienda) {
        this.offertaService = offertaService;
        this.ordineService = ordineService;
        this.ddtService = ddtService;
        this.fatturaService = fatturaService;
        this.soggettoService = soggettoService;
        this.tenantService = tenantService;
        this.logoAzienda = logoAzienda;
    }

    // ------------------------------------------------------------------ offerta

    public FilePdf offerta(Long id) {
        var o = offertaService.dettaglio(id);
        var cliente = soggettoService.trova(o.clienteId());
        var avvertenze = new ArrayList<String>();
        if (o.validaFino() != null) {
            avvertenze.add("Offerta valida fino al " + PdfDocumento.data(o.validaFino()) + ". Prezzi unitari in euro, IVA esclusa.");
        }
        var stampa = new Stampa("Offerta", null, o.numeroCompleto(), o.data(), null,
                intestatario("Spett.le", cliente, false), null,
                List.of(new Campo("Vostro riferimento", o.riferimentoCliente()),
                        new Campo("Valida fino al", PdfDocumento.data(o.validaFino())),
                        new Campo("Pagamento", Pagamenti.descrizione(o.modalitaPagamento(), o.condizioniPagamento())),
                        new Campo("Termini di consegna", o.terminiConsegna())),
                true, righe(o.righe(), r -> null), riepilogo(o.riepilogoIva()),
                new Totali(o.imponibileTotale(), o.ivaTotale(), o.totale(), "Totale offerta"),
                List.of(), o.note(), List.of("Per accettazione (timbro e firma del cliente)"), avvertenze);
        return pdf("Offerta", o.numeroCompleto(), id, stampa);
    }

    // ------------------------------------------------------------------ ordine

    public FilePdf ordine(Long id) {
        var o = ordineService.dettaglio(id);
        var cliente = soggettoService.trova(o.clienteId());
        String vostroOrdine = o.riferimentoCliente() == null ? null
                : o.riferimentoCliente() + (o.dataRiferimentoCliente() == null ? "" : " del " + PdfDocumento.data(o.dataRiferimentoCliente()));
        var stampa = new Stampa("Conferma d'ordine", null, o.numeroCompleto(), o.data(),
                o.stato() == StatoOrdine.ANNULLATO ? "ANNULLATO" : null,
                intestatario("Spett.le", cliente, false), null,
                List.of(new Campo("Vostro ordine", vostroOrdine),
                        new Campo("Nostra offerta", o.offertaNumero()),
                        new Campo("Consegna richiesta", PdfDocumento.data(o.dataConsegna())),
                        new Campo("Pagamento", Pagamenti.descrizione(o.modalitaPagamento(), o.condizioniPagamento()))),
                true,
                righe(o.righe(), r -> r.dataConsegna() != null && !r.dataConsegna().equals(o.dataConsegna())
                        ? "Consegna: " + PdfDocumento.data(r.dataConsegna()) : null),
                riepilogo(o.riepilogoIva()),
                new Totali(o.imponibileTotale(), o.ivaTotale(), o.totale(), "Totale ordine"),
                List.of(), o.note(), List.of(),
                List.of("Vi preghiamo di verificare i dati di questa conferma e di segnalarci subito eventuali differenze."));
        return pdf("Ordine", o.numeroCompleto(), id, stampa);
    }

    // ------------------------------------------------------------------ DDT

    public FilePdf ddt(Long id) {
        var d = ddtService.dettaglio(id);
        var destinatario = soggettoService.trova(d.destinatarioId());
        Indirizzo destinazione = null;
        if (pieno(d.destinazioneDenominazione()) || pieno(d.destinazioneIndirizzo())) {
            destinazione = new Indirizzo("Luogo di destinazione",
                    pieno(d.destinazioneDenominazione()) ? d.destinazioneDenominazione() : destinatario.getNomeVisualizzato(),
                    righeIndirizzo(d.destinazioneIndirizzo(), null, d.destinazioneCap(), d.destinazioneComune(),
                            d.destinazioneProvincia(), d.destinazioneNazione()));
        }
        var righe = d.righe().stream()
                .map(r -> new Stampa.Riga(r.codiceArticolo(), r.descrizione(), r.riferimentoOrdine(), r.unitaMisura(),
                        r.quantita(), null, null, null, null))
                .toList();
        var firme = new ArrayList<String>();
        firme.add("Firma del mittente");
        if (d.trasportoACura() == TrasportoACura.VETTORE) {
            firme.add("Firma del vettore");
        }
        firme.add("Firma del destinatario");
        boolean bozza = d.stato() == StatoDdt.BOZZA;
        var avvertenze = new ArrayList<String>();
        if (bozza) {
            avvertenze.add("DDT non ancora emesso: non può accompagnare la merce.");
        }
        var stampa = new Stampa("Documento di trasporto", "D.P.R. 472/1996", d.numeroCompleto(), d.data(),
                bozza ? "BOZZA" : null,
                intestatario("Destinatario", destinatario, false), destinazione,
                List.of(new Campo("Causale del trasporto", d.causaleTrasporto() == null ? null : d.causaleTrasporto().getDescrizione()),
                        new Campo("Trasporto a cura del", trasportoACura(d.trasportoACura())),
                        new Campo("Porto", d.porto() == null ? null : d.porto() == Porto.FRANCO ? "Franco" : "Assegnato"),
                        new Campo("Inizio trasporto", dataOra(d.dataOraTrasporto()))),
                false, righe, List.of(), null,
                List.of(new Sezione("Trasporto", List.of(
                        new Campo("Vettore", d.vettore()),
                        new Campo("Aspetto esteriore dei beni", d.aspettoBeni()),
                        new Campo("Numero colli", d.numeroColli() == null ? null : String.valueOf(d.numeroColli())),
                        new Campo("Peso lordo (kg)", d.pesoLordo() == null ? null : PdfDocumento.quantita(d.pesoLordo())),
                        new Campo("Peso netto (kg)", d.pesoNetto() == null ? null : PdfDocumento.quantita(d.pesoNetto()))))),
                d.note(), firme, avvertenze);
        return pdf("DDT", d.numeroCompleto(), id, stampa);
    }

    // ------------------------------------------------------------------ fattura

    public FilePdf fattura(Long id) {
        var f = fatturaService.dettaglio(id);
        var cliente = soggettoService.trova(f.clienteId());
        var azienda = tenantService.corrente();
        String titolo = switch (f.tipoDocumento()) {
            case TD04 -> "Nota di credito";
            case TD05 -> "Nota di debito";
            case TD24, TD25 -> "Fattura differita";
            default -> "Fattura";
        };
        boolean bozza = f.stato() == StatoFattura.BOZZA;
        String filigrana = bozza ? "BOZZA" : f.stato() == StatoFattura.SCARTATA ? "SCARTATA" : null;

        var estremi = new ArrayList<Campo>();
        if (f.tipoDocumento().isRettifica()) {
            estremi.add(new Campo("Rettifica la fattura", f.fatturaCollegataNumero() == null ? null
                    : "n. " + f.fatturaCollegataNumero() + " del " + PdfDocumento.data(f.fatturaCollegataData())));
        }
        estremi.add(new Campo("Codice destinatario", "0000000".equals(cliente.getCodiceDestinatario())
                ? (pieno(cliente.getPec()) ? "PEC " + cliente.getPec() : null) : cliente.getCodiceDestinatario()));

        var righe = f.righe().stream()
                .map(r -> new Stampa.Riga(r.codiceArticolo(), r.descrizione(),
                        r.riferimentoDdt() == null ? null
                                : "DDT " + r.riferimentoDdt() + (r.dataDdt() == null ? "" : " del " + PdfDocumento.data(r.dataDdt())),
                        r.unitaMisura(), r.quantita(), r.prezzoUnitario(), r.scontoPercentuale(), r.prezzoTotale(),
                        iva(r.aliquotaIva(), r.natura())))
                .toList();

        var pagamento = new ArrayList<Campo>();
        pagamento.add(new Campo("Modalità", Pagamenti.modalita(f.modalitaPagamento())));
        pagamento.add(new Campo("Condizioni", Pagamenti.condizioni(f.condizioniPagamento())));
        pagamento.add(new Campo("Scadenza", PdfDocumento.data(f.dataScadenza())));
        if ("MP05".equals(f.modalitaPagamento()) && pieno(azienda.getIban())) {
            pagamento.add(new Campo("IBAN per il bonifico", azienda.getIban()));
        }
        var sezioni = new ArrayList<Sezione>();
        if (!f.tipoDocumento().isNotaCredito()) {
            sezioni.add(new Sezione("Pagamento", pagamento));
        }
        if (pieno(f.causale())) {
            sezioni.add(new Sezione("Causale", List.of(new Campo("Causale del documento", f.causale()))));
        }

        var avvertenze = new ArrayList<String>();
        var bollo = f.riepilogoIva().stream()
                .filter(r -> NaturaIva.soggettaBollo(r.natura()))
                .map(FatturaDto.Riepilogo::imponibile)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (bollo.compareTo(SOGLIA_BOLLO) > 0) {
            avvertenze.add("Imposta di bollo di € 2,00 assolta in modo virtuale.");
        }
        if (bozza) {
            avvertenze.add("Documento non ancora emesso: non ha valore fiscale e il numero sarà assegnato all'emissione.");
        } else {
            avvertenze.add("Copia di cortesia priva di valore fiscale ai sensi dell'art. 21 del D.P.R. 633/1972. "
                    + "L'originale è la fattura elettronica trasmessa tramite il Sistema di Interscambio, disponibile "
                    + "nell'area riservata del sito dell'Agenzia delle Entrate.");
        }

        var stampa = new Stampa(titolo, "Copia di cortesia", f.numeroCompleto(), f.data(), filigrana,
                intestatario("Spett.le", cliente, true), null, estremi, true, righe,
                f.riepilogoIva().stream()
                        .map(r -> new RigaIva(descrizioneIva(r.aliquota(), r.natura()), r.imponibile(), r.imposta()))
                        .toList(),
                new Totali(f.imponibileTotale(), f.ivaTotale(), f.totale(), "Totale documento"),
                sezioni, f.note(), List.of(), avvertenze);
        return pdf(titolo.replace(" ", "-"), f.numeroCompleto(), id, stampa);
    }

    // ------------------------------------------------------------------ comuni

    private FilePdf pdf(String tipo, String numero, Long id, Stampa stampa) {
        String nome = tipo + "_" + (numero == null ? "bozza-" + id : numero.replace('/', '-')) + ".pdf";
        return new FilePdf(nome, PdfDocumento.genera(stampa, intestazione()));
    }

    private Intestazione intestazione() {
        Tenant t = tenantService.corrente();
        var righe = new ArrayList<String>(righeIndirizzo(t.getIndirizzo(), t.getNumeroCivico(), t.getCap(),
                t.getComune(), t.getProvincia(), t.getNazione()));
        righe.add(unisci(" · ", t.getPartitaIva() == null ? null : "P.IVA " + t.getPartitaIva(),
                t.getCodiceFiscale() == null || t.getCodiceFiscale().equals(t.getPartitaIva()) ? null : "C.F. " + t.getCodiceFiscale()));
        righe.add(unisci(" · ", t.getTelefono() == null ? null : "Tel. " + t.getTelefono(), t.getEmail()));
        righe.add(t.getPec() == null ? null : "PEC " + t.getPec());
        righe.removeIf(r -> !pieno(r));
        String piede = unisci(" · ", t.getRagioneSociale(),
                unisci(" ", t.getIndirizzo(), t.getNumeroCivico()), unisci(" ", t.getCap(), t.getComune()),
                t.getPartitaIva() == null ? null : "P.IVA " + t.getPartitaIva());
        byte[] logo = logoAzienda.leggi().map(LogoAzienda.Logo::contenuto).orElse(null);
        return new Intestazione(t.getRagioneSociale(), righe, piede, logo);
    }

    private static Indirizzo intestatario(String etichetta, Soggetto s, boolean datiFattura) {
        var righe = new ArrayList<String>(righeIndirizzo(s.getIndirizzo(), s.getNumeroCivico(), s.getCap(),
                s.getComune(), s.getProvincia(), s.getNazione()));
        if (pieno(s.getPartitaIva())) {
            righe.add("P.IVA " + s.getPartitaIva());
        }
        if (pieno(s.getCodiceFiscale()) && !s.getCodiceFiscale().equals(s.getPartitaIva())) {
            righe.add("C.F. " + s.getCodiceFiscale());
        }
        return new Indirizzo(etichetta, s.getNomeVisualizzato(), righe);
    }

    private static List<String> righeIndirizzo(String indirizzo, String civico, String cap, String comune,
                                               String provincia, String nazione) {
        var righe = new ArrayList<String>();
        righe.add(unisci(", ", indirizzo, civico));
        righe.add(unisci(" ", cap, comune, pieno(provincia) ? "(" + provincia + ")" : null,
                pieno(nazione) && !"IT".equals(nazione) ? "- " + nazione : null));
        righe.removeIf(r -> !pieno(r));
        return righe;
    }

    private static List<Stampa.Riga> righe(List<VenditeDto.Riga> righe,
                                          Function<VenditeDto.Riga, String> riferimento) {
        return righe.stream()
                .map(r -> new Stampa.Riga(r.codiceArticolo(), r.descrizione(), riferimento.apply(r), r.unitaMisura(),
                        r.quantita(), r.prezzoUnitario(), r.scontoPercentuale(), r.prezzoTotale(),
                        iva(r.aliquotaIva(), r.natura())))
                .toList();
    }

    private static List<RigaIva> riepilogo(List<FatturaDto.Riepilogo> riepilogo) {
        return riepilogo == null ? List.of() : riepilogo.stream()
                .map(r -> new RigaIva(descrizioneIva(r.aliquota(), r.natura()), r.imponibile(), r.imposta()))
                .toList();
    }

    private static String iva(BigDecimal aliquota, String natura) {
        return pieno(natura) ? natura : aliquota == null ? "" : PdfDocumento.percentuale(aliquota);
    }

    private static String descrizioneIva(BigDecimal aliquota, String natura) {
        return pieno(natura) ? natura + " - " + NaturaIva.riferimentoNormativo(natura)
                : "IVA " + PdfDocumento.percentuale(aliquota) + "%";
    }

    private static String trasportoACura(TrasportoACura t) {
        return t == null ? null : switch (t) {
            case MITTENTE -> "Mittente";
            case DESTINATARIO -> "Destinatario";
            case VETTORE -> "Vettore";
        };
    }

    private static String dataOra(Instant istante) {
        return istante == null ? null : DATA_ORA.format(istante.atZone(FUSO));
    }

    private static String unisci(String separatore, String... parti) {
        return Stream.of(parti).filter(StampeService::pieno).map(String::trim).collect(Collectors.joining(separatore));
    }

    private static boolean pieno(String s) {
        return s != null && !s.isBlank();
    }

}
