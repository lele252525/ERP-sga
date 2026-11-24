package it.sga.stampe;

import it.sga.stampe.Stampa.Campo;
import it.sga.stampe.Stampa.Indirizzo;
import it.sga.stampe.Stampa.Intestazione;
import it.sga.stampe.Stampa.RigaIva;
import it.sga.stampe.Stampa.Sezione;
import it.sga.stampe.Stampa.Totali;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PdfDocumentoTest {

    @Test
    void documentoLungoVaSuPiuPagineConPiedeETestataRipetuta() throws Exception {
        var righe = new ArrayList<Stampa.Riga>();
        for (int i = 1; i <= 70; i++) {
            righe.add(new Stampa.Riga("ART-" + i, "Articolo numero " + i + (i == 5 ? " con una descrizione molto lunga che deve andare a capo più volte "
                    + "perché non sta nella colonna della descrizione, anche con unaparolalunghissimasenzaspazichenonentranellacolonna" : ""),
                    i == 3 ? "DDT 7/2026 del 03/11/2026" : null, "PZ", new BigDecimal("2.5"), new BigDecimal("1234.5"),
                    i == 2 ? new BigDecimal("10") : BigDecimal.ZERO, new BigDecimal("3086.25"), "22"));
        }
        var stampa = new Stampa("Fattura", "Copia di cortesia", "12/2026", LocalDate.of(2026, 11, 24), "BOZZA",
                new Indirizzo("Spett.le", "Arredamenti Rossi S.r.l.", List.of("Via Roma, 1", "00100 Roma (RM)", "P.IVA 12345678903")),
                new Indirizzo("Luogo di destinazione", "Magazzino Nord", List.of("Via Milano, 3")),
                List.of(new Campo("Pagamento", "Bonifico bancario"), new Campo("Scadenza", "31/12/2026"),
                        new Campo("Vuoto", null)),
                true, righe,
                List.of(new RigaIva("IVA 22%", new BigDecimal("216037.50"), new BigDecimal("47528.25"))),
                new Totali(new BigDecimal("216037.50"), new BigDecimal("47528.25"), new BigDecimal("263565.75"), "Totale documento"),
                List.of(new Sezione("Pagamento", List.of(new Campo("IBAN per il bonifico", "IT60X0542811101000000123456")))),
                "Consegna al piano terra.\nTelefonare prima: “urgente” – grazie… Ősszeg ✓",
                List.of("Firma del cliente"), List.of("Copia di cortesia priva di valore fiscale."));

        byte[] pdf = PdfDocumento.genera(stampa, new Intestazione("Mobilificio Demo S.r.l.",
                List.of("Via dell'Industria, 10", "P.IVA 01234567897"), "Mobilificio Demo S.r.l. · P.IVA 01234567897", logo()));

        try (var doc = Loader.loadPDF(pdf)) {
            int pagine = doc.getNumberOfPages();
            assertThat(pagine).isGreaterThan(1);
            var testo = new PDFTextStripper().getText(doc);
            assertThat(testo).contains("Fattura", "N. 12/2026", "24/11/2026", "Arredamenti Rossi S.r.l.", "Magazzino Nord");
            assertThat(testo).contains("Pagina 1 di " + pagine, "Pagina " + pagine + " di " + pagine);
            assertThat(testo).contains("1.234,50", "3.086,25", "€ 263.565,75", "IT60X0542811101000000123456");
            assertThat(testo).contains("DDT 7/2026 del 03/11/2026", "ART-70", "Firma del cliente");
            // Caratteri fuori da Helvetica sostituiti, quelli tipografici mantenuti
            assertThat(testo).contains("“urgente” – grazie…", "Osszeg ?");
            assertThat(testo).doesNotContain("Vuoto");

            var stripper = new PDFTextStripper();
            stripper.setStartPage(2);
            stripper.setEndPage(2);
            // Dalla seconda pagina: testata ridotta e intestazione della tabella
            assertThat(stripper.getText(doc)).contains("Mobilificio Demo S.r.l.", "Fattura n. 12/2026 del 24/11/2026", "Descrizione");
        }
    }

    @Test
    void ddtSenzaPrezziETotali() throws Exception {
        var stampa = new Stampa("Documento di trasporto", "D.P.R. 472/1996", null, LocalDate.of(2026, 11, 24), null,
                new Indirizzo("Destinatario", "Cliente", List.of()), null, List.of(), false,
                List.of(new Stampa.Riga("PF-TAVOLO", "Tavolo", "Ordine 1/2026", "PZ", new BigDecimal("3"), null, null, null, null)),
                List.of(), null, List.of(), null, List.of("Firma del mittente", "Firma del destinatario"), List.of());
        byte[] pdf = PdfDocumento.genera(stampa, new Intestazione("Azienda", List.of(), "Azienda", null));
        try (var doc = Loader.loadPDF(pdf)) {
            var testo = new PDFTextStripper().getText(doc);
            assertThat(doc.getNumberOfPages()).isEqualTo(1);
            assertThat(testo).contains("Non ancora numerato", "Tavolo", "Ordine 1/2026", "Firma del destinatario");
            assertThat(testo).doesNotContain("Prezzo", "Importo", "Totale");
        }
    }

    @Test
    void spezzaRispettaLaLarghezza() {
        var font = new PDType1Font(FontName.HELVETICA);
        var righe = PdfDocumento.spezza("uno due tre quattro cinque sei sette otto nove dieci", font, 10, 60);
        assertThat(righe).hasSizeGreaterThan(2);
        assertThat(String.join(" ", righe)).isEqualTo("uno due tre quattro cinque sei sette otto nove dieci");
        assertThat(PdfDocumento.spezza("a\n\nb", font, 10, 100)).containsExactly("a", "", "b");
        assertThat(PdfDocumento.spezza(null, font, 10, 100)).isEmpty();
    }

    @Test
    void formatiItaliani() {
        assertThat(PdfDocumento.importo(new BigDecimal("1234.5"))).isEqualTo("1.234,50");
        assertThat(PdfDocumento.prezzo(new BigDecimal("0.05"))).isEqualTo("0,05");
        assertThat(PdfDocumento.prezzo(new BigDecimal("0.0125"))).isEqualTo("0,0125");
        assertThat(PdfDocumento.quantita(new BigDecimal("2.500"))).isEqualTo("2,5");
        assertThat(PdfDocumento.quantita(new BigDecimal("1000"))).isEqualTo("1.000");
        assertThat(PdfDocumento.data(LocalDate.of(2026, 1, 5))).isEqualTo("05/01/2026");
    }

    private static byte[] logo() throws Exception {
        var img = new BufferedImage(300, 100, BufferedImage.TYPE_INT_ARGB);
        var g = img.createGraphics();
        g.setColor(new Color(0x1B3A5C));
        g.fillRect(0, 0, 300, 100);
        g.dispose();
        var out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }
}
