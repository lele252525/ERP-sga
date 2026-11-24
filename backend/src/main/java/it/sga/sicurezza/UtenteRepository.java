package it.sga.sicurezza;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UtenteRepository extends JpaRepository<Utente, Long> {

    @EntityGraph(attributePaths = "accessi")
    Optional<Utente> findByUsername(String username);

    boolean existsByUsername(String username);

    @EntityGraph(attributePaths = "accessi")
    @Query("select u from Utente u where u.id = :id")
    Optional<Utente> conAccessi(@Param("id") Long id);

    @EntityGraph(attributePaths = "accessi")
    @Query("select u from Utente u order by u.username")
    List<Utente> tuttiConAccessi();

    /** Utenti abilitati a un'azienda (i super-amministratori solo se abilitati esplicitamente). */
    @EntityGraph(attributePaths = "accessi")
    @Query("""
            select distinct u from Utente u join u.accessi a
            where a.tenantId = :tenantId
            order by u.username""")
    List<Utente> abilitatiA(@Param("tenantId") String tenantId);

    @Query("""
            select count(distinct u) from Utente u join u.accessi a
            where a.tenantId = :tenantId and a.ruolo = it.sga.sicurezza.Ruolo.AMMINISTRATORE
              and u.attivo = true and u.id <> :esclusoId""")
    long altriAmministratoriAttivi(@Param("tenantId") String tenantId, @Param("esclusoId") Long esclusoId);

    @Query("select count(u) from Utente u where u.superAmministratore = true and u.attivo = true and u.id <> :esclusoId")
    long altriSuperAmministratoriAttivi(@Param("esclusoId") Long esclusoId);
}
