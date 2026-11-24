package it.sga.fatturazione.xml;

import it.sga.anagrafiche.Soggetto;
import it.sga.fatturazione.CalcoloFattura;
import it.sga.fatturazione.Fattura;
import it.sga.fatturazione.FatturaRiga;
import it.sga.fatturazione.NaturaIva;
import it.sga.tenant.Tenant;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Genera l'XML della fattura elettronica nel formato FatturaPA versione FPR12
 * (fatture tra privati: B2B e B2C), secondo le specifiche tecniche 1.2.x
 * dell'Agenzia delle Entrate.
 * <p>
 * Limiti attuali (estendibili): una sola sede, un solo dettaglio pagamento,
 * nessuna ritenuta/cassa previdenziale. Dei documenti collegati sono gestiti la fattura rettificata (DatiFattureCollegate) e i DDT (DatiDDT).
 */
public class FatturaPaXmlBuilder {

    public static final String NAMESPACE = "http://ivaservizi.agenziaentrate.gov.it/docs/xsd/fatture/v1.2";
    private static final String NS_DS = "http://www.w3.org/2000/09/xmldsig#";
    private static final String NS_XSI = "http://www.w3.org/2001/XMLSchema-instance";
    private static final BigDecimal SOGLIA_BOLLO = new BigDecimal("77.47");
    private static final BigDecimal IMPORTO_BOLLO = new BigDecimal("2.00");

    private Document doc;

    public String genera(Fattura fattura, Tenant cedente, String progressivoInvio, String idTrasmittente) {
        try {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            doc = factory.newDocumentBuilder().newDocument();
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException(e);
        }
        var root = doc.createElementNS(NAMESPACE, "p:FatturaElettronica");
        root.setAttribute("versione", "FPR12");
        root.setAttributeNS("http://www.w3.org/2000/xmlns/", "xmlns:ds", NS_DS);
        root.setAttributeNS("http://www.w3.org/2000/xmlns/", "xmlns:xsi", NS_XSI);
        root.setAttributeNS(NS_XSI, "xsi:schemaLocation", NAMESPACE
                + " http://www.fatturapa.gov.it/export/fatturazione/sdi/fatturapa/v1.2/Schema_del_file_xml_FatturaPA_versione_1.2.xsd");
        doc.appendChild(root);

        header(root, fattura, cedente, progressivoInvio, idTrasmittente);
        body(root, fattura, cedente);
        return serializza();
    }

    // ------------------------------------------------------------------ header

    private void header(Element root, Fattura f, Tenant cedente, String progressivo, String idTrasmittente) {
        var header = add(root, "FatturaElettronicaHeader");
        var cliente = f.getCliente();

        var trasmissione = add(header, "DatiTrasmissione");
        var idTr = add(trasmissione, "IdTrasmittente");
        text(idTr, "IdPaese", "IT");
        text(idTr, "IdCodice", idTrasmittente);
        text(trasmissione, "ProgressivoInvio", progressivo);
        text(trasmissione, "FormatoTrasmissione", "FPR12");
        boolean estero = !"IT".equals(cliente.getNazione());
        String codiceDestinatario = estero ? "XXXXXXX" : cliente.getCodiceDestinatario();
        text(trasmissione, "CodiceDestinatario", codiceDestinatario);
        if ("0000000".equals(codiceDestinatario) && notBlank(cliente.getPec())) {
            text(trasmissione, "PECDestinatario", cliente.getPec());
        }

        // Cedente / prestatore (l'azienda del tenant)
        var cp = add(header, "CedentePrestatore");
        var cpAnag = add(cp, "DatiAnagrafici");
        var cpIva = add(cpAnag, "IdFiscaleIVA");
        text(cpIva, "IdPaese", cedente.getNazione());
        text(cpIva, "IdCodice", cedente.getPartitaIva());
        if (notBlank(cedente.getCodiceFiscale())) {
            text(cpAnag, "CodiceFiscale", cedente.getCodiceFiscale());
        }
        text(add(cpAnag, "Anagrafica"), "Denominazione", tronca(cedente.getRagioneSociale(), 80));
        text(cpAnag, "RegimeFiscale", cedente.getRegimeFiscale());
        sede(add(cp, "Sede"), cedente.getIndirizzo(), cedente.getNumeroCivico(), cedente.getCap(),
                cedente.getComune(), cedente.getProvincia(), cedente.getNazione());
        if (notBlank(cedente.getTelefono()) || notBlank(cedente.getEmail())) {
            var contatti = add(cp, "Contatti");
            if (notBlank(cedente.getTelefono())) text(contatti, "Telefono", tronca(cedente.getTelefono(), 12));
            if (notBlank(cedente.getEmail())) text(contatti, "Email", cedente.getEmail());
        }

        // Cessionario / committente (il cliente)
        var cc = add(header, "CessionarioCommittente");
        var ccAnag = add(cc, "DatiAnagrafici");
        if (notBlank(cliente.getPartitaIva())) {
            var ccIva = add(ccAnag, "IdFiscaleIVA");
            text(ccIva, "IdPaese", cliente.getNazione());
            text(ccIva, "IdCodice", cliente.getPartitaIva());
        }
        if (notBlank(cliente.getCodiceFiscale())) {
            text(ccAnag, "CodiceFiscale", cliente.getCodiceFiscale());
        }
        anagrafica(add(ccAnag, "Anagrafica"), cliente);
        sede(add(cc, "Sede"), cliente.getIndirizzo(), cliente.getNumeroCivico(),
                estero ? "00000" : cliente.getCap(), cliente.getComune(),
                estero ? null : cliente.getProvincia(), cliente.getNazione());
    }

