package it.sga.stampe;

import it.sga.stampe.Stampa.Campo;
import it.sga.stampe.Stampa.Indirizzo;
import it.sga.stampe.Stampa.Intestazione;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDPageContentStream.AppendMode;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState;
import org.apache.pdfbox.util.Matrix;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Impagina una {@link Stampa} in un PDF A4 con PDFBox.
 * <p>
 * Usa i font standard del PDF (Helvetica): non servono file di font sul server. I caratteri che
 * Helvetica non contiene sono sostituiti dalla lettera base (ő → o) o da "?". Le pagine successive
 * alla prima ripetono una testata ridotta e l'intestazione della tabella; il piè di pagina riporta
 * i dati dell'azienda e "Pagina x di y".
 */
@Slf4j
public final class PdfDocumento {

    private static final PDRectangle FORMATO = PDRectangle.A4;
    private static final float MARGINE = 40f;
    private static final float MARGINE_BASSO = 58f;
    private static final float LARGHEZZA = FORMATO.getWidth() - 2 * MARGINE;

    private static final Color TESTO = new Color(0x1F, 0x23, 0x2B);
    private static final Color GRIGIO = new Color(0x5F, 0x67, 0x72);
    private static final Color BORDO = new Color(0xC9, 0xCE, 0xD4);
    private static final Color SFONDO = new Color(0xEE, 0xF0, 0xF2);
    private static final Color ACCENTO = new Color(0x1B, 0x3A, 0x5C);

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Sostituzioni dei caratteri non presenti in Helvetica (WinAnsi), calcolate una volta per carattere. */
    private static final Map<Integer, String> SOSTITUZIONI = new ConcurrentHashMap<>();
    private static final PDType1Font CONTROLLO = new PDType1Font(FontName.HELVETICA);

    private record Colonna(String titolo, float larghezza, boolean destra) {
    }

    private final Stampa s;
    private final Intestazione az;
    private final PDDocument doc = new PDDocument();
    private final PDFont normale = new PDType1Font(FontName.HELVETICA);
    private final PDFont grassetto = new PDType1Font(FontName.HELVETICA_BOLD);
    private final PDFont corsivo = new PDType1Font(FontName.HELVETICA_OBLIQUE);
    private final List<Colonna> colonne;
    private PDImageXObject logo;
    private PDPageContentStream cs;
    private float y;

    private PdfDocumento(Stampa stampa, Intestazione intestazione) {
        this.s = stampa;
        this.az = intestazione;
        var fisse = stampa.conPrezzi()
                ? List.of(new Colonna("Codice", 76, false), new Colonna("Descrizione", 0, false),
                new Colonna("U.M.", 26, false), new Colonna("Quantità", 44, true), new Colonna("Prezzo", 54, true),
                new Colonna("Sc. %", 30, true), new Colonna("Importo", 60, true), new Colonna("IVA", 28, true))
                : List.of(new Colonna("Codice", 95, false), new Colonna("Descrizione", 0, false),
                new Colonna("U.M.", 40, false), new Colonna("Quantità", 70, true));
        float occupata = (float) fisse.stream().mapToDouble(Colonna::larghezza).sum();
        this.colonne = fisse.stream()
                .map(c -> c.larghezza() == 0 ? new Colonna(c.titolo(), LARGHEZZA - occupata, false) : c)
                .toList();
    }

    /** Genera il PDF del documento. */
    public static byte[] genera(Stampa stampa, Intestazione intestazione) {
        var pdf = new PdfDocumento(stampa, intestazione);
        try {
            return pdf.crea();
        } catch (IOException e) {
            throw new UncheckedIOException("Generazione del PDF non riuscita", e);
        } finally {
            try {
                pdf.doc.close();
            } catch (IOException e) {
                log.warn("Chiusura del PDF non riuscita", e);
            }
        }
    }

