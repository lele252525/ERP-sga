// Prova dal vivo delle categorie degli articoli (V14): albero di macro categorie e categorie, cicli,
// profondità, rami disattivati, eliminazione, articoli per ramo, distinta base (elenco filtrato,
// esplosione, costi per categoria), permessi, isolamento tra aziende, dati demo.
// Lavora nell'azienda "collaudo-categorie".
const B = 'http://localhost:8080';
const T = 'collaudo-categorie';
let ok = 0, ko = 0;

function verifica(desc, atteso, ottenuto) {
  if (String(atteso) === String(ottenuto)) { ok++; console.log('OK  ' + desc); }
  else { ko++; console.log(`KO  ${desc}: atteso [${atteso}] ottenuto [${ottenuto}]`); }
}
async function req(metodo, url, token, corpo, tenant) {
  const h = { 'Content-Type': 'application/json' };
  if (token) h.Authorization = 'Bearer ' + token;
  if (tenant) h['X-Tenant-ID'] = tenant;
  const r = await fetch(B + url, { method: metodo, headers: h, body: corpo === undefined ? undefined : JSON.stringify(corpo) });
  const testo = await r.text();
  let body; try { body = JSON.parse(testo); } catch { body = testo; }
  return { s: r.status, b: body };
}
async function login(u) {
  const r = await req('POST', '/api/auth/login', null, { username: u, password: 'SgaDemo2026' });
  if (r.s !== 200) throw new Error('login ' + u + ' ' + r.s);
  return r.b.token;
}
const TS = await login('admin');
const A = (m, u, c) => req(m, u, TS, c, T);
const rifiuto = (r, testo) => `${r.s >= 400 && r.s < 500} ${String(r.b && r.b.detail).includes(testo)}`;

// ------------------------------------------------------------------ azienda
const azienda = { id: T, ragioneSociale: 'Collaudo categorie S.r.l.', partitaIva: '01234567897', regimeFiscale: 'RF01',
  indirizzo: 'Via Prova', numeroCivico: '1', cap: '20100', comune: 'Milano', provincia: 'MI', nazione: 'IT', attivo: true,
  politicaCosto: 'ANAGRAFICA' };
let r = await req('POST', '/api/admin/tenants', TS, azienda);
if (r.s !== 201) r = await req('PUT', '/api/admin/tenants/' + T, TS, azienda);
verifica('azienda di collaudo pronta', true, r.s === 200 || r.s === 201);

const suf = Date.now().toString(36).toUpperCase();
const cod = c => c + '-' + suf;
const cat = async (codice, descrizione, padre, extra = {}) => {
  const r = await A('POST', '/api/categorie-articoli', { codice: cod(codice), descrizione, padreId: padre ? padre.id : null, ...extra });
  if (r.s !== 201) throw new Error('categoria ' + codice + ' ' + JSON.stringify(r.b));
  return r.b;
};
const dati = (c, extra = {}) => ({ codice: c.codice, descrizione: c.descrizione, padreId: c.padreId, ordine: c.ordine,
  attiva: c.attiva, ...extra });
const art = async (codice, tipo, categoria, extra = {}) => {
  const r = await A('POST', '/api/articoli', { codice: cod(codice), descrizione: codice, tipo, unitaMisura: 'PZ',
    prezzoAcquisto: 1, aliquotaIva: 22, categoriaId: categoria ? categoria.id : null, ...extra });
  return r;
};

// ------------------------------------------------------------------ albero
const MP = await cat('MP', 'Materie prime ' + suf, null, { ordine: 10 });
const LEGNO = await cat('LEGNO', 'Legno', MP);
const TAVOLE = await cat('TAVOLE', 'Tavole', LEGNO);
const FERR = await cat('FERR', 'Ferramenta', MP);
const PF = await cat('PF', 'Prodotti finiti ' + suf, null, { ordine: 20 });
const TAVOLI = await cat('TAVOLI', 'Tavoli', PF);
verifica('codice in maiuscolo, livello e percorso', `TAVOLE-${suf} 3 Materie prime ${suf} › Legno › Tavole ${MP.id}`,
  `${TAVOLE.codice} ${TAVOLE.livello} ${TAVOLE.percorso} ${TAVOLE.macroCategoriaId}`);

r = await A('GET', '/api/categorie-articoli');
const nodoMp = r.b.find(n => n.id === MP.id);
verifica('albero: macro categoria con le sue categorie', `200 FERR-${suf},LEGNO-${suf} TAVOLE-${suf}`,
  `${r.s} ${nodoMp.figli.map(f => f.codice).join()} ${nodoMp.figli[1].figli.map(f => f.codice).join()}`);
r = await A('GET', '/api/categorie-articoli/elenco');
const iMp = r.b.findIndex(v => v.id === MP.id);
verifica('elenco piatto in ordine di albero', `${MP.id},${FERR.id},${LEGNO.id},${TAVOLE.id}`,
  r.b.slice(iMp, iMp + 4).map(v => v.id).join());

