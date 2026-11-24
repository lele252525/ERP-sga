package it.sga.common;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "numeratore")
public class Numeratore extends TenantOwnedEntity {

    @Column(nullable = false)
    private String tipo;

    @Column(nullable = false)
    private Integer anno;

    @Column(name = "ultimo_numero", nullable = false)
    private Integer ultimoNumero = 0;

    @Version
    private Integer version;
}
