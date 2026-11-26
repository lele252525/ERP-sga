# Progettazione del nuovo ERP

Documentazione di analisi e progettazione per estendere SGA ai sette moduli del
[Master Plan ERP v1.0](../masterplan_erp_v1.0.html): Magazzino, Produzione, Simulazione, Acquisti, Vendite,
Pianificazione, Costi. È **da validare**: in questa fase non si modificano codice e database.

## Documenti

| File | Contenuto | Versione |
|---|---|---|
| [01-analisi-as-is.md](01-analisi-as-is.md) | Stato attuale verificato nel codice: stack, struttura, backend, frontend, database ed ER attuale, API, logiche, aziende e utenti, ruoli, dipendenze, funzionalità, duplicazioni e debiti tecnici | 1.0 |
| [02-gap-analysis.md](02-gap-analysis.md) | Confronto requisito per requisito con il Master Plan: stato, disponibile, mancante, da estendere, incompatibilità, file e tabelle, dipendenze, priorità, soluzione | 1.0 |
| [progetto-tecnico-erp.md](progetto-tecnico-erp.md) | Architettura TO-BE: moduli, modello dati ed ER, servizi condivisi, contratti, regole e algoritmi, simulazione, permessi e licenze, storico, flussi, interfacce, struttura, test, MRP, roadmap, rischi e decisioni | 0.3 |
| [04-domande-aperte.md](04-domande-aperte.md) | Domande a cui codice e Master Plan non rispondono, con chi deve rispondere e cosa cambia | 1.0 |
| [05-allineamento-dispensa-distinta.md](05-allineamento-dispensa-distinta.md) | Confronto con la dispensa *La distinta base*: come è realizzato ogni argomento, scelte fatte, cosa resta fuori | 1.0 |

## Dove trovare ciascun elaborato richiesto

| # | Elaborato | Dove |
|---|---|---|
| 1 | Analisi AS-IS | [01](01-analisi-as-is.md) |
| 2 | GAP Analysis | [02](02-gap-analysis.md) |
| 3 | Architettura TO-BE | Progetto, cap. 4–5 |
| 4 | Modello dati ed ER diagram | Progetto, cap. 6 e §10.2 (TO-BE); [01 §4.2](01-analisi-as-is.md#42-diagramma-er-stato-attuale) (attuale) |
| 5 | Matrice delle dipendenze tra moduli | Progetto, §5.9–5.10 (TO-BE); [01 §7.1](01-analisi-as-is.md#71-matrice-delle-dipendenze-tra-pacchetti-dagli-import-e-dalle-query-jpql) (attuale) |
| 6 | Specifiche dei servizi condivisi | Progetto, cap. 7 |
| 7 | Regole di business e algoritmi | Progetto, cap. 9 |
| 8 | Contratti di integrazione | Progetto, cap. 8 |
| 9 | Flussi operativi | Progetto, cap. 13 |
| 10 | Piano di implementazione | Progetto, cap. 18 |
| 11 | Piano di test | Progetto, cap. 16 |
| 12 | Registro dei rischi e delle decisioni | Progetto, cap. 19 (decisioni D01–D16, scostamenti motivati dal Master Plan, rischi) |
| 13 | Domande aperte | [04](04-domande-aperte.md) |

## Convenzioni

- **[V]** fatto verificato nel codice, con file o tabella; **[D]** deduzione non verificata direttamente;
  **[P]** proposta; **[I]** ipotesi da confermare (rimanda a una domanda aperta).
- Codici dei requisiti come nel Master Plan (MAG-01…, PRO-01…, RB-01…, T01…); decisioni D01–D16, domande
  Q01–Q26, test SGA S01–S10.
- Ogni informazione sta in un solo documento: l'AS-IS contiene i fatti, la GAP Analysis il confronto, il
  progetto le proposte.

## Stato di avanzamento

**25/11/2026 — Fondamenta realizzate (migrazione V12).** Su richiesta del committente sono state
anticipate, prima dell'approvazione formale, le parti di M1–M3 che correggono le incompatibilità della
[GAP Analysis §10](02-gap-analysis.md#10-incompatibilità-da-risolvere-prima-di-estendere) e le priorità P1:

| Tema | Realizzato | Rispetto al progetto |
|---|---|---|
| Concorrenza sulle quantità | `saldo_magazzino` aggiornato da trigger, lock `FOR UPDATE` in ordine di id | Come §7.5 / D14 |
| Movimenti immutabili e storni | Trigger contro `UPDATE`/`DELETE`; `storno_di_id` (uno storno per movimento); riapertura di DDT e fatture e storno della produzione con movimenti opposti | Senza `documento_magazzino`: ogni movimento resta una riga autonoma |
| Costo medio | `valore_articolo` per azienda (D08), ricostruito dai movimenti storici in ordine di data | Come §9.7 |
| Politica di costo | `tenant.politica_costo`: anagrafica (predefinita), ultimo acquisto, medio ponderato; fallback al prezzo in anagrafica | Base di COS-01; niente costi standard per periodo |
| Proprietà del costo (D02) | Produzione e carichi non scrivono più `articolo.prezzo_acquisto` | Come D02 |
| Distinta a stati (D04) | `BOZZA/RILASCIATA/OBSOLETA`, immutabilità con trigger, `attiva` colonna derivata; storiche usate in produzione → obsolete | Senza validità per date né distinte per deposito |
| Impegni | Tabella `impegno` per deposito, sostituiti dal modulo fonte (ordini clienti, ordini di produzione in bozza) | Senza `saldo.impegnato` né consumo parziale |
| Ordini di produzione | Bozza (copia delle righe, impegni) → conferma atomica (costo consuntivo) → storno con motivo | PRO-01…04; senza richieste, alternative, consuntivo dei tempi |
| Unità di misura (RB-01) | `unita_misura`, conversioni generali e per articolo, unità della riga di distinta con fattore fissato al salvataggio | Il codice dell'unità è chiave naturale (FK con `ON UPDATE CASCADE`) invece di `unita_base_id` |
| Licenze (§11.4) | `azienda_modulo`, controllo a ogni richiesta (403 `MODULO_NON_ATTIVO`), permessi del profilo filtrati | Senza pacchetti commerciali: un interruttore per modulo |
| Riferimenti dei movimenti (D15) | FK distinte per DDT, fattura e ordine di produzione | Scostamento da D15: si è preferita l'integrità referenziale |

Prove: 78 test unitari, 58 prove dal vivo sulle nuove funzioni e le prove precedenti (vendite 68,
stampe 35, correzioni 10) tutte superate. Il frontend è stato allineato lo stesso giorno (pagine Ordini di produzione e
Unità di misura, politica di costo e moduli attivi nelle Impostazioni, storno in Magazzino).

**26/11/2026 — Distinta base allineata alla dispensa (migrazione V13).** Distinta combinata, per
opzioni (configuratore, vincoli, parametri), fantasmi, codici fittizi e distinte di pianificazione,
low-level code, implosione multilivello, piano dei fabbisogni lordo e netto: vedi
[05-allineamento-dispensa-distinta.md](05-allineamento-dispensa-distinta.md). Prove: 91 test unitari,
36 prove dal vivo nuove e tutte le precedenti superate. Q11 (varianti configurabili) è stata anticipata.

## Prossimi passi

1. Risposte alle domande aperte bloccanti (Q01, Q05, Q22 subito; le altre per milestone).
2. Approvazione delle decisioni D01–D16 e degli scostamenti dal Master Plan (progetto §19.3).
3. Avvio di M0 (repository git, test d'integrazione, azienda di collaudo) e della prima vertical slice.
