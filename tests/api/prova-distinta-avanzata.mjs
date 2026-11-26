// Prova dal vivo della distinta base avanzata (V13), sugli esempi della dispensa "La distinta base":
// pala da neve (esplosione, implosione, livelli, eliminazione), hamburger (piano netto), famiglia
// (distinta di pianificazione), auto per opzioni (configuratore e vincoli), fantasma, distinta
// combinata, lead time, distinte uguali. Lavora nell'azienda "collaudo-distinta".
const B = 'http://localhost:8080';
const T = 'collaudo-distinta';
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
const n = v => v === null || v === undefined ? v : Number(v);
const TS = await login('admin');
const A = (m, u, c) => req(m, u, TS, c, T);
const errore = r => `${r.s} ${r.b && r.b.codice}`;

// ------------------------------------------------------------------ azienda
const azienda = { id: T, ragioneSociale: 'Collaudo distinta S.r.l.', partitaIva: '01234567897', regimeFiscale: 'RF01',
  indirizzo: 'Via Prova', numeroCivico: '1', cap: '20100', comune: 'Milano', provincia: 'MI', nazione: 'IT', attivo: true,
  politicaCosto: 'ANAGRAFICA' };
let r = await req('POST', '/api/admin/tenants', TS, azienda);
if (r.s !== 201) r = await req('PUT', '/api/admin/tenants/' + T, TS, azienda);
verifica('azienda di collaudo pronta', true, r.s === 200 || r.s === 201);

const suf = Date.now().toString(36).toUpperCase();
const cod = c => c + '-' + suf;
const art = async (codice, tipo, extra = {}) => {
  const r = await A('POST', '/api/articoli', { codice: cod(codice), descrizione: codice, tipo, unitaMisura: 'PZ',
    prezzoAcquisto: 1, aliquotaIva: 22, ...extra });
  if (r.s !== 201) throw new Error('articolo ' + codice + ' ' + JSON.stringify(r.b));
  return r.b;
};
const distinta = async (padre, righe, extra = {}) => {
  const r = await A('POST', '/api/distinte-base', { articoloId: padre.id, righe, ...extra });
  if (r.s !== 201) throw new Error('distinta ' + padre.codice + ' ' + JSON.stringify(r.b));
  const ril = await A('POST', '/api/distinte-base/' + r.b.id + '/rilascia');
  if (ril.s !== 200) throw new Error('rilascio ' + padre.codice + ' ' + JSON.stringify(ril.b));
  return ril.b;
};
const carico = (articoloId, quantita) =>
  A('POST', '/api/magazzino/movimenti', { articoloId, tipo: 'CARICO', causale: 'GIACENZA_INIZIALE', quantita, costoUnitario: 1 });
const riga = (a, q, extra = {}) => ({ componenteId: a.id, quantita: q, ...extra });

// ------------------------------------------------------------------ anagrafica: famiglia, lead time, lotto, fornitore
r = await A('POST', '/api/soggetti', { tipo: 'FORNITORE', denominazione: 'Fornitore ' + suf, partitaIva: '12345678903',
  codiceFiscale: '12345678903', indirizzo: 'Via Roma', numeroCivico: '1', cap: '00100', comune: 'Roma', provincia: 'RM', nazione: 'IT' });
const FORN = r.b.id;
r = await A('POST', '/api/soggetti', { tipo: 'CLIENTE', denominazione: 'Cliente ' + suf, partitaIva: '12345678903',
  codiceFiscale: '12345678903', indirizzo: 'Via Roma', numeroCivico: '1', cap: '00100', comune: 'Roma', provincia: 'RM',
  nazione: 'IT', codiceDestinatario: 'ABC1234' });
const CLI = r.b.id;
const BULL = await art('BULLONE', 'MATERIA_PRIMA', { famiglia: 'viteria', leadTimeGiorni: 7, lottoRiordino: 100, fornitoreId: FORN });
verifica('articolo con famiglia, lead time, lotto e fornitore', 'VITERIA 7 100 true',
  `${BULL.famiglia} ${BULL.leadTimeGiorni} ${n(BULL.lottoRiordino)} ${!!BULL.fornitoreNome}`);
