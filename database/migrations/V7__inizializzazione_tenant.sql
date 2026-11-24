-- =============================================================================
-- V7 - Procedura di inizializzazione di un nuovo tenant
-- -----------------------------------------------------------------------------
-- Crea i dati minimi indispensabili per operare:
--   - deposito principale
--   - piano dei conti semplificato con i conti "di sistema"
-- Viene invocata dal backend alla creazione di un tenant
-- (POST /api/admin/tenants) ed è idempotente.
-- =============================================================================

CREATE OR REPLACE FUNCTION inizializza_tenant(p_tenant VARCHAR) RETURNS VOID
LANGUAGE plpgsql AS
$$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM tenant WHERE id = p_tenant) THEN
        RAISE EXCEPTION 'Tenant % inesistente', p_tenant;
    END IF;

    -- Deposito principale
    INSERT INTO deposito (tenant_id, codice, descrizione, predefinito)
    VALUES (p_tenant, 'PRINC', 'Magazzino principale', TRUE)
    ON CONFLICT (tenant_id, codice) DO NOTHING;

    -- Piano dei conti semplificato
    INSERT INTO conto (tenant_id, codice, descrizione, tipo, liquidita, ruolo_sistema)
    VALUES
        -- Attività
        (p_tenant, '1.01', 'Cassa',                             'ATTIVITA',         TRUE,  'CASSA'),
        (p_tenant, '1.02', 'Banca c/c',                         'ATTIVITA',         TRUE,  'BANCA'),
        (p_tenant, '1.10', 'Crediti verso clienti',             'ATTIVITA',         FALSE, 'CREDITI_CLIENTI'),
        (p_tenant, '1.20', 'IVA a credito',                     'ATTIVITA',         FALSE, 'IVA_CREDITO'),
        (p_tenant, '1.30', 'Rimanenze di magazzino',            'ATTIVITA',         FALSE, NULL),
        (p_tenant, '1.40', 'Immobilizzazioni materiali',        'ATTIVITA',         FALSE, NULL),
        (p_tenant, '1.90', 'Altri crediti',                     'ATTIVITA',         FALSE, NULL),
        -- Passività
        (p_tenant, '2.01', 'Debiti verso fornitori',            'PASSIVITA',        FALSE, 'DEBITI_FORNITORI'),
        (p_tenant, '2.10', 'IVA a debito',                      'PASSIVITA',        FALSE, 'IVA_DEBITO'),
        (p_tenant, '2.20', 'Erario c/IVA',                      'PASSIVITA',        FALSE, 'ERARIO_IVA'),
        (p_tenant, '2.30', 'Debiti tributari',                  'PASSIVITA',        FALSE, NULL),
        (p_tenant, '2.40', 'Debiti verso dipendenti',           'PASSIVITA',        FALSE, NULL),
        (p_tenant, '2.50', 'Finanziamenti passivi',             'PASSIVITA',        FALSE, NULL),
        (p_tenant, '2.90', 'Altri debiti',                      'PASSIVITA',        FALSE, NULL),
        -- Patrimonio netto
        (p_tenant, '3.01', 'Capitale sociale',                  'PATRIMONIO_NETTO', FALSE, NULL),
        (p_tenant, '3.02', 'Utili (perdite) portati a nuovo',   'PATRIMONIO_NETTO', FALSE, NULL),
        -- Costi
        (p_tenant, '4.01', 'Acquisti materie prime e merci',    'COSTO',            FALSE, 'COSTI_ACQUISTI'),
        (p_tenant, '4.10', 'Costi per servizi',                 'COSTO',            FALSE, NULL),
        (p_tenant, '4.20', 'Affitti e locazioni',               'COSTO',            FALSE, NULL),
        (p_tenant, '4.30', 'Utenze',                            'COSTO',            FALSE, NULL),
        (p_tenant, '4.40', 'Costi del personale',               'COSTO',            FALSE, NULL),
        (p_tenant, '4.50', 'Oneri bancari',                     'COSTO',            FALSE, NULL),
        (p_tenant, '4.90', 'Altri costi di gestione',           'COSTO',            FALSE, NULL),
        -- Ricavi
        (p_tenant, '5.01', 'Ricavi delle vendite',              'RICAVO',           FALSE, 'RICAVI_VENDITE'),
        (p_tenant, '5.02', 'Ricavi per prestazioni di servizi', 'RICAVO',           FALSE, NULL),
        (p_tenant, '5.90', 'Altri ricavi e proventi',           'RICAVO',           FALSE, NULL)
    ON CONFLICT (tenant_id, codice) DO NOTHING;
END;
$$;
