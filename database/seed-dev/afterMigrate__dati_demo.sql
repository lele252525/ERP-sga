-- =============================================================================
-- Dati DEMO - eseguiti SOLO nell'ambiente "dev" (callback Flyway afterMigrate)
-- Script idempotente: può essere rieseguito a ogni avvio senza duplicare dati.
-- =============================================================================

INSERT INTO tenant (id, ragione_sociale, partita_iva, codice_fiscale, regime_fiscale,
                    indirizzo, numero_civico, cap, comune, provincia, nazione, email, pec, telefono, iban)
VALUES ('demo', 'Officine Demo S.r.l.', '01234567897', '01234567897', 'RF01',
        'Via dell''Industria', '10', '20100', 'Milano', 'MI', 'IT',
        'info@officinedemo.example', 'officinedemo@pec.example', '02 1234567', 'IT60X0542811101000000123456')
ON CONFLICT (id) DO NOTHING;

INSERT INTO tenant (id, ragione_sociale, partita_iva, codice_fiscale, regime_fiscale,
                    indirizzo, numero_civico, cap, comune, provincia, nazione)
VALUES ('seconda-azienda', 'Seconda Azienda S.n.c.', '09876543217', '09876543217', 'RF01',
        'Corso Roma', '5', '10100', 'Torino', 'TO', 'IT')
ON CONFLICT (id) DO NOTHING;

SELECT inizializza_tenant('demo');
SELECT inizializza_tenant('seconda-azienda');

-- Articoli
INSERT INTO articolo (tenant_id, codice, descrizione, tipo, unita_misura, prezzo_acquisto, prezzo_vendita, aliquota_iva, scorta_minima)
VALUES
    ('demo', 'MP-LEGNO',   'Tavola in legno di faggio 200x20x2 cm', 'MATERIA_PRIMA',   'PZ', 12.50,   0,   22, 50),
    ('demo', 'MP-VITE',    'Vite autofilettante 4x40 mm',           'MATERIA_PRIMA',   'PZ',  0.05,   0,   22, 2000),
    ('demo', 'MP-COLLA',   'Colla vinilica professionale',          'MATERIA_PRIMA',   'KG',  6.00,   0,   22, 10),
    ('demo', 'MP-VERNICE', 'Vernice trasparente all''acqua',        'MATERIA_PRIMA',   'LT', 14.00,   0,   22, 5),
    ('demo', 'SL-GAMBA',   'Gamba tavolo verniciata',               'SEMILAVORATO',    'PZ',  0,      0,   22, 20),
    ('demo', 'SL-PIANO',   'Piano tavolo 120x80 assemblato',        'SEMILAVORATO',    'PZ',  0,      0,   22, 5),
    ('demo', 'PF-TAVOLO',  'Tavolo in faggio 120x80',               'PRODOTTO_FINITO', 'PZ',  0,    390,   22, 2),
    ('demo', 'SRV-MONT',   'Servizio di montaggio a domicilio',     'SERVIZIO',        'H',   0,     35,   22, 0)
ON CONFLICT (tenant_id, codice) DO NOTHING;

UPDATE articolo SET gestito_a_magazzino = FALSE WHERE tenant_id = 'demo' AND codice = 'SRV-MONT';

-- Categorie degli articoli: macro categorie e categorie
INSERT INTO categoria_articolo (tenant_id, codice, descrizione, ordine)
VALUES
    ('demo', 'MP',      'Materie prime',   10),
    ('demo', 'SL',      'Semilavorati',    20),
    ('demo', 'PF',      'Prodotti finiti', 30),
    ('demo', 'SERVIZI', 'Servizi',         40)
ON CONFLICT (tenant_id, codice) DO NOTHING;

INSERT INTO categoria_articolo (tenant_id, codice, descrizione, padre_id, ordine)
SELECT 'demo', c.codice, c.descrizione, p.id, c.ordine
FROM (VALUES
        ('LEGNO',       'Legno',                'MP', 10),
        ('FERRAMENTA',  'Ferramenta',           'MP', 20),
        ('FINITURE',    'Collanti e vernici',   'MP', 30),
        ('COMP-TAVOLO', 'Componenti per tavoli', 'SL', 10),
        ('TAVOLI',      'Tavoli',               'PF', 10)
     ) AS c (codice, descrizione, padre, ordine)
JOIN categoria_articolo p ON p.tenant_id = 'demo' AND p.codice = c.padre
ON CONFLICT (tenant_id, codice) DO NOTHING;