r = await A('POST', '/api/articoli', { codice: cod('X'), descrizione: 'x', tipo: 'MATERIA_PRIMA', aliquotaIva: 22, fornitoreId: CLI });
verifica('un cliente non è un fornitore', 422, r.s);
const FAM = await art('FAMIGLIA', 'FITTIZIO', { gestitoAMagazzino: true });
verifica('codice fittizio: mai gestito a magazzino', 'FITTIZIO false', `${FAM.tipo} ${FAM.gestitoAMagazzino}`);

// ------------------------------------------------------------------ pala da neve 1605
const P = {};
for (const c of ['118', '14127', '048', '062', '2142', '019', '457', '082', '1118', '129']) P[c] = await art('P' + c, 'MATERIA_PRIMA');
for (const c of ['314', '13122', '11495']) P[c] = await art('P' + c, 'SEMILAVORATO');
P['1605'] = await art('P1605', 'PRODOTTO_FINITO');
await distinta(P['11495'], [riga(P['1118'], 1), riga(P['129'], 1)]);
await distinta(P['13122'], [riga(P['11495'], 1), riga(P['457'], 1), riga(P['082'], 2)]);
await distinta(P['314'], [riga(P['2142'], 1), riga(P['019'], 1), riga(P['14127'], 6)]);
const PALA = await distinta(P['1605'], [riga(P['118'], 1), riga(P['314'], 1), riga(P['14127'], 4), riga(P['048'], 1),
  riga(P['13122'], 1), riga(P['062'], 4)]);
r = await A('GET', `/api/distinte-base/${PALA.id}/riepilogo?quantita=8`);
const voce = c => r.b.codici.find(v => v.codice === cod('P' + c));
verifica('esplosione di 8 pale: 80 rivetti, 16 chiodi 082', '80 16', `${n(voce('14127').quantita)} ${n(voce('082').quantita)}`);
verifica('rivetto al livello più basso (2), struttura complessa a 3 livelli', '2 3 COMPLESSA',
  `${voce('14127').livello} ${r.b.profondita} ${r.b.struttura}`);
verifica('profilo di numerosità 5 / 6 / 2', '5,6,2', r.b.profilo.map(p => p.numeroCodici).join(','));
r = await A('GET', `/api/distinte-base/implosione/${P['14127'].id}`);
verifica('implosione del rivetto: 10 nella pala, 6 nello scoop assy', '10 6',
  `${n(r.b.impieghi.find(i => i.articoloId === P['1605'].id)?.quantita)} ${n(r.b.impieghi.find(i => i.articoloId === P['314'].id)?.quantita)}`);
r = await A('GET', '/api/distinte-base/livelli');
verifica('low-level code: 1605 → 0, 129 → 3', '0 3',
  `${r.b.find(l => l.articoloId === P['1605'].id)?.livello} ${r.b.find(l => l.articoloId === P['129'].id)?.livello}`);
const ALTRO = await art('ALTRO', 'PRODOTTO_FINITO');
await distinta(ALTRO, [riga(P['14127'], 2)]);
await carico(P['457'].id, 12);
r = await A('GET', `/api/distinte-base/eliminazione/${P['1605'].id}`);
const esclusivi = r.b.esclusivi.map(e => e.articoloId);
verifica('eliminazione: il manico è esclusivo (con giacenza 12), il rivetto no', 'true 12 false',
  `${esclusivi.includes(P['457'].id)} ${n(r.b.esclusivi.find(e => e.articoloId === P['457'].id)?.giacenza)} ${esclusivi.includes(P['14127'].id)}`);

