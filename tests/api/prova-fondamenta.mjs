// Prova dal vivo delle fondamenta (V12): licenze, unità di misura, distinta con stati, saldi con lock,
// costo medio, storni, impegni, ordini di produzione. Lavora nell'azienda "collaudo-fondamenta".
const B = 'http://localhost:8080';
const T = 'collaudo-fondamenta';
let ok = 0, ko = 0;
const oggi = new Date().toISOString().slice(0, 10);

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
const n = v => v === null || v === undefined ? v : Number(v);
const TS = await login('admin');
const A = (m, u, c) => req(m, u, TS, c, T);
const errore = r => `${r.s} ${r.b && r.b.codice}`;

// ------------------------------------------------------------------ azienda e licenze
const azienda = { id: T, ragioneSociale: 'Collaudo fondamenta S.r.l.', partitaIva: '01234567897', regimeFiscale: 'RF01',
  indirizzo: 'Via Prova', numeroCivico: '1', cap: '20100', comune: 'Milano', provincia: 'MI', nazione: 'IT', attivo: true };
let r = await req('POST', '/api/admin/tenants', TS, azienda);
if (r.s !== 201) r = await req('PUT', '/api/admin/tenants/' + T, TS, azienda);
verifica('azienda di collaudo pronta', true, r.s === 200 || r.s === 201);
// La prova riparte sempre dalla politica di costo predefinita
await req('PUT', '/api/admin/tenants/' + T, TS, { ...azienda, politicaCosto: 'ANAGRAFICA' });

r = await A('GET', '/api/azienda/moduli');
verifica('moduli dell\'azienda: 13, licenziabili tutti attivi', '13 true', `${r.b.length} ${r.b.filter(m => m.licenziabile).every(m => m.utilizzabile)}`);
r = await req('PUT', `/api/admin/tenants/${T}/moduli`, TS, [{ modulo: 'PRODUZIONE', attivo: false }]);
verifica('licenza produzione disattivata', false, r.b.find(m => m.modulo === 'PRODUZIONE')?.utilizzabile);
r = await A('GET', '/api/produzione');
verifica('API di un modulo non attivo: 403 MODULO_NON_ATTIVO', '403 MODULO_NON_ATTIVO', errore(r));
r = await req('GET', '/api/auth/me', TS);
verifica('profilo: produzione a NESSUNO nell\'azienda senza licenza', 'NESSUNO',
  r.b.aziende.find(a => a.id === T)?.permessi?.PRODUZIONE);
r = await req('PUT', `/api/admin/tenants/${T}/moduli`, TS, [{ modulo: 'ARTICOLI', attivo: false }]);
verifica('un modulo di base non ha licenza', '422 REGOLA_VIOLATA', errore(r));
r = await req('PUT', `/api/admin/tenants/${T}/moduli`, TS, [{ modulo: 'PRODUZIONE', attivo: true }]);
r = await A('GET', '/api/produzione');
verifica('licenza riattivata: API di nuovo disponibile', 200, r.s);
const TP = await login('produzione');
r = await req('GET', `/api/admin/tenants/${T}/moduli`, TP);
verifica('licenze gestite solo dal super-amministratore', 403, r.s);

// ------------------------------------------------------------------ unità di misura
r = await A('GET', '/api/unita-misura');
verifica('unità standard presenti (PZ, KG, CF, G)', true, ['PZ', 'KG', 'CF', 'G'].every(c => r.b.some(u => u.codice === c)));
r = await A('POST', '/api/unita-misura', { codice: 'bar', descrizione: 'Barre', dimensione: 'PEZZI', decimali: 0 });
const BAR = r.b.id;
verifica('nuova unità BAR (codice in maiuscolo)', '201 BAR', `${r.s} ${r.b.codice}`);
r = await A('POST', '/api/unita-misura', { codice: 'BAR', descrizione: 'Doppione' });
verifica('unità doppia rifiutata', 422, r.s);

const suf = Date.now().toString(36).toUpperCase();
const art = async (codice, tipo, um, prezzo) => A('POST', '/api/articoli', { codice: codice + '-' + suf,
  descrizione: codice + ' di prova', tipo, unitaMisura: um, prezzoAcquisto: prezzo, aliquotaIva: 22 });
r = await art('X', 'MATERIA_PRIMA', 'XYZ', 1);
verifica('articolo con unità inesistente rifiutato', 422, r.s);
const VITE = (await art('VITE', 'MATERIA_PRIMA', 'PZ', 0.05)).b;
const LAM = (await art('LAM', 'MATERIA_PRIMA', 'KG', 8)).b;
const SL = (await art('SL', 'SEMILAVORATO', 'PZ', 0)).b;
const PF = (await art('PF', 'PRODOTTO_FINITO', 'PZ', 0)).b;
r = await A('PUT', `/api/articoli/${VITE.id}/conversioni`, [{ unita: 'CF', fattore: 100, note: 'scatola da 100' }]);
verifica('conversione dell\'articolo: 1 CF = 100 PZ', 'PZ CF 100', `${r.b.unitaBase} ${r.b.conversioni[0]?.unita} ${n(r.b.conversioni[0]?.fattore)}`);
r = await A('DELETE', `/api/unita-misura/${BAR}`);
verifica('unità non usata eliminata', 204, r.s);

