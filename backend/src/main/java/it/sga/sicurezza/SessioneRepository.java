package it.sga.sicurezza;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface SessioneRepository extends JpaRepository<Sessione, Long> {

    @Query("""
            select s from Sessione s join fetch s.utente u left join fetch u.accessi
            where s.tokenHash = :hash""")
    Optional<Sessione> perToken(@Param("hash") String tokenHash);

    /** Chiude tutte le sessioni aperte dell'utente. */
    @Modifying
    @Query("""
            update Sessione s set s.revocataIl = :adesso
            where s.utente.id = :utenteId and s.revocataIl is null""")
    int revocaTutte(@Param("utenteId") Long utenteId, @Param("adesso") Instant adesso);

    /** Chiude le sessioni aperte dell'utente tranne quella indicata (es. quella in uso). */
    @Modifying
    @Query("""
            update Sessione s set s.revocataIl = :adesso
            where s.utente.id = :utenteId and s.revocataIl is null and s.id <> :tranneId""")
    int revocaAltre(@Param("utenteId") Long utenteId, @Param("tranneId") Long tranneId,
                    @Param("adesso") Instant adesso);

    @Modifying
    @Query("update Sessione s set s.ultimoUso = :adesso, s.scadeIl = :scadeIl where s.id = :id")
    void rinnova(@Param("id") Long id, @Param("adesso") Instant adesso, @Param("scadeIl") Instant scadeIl);

    /** Elimina le sessioni scadute o chiuse da più di un giorno. */
    @Modifying
    @Query("delete from Sessione s where s.scadeIl < :limite or s.revocataIl < :limite")
    int eliminaVecchie(@Param("limite") Instant limite);
}