// ------------------------------------------------------------------ hamburger: piano lordo e netto
const CARNE = await art('POLPETTA', 'MATERIA_PRIMA', { unitaMisura: 'G' });
const PAN = await art('PANINO', 'MATERIA_PRIMA');
const SES = await art('SESAMO', 'MATERIA_PRIMA');
const REG = await art('REGULAR', 'PRODOTTO_FINITO');
const SUP = await art('SUPER', 'PRODOTTO_FINITO');
const DUP = await art('DUPER', 'PRODOTTO_FINITO');
await distinta(REG, [riga(CARNE, 125), riga(PAN, 1)]);
await distinta(SUP, [riga(CARNE, 250), riga(SES, 1)]);
await distinta(DUP, [riga(CARNE, 250), riga(SES, 1)]);
await carico(PAN.id, 25);
await carico(SES.id, 20);
r = await A('GET', `/api/distinte-base/piano-fabbisogni?righe=${REG.id}:40,${SUP.id}:90,${DUP.id}:70`);
const pv = id => r.b.righe.find(x => x.articoloId === id);
verifica('carne per 200 hamburger: 45.000 g', 45000, n(pv(CARNE.id).lordo));
verifica('panini da ordinare 15, al sesamo 140', '15 140', `${n(pv(PAN.id).ordineSuggerito)} ${n(pv(SES.id).ordineSuggerito)}`);
r = await A('GET', `/api/distinte-base/piano-fabbisogni?righe=${REG.id}:40&netto=false`);
verifica('piano lordo: 40 panini senza sottrarre la giacenza', 40, n(r.b.righe.find(x => x.articoloId === PAN.id).ordineSuggerito));
r = await A('GET', `/api/distinte-base/piano-fabbisogni?righe=abc`);
verifica('piano con parametri errati: 422', 422, r.s);

// ------------------------------------------------------------------ distinta di pianificazione (famiglia)
const COUPE = await art('COUPE', 'FITTIZIO');
const M1400 = await art('C1400', 'PRODOTTO_FINITO');
const M1600 = await art('C1600', 'PRODOTTO_FINITO');
await distinta(COUPE, [riga(M1400, 0.45), riga(M1600, 0.40)]);
await distinta(FAM, [riga(COUPE, 0.25)]);
r = await A('GET', `/api/distinte-base/piano-fabbisogni?righe=${FAM.id}:200000`);
verifica('previsione di famiglia: 200.000 × 0,25 × 0,45 = 22.500 coupé 1400', '22500 PIANIFICAZIONE',
  `${n(r.b.righe.find(x => x.articoloId === M1400.id).lordo)} ${r.b.righe.find(x => x.articoloId === COUPE.id).azione}`);
r = await A('POST', '/api/distinte-base', { articoloId: COUPE.id, righe: [riga(M1400, 1)], fasi: [{ processoId: 1, tempoCiclo: 1 }] });
verifica('un codice fittizio non ha ciclo di lavorazione', 422, r.s);
r = await A('GET', '/api/distinte-base');
verifica('elenco: distinta di pianificazione riconosciuta', true, r.b.find(d => d.articoloId === FAM.id)?.pianificazione);

// ------------------------------------------------------------------ distinta per opzioni (configuratore)
const AUTO = await art('AUTO', 'PRODOTTO_FINITO');
const TEL = await art('TELAIO', 'MATERIA_PRIMA');
const ROSSO = await art('ROSSO', 'MATERIA_PRIMA');
const BLU = await art('BLU', 'MATERIA_PRIMA');
const C1200 = await art('M1200', 'MATERIA_PRIMA');
const C2000 = await art('M2000', 'MATERIA_PRIMA');
const TETTO = await art('TETTO', 'MATERIA_PRIMA');
const CAVO = await art('CAVO', 'MATERIA_PRIMA');
r = await A('POST', '/api/distinte-base', { articoloId: AUTO.id,
  righe: [riga(TEL, 1), riga(ROSSO, 1, { variante: 'colore' }), riga(BLU, 1, { variante: 'colore', predefinita: true }),
    riga(C1200, 1, { variante: 'motore', predefinita: true }), riga(C2000, 1, { variante: 'motore' }),
    riga(TETTO, 1, { opzionale: true }), riga(CAVO, 2, { parametro: 'l' })],
  parametri: [{ codice: 'L', descrizione: 'Lunghezza', unitaMisura: 'M', minimo: 1, massimo: 5, predefinito: 2 }],
  vincoli: [{ tipo: 'ESCLUDE', seComponenteId: ROSSO.id, alloraComponenteId: C2000.id, note: 'non a catalogo' },
    { tipo: 'RICHIEDE', seComponenteId: C2000.id, alloraComponenteId: TETTO.id }] });