// ------------------------------------------------------------------ distinta con unità e stati
const nuovaDistinta = (padre, righe, attiva) => A('POST', '/api/distinte-base', { articoloId: padre, attiva, righe });
r = await nuovaDistinta(SL.id, [{ componenteId: LAM.id, quantita: 2, unitaMisura: 'M' }], false);
verifica('unità senza conversione: CONVERSIONE_MANCANTE', '422 CONVERSIONE_MANCANTE', errore(r));
r = await nuovaDistinta(SL.id, [{ componenteId: VITE.id, quantita: 2, unitaMisura: 'CF' },
  { componenteId: LAM.id, quantita: 500, unitaMisura: 'G' }], false);
const D1 = r.b;
verifica('distinta creata in bozza', '201 BOZZA false', `${r.s} ${D1.stato} ${D1.attiva}`);
verifica('riga in CF: fattore 100, 200 PZ di base', '100 200 PZ', `${n(D1.righe[0].fattoreConversione)} ${n(D1.righe[0].quantitaBase)} ${D1.righe[0].unitaBase}`);
verifica('riga in G su articolo in KG: 0,5 KG (conversione inversa)', '0.001 0.5', `${n(D1.righe[1].fattoreConversione)} ${n(D1.righe[1].quantitaBase)}`);
r = await A('POST', '/api/distinte-base/' + D1.id + '/rilascia');
verifica('rilascio della bozza', 'RILASCIATA true', `${r.b.stato} ${r.b.attiva}`);
r = await A('PUT', '/api/distinte-base/' + D1.id, { ...D1, descrizione: 'modifica' });
verifica('versione rilasciata non modificabile', '422 DOCUMENTO_NON_MODIFICABILE', errore(r));
r = await A('DELETE', '/api/distinte-base/' + D1.id);
verifica('versione rilasciata non eliminabile', '422 DOCUMENTO_NON_MODIFICABILE', errore(r));
r = await A('POST', '/api/distinte-base/' + D1.id + '/nuova-versione');
const D2 = r.b;
verifica('nuova versione per copia, in bozza', '201 2 BOZZA 2', `${r.s} ${D2.versione} ${D2.stato} ${D2.righe.length}`);
r = await A('POST', '/api/distinte-base/' + D2.id + '/rilascia');
const v1 = (await A('GET', '/api/distinte-base/' + D1.id)).b;
verifica('rilascio v2: v1 diventa obsoleta', 'RILASCIATA OBSOLETA', `${r.b.stato} ${v1.stato}`);
r = await A('POST', '/api/distinte-base/' + D1.id + '/attiva');
const v2 = (await A('GET', '/api/distinte-base/' + D2.id)).b;
verifica('v1 rimessa in uso (compatibilità /attiva), v2 obsoleta', 'RILASCIATA OBSOLETA', `${r.b.stato} ${v2.stato}`);
r = await A('PUT', '/api/articoli/' + VITE.id, { ...VITE, unitaMisura: 'KG' });
verifica('unità base di un componente usato: non si cambia', 422, r.s);
const dPF = (await nuovaDistinta(PF.id, [{ componenteId: SL.id, quantita: 1 }], false)).b;

// ------------------------------------------------------------------ costo medio e saldi
const carico = (articoloId, quantita, costoUnitario, causale = 'ACQUISTO', tipo = 'CARICO') =>
  A('POST', '/api/magazzino/movimenti', { articoloId, tipo, causale, quantita, costoUnitario });
await carico(VITE.id, 1000, 0.10);
r = await carico(VITE.id, 1000, 0.20);
verifica('costo medio dopo due acquisti (0,10 e 0,20)', 0.15, n(r.b.costoMedioDopo));
await carico(LAM.id, 10, 8);
const giacenza = async id => (await A('GET', '/api/magazzino/giacenze?q=' + suf)).b.find(g => g.articoloId === id);
let g = await giacenza(VITE.id);
verifica('giacenze: 2000 PZ, costo medio 0,15, ultimo acquisto 0,20, valore 300', '2000 0.15 0.2 300',
  `${n(g.giacenza)} ${n(g.costoMedio)} ${n(g.ultimoCostoAcquisto)} ${n(g.valore)}`);
r = await A('GET', '/api/articoli/' + VITE.id);
verifica('il carico non tocca il prezzo d\'acquisto in anagrafica', 0.05, n(r.b.prezzoAcquisto));