    private byte[] crea() throws IOException {
        caricaLogo();
        informazioni();
        nuovaPagina(true);
        testata();
        griglia(s.estremi());
        tabella();
        if (s.conPrezzi()) {
            riepilogo();
        }
        for (var sezione : s.sezioni()) {
            sezione(sezione);
        }
        note();
        firme();
        avvertenze();
        cs.close();
        cs = null;
        piediPagina();
        var out = new ByteArrayOutputStream();
        doc.save(out);
        return out.toByteArray();
    }

    private void caricaLogo() {
        if (az.logo() == null || az.logo().length == 0) {
            return;
        }
        try {
            logo = PDImageXObject.createFromByteArray(doc, az.logo(), "logo");
        } catch (IOException | RuntimeException e) {
            // Il logo è verificato al caricamento: se comunque non si legge, si stampa senza
            log.warn("Logo dell'azienda non utilizzabile nella stampa: {}", e.getMessage());
        }
    }

    private void informazioni() {
        var info = new PDDocumentInformation();
        info.setTitle(s.titolo() + (s.numero() == null ? "" : " " + s.numero()));
        info.setAuthor(az.ragioneSociale());
        info.setCreator("SGA");
        info.setCreationDate(Calendar.getInstance());
        doc.setDocumentInformation(info);
    }

    // ------------------------------------------------------------------ pagine

    private void nuovaPagina(boolean prima) throws IOException {
        if (cs != null) {
            cs.close();
        }
        var pagina = new PDPage(FORMATO);
        doc.addPage(pagina);
        cs = new PDPageContentStream(doc, pagina);
        y = FORMATO.getHeight() - MARGINE;
        if (!prima) {
            testataRidotta();
        }
    }

    /** Se lo spazio non basta passa alla pagina successiva; restituisce true se ha cambiato pagina. */
    private boolean spazio(float altezza) throws IOException {
        if (y - altezza >= MARGINE_BASSO) {
            return false;
        }
        nuovaPagina(false);
        return true;
    }

    private void testataRidotta() throws IOException {
        y -= 9;
        testo(az.ragioneSociale(), grassetto, 9, MARGINE, y, TESTO);
        testoDestra(s.titolo() + (s.numero() == null ? "" : " n. " + s.numero()) + " del " + data(s.data()),
                grassetto, 9, MARGINE + LARGHEZZA, y, ACCENTO);
        y -= 6;
        linea(MARGINE, y, MARGINE + LARGHEZZA, y, BORDO);
        y -= 12;
    }

    // ------------------------------------------------------------------ testata

    private void testata() throws IOException {
        float alto = y;

        // Sinistra: logo e dati dell'azienda
        float largSx = LARGHEZZA * 0.5f;
        float ySx = alto;
        if (logo != null) {
            float scala = Math.min(180f / logo.getWidth(), 60f / logo.getHeight());
            float w = logo.getWidth() * scala;
            float h = logo.getHeight() * scala;
            cs.drawImage(logo, MARGINE, ySx - h, w, h);
            ySx -= h + 10;
        }
        for (String r : spezza(az.ragioneSociale(), grassetto, 11, largSx)) {
            ySx -= 13;
            testo(r, grassetto, 11, MARGINE, ySx, TESTO);
        }
        ySx -= 2;
        for (String riga : az.righe()) {
            for (String r : spezza(riga, normale, 8, largSx)) {
                ySx -= 10;
                testo(r, normale, 8, MARGINE, ySx, GRIGIO);
            }
        }

        // Destra: tipo e numero del documento, intestatario, destinazione
        float xDx = MARGINE + LARGHEZZA * 0.56f;
        float largDx = LARGHEZZA * 0.44f;
        float yDx = alto - 15;
        testo(s.titolo(), grassetto, 15, xDx, yDx, ACCENTO);
        if (pieno(s.sottotitolo())) {
            yDx -= 12;
            testo(s.sottotitolo(), corsivo, 8.5f, xDx, yDx, GRIGIO);
        }
        yDx -= 14;
        String numero = s.numero() == null ? "Non ancora numerato" : "N. " + s.numero();
        testo(numero + "  del " + data(s.data()), grassetto, 10, xDx, yDx, TESTO);
        yDx -= 12;
        yDx = blocco(s.intestatario(), xDx, yDx, largDx);
        if (s.destinazione() != null) {
            yDx = blocco(s.destinazione(), xDx, yDx - 6, largDx);
        }
        y = Math.min(ySx, yDx) - 16;
    }

