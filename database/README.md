# Database (PostgreSQL 18)

## Struttura

| Cartella       | Contenuto                                                                 |
|----------------|---------------------------------------------------------------------------|
| `migrations/`  | Script **Flyway** versionati (`V<n>__descrizione.sql`): unica fonte dello schema |
| `seed-dev/`    | Dati demo, eseguiti **solo** nell'ambiente `dev` (callback `afterMigrate`)  |
| `init/`        | Script eseguiti da Docker alla prima creazione del volume (crea `sga_test`) |

Il backend copia `migrations/` e `seed-dev/` nel proprio classpath in fase di build
(vedi `backend/pom.xml`), quindi **lo schema si crea/aggiorna da solo all'avvio del backend**.

## Avvio rapido

```bash
cd database
docker compose up -d
```

| Ambiente | Database   | Utente / password                  |
|----------|------------|------------------------------------|
| dev      | `sga_dev`  | `sga` / `sga`                      |
| test     | `sga_test` | `sga` / `sga`                      |
| prod     | da variabili d'ambiente `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` |

## Multi-tenant

- Ogni tabella di dominio ha la colonna `tenant_id` (FK verso `tenant`).
- Le chiavi esterne sono **composte** `(tenant_id, id)`: il database stesso impedisce
  che una fattura del tenant A punti a un cliente del tenant B.
- Un nuovo tenant si inizializza con `SELECT inizializza_tenant('codice');`
  (deposito principale + piano dei conti), chiamata in automatico dal backend.

## Regole per nuove migrazioni

1. Non modificare mai una migrazione già applicata: crearne una nuova `V8__...sql`.
2. Ogni nuova tabella di dominio deve avere `tenant_id`, `UNIQUE (tenant_id, id)`
   e FK composte verso le altre tabelle.
