package it.sga.anagrafiche;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SoggettoDto(
        Long id,
        @NotNull TipoSoggetto tipo,
        @Size(max = 200) String denominazione,
        @Size(max = 100) String nome,
        @Size(max = 100) String cognome,
        @Size(max = 28) String partitaIva,
        @Pattern(regexp = "^$|^[A-Za-z0-9]{11,16}$", message = "codice fiscale non valido") String codiceFiscale,
        @Size(max = 200) String indirizzo,
        @Size(max = 10) String numeroCivico,
        @Size(max = 5) String cap,
        @Size(max = 100) String comune,
        @Pattern(regexp = "^$|^[A-Za-z]{2}$", message = "sigla provincia di 2 lettere") String provincia,
        @Pattern(regexp = "^$|^[A-Za-z]{2}$", message = "codice nazione ISO di 2 lettere") String nazione,
        @Pattern(regexp = "^$|^[A-Za-z0-9]{6,7}$", message = "codice destinatario SDI di 7 caratteri (6 per la PA)") String codiceDestinatario,
        @Size(max = 200) String pec,
        @Size(max = 200) String email,
        @Size(max = 50) String telefono,
        @Size(max = 34) String iban,
        Boolean attivo,
        String note,
        String nomeVisualizzato
) {

    public static SoggettoDto from(Soggetto s) {
        return new SoggettoDto(s.getId(), s.getTipo(), s.getDenominazione(), s.getNome(), s.getCognome(),
                s.getPartitaIva(), s.getCodiceFiscale(), s.getIndirizzo(), s.getNumeroCivico(), s.getCap(),
                s.getComune(), s.getProvincia(), s.getNazione(), s.getCodiceDestinatario(), s.getPec(),
                s.getEmail(), s.getTelefono(), s.getIban(), s.isAttivo(), s.getNote(), s.getNomeVisualizzato());
    }

    void applyTo(Soggetto s) {
        s.setTipo(tipo);
        s.setDenominazione(pulisci(denominazione));
        s.setNome(pulisci(nome));
        s.setCognome(pulisci(cognome));
        s.setPartitaIva(partitaIva(partitaIva, nazione));
        s.setCodiceFiscale(maiuscolo(codiceFiscale));
        s.setIndirizzo(pulisci(indirizzo));
        s.setNumeroCivico(pulisci(numeroCivico));
        s.setCap(pulisci(cap));
        s.setComune(pulisci(comune));
        s.setProvincia(maiuscolo(provincia));
        s.setNazione(nazione == null || nazione.isBlank() ? "IT" : nazione.trim().toUpperCase());
        s.setCodiceDestinatario(codiceDestinatario == null || codiceDestinatario.isBlank()
                ? "0000000" : codiceDestinatario.trim().toUpperCase());
        s.setPec(pulisci(pec));
        s.setEmail(pulisci(email));
        s.setTelefono(pulisci(telefono));
        s.setIban(maiuscolo(iban));
        s.setAttivo(attivo == null || attivo);
        s.setNote(note);
    }

    /** Toglie spazi e, per i soggetti italiani, il prefisso "IT" scritto davanti alla partita IVA. */
    private static String partitaIva(String v, String nazione) {
        if (v == null || v.isBlank()) return null;
        var p = v.replace(" ", "").toUpperCase();
        boolean italiano = nazione == null || nazione.isBlank() || "IT".equalsIgnoreCase(nazione.trim());
        return italiano && p.startsWith("IT") ? p.substring(2) : p;
    }

    private static String pulisci(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    private static String maiuscolo(String v) {
        return v == null || v.isBlank() ? null : v.trim().toUpperCase().replace(" ", "");
    }
}