r = await A('POST', '/api/categorie-articoli', { codice: cod('LEGNO'), descrizione: 'doppione' });
verifica('codice già usato', 'true true', rifiuto(r, 'Esiste già una categoria'));
r = await A('POST', '/api/categorie-articoli', { codice: '', descrizione: 'x' });
verifica('codice obbligatorio', 'true DATI_NON_VALIDI', `${r.s === 400} ${r.b.codice}`);

// ------------------------------------------------------------------ cicli e profondità
r = await A('PUT', '/api/categorie-articoli/' + MP.id, dati(MP, { padreId: TAVOLE.id }));
verifica('macro categoria sotto una sua sottocategoria: rifiutato', 'true true', rifiuto(r, 'sua sottocategoria'));
r = await A('PUT', '/api/categorie-articoli/' + LEGNO.id, dati(LEGNO, { padreId: LEGNO.id }));
verifica('categoria sotto se stessa: rifiutato', 'true true', rifiuto(r, 'sotto se stessa'));
const L4 = await cat('L4', 'Quarto livello', TAVOLE);
const L5 = await cat('L5', 'Quinto livello', L4);
r = await A('POST', '/api/categorie-articoli', { codice: cod('L6'), descrizione: 'Sesto', padreId: L5.id });
verifica('sesto livello: rifiutato', 'true true', rifiuto(r, 'supererebbe i 5 livelli'));
r = await A('PUT', '/api/categorie-articoli/' + FERR.id, dati(FERR, { padreId: PF.id }));
verifica('spostamento di una categoria in un altro ramo', `200 Prodotti finiti ${suf} › Ferramenta`, `${r.s} ${r.b.percorso}`);
r = await A('PUT', '/api/categorie-articoli/' + FERR.id, dati(FERR, { padreId: MP.id }));
verifica('e ritorno', 200, r.s);

// ------------------------------------------------------------------ articoli
r = await art('TAVOLA', 'MATERIA_PRIMA', TAVOLE);
const TAVOLA = r.b;
verifica('articolo con categoria: percorso e macro categoria', `201 Materie prime ${suf} › Legno › Tavole ${MP.id} Materie prime ${suf}`,
  `${r.s} ${TAVOLA.categoriaPercorso} ${TAVOLA.macroCategoriaId} ${TAVOLA.macroCategoria}`);
const VITE = (await art('VITE', 'MATERIA_PRIMA', FERR, { prezzoAcquisto: 0.5 })).b;
const COLLA = (await art('COLLA', 'MATERIA_PRIMA', null, { prezzoAcquisto: 2 })).b;
const TAVOLO = (await art('TAVOLO', 'PRODOTTO_FINITO', TAVOLI)).b;

r = await A('GET', '/api/articoli?categoriaId=' + MP.id);
verifica('articoli della macro categoria (tutto il ramo)', `${TAVOLA.id},${VITE.id}`, r.b.map(a => a.id).join());
r = await A('GET', '/api/articoli?categoriaId=' + LEGNO.id);
verifica('articoli di una categoria intermedia', `${TAVOLA.id}`, r.b.map(a => a.id).join());
r = await A('GET', '/api/articoli?senzaCategoria=true&q=' + suf);
verifica('articoli senza categoria', `${COLLA.id}`, r.b.map(a => a.id).join());
r = await A('GET', '/api/categorie-articoli/' + MP.id);
verifica('conteggio articoli: diretti e di tutto il ramo', '0 2 2', `${r.b.numeroArticoli} ${r.b.numeroArticoliTotali} ${r.b.numeroSottocategorie}`);

r = await A('PUT', '/api/articoli/' + COLLA.id, { ...COLLA, categoriaId: FERR.id });
verifica('assegnare la categoria a un articolo esistente', `200 ${FERR.id}`, `${r.s} ${r.b.categoriaId}`);
r = await A('PUT', '/api/articoli/' + COLLA.id, { ...COLLA, categoriaId: null });
verifica('togliere la categoria', '200 null', `${r.s} ${r.b.categoriaId}`);

// ------------------------------------------------------------------ rami disattivati
r = await A('PUT', '/api/categorie-articoli/' + LEGNO.id, dati(LEGNO, { attiva: false }));
verifica('disattivare una categoria', '200 false', `${r.s} ${r.b.usabile}`);
r = await art('TAVOLA2', 'MATERIA_PRIMA', TAVOLE);
verifica('sotto un ramo disattivato non si assegnano articoli', 'true true', rifiuto(r, 'è disattivata'));
r = await A('PUT', '/api/articoli/' + TAVOLA.id, { ...TAVOLA, descrizione: 'Tavola modificata' });
verifica('l\'articolo che ha già la categoria si modifica lo stesso', `200 ${TAVOLE.id}`, `${r.s} ${r.b.categoriaId}`);
r = await A('POST', '/api/categorie-articoli', { codice: cod('NUOVA'), descrizione: 'Nuova', padreId: LEGNO.id });
verifica('sotto una categoria disattivata non si aggiungono sottocategorie', 'true true', rifiuto(r, 'è disattivata'));
r = await A('GET', '/api/categorie-articoli/elenco?soloAttive=true');
verifica('elenco per le tendine senza il ramo disattivato', 'false false true',
  `${r.b.some(v => v.id === LEGNO.id)} ${r.b.some(v => v.id === TAVOLE.id)} ${r.b.some(v => v.id === FERR.id)}`);
