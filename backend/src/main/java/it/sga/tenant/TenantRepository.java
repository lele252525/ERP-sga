package it.sga.tenant;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TenantRepository extends JpaRepository<Tenant, String> {

    boolean existsByIdAndAttivoTrue(String id);

    List<Tenant> findAllByOrderByRagioneSocialeAsc();
}