verifica('distinta per opzioni: varianti, parametro e vincoli salvati', '201 COLORE 1 2 true',
  `${r.s} ${r.b.righe?.[1]?.variante} ${r.b.parametri?.length} ${r.b.vincoli?.length} ${r.b.configurabile}`);
const DA = (await A('POST', '/api/distinte-base/' + r.b.id + '/rilascia')).b;
const rid = a => DA.righe.find(x => x.componenteId === a.id).id;
r = await A('GET', `/api/distinte-base/${DA.id}/opzioni`);
verifica('questionario: 2 gruppi, 1 accessorio, 1 parametro', '2 1 1',
  `${r.b.gruppi.length} ${r.b.facoltative.length} ${r.b.parametri.length}`);
r = await A('GET', `/api/distinte-base/${DA.id}/configura?scelte=${rid(C2000)}&parametri=L:3`);
verifica('configurazione blu 2000: il tetto entra da solo, cavo 6', true,
  r.b.radice.componenti.some(c => c.articoloId === TETTO.id) && n(r.b.radice.componenti.find(c => c.articoloId === CAVO.id).quantitaTotale) === 6);
verifica('descrizione della configurazione', true, /MOTORE: M2000/.test(r.b.descrizione) && /L = 3 M/.test(r.b.descrizione));
r = await A('GET', `/api/distinte-base/${DA.id}/configura?scelte=${rid(ROSSO)},${rid(C2000)}`);
verifica('rosso 2000: combinazione non ammessa', true, r.s === 422 && /esclude/.test(r.b.detail));
r = await A('GET', `/api/distinte-base/${DA.id}/configura?parametri=L:9`);
verifica('parametro fuori intervallo: 422', 422, r.s);
r = await A('GET', `/api/distinte-base/${DA.id}/esplosione?completa=true`);
verifica('esplosione completa: tutte le 7 righe', 7, r.b.radice.componenti.length);
for (const a of [TEL, BLU, C2000, TETTO, CAVO]) await carico(a.id, 100);
r = await A('POST', '/api/produzione', { distintaId: DA.id, quantita: 2,
  configurazione: { scelte: [rid(C2000)], parametri: { L: 3 } } });
const OP = r.b;
verifica('ordine di produzione configurato', '201 true',
  `${r.s} ${/M2000/.test(OP.configurazione || '')}`);
verifica('materiali dell\'ordine: telaio, blu, 2000, tetto, cavo 12', 'true 12',
  `${[TEL, BLU, C2000, TETTO].every(a => OP.righe.some(x => x.articoloId === a.id))} ${n(OP.righe.find(x => x.articoloId === CAVO.id)?.quantitaPrevista)}`);
r = await A('PUT', '/api/produzione/' + OP.id, { quantita: 1, data: OP.data, depositoId: OP.depositoId });
verifica('cambio quantità: i materiali si ricalcolano con la stessa configurazione', 6,
  n(r.b.righe.find(x => x.articoloId === CAVO.id)?.quantitaPrevista));
r = await A('POST', '/api/produzione/' + OP.id + '/conferma');
verifica('ordine configurato confermato', 'CONFERMATO', r.b.stato);