    /** Riquadro con etichetta, nome e indirizzo; restituisce la y sotto il riquadro. */
    private float blocco(Indirizzo ind, float x, float alto, float larghezza) throws IOException {
        float interno = larghezza - 14;
        var nome = spezza(ind.nome(), grassetto, 10, interno);
        var righe = new ArrayList<String>();
        for (String r : ind.righe()) {
            righe.addAll(spezza(r, normale, 8.5f, interno));
        }
        float altezza = 7 + 9 + nome.size() * 12.5f + righe.size() * 10.5f + 6;
        rettangolo(x, alto - altezza, larghezza, altezza, BORDO, null);
        float yy = alto - 7 - 6.5f;
        testo(ind.etichetta(), normale, 7, x + 7, yy, GRIGIO);
        yy -= 2;
        for (String r : nome) {
            yy -= 12.5f;
            testo(r, grassetto, 10, x + 7, yy, TESTO);
        }
        for (String r : righe) {
            yy -= 10.5f;
            testo(r, normale, 8.5f, x + 7, yy, TESTO);
        }
        return alto - altezza;
    }

    /**
     * Riquadri etichetta/valore, al massimo quattro per riga; i campi senza valore non si stampano.
     * Se i valori ci stanno su una riga sola, ogni riquadro è largo quanto serve al suo contenuto
     * (così un IBAN non va a capo); altrimenti i riquadri sono uguali e i valori vanno a capo.
     */
    private void griglia(List<Campo> campi) throws IOException {
        var pieni = campi.stream().filter(c -> pieno(c.valore())).toList();
        if (pieni.isEmpty()) {
            return;
        }
        // Righe equilibrate: 5 campi diventano 3 + 2, non 4 + 1
        int righe = (pieni.size() + 3) / 4;
        int perRiga = (pieni.size() + righe - 1) / righe;
        for (int i = 0; i < pieni.size(); i += perRiga) {
            var gruppo = pieni.subList(i, Math.min(pieni.size(), i + perRiga));
            var larghezze = larghezzeCelle(gruppo);
            var valori = new ArrayList<List<String>>();
            for (int j = 0; j < gruppo.size(); j++) {
                valori.add(spezza(gruppo.get(j).valore(), normale, 8.5f, larghezze[j] - 10));
            }
            int maxRighe = valori.stream().mapToInt(List::size).max().orElse(1);
            float altezza = 6 + 8 + maxRighe * 10.5f + 5;
            spazio(altezza);
            float x = MARGINE;
            for (int j = 0; j < gruppo.size(); j++) {
                rettangolo(x, y - altezza, larghezze[j], altezza, BORDO, null);
                testo(gruppo.get(j).etichetta(), normale, 6.5f, x + 5, y - 11, GRIGIO);
                float yy = y - 13;
                for (String r : valori.get(j)) {
                    yy -= 10.5f;
                    testo(r, normale, 8.5f, x + 5, yy, TESTO);
                }
                x += larghezze[j];
            }
            y -= altezza;
        }
        y -= 12;
    }