UPDATE articolo a SET categoria_id = c.id
FROM (VALUES
        ('MP-LEGNO',   'LEGNO'),
        ('MP-VITE',    'FERRAMENTA'),
        ('MP-COLLA',   'FINITURE'),
        ('MP-VERNICE', 'FINITURE'),
        ('SL-GAMBA',   'COMP-TAVOLO'),
        ('SL-PIANO',   'COMP-TAVOLO'),
        ('PF-TAVOLO',  'TAVOLI'),
        ('SRV-MONT',   'SERVIZI')
     ) AS m (articolo, categoria)
JOIN categoria_articolo c ON c.tenant_id = 'demo' AND c.codice = m.categoria
WHERE a.tenant_id = 'demo' AND a.codice = m.articolo AND a.categoria_id IS NULL;

-- Soggetti
INSERT INTO soggetto (tenant_id, tipo, denominazione, partita_iva, codice_fiscale, indirizzo, numero_civico, cap, comune, provincia, codice_destinatario, email)
SELECT 'demo', 'CLIENTE', 'Arredamenti Rossi S.p.A.', '12345678903', '12345678903', 'Via Garibaldi', '22', '00100', 'Roma', 'RM', 'ABC1234', 'acquisti@rossi.example'
WHERE NOT EXISTS (SELECT 1 FROM soggetto WHERE tenant_id = 'demo' AND partita_iva = '12345678903');

INSERT INTO soggetto (tenant_id, tipo, nome, cognome, codice_fiscale, indirizzo, numero_civico, cap, comune, provincia, codice_destinatario, email)
SELECT 'demo', 'CLIENTE', 'Mario', 'Bianchi', 'BNCMRA80A01F205X', 'Via Verdi', '3', '20121', 'Milano', 'MI', '0000000', 'mario.bianchi@example.com'
WHERE NOT EXISTS (SELECT 1 FROM soggetto WHERE tenant_id = 'demo' AND codice_fiscale = 'BNCMRA80A01F205X');

INSERT INTO soggetto (tenant_id, tipo, denominazione, partita_iva, codice_fiscale, indirizzo, numero_civico, cap, comune, provincia, codice_destinatario)
SELECT 'demo', 'FORNITORE', 'Legnami del Nord S.r.l.', '11223344554', '11223344554', 'Via dei Boschi', '1', '38100', 'Trento', 'TN', 'XYZ9876'
WHERE NOT EXISTS (SELECT 1 FROM soggetto WHERE tenant_id = 'demo' AND partita_iva = '11223344554');

-- Distinte base (multilivello: tavolo -> piano + gambe -> materie prime)
INSERT INTO distinta_base (tenant_id, articolo_id, versione, descrizione)
SELECT 'demo', a.id, 1, 'Ciclo standard ' || a.codice
FROM articolo a
WHERE a.tenant_id = 'demo' AND a.codice IN ('PF-TAVOLO', 'SL-PIANO', 'SL-GAMBA')
ON CONFLICT (tenant_id, articolo_id, versione) DO NOTHING;

INSERT INTO distinta_base_riga (tenant_id, distinta_id, componente_id, posizione, quantita, scarto_percentuale)
SELECT 'demo', d.id, c.id, r.posizione, r.quantita, r.scarto
FROM (VALUES
        ('PF-TAVOLO', 'SL-PIANO',   10, 1.0,   0.0),
        ('PF-TAVOLO', 'SL-GAMBA',   20, 4.0,   0.0),
        ('PF-TAVOLO', 'MP-VITE',    30, 16.0,  5.0),
        ('SL-PIANO',  'MP-LEGNO',   10, 4.0,  10.0),
        ('SL-PIANO',  'MP-COLLA',   20, 0.3,   0.0),
        ('SL-PIANO',  'MP-VERNICE', 30, 0.5,   0.0),
        ('SL-GAMBA',  'MP-LEGNO',   10, 0.5,  10.0),
        ('SL-GAMBA',  'MP-VERNICE', 20, 0.1,   0.0)
     ) AS r(padre, componente, posizione, quantita, scarto)
JOIN articolo p ON p.tenant_id = 'demo' AND p.codice = r.padre
JOIN distinta_base d ON d.tenant_id = 'demo' AND d.articolo_id = p.id AND d.versione = 1
JOIN articolo c ON c.tenant_id = 'demo' AND c.codice = r.componente
WHERE NOT EXISTS (SELECT 1 FROM distinta_base_riga x WHERE x.distinta_id = d.id AND x.componente_id = c.id);

