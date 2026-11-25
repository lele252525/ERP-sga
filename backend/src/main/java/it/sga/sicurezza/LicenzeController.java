package it.sga.sicurezza;

import it.sga.sicurezza.Licenze.Licenza;
import it.sga.sicurezza.Licenze.ModificaLicenza;
import it.sga.tenant.TenantContext;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Moduli attivi per azienda: il super-amministratore li gestisce, l'azienda li consulta.
 */
@RestController
public class LicenzeController {

    private final Licenze licenze;

    public LicenzeController(Licenze licenze) {
        this.licenze = licenze;
    }

    @GetMapping("/api/admin/tenants/{id}/moduli")
    public List<Licenza> moduli(@PathVariable String id) {
        return licenze.elenco(id);
    }

    /** Aggiorna solo i moduli elencati; gli altri restano come sono. */
    @PutMapping("/api/admin/tenants/{id}/moduli")
    public List<Licenza> aggiorna(@PathVariable String id, @RequestBody List<@Valid ModificaLicenza> modifiche) {
        return licenze.aggiorna(id, modifiche);
    }

    /** Moduli dell'azienda su cui si sta operando, con lo stato della licenza. */
    @GetMapping("/api/azienda/moduli")
    public List<Licenza> moduliAzienda() {
        return licenze.elenco(TenantContext.require());
    }
}