    private float[] larghezzeCelle(List<Campo> gruppo) {
        int n = gruppo.size();
        float[] naturali = new float[n];
        float somma = 0;
        for (int j = 0; j < n; j++) {
            var c = gruppo.get(j);
            // Un valore su più paragrafi va comunque a capo: conta come "non ci sta"
            float valore = c.valore().contains("\n") ? LARGHEZZA : larghezza(c.valore(), normale, 8.5f);
            naturali[j] = Math.max(larghezza(c.etichetta(), normale, 6.5f), valore) + 12;
            somma += naturali[j];
        }
        float[] larghezze = new float[n];
        for (int j = 0; j < n; j++) {
            larghezze[j] = somma <= LARGHEZZA ? naturali[j] + (LARGHEZZA - somma) / n : LARGHEZZA / n;
        }
        return larghezze;
    }

    // ------------------------------------------------------------------ righe

    private void tabella() throws IOException {
        spazio(16 + 24);
        intestazioneTabella();
        if (s.righe().isEmpty()) {
            y -= 14;
            testo("Nessuna riga", corsivo, 8.5f, MARGINE + 4, y, GRIGIO);
            y -= 6;
        }
        for (var r : s.righe()) {
            riga(r);
        }
        y -= 12;
    }

    private void intestazioneTabella() throws IOException {
        rettangolo(MARGINE, y - 16, LARGHEZZA, 16, null, SFONDO);
        float x = MARGINE;
        for (var c : colonne) {
            if (c.destra()) {
                testoDestra(c.titolo(), grassetto, 7.5f, x + c.larghezza() - 4, y - 11, TESTO);
            } else {
                testo(c.titolo(), grassetto, 7.5f, x + 4, y - 11, TESTO);
            }
            x += c.larghezza();
        }
        y -= 16;
    }

    private void riga(Stampa.Riga r) throws IOException {
        float largCodice = colonne.get(0).larghezza() - 8;
        float largDescr = colonne.get(1).larghezza() - 8;
        var codice = spezza(r.codice(), normale, 8, largCodice);
        var descrizione = spezza(r.descrizione(), normale, 8.5f, largDescr);
        var riferimento = spezza(r.riferimento(), corsivo, 7.5f, largDescr);
        float altezza = Math.max(codice.size() * 10f, descrizione.size() * 10.5f + riferimento.size() * 9.5f) + 7;
        if (spazio(altezza)) {
            intestazioneTabella();
        }
        float base = y - 11;
        float x = MARGINE;
        float yy = base;
        for (String c : codice) {
            testo(c, normale, 8, x + 4, yy, TESTO);
            yy -= 10;
        }
        x += colonne.get(0).larghezza();
        yy = base;
        for (String d : descrizione) {
            testo(d, normale, 8.5f, x + 4, yy, TESTO);
            yy -= 10.5f;
        }
        for (String d : riferimento) {
            testo(d, corsivo, 7.5f, x + 4, yy + 1, GRIGIO);
            yy -= 9.5f;
        }
        x += colonne.get(1).larghezza();
        var valori = s.conPrezzi()
                ? List.of(nn(r.unitaMisura()), quantita(r.quantita()), prezzo(r.prezzo()),
                r.sconto() == null || r.sconto().signum() == 0 ? "" : percentuale(r.sconto()),
                importo(r.importo()), nn(r.iva()))
                : List.of(nn(r.unitaMisura()), quantita(r.quantita()));
        for (int i = 0; i < valori.size(); i++) {
            var c = colonne.get(i + 2);
            if (c.destra()) {
                testoDestra(valori.get(i), normale, 8.5f, x + c.larghezza() - 4, base, TESTO);
            } else {
                testo(valori.get(i), normale, 8.5f, x + 4, base, TESTO);
            }
            x += c.larghezza();
        }
        y -= altezza;
        linea(MARGINE, y, MARGINE + LARGHEZZA, y, BORDO);
    }

    // ------------------------------------------------------------------ totali