    private void anagrafica(Element anagrafica, Soggetto s) {
        if (notBlank(s.getDenominazione())) {
            text(anagrafica, "Denominazione", tronca(s.getDenominazione(), 80));
        } else {
            text(anagrafica, "Nome", tronca(s.getNome(), 60));
            text(anagrafica, "Cognome", tronca(s.getCognome(), 60));
        }
    }

    private void sede(Element sede, String indirizzo, String civico, String cap, String comune,
                      String provincia, String nazione) {
        text(sede, "Indirizzo", tronca(indirizzo, 60));
        if (notBlank(civico)) text(sede, "NumeroCivico", tronca(civico, 8));
        text(sede, "CAP", cap);
        text(sede, "Comune", tronca(comune, 60));
        if (notBlank(provincia)) text(sede, "Provincia", provincia);
        text(sede, "Nazione", nazione);
    }

    // ------------------------------------------------------------------ body

    private void body(Element root, Fattura f, Tenant cedente) {
        var body = add(root, "FatturaElettronicaBody");
        var totali = CalcoloFattura.totali(f.getRighe());

        var datiGenerali = add(body, "DatiGenerali");
        var generali = add(datiGenerali, "DatiGeneraliDocumento");
        text(generali, "TipoDocumento", f.getTipoDocumento().name());
        text(generali, "Divisa", "EUR");
        text(generali, "Data", f.getData().toString());
        text(generali, "Numero", f.getNumeroCompleto());
        var nonImponibileBollo = totali.riepiloghi().stream()
                .filter(r -> NaturaIva.soggettaBollo(r.natura()))
                .map(CalcoloFattura.Riepilogo::imponibile)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (nonImponibileBollo.compareTo(SOGLIA_BOLLO) > 0) {
            var bollo = add(generali, "DatiBollo");
            text(bollo, "BolloVirtuale", "SI");
            text(bollo, "ImportoBollo", importo(IMPORTO_BOLLO));
        }
        text(generali, "ImportoTotaleDocumento", importo(totali.totale()));
        if (notBlank(f.getCausale())) {
            // La causale è limitata a 200 caratteri per elemento: si spezza su più elementi
            String causale = f.getCausale().strip();
            for (int i = 0; i < causale.length(); i += 200) {
                text(generali, "Causale", causale.substring(i, Math.min(causale.length(), i + 200)));
            }
        }
        // Ordine dello schema: DatiGeneraliDocumento, ..., DatiFattureCollegate, ..., DatiDDT
        if (notBlank(f.getFatturaCollegataNumero()) && f.getFatturaCollegataData() != null) {
            var collegata = add(datiGenerali, "DatiFattureCollegate");
            text(collegata, "IdDocumento", tronca(f.getFatturaCollegataNumero(), 20));
            text(collegata, "Data", f.getFatturaCollegataData().toString());
        }
        datiDdt(datiGenerali, f);

        var beni = add(body, "DatiBeniServizi");
        for (FatturaRiga r : f.getRighe()) {
            var linea = add(beni, "DettaglioLinee");
            text(linea, "NumeroLinea", String.valueOf(r.getNumeroLinea()));
            if (notBlank(r.getCodiceArticolo())) {
                var codice = add(linea, "CodiceArticolo");
                text(codice, "CodiceTipo", "INTERNO");
                text(codice, "CodiceValore", tronca(r.getCodiceArticolo(), 35));
            }
            text(linea, "Descrizione", tronca(r.getDescrizione(), 1000));
            text(linea, "Quantita", decimale(r.getQuantita()));
            if (notBlank(r.getUnitaMisura())) text(linea, "UnitaMisura", tronca(r.getUnitaMisura(), 10));
            text(linea, "PrezzoUnitario", decimale(r.getPrezzoUnitario()));
            if (r.getScontoPercentuale() != null && r.getScontoPercentuale().signum() != 0) {
                var sconto = add(linea, "ScontoMaggiorazione");
                text(sconto, "Tipo", "SC");
                text(sconto, "Percentuale", importo(r.getScontoPercentuale()));
            }
            text(linea, "PrezzoTotale", importo(r.getPrezzoTotale()));
            text(linea, "AliquotaIVA", importo(r.getAliquotaIva()));
            if (notBlank(r.getNatura())) text(linea, "Natura", r.getNatura());
        }
        for (var riepilogo : totali.riepiloghi()) {
            var dr = add(beni, "DatiRiepilogo");
            text(dr, "AliquotaIVA", importo(riepilogo.aliquota()));
            if (riepilogo.natura() != null) text(dr, "Natura", riepilogo.natura());
            text(dr, "ImponibileImporto", importo(riepilogo.imponibile()));
            text(dr, "Imposta", importo(riepilogo.imposta()));
            if (riepilogo.natura() == null) {
                text(dr, "EsigibilitaIVA", "I");
            } else {
                text(dr, "RiferimentoNormativo", tronca(NaturaIva.riferimentoNormativo(riepilogo.natura()), 100));
            }
        }

        var pagamento = add(body, "DatiPagamento");
        text(pagamento, "CondizioniPagamento", f.getCondizioniPagamento());
        var dettaglio = add(pagamento, "DettaglioPagamento");
        text(dettaglio, "ModalitaPagamento", f.getModalitaPagamento());
        if (f.getDataScadenza() != null) text(dettaglio, "DataScadenzaPagamento", f.getDataScadenza().toString());
        text(dettaglio, "ImportoPagamento", importo(totali.totale()));
        if (notBlank(cedente.getIban()) && "MP05".equals(f.getModalitaPagamento())) {
            text(dettaglio, "IBAN", cedente.getIban());
        }
    }