r = await A('PUT', '/api/categorie-articoli/' + LEGNO.id, dati(LEGNO, { attiva: true }));
verifica('riattivare', '200 true', `${r.s} ${r.b.usabile}`);

// ------------------------------------------------------------------ eliminazione
r = await A('DELETE', '/api/categorie-articoli/' + MP.id);
verifica('non si elimina una categoria con sottocategorie', 'true true', rifiuto(r, 'sottocategorie'));
r = await A('DELETE', '/api/categorie-articoli/' + TAVOLI.id);
verifica('non si elimina una categoria con articoli', 'true true', rifiuto(r, 'è assegnata a 1 articolo'));
r = await A('DELETE', '/api/categorie-articoli/' + L5.id);
verifica('si elimina una categoria vuota', 204, r.s);
r = await A('GET', '/api/categorie-articoli/' + L5.id);
verifica('categoria eliminata', 404, r.s);

// ------------------------------------------------------------------ distinta base
r = await A('POST', '/api/distinte-base', { articoloId: TAVOLO.id, righe: [
  { componenteId: TAVOLA.id, quantita: 6 }, { componenteId: VITE.id, quantita: 16 }, { componenteId: COLLA.id, quantita: 1 }] });
verifica('distinta del tavolo', 201, r.s);
const D = r.b;
verifica('righe con la categoria del componente', `Materie prime ${suf} › Legno › Tavole|Materie prime ${suf} › Ferramenta|null`,
  D.righe.map(x => String(x.componenteCategoria)).join('|'));
r = await A('GET', '/api/distinte-base?categoriaId=' + PF.id);
verifica('elenco distinte filtrato per macro categoria', `${D.id} Prodotti finiti ${suf} › Tavoli`,
  `${r.b.map(x => x.id).join()} ${r.b[0] && r.b[0].categoria}`);
r = await A('GET', '/api/distinte-base?categoriaId=' + MP.id);
verifica('nessuna distinta nel ramo delle materie prime', 0, r.b.length);
r = await A('GET', `/api/distinte-base/${D.id}/esplosione`);
verifica('esplosione con la categoria di ogni nodo', `Prodotti finiti ${suf} › Tavoli ${TAVOLE.id}`,
  `${r.b.radice.categoria} ${r.b.radice.componenti[0].categoriaId}`);
r = await A('GET', `/api/distinte-base/${D.id}/costi?quantita=1`);
// tavole 6 x 1 = 6, viti 16 x 0,5 = 8, colla 1 x 2 = 2: totale 16
verifica('costi per macro categoria', `Materie prime ${suf}:14.00:87.50|Senza categoria:2.00:12.50`,
  r.b.categorie.map(c => `${c.descrizione}:${Number(c.costo).toFixed(2)}:${Number(c.percentuale).toFixed(2)}`).join('|'));
verifica('dettaglio per categoria dentro la macro', `Materie prime ${suf} › Ferramenta,Materie prime ${suf} › Legno › Tavole`,
  r.b.categorie[0].dettaglio.map(c => c.descrizione).join());
r = await A('GET', `/api/distinte-base/${D.id}/riepilogo`);
verifica('riepilogo con la categoria', `Materie prime ${suf} › Ferramenta`,
  r.b.codici.find(c => c.articoloId === VITE.id).categoria);

// ------------------------------------------------------------------ permessi, aziende, dati demo
const TC = await login('commerciale');
r = await req('GET', '/api/categorie-articoli', TC, undefined, 'demo');
verifica('commerciale: consulta le categorie', 200, r.s);
r = await req('POST', '/api/categorie-articoli', TC, { codice: 'NO', descrizione: 'no' }, 'demo');
verifica('commerciale: non le modifica', '403 PERMESSO_NEGATO', `${r.s} ${r.b.codice}`);
r = await req('GET', '/api/categorie-articoli/' + MP.id, TS, undefined, 'demo');
verifica('una categoria di un\'altra azienda non si vede', 404, r.s);
r = await req('GET', '/api/articoli?q=PF-TAVOLO', TC, undefined, 'demo');
verifica('dati demo: tavolo nella categoria Tavoli', 'Prodotti finiti › Tavoli', r.b[0] && r.b[0].categoriaPercorso);
r = await req('GET', '/api/categorie-articoli', TC, undefined, 'demo');
verifica('dati demo: quattro macro categorie', 'MP,SL,PF,SERVIZI', r.b.map(n => n.codice).join());

console.log(`\n${ok} OK, ${ko} KO`);
process.exit(ko ? 1 : 0);
