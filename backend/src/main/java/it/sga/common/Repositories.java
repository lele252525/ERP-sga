package it.sga.common;

import org.springframework.data.jpa.repository.JpaRepository;

/** Helper per il caricamento sicuro delle entità di tenant. */
public final class Repositories {

    private Repositories() {
    }

    /**
     * Carica un'entità per id verificando che appartenga al tenant corrente;
     * in caso contrario si comporta come se non esistesse (404).
     */
    public static <T extends TenantOwnedEntity> T trova(JpaRepository<T, Long> repository, Long id, String entita) {
        if (id == null) {
            throw new BusinessException(entita + ": identificativo mancante");
        }
        return repository.findById(id)
                .filter(TenantOwnedEntity::isDelTenantCorrente)
                .orElseThrow(() -> NotFoundException.of(entita, id));
    }
}