    private void riepilogo() throws IOException {
        var iva = s.riepilogoIva();
        float altezzaIva = 16 + iva.size() * 13 + 4;
        float altezzaTot = s.totali() == null ? 0 : 3 * 15 + 12;
        spazio(Math.max(altezzaIva, altezzaTot));
        float alto = y;

        // Riepilogo IVA a sinistra
        float largIva = LARGHEZZA * 0.56f;
        if (!iva.isEmpty()) {
            float[] col = {largIva * 0.52f, largIva * 0.26f, largIva * 0.22f};
            rettangolo(MARGINE, y - 16, largIva, 16, null, SFONDO);
            testo("Riepilogo IVA", grassetto, 7.5f, MARGINE + 4, y - 11, TESTO);
            testoDestra("Imponibile", grassetto, 7.5f, MARGINE + col[0] + col[1] - 4, y - 11, TESTO);
            testoDestra("Imposta", grassetto, 7.5f, MARGINE + largIva - 4, y - 11, TESTO);
            float yy = y - 16;
            for (var r : iva) {
                yy -= 13;
                String descrizione = spezza(r.descrizione(), normale, 8, col[0] - 8).getFirst();
                testo(descrizione, normale, 8, MARGINE + 4, yy + 3.5f, TESTO);
                testoDestra(importo(r.imponibile()), normale, 8.5f, MARGINE + col[0] + col[1] - 4, yy + 3.5f, TESTO);
                testoDestra(importo(r.imposta()), normale, 8.5f, MARGINE + largIva - 4, yy + 3.5f, TESTO);
                linea(MARGINE, yy, MARGINE + largIva, yy, BORDO);
            }
        }

        // Totali a destra
        float yTot = alto;
        if (s.totali() != null) {
            var t = s.totali();
            float largTot = LARGHEZZA * 0.38f;
            float x = MARGINE + LARGHEZZA - largTot;
            float destra = MARGINE + LARGHEZZA - 6;
            yTot -= 13;
            testo("Imponibile", normale, 8.5f, x + 6, yTot, GRIGIO);
            testoDestra(importo(t.imponibile()), normale, 9, destra, yTot, TESTO);
            yTot -= 14;
            testo("IVA", normale, 8.5f, x + 6, yTot, GRIGIO);
            testoDestra(importo(t.iva()), normale, 9, destra, yTot, TESTO);
            yTot -= 8;
            rettangolo(x, yTot - 22, largTot, 22, null, SFONDO);
            testo(t.etichettaTotale(), grassetto, 9, x + 6, yTot - 14.5f, TESTO);
            testoDestra("€ " + importo(t.totale()), grassetto, 11, destra, yTot - 15, ACCENTO);
            yTot -= 22;
        }
        y = Math.min(alto - altezzaIva, yTot) - 14;
    }

    // ------------------------------------------------------------------ parti finali

    private void sezione(Stampa.Sezione sezione) throws IOException {
        if (sezione.campi().stream().allMatch(c -> !pieno(c.valore()))) {
            return;
        }
        spazio(14 + 34);
        y -= 10;
        testo(sezione.titolo(), grassetto, 9, MARGINE, y, ACCENTO);
        y -= 5;
        griglia(sezione.campi());
    }

    private void note() throws IOException {
        if (!pieno(s.note())) {
            return;
        }
        var righe = spezza(s.note(), normale, 8.5f, LARGHEZZA);
        spazio(15 + Math.min(righe.size(), 3) * 10.5f);
        y -= 10;
        testo("Note", grassetto, 9, MARGINE, y, ACCENTO);
        y -= 3;
        for (String r : righe) {
            spazio(10.5f);
            y -= 10.5f;
            testo(r, normale, 8.5f, MARGINE, y, TESTO);
        }
        y -= 12;
    }