    /** Un blocco DatiDDT per ogni DDT fatturato, con le linee della fattura che lo riguardano. */
    private void datiDdt(Element datiGenerali, Fattura f) {
        var ddt = new java.util.LinkedHashMap<String, java.util.List<FatturaRiga>>();
        for (FatturaRiga r : f.getRighe()) {
            if (notBlank(r.getRiferimentoDdt()) && r.getDataDdt() != null) {
                ddt.computeIfAbsent(r.getRiferimentoDdt() + "|" + r.getDataDdt(), k -> new java.util.ArrayList<>()).add(r);
            }
        }
        for (var righe : ddt.values()) {
            var el = add(datiGenerali, "DatiDDT");
            text(el, "NumeroDDT", tronca(righe.getFirst().getRiferimentoDdt(), 20));
            text(el, "DataDDT", righe.getFirst().getDataDdt().toString());
            for (var r : righe) {
                text(el, "RiferimentoNumeroLinea", String.valueOf(r.getNumeroLinea()));
            }
        }
    }

    // ------------------------------------------------------------------ util

    private Element add(Element parent, String nome) {
        var el = doc.createElement(nome);
        parent.appendChild(el);
        return el;
    }

    private void text(Element parent, String nome, String valore) {
        add(parent, nome).setTextContent(valore == null ? "" : valore);
    }

    private String serializza() {
        try {
            var transformer = TransformerFactory.newInstance().newTransformer();
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
            doc.setXmlStandalone(true);
            var writer = new StringWriter();
            transformer.transform(new DOMSource(doc), new StreamResult(writer));
            // a capo dopo la dichiarazione XML (il Transformer lo omette con standalone=yes)
            return writer.toString().replaceFirst("\\?><", "?>\n<");
        } catch (TransformerException e) {
            throw new IllegalStateException("Errore nella generazione dell'XML", e);
        }
    }

    /** Importi: sempre 2 decimali con il punto. */
    static String importo(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** Quantità e prezzi unitari: da 2 a 8 decimali. */
    static String decimale(BigDecimal v) {
        int scala = Math.min(8, Math.max(2, v.stripTrailingZeros().scale()));
        return v.setScale(scala, RoundingMode.HALF_UP).toPlainString();
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private static String tronca(String s, int max) {
        if (s == null) return null;
        var t = s.strip();
        return t.length() <= max ? t : t.substring(0, max);
    }
}