-- Giacenze iniziali
INSERT INTO movimento_magazzino (tenant_id, data, articolo_id, deposito_id, tipo, causale, quantita, costo_unitario, riferimento)
SELECT 'demo', date_trunc('year', current_date)::date, a.id, dep.id, 'CARICO', 'GIACENZA_INIZIALE', g.quantita, a.prezzo_acquisto, 'Giacenza iniziale demo'
FROM (VALUES ('MP-LEGNO', 120), ('MP-VITE', 5000), ('MP-COLLA', 8), ('MP-VERNICE', 20), ('PF-TAVOLO', 3)) AS g(codice, quantita)
JOIN articolo a ON a.tenant_id = 'demo' AND a.codice = g.codice
JOIN deposito dep ON dep.tenant_id = 'demo' AND dep.predefinito
WHERE NOT EXISTS (SELECT 1 FROM movimento_magazzino m WHERE m.tenant_id = 'demo' AND m.causale = 'GIACENZA_INIZIALE' AND m.articolo_id = a.id);

-- Anagrafica dei processi
INSERT INTO processo (tenant_id, codice, descrizione, reparto, esterno, costo_orario, costo_pezzo)
VALUES
    ('demo', 'TAGLIO',   'Taglio a misura',              'Falegnameria', FALSE, 38.00,  0),
    ('demo', 'FORATURA', 'Foratura e fresatura',          'Falegnameria', FALSE, 35.00,  0),
    ('demo', 'INCOLL',   'Incollaggio e pressatura',      'Assemblaggio', FALSE, 32.00,  0),
    ('demo', 'VERNIC',   'Verniciatura a spruzzo',        'Verniciatura', FALSE, 42.00,  0),
    ('demo', 'MONTAGGIO','Montaggio finale e collaudo',   'Assemblaggio', FALSE, 30.00,  0),
    ('demo', 'LACC-EST', 'Laccatura presso terzista',     'Terzisti',     TRUE,   0,    18.00)
ON CONFLICT (tenant_id, codice) DO NOTHING;

-- Lotto standard delle distinte demo (solo alla prima creazione del ciclo)
UPDATE distinta_base d SET lotto_standard = l.lotto
FROM (VALUES ('PF-TAVOLO', 10), ('SL-PIANO', 10), ('SL-GAMBA', 40)) AS l(codice, lotto)
JOIN articolo a ON a.tenant_id = 'demo' AND a.codice = l.codice
WHERE d.tenant_id = 'demo' AND d.articolo_id = a.id AND d.versione = 1
  AND NOT EXISTS (SELECT 1 FROM distinta_base_fase f WHERE f.distinta_id = d.id);

-- Cicli di lavorazione (tempi in minuti: attrezzaggio per lotto, ciclo per pezzo)
INSERT INTO distinta_base_fase (tenant_id, distinta_id, processo_id, posizione, tempo_attrezzaggio, tempo_ciclo)
SELECT 'demo', d.id, p.id, f.posizione, f.attrezzaggio, f.ciclo
FROM (VALUES
        ('SL-GAMBA',  'TAGLIO',    10, 15,  3.0),
        ('SL-GAMBA',  'FORATURA',  20, 10,  1.5),
        ('SL-GAMBA',  'VERNIC',    30, 20,  4.0),
        ('SL-PIANO',  'TAGLIO',    10, 15, 12.0),
        ('SL-PIANO',  'INCOLL',    20, 10, 25.0),
        ('SL-PIANO',  'VERNIC',    30, 20, 15.0),
        ('PF-TAVOLO', 'FORATURA',  10, 10,  5.0),
        ('PF-TAVOLO', 'MONTAGGIO', 20,  5, 20.0)
     ) AS f(articolo, processo, posizione, attrezzaggio, ciclo)
JOIN articolo a ON a.tenant_id = 'demo' AND a.codice = f.articolo
JOIN distinta_base d ON d.tenant_id = 'demo' AND d.articolo_id = a.id AND d.versione = 1
JOIN processo p ON p.tenant_id = 'demo' AND p.codice = f.processo
WHERE NOT EXISTS (SELECT 1 FROM distinta_base_fase x WHERE x.distinta_id = d.id AND x.posizione = f.posizione);

-- Le distinte demo nascono in bozza (righe e fasi si inseriscono solo in bozza) e poi si rilasciano
UPDATE distinta_base d SET stato = 'RILASCIATA', rilasciata_il = now(), rilasciata_da = 'sistema'
FROM articolo a
WHERE d.tenant_id = 'demo' AND a.tenant_id = d.tenant_id AND a.id = d.articolo_id AND d.versione = 1
  AND d.stato = 'BOZZA' AND a.codice IN ('PF-TAVOLO', 'SL-PIANO', 'SL-GAMBA')
  AND NOT EXISTS (SELECT 1 FROM distinta_base x
                  WHERE x.tenant_id = d.tenant_id AND x.articolo_id = d.articolo_id AND x.stato <> 'BOZZA');