    private void firme() throws IOException {
        if (s.firme().isEmpty()) {
            return;
        }
        float altezza = 50;
        spazio(altezza + 8);
        y -= 8;
        int n = s.firme().size();
        float distanza = 18;
        float larg = Math.min(230, (LARGHEZZA - (n - 1) * distanza) / n);
        // Una firma sola va a destra; più firme si distribuiscono su tutta la larghezza
        float passo = n == 1 ? 0 : (LARGHEZZA - larg) / (n - 1);
        for (int i = 0; i < n; i++) {
            float x = n == 1 ? MARGINE + LARGHEZZA - larg : MARGINE + i * passo;
            testo(s.firme().get(i), normale, 7.5f, x, y - 8, GRIGIO);
            linea(x, y - altezza, x + larg, y - altezza, GRIGIO);
        }
        y -= altezza + 12;
    }

    private void avvertenze() throws IOException {
        for (String a : s.avvertenze()) {
            for (String r : spezza(a, corsivo, 7, LARGHEZZA)) {
                spazio(9);
                y -= 9;
                testo(r, corsivo, 7, MARGINE, y, GRIGIO);
            }
            y -= 3;
        }
    }

    private void piediPagina() throws IOException {
        int totale = doc.getNumberOfPages();
        String piede = spezza(az.piede(), normale, 7, LARGHEZZA - 70).stream().findFirst().orElse("");
        for (int i = 0; i < totale; i++) {
            try (var c = new PDPageContentStream(doc, doc.getPage(i), AppendMode.APPEND, true, true)) {
                cs = c;
                if (pieno(s.filigrana())) {
                    filigrana(s.filigrana());
                }
                linea(MARGINE, 44, MARGINE + LARGHEZZA, 44, BORDO);
                testo(piede, normale, 7, MARGINE, 32, GRIGIO);
                testoDestra("Pagina " + (i + 1) + " di " + totale, normale, 7, MARGINE + LARGHEZZA, 32, GRIGIO);
            }
        }
        cs = null;
    }

    private void filigrana(String scritta) throws IOException {
        var trasparenza = new PDExtendedGraphicsState();
        trasparenza.setNonStrokingAlphaConstant(0.10f);
        cs.saveGraphicsState();
        cs.setGraphicsStateParameters(trasparenza);
        float dimensione = 110;
        float w = larghezza(scritta, grassetto, dimensione);
        double angolo = Math.toRadians(40);
        float cx = FORMATO.getWidth() / 2;
        float cy = FORMATO.getHeight() / 2;
        float x0 = (float) (cx - Math.cos(angolo) * w / 2 + Math.sin(angolo) * dimensione * 0.35);
        float y0 = (float) (cy - Math.sin(angolo) * w / 2 - Math.cos(angolo) * dimensione * 0.35);
        cs.beginText();
        cs.setFont(grassetto, dimensione);
        cs.setNonStrokingColor(GRIGIO);
        cs.setTextMatrix(Matrix.getRotateInstance(angolo, x0, y0));
        cs.showText(pulisci(scritta));
        cs.endText();
        cs.restoreGraphicsState();
    }

    // ------------------------------------------------------------------ disegno

    private void testo(String t, PDFont font, float dimensione, float x, float yy, Color colore) throws IOException {
        if (t == null || t.isEmpty()) {
            return;
        }
        cs.beginText();
        cs.setFont(font, dimensione);
        cs.setNonStrokingColor(colore);
        cs.newLineAtOffset(x, yy);
        cs.showText(pulisci(t));
        cs.endText();
    }

    private void testoDestra(String t, PDFont font, float dimensione, float destra, float yy, Color colore)
            throws IOException {
        testo(t, font, dimensione, destra - larghezza(t, font, dimensione), yy, colore);
    }

    private void linea(float x1, float y1, float x2, float y2, Color colore) throws IOException {
        cs.setStrokingColor(colore);
        cs.setLineWidth(0.5f);
        cs.moveTo(x1, y1);
        cs.lineTo(x2, y2);
        cs.stroke();
    }

