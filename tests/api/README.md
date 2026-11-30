# Prove dal vivo delle API

Script Node (versione 18 o successiva, nessuna dipendenza) che chiamano il backend in esecuzione su
`http://localhost:8080` con gli utenti demo (profilo `dev`). Ognuno lavora in un'azienda di collaudo
propria, creata se manca, per non toccare i dati dell'azienda `demo`.

| Script | Cosa prova |
|---|---|
| `prova-fondamenta.mjs` | Licenze per modulo, unità di misura e conversioni, distinta a stati, costo medio, ordini di produzione (bozza, conferma, storno), storni dei movimenti, scarichi contemporanei, impegni, politica di costo, riconciliazione |
| `prova-vendite.mjs` | Offerte, ordini clienti, DDT, fatture differite e immediate, evasione e impegnato |
| `prova-correzioni.mjs` | Correzioni emerse scrivendo il manuale |
| `prova-stampe.mjs` | Stampe PDF, logo dell'azienda, note di credito con fattura collegata |
| `prova-categorie.mjs` | Categorie degli articoli ad albero: macro categorie, cicli, 5 livelli, spostamenti, rami disattivati, eliminazione, filtri degli articoli e delle distinte, costi per categoria, permessi, isolamento tra aziende, dati demo |
| `prova-distinta-avanzata.mjs` | Esempi della dispensa sulla distinta base: pala da neve (esplosione, implosione, livelli, eliminazione), hamburger (piano netto), famiglia, auto per opzioni (configuratore e vincoli), fantasma, distinta combinata, lead time, distinte uguali |

```bash
node tests/api/prova-fondamenta.mjs
```

Ogni script stampa una riga `OK` o `KO` per controllo e il totale finale. Gli script si possono
rieseguire: creano ogni volta articoli e documenti nuovi.
