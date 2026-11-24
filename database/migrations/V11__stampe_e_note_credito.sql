-- =============================================================================
-- V11 - Stampe PDF e riferimento delle note di credito
-- -----------------------------------------------------------------------------
-- 1. Logo dell'azienda stampato su offerte, ordini, DDT e fatture di cortesia.
--    Sta in una tabella a parte per non caricarlo con i dati dell'azienda.
-- 2. Fattura collegata alle note di credito/debito (DatiFattureCollegate nell'XML):
--    o una fattura del gestionale (fattura_collegata_id) o una fattura precedente
--    all'avvio, indicata con numero e data.
-- =============================================================================

CREATE TABLE azienda_logo (
    tenant_id    VARCHAR(50)  PRIMARY KEY REFERENCES tenant (id) ON DELETE CASCADE,
    contenuto    BYTEA        NOT NULL,
    tipo         VARCHAR(20)  NOT NULL,
    larghezza    INT          NOT NULL,
    altezza      INT          NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_by   VARCHAR(100),
    CONSTRAINT ck_azienda_logo_tipo CHECK (tipo IN ('image/png', 'image/jpeg')),
    CONSTRAINT ck_azienda_logo_dimensione CHECK (octet_length(contenuto) <= 1048576)
);

COMMENT ON TABLE azienda_logo IS 'Logo dell''azienda (PNG o JPEG, max 1 MB) per le stampe PDF';

ALTER TABLE fattura
    ADD COLUMN fattura_collegata_id     BIGINT,
    ADD COLUMN fattura_collegata_numero VARCHAR(20),
    ADD COLUMN fattura_collegata_data   DATE,
    ADD CONSTRAINT fk_fattura_collegata FOREIGN KEY (tenant_id, fattura_collegata_id) REFERENCES fattura (tenant_id, id),
    ADD CONSTRAINT ck_fattura_collegata CHECK ((fattura_collegata_numero IS NULL) = (fattura_collegata_data IS NULL)),
    ADD CONSTRAINT ck_fattura_collegata_tipo CHECK (fattura_collegata_numero IS NULL OR tipo_documento IN ('TD04', 'TD05'));

CREATE INDEX ix_fattura_collegata ON fattura (fattura_collegata_id) WHERE fattura_collegata_id IS NOT NULL;
