package it.sga.produzione;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface OrdineProduzioneRepository
        extends JpaRepository<OrdineProduzione, Long>, JpaSpecificationExecutor<OrdineProduzione> {
}