-- =============================================================================
-- Vendite demo: un'offerta inviata e un ordine aperto per Arredamenti Rossi
-- (numerati nell'anno corrente; i numeratori si allineano per i documenti successivi)
-- =============================================================================
INSERT INTO offerta (tenant_id, anno, numero, data, cliente_id, stato, valida_fino, riferimento_cliente,
                     termini_consegna, created_by, updated_by)
SELECT 'demo', EXTRACT(YEAR FROM current_date)::int, 1, current_date, s.id, 'INVIATA', current_date + 30,
       'Richiesta del ' || to_char(current_date, 'DD/MM/YYYY'), 'Consegna in 3 settimane', 'sistema', 'sistema'
FROM soggetto s
WHERE s.tenant_id = 'demo' AND s.partita_iva = '12345678903'
ON CONFLICT (tenant_id, anno, numero) DO NOTHING;

INSERT INTO offerta_riga (tenant_id, offerta_id, numero_linea, articolo_id, codice_articolo, descrizione, quantita,
                          unita_misura, prezzo_unitario, sconto_percentuale, aliquota_iva, prezzo_totale)
SELECT 'demo', o.id, r.linea, a.id, a.codice, a.descrizione, r.quantita, a.unita_misura, a.prezzo_vendita, r.sconto, 22,
       round(r.quantita * a.prezzo_vendita * (1 - r.sconto / 100), 2)
FROM (VALUES (1, 'PF-TAVOLO', 4, 5.0), (2, 'SRV-MONT', 3, 0.0)) AS r(linea, codice, quantita, sconto)
JOIN articolo a ON a.tenant_id = 'demo' AND a.codice = r.codice
JOIN offerta o ON o.tenant_id = 'demo' AND o.anno = EXTRACT(YEAR FROM current_date)::int AND o.numero = 1
WHERE NOT EXISTS (SELECT 1 FROM offerta_riga x WHERE x.offerta_id = o.id);

INSERT INTO ordine_cliente (tenant_id, anno, numero, data, cliente_id, stato, riferimento_cliente,
                            data_riferimento_cliente, data_consegna, created_by, updated_by)
SELECT 'demo', EXTRACT(YEAR FROM current_date)::int, 1, current_date, s.id, 'APERTO', 'ODA 2026/118',
       current_date, current_date + 14, 'sistema', 'sistema'
FROM soggetto s
WHERE s.tenant_id = 'demo' AND s.partita_iva = '12345678903'
ON CONFLICT (tenant_id, anno, numero) DO NOTHING;

INSERT INTO ordine_cliente_riga (tenant_id, ordine_id, numero_linea, articolo_id, codice_articolo, descrizione, quantita,
                                 unita_misura, prezzo_unitario, sconto_percentuale, aliquota_iva, prezzo_totale)
SELECT 'demo', o.id, r.linea, a.id, a.codice, a.descrizione, r.quantita, a.unita_misura, a.prezzo_vendita, 0, 22,
       round(r.quantita * a.prezzo_vendita, 2)
FROM (VALUES (1, 'PF-TAVOLO', 2), (2, 'SRV-MONT', 2)) AS r(linea, codice, quantita)
JOIN articolo a ON a.tenant_id = 'demo' AND a.codice = r.codice
JOIN ordine_cliente o ON o.tenant_id = 'demo' AND o.anno = EXTRACT(YEAR FROM current_date)::int AND o.numero = 1
WHERE NOT EXISTS (SELECT 1 FROM ordine_cliente_riga x WHERE x.ordine_id = o.id);

-- Totali di testata (tutte le righe demo sono al 22%)
UPDATE offerta o
SET imponibile_totale = t.imponibile, iva_totale = round(t.imponibile * 0.22, 2),
    totale = t.imponibile + round(t.imponibile * 0.22, 2)
FROM (SELECT offerta_id, sum(prezzo_totale) AS imponibile FROM offerta_riga WHERE tenant_id = 'demo' GROUP BY offerta_id) t
WHERE o.id = t.offerta_id AND o.tenant_id = 'demo' AND o.totale = 0;

UPDATE ordine_cliente o
SET imponibile_totale = t.imponibile, iva_totale = round(t.imponibile * 0.22, 2),
    totale = t.imponibile + round(t.imponibile * 0.22, 2)
FROM (SELECT ordine_id, sum(prezzo_totale) AS imponibile FROM ordine_cliente_riga WHERE tenant_id = 'demo' GROUP BY ordine_id) t
WHERE o.id = t.ordine_id AND o.tenant_id = 'demo' AND o.totale = 0;

-- Impegno di magazzino del residuo dell'ordine demo (l'applicazione lo registra da sé per gli ordini nuovi)
INSERT INTO impegno (tenant_id, articolo_id, deposito_id, quantita, fonte_tipo, fonte_id, fonte_riga_id,
                     data_prevista, riferimento)
