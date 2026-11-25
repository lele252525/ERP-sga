package it.sga.tenant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Dati di un tenant / profilo azienda. */
public record TenantDto(
        @Pattern(regexp = "^[a-z0-9][a-z0-9_-]{1,49}$", message = "solo minuscole, numeri, '-' e '_' (2-50 caratteri)")
        String id,
        @NotBlank @Size(max = 200) String ragioneSociale,
        @Pattern(regexp = "^$|^\\d{11}$", message = "la partita IVA deve avere 11 cifre") String partitaIva,
        @Size(max = 16) String codiceFiscale,
        @Pattern(regexp = "^RF(0[1-9]|1[0-9]|2[0-8])$", message = "regime fiscale non valido (RF01..RF28)") String regimeFiscale,
        @Size(max = 200) String indirizzo,
        @Size(max = 10) String numeroCivico,
        @Pattern(regexp = "^$|^\\d{5}$", message = "CAP di 5 cifre") String cap,
        @Size(max = 100) String comune,
        @Pattern(regexp = "^$|^[A-Z]{2}$", message = "sigla provincia di 2 lettere maiuscole") String provincia,
        @Pattern(regexp = "^[A-Z]{2}$", message = "codice nazione ISO di 2 lettere") String nazione,
        @Size(max = 200) String email,
        @Size(max = 200) String pec,
        @Size(max = 50) String telefono,
        @Size(max = 34) String iban,
        Boolean attivo,
        /** Costo dei materiali nei calcoli delle distinte; se assente in modifica resta invariato. */
        PoliticaCosto politicaCosto
) {

    public static TenantDto from(Tenant t) {
        return new TenantDto(t.getId(), t.getRagioneSociale(), t.getPartitaIva(), t.getCodiceFiscale(),
                t.getRegimeFiscale(), t.getIndirizzo(), t.getNumeroCivico(), t.getCap(), t.getComune(),
                t.getProvincia(), t.getNazione(), t.getEmail(), t.getPec(), t.getTelefono(), t.getIban(), t.isAttivo(), t.getPoliticaCosto());
    }

    void applyTo(Tenant t) {
        t.setRagioneSociale(ragioneSociale);
        t.setPartitaIva(vuotoANull(partitaIva));
        t.setCodiceFiscale(vuotoANull(codiceFiscale));
        t.setRegimeFiscale(regimeFiscale == null ? "RF01" : regimeFiscale);
        t.setIndirizzo(indirizzo);
        t.setNumeroCivico(numeroCivico);
        t.setCap(vuotoANull(cap));
        t.setComune(comune);
        t.setProvincia(vuotoANull(provincia));
        t.setNazione(nazione == null ? "IT" : nazione);
        t.setEmail(email);
        t.setPec(pec);
        t.setTelefono(telefono);
        t.setIban(vuotoANull(iban));
        if (attivo != null) {
            t.setAttivo(attivo);
        }
        if (politicaCosto != null) {
            t.setPoliticaCosto(politicaCosto);
        }
    }

    private static String vuotoANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