// ------------------------------------------------------------------ fantasma
r = await A('POST', '/api/processi', { codice: cod('VERN'), descrizione: 'Verniciatura', costoOrario: 60 });
const VERN = r.b;
const GREZZO = await art('GREZZO', 'MATERIA_PRIMA');
const VITE = await art('VITE', 'MATERIA_PRIMA');
const VERNICIATO = await art('VERNICIATO', 'SEMILAVORATO', { gestitoAMagazzino: false });
const PF = await art('PF', 'PRODOTTO_FINITO');
await distinta(VERNICIATO, [riga(GREZZO, 2)], { fasi: [{ processoId: VERN.id, tempoCiclo: 1, attrezzature: 'Pistola a spruzzo' }] });
const DPF = await distinta(PF, [riga(VERNICIATO, 1), riga(VITE, 4)]);
verifica('riga del fantasma riconosciuta', true, DPF.righe[0].fantasma);
await carico(GREZZO.id, 100);
await carico(VITE.id, 100);
r = await A('POST', '/api/produzione', { distintaId: DPF.id, quantita: 10 });
verifica('ordine: si prelevano grezzo (20) e viti, non il fantasma', '20 false',
  `${n(r.b.righe.find(x => x.articoloId === GREZZO.id)?.quantitaPrevista)} ${r.b.righe.some(x => x.articoloId === VERNICIATO.id)}`);
r = await A('POST', '/api/produzione/' + r.b.id + '/conferma');
verifica('la verniciatura del fantasma entra nel costo (10 minuti = 10 €)', 10, n(r.b.costoLavorazioni));
const dv = (await A('GET', '/api/distinte-base')).b.find(d => d.articoloId === VERNICIATO.id);
r = await A('GET', '/api/distinte-base/' + dv.id);
verifica('attrezzature della fase salvate', 'Pistola a spruzzo', r.b.fasi[0].attrezzature);
r = await A('PUT', '/api/articoli/' + GREZZO.id, { ...GREZZO, gestitoAMagazzino: false });
verifica('con giacenza un articolo resta gestito a magazzino', 422, r.s);

// ------------------------------------------------------------------ distinta combinata e lead time
const MOT = await art('MOTORE', 'MATERIA_PRIMA', { leadTimeGiorni: 20 });
const CAMB = await art('CAMBIO', 'MATERIA_PRIMA', { leadTimeGiorni: 5 });
const GRP = await art('GRUPPO', 'SEMILAVORATO', { leadTimeGiorni: 3 });
const VEIC = await art('VEICOLO', 'PRODOTTO_FINITO', { leadTimeGiorni: 2 });
await distinta(GRP, [riga(MOT, 1)]);
const DV = await distinta(VEIC, [riga(GRP, 1, { vista: 'TECNICA' }), riga(MOT, 1, { vista: 'PRODUZIONE' }), riga(CAMB, 1)]);
r = await A('GET', `/api/distinte-base/${DV.id}/esplosione`);
verifica('vista di produzione: motore e cambio; lead time cumulativo 22', 'true 22',
  `${r.b.radice.componenti.map(c => c.articoloId).join() === [MOT.id, CAMB.id].join()} ${r.b.leadTimeCumulativo}`);
r = await A('GET', `/api/distinte-base/${DV.id}/esplosione?vista=TECNICA`);
verifica('vista tecnica: gruppo e cambio; lead time 25', 'true 25',
  `${r.b.radice.componenti.map(c => c.articoloId).join() === [GRP.id, CAMB.id].join()} ${r.b.leadTimeCumulativo}`);

// ------------------------------------------------------------------ distinte uguali
const U1 = await art('U1', 'PRODOTTO_FINITO');
const U2 = await art('U2', 'PRODOTTO_FINITO');
await distinta(U1, [riga(MOT, 1), riga(CAMB, 2)]);
await distinta(U2, [riga(CAMB, 2), riga(MOT, 1)]);
r = await A('GET', '/api/distinte-base/duplicati');
verifica('distinte uguali segnalate', true, r.b.some(g => g.distinte.some(d => d.articoloId === U1.id) && g.distinte.some(d => d.articoloId === U2.id)));

console.log(`\n${ok} OK, ${ko} KO`);
process.exit(ko ? 1 : 0);
