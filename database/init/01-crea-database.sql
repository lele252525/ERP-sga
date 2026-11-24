-- Eseguito automaticamente da Docker solo alla PRIMA creazione del volume.
-- Il database "sga_dev" è creato dalla variabile POSTGRES_DB;
-- qui creiamo il database per i test automatici.
-- Lo schema NON va creato qui: lo gestisce Flyway all'avvio del backend
-- usando gli script in database/migrations.

CREATE DATABASE sga_test OWNER sga;