    private void rettangolo(float x, float yy, float w, float h, Color bordo, Color sfondo) throws IOException {
        if (sfondo != null) {
            cs.setNonStrokingColor(sfondo);
            cs.addRect(x, yy, w, h);
            cs.fill();
        }
        if (bordo != null) {
            cs.setStrokingColor(bordo);
            cs.setLineWidth(0.5f);
            cs.addRect(x, yy, w, h);
            cs.stroke();
        }
    }

    // ------------------------------------------------------------------ testo

    private static float larghezza(String t, PDFont font, float dimensione) {
        try {
            return font.getStringWidth(pulisci(t)) / 1000f * dimensione;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Divide il testo in righe che stanno nella larghezza indicata (a capo sugli spazi, o dentro le parole troppo lunghe). */
    static List<String> spezza(String testo, PDFont font, float dimensione, float larghezza) {
        var righe = new ArrayList<String>();
        if (testo == null || testo.isBlank()) {
            return righe;
        }
        for (String paragrafo : testo.replace("\r", "").strip().split("\n", -1)) {
            String p = pulisci(paragrafo).strip();
            if (p.isEmpty()) {
                righe.add("");
                continue;
            }
            var riga = new StringBuilder();
            for (String parola : p.split(" +")) {
                String prova = riga.isEmpty() ? parola : riga + " " + parola;
                if (larghezza(prova, font, dimensione) <= larghezza) {
                    riga.setLength(0);
                    riga.append(prova);
                    continue;
                }
                if (!riga.isEmpty()) {
                    righe.add(riga.toString());
                    riga.setLength(0);
                }
                while (parola.length() > 1 && larghezza(parola, font, dimensione) > larghezza) {
                    int n = parola.length() - 1;
                    while (n > 1 && larghezza(parola.substring(0, n), font, dimensione) > larghezza) {
                        n--;
                    }
                    righe.add(parola.substring(0, n));
                    parola = parola.substring(n);
                }
                riga.append(parola);
            }
            righe.add(riga.toString());
        }
        return righe;
    }

    /** Sostituisce i caratteri che il font standard non sa disegnare. */
    static String pulisci(String testo) {
        if (testo == null) {
            return "";
        }
        var sb = new StringBuilder(testo.length());
        testo.codePoints().forEach(cp -> sb.append(SOSTITUZIONI.computeIfAbsent(cp, PdfDocumento::sostituto)));
        return sb.toString();
    }

    private static String sostituto(int cp) {
        if (cp == '\t' || cp == '\n' || cp == '\r' || Character.isISOControl(cp)) {
            return " ";
        }
        String c = new String(Character.toChars(cp));
        if (codificabile(c)) {
            return c;
        }
        String base = Normalizer.normalize(c, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return !base.isEmpty() && codificabile(base) ? base : "?";
    }

    private static boolean codificabile(String c) {
        synchronized (CONTROLLO) {
            try {
                CONTROLLO.encode(c);
                return true;
            } catch (IllegalArgumentException | IOException e) {
                return false;
            }
        }
    }

    // ------------------------------------------------------------------ formati

    private static DecimalFormat formato(String schema) {
        var f = new DecimalFormat(schema, DecimalFormatSymbols.getInstance(Locale.ITALY));
        f.setRoundingMode(RoundingMode.HALF_UP);
        return f;
    }

    static String importo(BigDecimal v) {
        return v == null ? "" : formato("#,##0.00").format(v);
    }

    static String prezzo(BigDecimal v) {
        return v == null ? "" : formato("#,##0.00######").format(v);
    }

    static String quantita(BigDecimal v) {
        return v == null ? "" : formato("#,##0.######").format(v);
    }

    static String percentuale(BigDecimal v) {
        return v == null ? "" : formato("#,##0.##").format(v);
    }

    static String data(LocalDate d) {
        return d == null ? "" : DATA.format(d);
    }

    private static String nn(String s) {
        return s == null ? "" : s;
    }

    private static boolean pieno(String s) {
        return s != null && !s.isBlank();
    }
}