// ------------------------------------------------------------------ ordine di produzione
r = await A('POST', '/api/produzione', { distintaId: D2.id, quantita: 3 });
verifica('produzione da versione obsoleta rifiutata', 422, r.s);
r = await A('POST', '/api/produzione', { distintaId: dPF.id, quantita: 1 });
verifica('produzione da bozza rifiutata', 422, r.s);
r = await A('POST', '/api/produzione', { distintaId: D1.id, quantita: 3, note: 'prova' });
let odp = r.b;
verifica('bozza di produzione: 600 viti, 1,5 kg di lamiera, versione 1', '201 BOZZA 600 1.5 1',
  `${r.s} ${odp.stato} ${n(odp.righe[0].quantitaPrevista)} ${n(odp.righe[1].quantitaPrevista)} ${odp.distintaVersione}`);
r = await A('GET', '/api/magazzino/impegni?articoloId=' + VITE.id);
verifica('la bozza impegna i materiali', 'ORDINE_PRODUZIONE 600', `${r.b[0]?.fonteTipo} ${n(r.b[0]?.quantita)}`);
g = await giacenza(VITE.id);
verifica('giacenza 2000, impegnato 600, disponibile 1400', '2000 600 1400', `${n(g.giacenza)} ${n(g.impegnato)} ${n(g.disponibile)}`);
const lam = odp.righe.find(x => x.articoloId === LAM.id);
r = await A('PUT', '/api/produzione/' + odp.id, { quantita: 3, data: oggi, note: 'prova',
  righe: [{ id: lam.id, quantitaEffettiva: 1.6, note: 'sfrido' }] });
verifica('quantità effettiva modificata in bozza', 1.6, n(r.b.righe.find(x => x.articoloId === LAM.id).quantitaEffettiva));
r = await A('POST', '/api/produzione/' + odp.id + '/conferma');
odp = r.b;
// 600 × 0,15 + 1,6 × 8 = 102,80 → 34,2667 al pezzo
verifica('conferma: consuntivo materiali 102,80, costo 34,2667', 'CONFERMATO 102.8 34.2667',
  `${odp.stato} ${n(odp.costoMateriali)} ${n(odp.costoUnitario)}`);
verifica('movimenti collegati all\'ordine (2 scarichi + 1 carico)', '3 true',
  `${odp.movimenti.length} ${odp.movimenti.every(m => m.ordineProduzioneId === odp.id)}`);
g = await giacenza(VITE.id);
const gSL = await giacenza(SL.id);
verifica('dopo la conferma: viti 1400 senza impegni, semilavorato 3', '1400 0 3', `${n(g.giacenza)} ${n(g.impegnato)} ${n(gSL.giacenza)}`);
r = await A('PUT', '/api/produzione/' + odp.id, { quantita: 5, data: oggi });
verifica('ordine confermato non modificabile', '422 DOCUMENTO_NON_MODIFICABILE', errore(r));
r = await A('DELETE', '/api/produzione/' + odp.id);
verifica('ordine confermato non eliminabile', 422, r.s);
r = await A('POST', '/api/produzione/' + odp.id + '/storno', {});
verifica('storno senza motivo rifiutato', 400, r.s);
r = await A('POST', '/api/produzione/' + odp.id + '/storno', { motivo: 'Prova di storno' });
verifica('storno dell\'ordine: 3 movimenti opposti', 'STORNATO 6', `${r.b.stato} ${r.b.movimenti.length}`);
g = await giacenza(VITE.id);
const gL = await giacenza(LAM.id);
const gSL2 = await giacenza(SL.id);
verifica('dopo lo storno: viti 2000, lamiera 10, semilavorato 0, costo medio viti 0,15', '2000 10 0 0.15',
  `${n(g.giacenza)} ${n(gL.giacenza)} ${n(gSL2.giacenza)} ${n(g.costoMedio)}`);
r = await A('POST', '/api/produzione/' + odp.id + '/storno', { motivo: 'di nuovo' });
verifica('secondo storno rifiutato', 422, r.s);

r = await A('POST', '/api/distinte-base/' + D1.id + '/produzione', { quantita: 2 });
verifica('produzione rapida dalla distinta: crea e conferma un ordine', true, r.s === 200 && !!r.b.ordineProduzioneId && !!r.b.numeroOrdine);
const rapido = (await A('GET', '/api/produzione/' + r.b.ordineProduzioneId)).b;
verifica('ordine della produzione rapida confermato', 'CONFERMATO', rapido.stato);

