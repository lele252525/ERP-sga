package it.sga.tenant;

import it.sga.common.BusinessException;
import it.sga.common.NotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
public class TenantService {

    private final TenantRepository repository;
    private final JdbcTemplate jdbc;

    public TenantService(TenantRepository repository, JdbcTemplate jdbc) {
        this.repository = repository;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<TenantDto> elenco() {
        return repository.findAllByOrderByRagioneSocialeAsc().stream().map(TenantDto::from).toList();
    }

    /**
     * Crea un nuovo tenant e lo inizializza (deposito principale + piano dei conti)
     * tramite la funzione SQL {@code inizializza_tenant}.
     */
    @Transactional
    public TenantDto crea(TenantDto dto) {
        BusinessException.check(dto.id() != null && !dto.id().isBlank(), "Il codice dell'azienda è obbligatorio");
        BusinessException.check(!repository.existsById(dto.id()), "Esiste già un'azienda con codice " + dto.id());
        validaPartitaIva(dto);
        var tenant = new Tenant();
        tenant.setId(dto.id());
        dto.applyTo(tenant);
        repository.saveAndFlush(tenant);
        jdbc.queryForList("SELECT inizializza_tenant(?)", tenant.getId());
        log.info("Creato e inizializzato il tenant {}", tenant.getId());
        return TenantDto.from(tenant);
    }

    @Transactional
    public TenantDto aggiorna(String id, TenantDto dto) {
        var tenant = repository.findById(id).orElseThrow(() -> NotFoundException.of("Azienda", id));
        validaPartitaIva(dto);
        dto.applyTo(tenant);
        return TenantDto.from(tenant);
    }

    @Transactional(readOnly = true)
    public Tenant corrente() {
        String id = TenantContext.require();
        return repository.findById(id).orElseThrow(() -> NotFoundException.of("Azienda", id));
    }

    /** La partita IVA si controlla già al salvataggio (cifra di controllo), non solo all'emissione delle fatture. */
    private static void validaPartitaIva(TenantDto dto) {
        var piva = dto.partitaIva();
        BusinessException.check(piva == null || piva.isBlank() || it.sga.anagrafiche.PartitaIva.valida(piva),
                "La partita IVA " + piva + " non è valida: controlla le cifre");
    }
}