SELECT r.tenant_id, r.articolo_id, coalesce(o.deposito_id, d.id), r.quantita - r.quantita_evasa,
       'ORDINE_CLIENTE', o.id, r.id, coalesce(r.data_consegna, o.data_consegna),
       'Ordine cliente ' || o.numero || '/' || o.anno
FROM ordine_cliente_riga r
JOIN ordine_cliente o ON o.tenant_id = r.tenant_id AND o.id = r.ordine_id
JOIN articolo a ON a.tenant_id = r.tenant_id AND a.id = r.articolo_id
JOIN deposito d ON d.tenant_id = r.tenant_id AND d.predefinito
WHERE r.tenant_id = 'demo' AND o.stato IN ('APERTO', 'PARZIALE') AND NOT r.chiusa
  AND r.quantita > r.quantita_evasa AND a.gestito_a_magazzino
ON CONFLICT (tenant_id, fonte_tipo, fonte_riga_id) DO NOTHING;

INSERT INTO numeratore (tenant_id, tipo, anno, ultimo_numero)
SELECT 'demo', n.tipo, EXTRACT(YEAR FROM current_date)::int, 1
FROM (VALUES ('OFFERTA'), ('ORDINE_CLIENTE')) AS n(tipo)
ON CONFLICT (tenant_id, tipo, anno) DO UPDATE SET ultimo_numero = GREATEST(numeratore.ultimo_numero, 1);

-- =============================================================================
-- Utenti demo (solo sviluppo): password per tutti "SgaDemo2026", nessun cambio obbligatorio.
-- admin = super-amministratore; gli altri uno per ruolo sull'azienda "demo";
-- "amministrazione" vede anche "seconda-azienda" in sola lettura (prova del cambio azienda).
-- =============================================================================
INSERT INTO utente (username, nome, cognome, password_hash, super_amministratore, deve_cambiare_password,
                    created_by, updated_by)
VALUES
    ('admin',           'Amministratore', 'di sistema',  '{bcrypt}$2a$10$E4OkhI1S6W5fHiDxBpynDugIRLDesnqQx/5LCQus5qKu8xySs.vAS', TRUE,  FALSE, 'sistema', 'sistema'),
    ('amministratore',  'Anna',           'Amministra',  '{bcrypt}$2a$10$E4OkhI1S6W5fHiDxBpynDugIRLDesnqQx/5LCQus5qKu8xySs.vAS', FALSE, FALSE, 'sistema', 'sistema'),
    ('amministrazione', 'Carlo',          'Contabile',   '{bcrypt}$2a$10$E4OkhI1S6W5fHiDxBpynDugIRLDesnqQx/5LCQus5qKu8xySs.vAS', FALSE, FALSE, 'sistema', 'sistema'),
    ('commerciale',     'Marta',          'Vendite',     '{bcrypt}$2a$10$E4OkhI1S6W5fHiDxBpynDugIRLDesnqQx/5LCQus5qKu8xySs.vAS', FALSE, FALSE, 'sistema', 'sistema'),
    ('produzione',      'Paolo',          'Reparto',     '{bcrypt}$2a$10$E4OkhI1S6W5fHiDxBpynDugIRLDesnqQx/5LCQus5qKu8xySs.vAS', FALSE, FALSE, 'sistema', 'sistema'),
    ('lettura',         'Laura',          'Consulta',    '{bcrypt}$2a$10$E4OkhI1S6W5fHiDxBpynDugIRLDesnqQx/5LCQus5qKu8xySs.vAS', FALSE, FALSE, 'sistema', 'sistema')
ON CONFLICT (username) DO NOTHING;

INSERT INTO utente_azienda (utente_id, tenant_id, ruolo)
SELECT u.id, v.tenant_id, v.ruolo
FROM (VALUES
        ('amministratore',  'demo',            'AMMINISTRATORE'),
        ('amministrazione', 'demo',            'AMMINISTRAZIONE'),
        ('amministrazione', 'seconda-azienda', 'LETTURA'),
        ('commerciale',     'demo',            'COMMERCIALE'),
        ('produzione',      'demo',            'PRODUZIONE'),
        ('lettura',         'demo',            'LETTURA')
     ) AS v (username, tenant_id, ruolo)
JOIN utente u ON u.username = v.username
ON CONFLICT (utente_id, tenant_id) DO NOTHING;
