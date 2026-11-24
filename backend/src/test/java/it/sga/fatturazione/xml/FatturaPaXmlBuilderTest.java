package it.sga.fatturazione.xml;

import it.sga.anagrafiche.Soggetto;
import it.sga.anagrafiche.TipoSoggetto;
import it.sga.fatturazione.CalcoloFattura;
import it.sga.fatturazione.Fattura;
import it.sga.fatturazione.FatturaRiga;
import it.sga.tenant.Tenant;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class FatturaPaXmlBuilderTest {

    @Test
    void generaXmlFpr12Completo() throws Exception {
        var fattura = new Fattura();
        fattura.setAnno(2026);
        fattura.setNumero(12);
        fattura.setData(LocalDate.of(2026, 11, 16));
        fattura.setCliente(cliente());
        fattura.setCausale("Fornitura arredi");
        fattura.setDataScadenza(LocalDate.of(2026, 12, 16));
        fattura.aggiungiRiga(riga("PF-TAVOLO", "Tavolo in faggio", "2", "390", "10", "22", null));
        fattura.aggiungiRiga(riga(null, "Spese di trasporto esenti", "1", "100", "0", "0", "N4"));
        CalcoloFattura.ricalcola(fattura);

        String xml = new FatturaPaXmlBuilder().genera(fattura, cedente(), "0000A", "01234567897");
        var doc = parse(xml);
        var xp = XPathFactory.newInstance().newXPath();

        assertThat(xml).contains("versione=\"FPR12\"").contains(FatturaPaXmlBuilder.NAMESPACE).contains("?>\n<p:");
        assertThat(xp.evaluate("//DatiTrasmissione/ProgressivoInvio", doc)).isEqualTo("0000A");
        assertThat(xp.evaluate("//DatiTrasmissione/CodiceDestinatario", doc)).isEqualTo("ABC1234");
        assertThat(xp.evaluate("//CedentePrestatore//IdFiscaleIVA/IdCodice", doc)).isEqualTo("01234567897");
        assertThat(xp.evaluate("//CessionarioCommittente//Denominazione", doc)).isEqualTo("Arredamenti Rossi S.p.A.");
        assertThat(xp.evaluate("//DatiGeneraliDocumento/Numero", doc)).isEqualTo("12/2026");
        // 2 x 390 - 10% = 702,00 ; IVA 22% = 154,44 ; esente 100,00 -> totale 956,44
        assertThat(xp.evaluate("//DatiGeneraliDocumento/ImportoTotaleDocumento", doc)).isEqualTo("956.44");
        assertThat(xp.evaluate("count(//DettaglioLinee)", doc)).isEqualTo("2");
        assertThat(xp.evaluate("//DettaglioLinee[1]/PrezzoTotale", doc)).isEqualTo("702.00");
        assertThat(xp.evaluate("//DettaglioLinee[1]/ScontoMaggiorazione/Percentuale", doc)).isEqualTo("10.00");
        assertThat(xp.evaluate("count(//DatiRiepilogo)", doc)).isEqualTo("2");
        assertThat(xp.evaluate("//DatiRiepilogo[Natura='N4']/RiferimentoNormativo", doc)).contains("art. 10");
        // Importo esente > 77,47 -> bollo virtuale
        assertThat(xp.evaluate("//DatiBollo/BolloVirtuale", doc)).isEqualTo("SI");
        assertThat(xp.evaluate("//DettaglioPagamento/IBAN", doc)).isEqualTo("IT60X0542811101000000123456");
    }

    @Test
    void fatturaDifferitaRiportaIDdtConLeLineeCollegate() throws Exception {
        var fattura = new Fattura();
        fattura.setTipoDocumento(it.sga.fatturazione.TipoDocumento.TD24);
        fattura.setAnno(2026);
        fattura.setNumero(20);
        fattura.setData(LocalDate.of(2026, 11, 30));
        fattura.setCliente(cliente());
        var a = riga("PF-TAVOLO", "Tavolo", "1", "390", "0", "22", null);
        var b = riga("MP-VITE", "Viti", "100", "0.05", "0", "22", null);
        var c = riga("PF-TAVOLO", "Tavolo", "2", "390", "0", "22", null);
        var trasporto = riga(null, "Trasporto", "1", "30", "0", "22", null);
        a.setRiferimentoDdt("7/2026");
        a.setDataDdt(LocalDate.of(2026, 11, 3));
        b.setRiferimentoDdt("7/2026");
        b.setDataDdt(LocalDate.of(2026, 11, 3));
        c.setRiferimentoDdt("9/2026");
        c.setDataDdt(LocalDate.of(2026, 11, 20));
        fattura.aggiungiRiga(a);
        fattura.aggiungiRiga(b);
        fattura.aggiungiRiga(c);
        fattura.aggiungiRiga(trasporto);
        CalcoloFattura.ricalcola(fattura);

        var doc = parse(new FatturaPaXmlBuilder().genera(fattura, cedente(), "0000B", "01234567897"));
        var xp = XPathFactory.newInstance().newXPath();

        assertThat(xp.evaluate("//DatiGeneraliDocumento/TipoDocumento", doc)).isEqualTo("TD24");
        assertThat(xp.evaluate("count(//DatiGenerali/DatiDDT)", doc)).isEqualTo("2");
        // DatiDDT segue DatiGeneraliDocumento, come vuole lo schema
        assertThat(xp.evaluate("name(//DatiGenerali/*[1])", doc)).isEqualTo("DatiGeneraliDocumento");
        assertThat(xp.evaluate("//DatiDDT[1]/NumeroDDT", doc)).isEqualTo("7/2026");
        assertThat(xp.evaluate("//DatiDDT[1]/DataDDT", doc)).isEqualTo("2026-11-03");
        assertThat(xp.evaluate("count(//DatiDDT[1]/RiferimentoNumeroLinea)", doc)).isEqualTo("2");
        assertThat(xp.evaluate("//DatiDDT[1]/RiferimentoNumeroLinea[2]", doc)).isEqualTo("2");
        assertThat(xp.evaluate("//DatiDDT[2]/NumeroDDT", doc)).isEqualTo("9/2026");
        assertThat(xp.evaluate("//DatiDDT[2]/RiferimentoNumeroLinea", doc)).isEqualTo("3");
    }

    @Test
    void notaDiCreditoRiportaLaFatturaRettificataPrimaDeiDdt() throws Exception {
        var nota = new Fattura();
        nota.setTipoDocumento(it.sga.fatturazione.TipoDocumento.TD04);
        nota.setAnno(2026);
        nota.setNumero(21);
        nota.setData(LocalDate.of(2026, 12, 2));
        nota.setCliente(cliente());
        nota.setFatturaCollegataNumero("20/2026");
        nota.setFatturaCollegataData(LocalDate.of(2026, 11, 30));
        var reso = riga("PF-TAVOLO", "Tavolo reso", "1", "390", "0", "22", null);
        reso.setRiferimentoDdt("7/2026");
        reso.setDataDdt(LocalDate.of(2026, 11, 3));
        nota.aggiungiRiga(reso);
        CalcoloFattura.ricalcola(nota);

        var doc = parse(new FatturaPaXmlBuilder().genera(nota, cedente(), "0000C", "01234567897"));
        var xp = XPathFactory.newInstance().newXPath();

        assertThat(xp.evaluate("//DatiFattureCollegate/IdDocumento", doc)).isEqualTo("20/2026");
        assertThat(xp.evaluate("//DatiFattureCollegate/Data", doc)).isEqualTo("2026-11-30");
        assertThat(xp.evaluate("name(//DatiGenerali/*[2])", doc)).isEqualTo("DatiFattureCollegate");
        assertThat(xp.evaluate("name(//DatiGenerali/*[3])", doc)).isEqualTo("DatiDDT");
    }

    @Test
    void formattazioneNumeri() {
        assertThat(FatturaPaXmlBuilder.importo(new BigDecimal("10"))).isEqualTo("10.00");
        assertThat(FatturaPaXmlBuilder.decimale(new BigDecimal("1.5"))).isEqualTo("1.50");
        assertThat(FatturaPaXmlBuilder.decimale(new BigDecimal("0.123456789"))).isEqualTo("0.12345679");
    }

    private static Document parse(String xml) throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        return factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }

    private static Tenant cedente() {
        var t = new Tenant();
        t.setId("demo");
        t.setRagioneSociale("Officine Demo S.r.l.");
        t.setPartitaIva("01234567897");
        t.setIndirizzo("Via dell'Industria");
        t.setNumeroCivico("10");
        t.setCap("20100");
        t.setComune("Milano");
        t.setProvincia("MI");
        t.setIban("IT60X0542811101000000123456");
        return t;
    }

    private static Soggetto cliente() {
        var s = new Soggetto();
        s.setTipo(TipoSoggetto.CLIENTE);
        s.setDenominazione("Arredamenti Rossi S.p.A.");
        s.setPartitaIva("12345678903");
        s.setIndirizzo("Via Garibaldi");
        s.setCap("00100");
        s.setComune("Roma");
        s.setProvincia("RM");
        s.setCodiceDestinatario("ABC1234");
        return s;
    }

    private static FatturaRiga riga(String codice, String descrizione, String qta, String prezzo, String sconto,
                                    String aliquota, String natura) {
        var r = new FatturaRiga();
        r.setCodiceArticolo(codice);
        r.setDescrizione(descrizione);
        r.setQuantita(new BigDecimal(qta));
        r.setPrezzoUnitario(new BigDecimal(prezzo));
        r.setScontoPercentuale(new BigDecimal(sconto));
        r.setAliquotaIva(new BigDecimal(aliquota));
        r.setNatura(natura);
        return r;
    }
}