// ------------------------------------------------------------------ storni dei movimenti manuali
r = await carico(VITE.id, 5, null, 'ALTRO');
const manuale = r.b;
r = await A('POST', `/api/magazzino/movimenti/${manuale.id}/storno`, { note: 'inserito per errore' });
const storno = r.b;
verifica('storno di un movimento manuale', `201 SCARICO ${manuale.id}`, `${r.s} ${storno.tipo} ${storno.stornoDiId}`);
r = await A('POST', `/api/magazzino/movimenti/${manuale.id}/storno`, {});
verifica('movimento già stornato', '422 DOCUMENTO_NON_MODIFICABILE', errore(r));
r = await A('POST', `/api/magazzino/movimenti/${storno.id}/storno`, {});
verifica('uno storno non si storna', 422, r.s);
r = await A('GET', '/api/magazzino/movimenti?articoloId=' + VITE.id);
verifica('elenco: l\'originale mostra lo storno', storno.id, r.b.find(m => m.id === manuale.id)?.stornatoDaId);
r = await carico(VITE.id, 7, null, 'ALTRO');
const r2 = await A('DELETE', `/api/magazzino/movimenti/${r.b.id}`);
const dopo = (await A('GET', '/api/magazzino/movimenti?articoloId=' + VITE.id)).b;
verifica('DELETE (compatibilità) registra uno storno e non cancella', '204 true', `${r2.s} ${dopo.some(m => m.stornoDiId === r.b.id)}`);

// ------------------------------------------------------------------ concorrenza
g = await giacenza(VITE.id);
const prima = n(g.giacenza);
const quanti = Math.floor(prima / 300);
const esiti = await Promise.all(Array.from({ length: quanti + 4 }, () =>
  A('POST', '/api/magazzino/movimenti', { articoloId: VITE.id, tipo: 'SCARICO', causale: 'ALTRO', quantita: 300 })));
const riusciti = esiti.filter(x => x.s === 201).length;
const rifiutati = esiti.filter(x => x.s === 422 && x.b.codice === 'GIACENZA_INSUFFICIENTE').length;
g = await giacenza(VITE.id);
verifica(`${quanti + 4} scarichi contemporanei da 300 su ${prima}: ${quanti} riusciti, 4 rifiutati, mai sotto zero`,
  `${quanti} 4 ${prima - quanti * 300}`, `${riusciti} ${rifiutati} ${n(g.giacenza)}`);

// ------------------------------------------------------------------ impegni degli ordini clienti
r = await A('POST', '/api/soggetti', { tipo: 'CLIENTE', denominazione: 'Cliente ' + suf, partitaIva: '12345678903',
  codiceFiscale: '12345678903', indirizzo: 'Via Roma', numeroCivico: '1', cap: '00100', comune: 'Roma', provincia: 'RM',
  nazione: 'IT', codiceDestinatario: 'ABC1234' });
const cliente = r.b.id;
r = await A('POST', '/api/ordini-clienti', { data: oggi, clienteId: cliente, righe: [{ articoloId: SL.id, quantita: 2 }] });
const ordine = r.b;
r = await A('GET', '/api/magazzino/impegni?articoloId=' + SL.id);
verifica('l\'ordine cliente impegna il residuo nel deposito', 'ORDINE_CLIENTE 2', `${r.b[0]?.fonteTipo} ${n(r.b[0]?.quantita)}`);
await A('POST', `/api/ordini-clienti/${ordine.id}/annulla`);
r = await A('GET', '/api/magazzino/impegni?articoloId=' + SL.id);
verifica('ordine annullato: impegno liberato', 0, r.b.length);

// ------------------------------------------------------------------ politica di costo
const az = (await A('GET', '/api/azienda')).b;
verifica('politica di costo predefinita', 'ANAGRAFICA', az.politicaCosto);
let costi = (await A('GET', `/api/distinte-base/${D1.id}/costi?quantita=1`)).b;
verifica('costo viti in distinta da anagrafica (0,05)', 0.05, n(costi.materiali.find(m => m.articoloId === VITE.id).costoUnitario));
r = await A('PUT', '/api/azienda', { ...az, politicaCosto: 'MEDIO_PONDERATO' });
costi = (await A('GET', `/api/distinte-base/${D1.id}/costi?quantita=1`)).b;
verifica('con MEDIO_PONDERATO il costo è il medio di magazzino (0,15)', '200 0.15', `${r.s} ${n(costi.materiali.find(m => m.articoloId === VITE.id).costoUnitario)}`);
r = await A('PUT', '/api/azienda', { ...az, politicaCosto: null });
verifica('politica assente in modifica: resta invariata', 'MEDIO_PONDERATO', r.b.politicaCosto);

// ------------------------------------------------------------------ riconciliazione
r = await A('GET', '/api/magazzino/riconciliazione');
verifica('riconciliazione: saldi e valori coincidono con i movimenti', '200 0', `${r.s} ${r.b.length}`);

console.log(`----- ${ok} OK, ${ko} KO`);
