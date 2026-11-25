// Prova dal vivo del modulo Vendite. Lavora nell'azienda "collaudo-vendite" (creata se manca,
// disattivata alla fine) per non lasciare documenti numerati nell'azienda demo.
const B = 'http://localhost:8080';
const T = 'collaudo-vendite';
let ok = 0, ko = 0;
const oggi = new Date().toISOString().slice(0, 10);
const fra = g => new Date(Date.now() + g * 864e5).toISOString().slice(0, 10);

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
const nota = r => (r.b && r.b.detail) ? '    → ' + r.b.detail : '';

const TS = await login('admin');
const A = (m, u, c) => req(m, u, TS, c, T);

// ------------------------------------------------------------------ preparazione
const azienda = { id: T, ragioneSociale: 'Collaudo vendite S.r.l.', partitaIva: '01234567897', regimeFiscale: 'RF01',
  indirizzo: 'Via Prova', numeroCivico: '1', cap: '20100', comune: 'Milano', provincia: 'MI', nazione: 'IT', attivo: true };
let r = await req('POST', '/api/admin/tenants', TS, azienda);
if (r.s !== 201) r = await req('PUT', '/api/admin/tenants/' + T, TS, azienda);
verifica('azienda di collaudo pronta', true, r.s === 200 || r.s === 201);

const suf = Date.now().toString(36).toUpperCase();
const art = async (codice, tipo, prezzo) => (await A('POST', '/api/articoli', { codice: codice + '-' + suf,
  descrizione: codice + ' di prova', tipo, unitaMisura: tipo === 'SERVIZIO' ? 'H' : 'PZ', prezzoVendita: prezzo,
  aliquotaIva: 22, prezzoAcquisto: 100 })).b.id;
const TAV = await art('TAV', 'PRODOTTO_FINITO', 390);
const MON = await art('MON', 'SERVIZIO', 35);
const cliente = async (nome, piva) => {
  const r = await A('POST', '/api/soggetti', { tipo: 'CLIENTE', denominazione: nome + ' ' + suf, partitaIva: piva,
    codiceFiscale: piva, indirizzo: 'Via Roma', numeroCivico: '1', cap: '00100', comune: 'Roma', provincia: 'RM',
    nazione: 'IT', codiceDestinatario: 'ABC1234' });
  if (r.s !== 201) throw new Error('cliente ' + r.s + ' ' + JSON.stringify(r.b));
  return r.b.id;
};
const C1 = await cliente('Cliente Uno', '12345678903');
const C2 = await cliente('Cliente Due', '11223344554');
r = await A('POST', '/api/magazzino/movimenti', { articoloId: TAV, tipo: 'CARICO', causale: 'GIACENZA_INIZIALE', quantita: 10 });
verifica('carico iniziale 10 tavoli', 201, r.s);
const giac = async () => (await A('GET', '/api/magazzino/giacenze?q=TAV-' + suf)).b.find(g => g.articoloId === TAV);

// ------------------------------------------------------------------ offerta
r = await A('POST', '/api/offerte', { data: oggi, clienteId: C1, validaFino: fra(30),
  righe: [{ articoloId: TAV, quantita: 3 }, { articoloId: MON, quantita: 2 }] });
verifica('offerta creata', 201, r.s);
const OFF = r.b.id;
verifica('prezzo preso dall\'articolo', 390, Number(r.b.righe[0].prezzoUnitario));
verifica('totali offerta (1240 + IVA)', '1240.00 1512.80', `${Number(r.b.imponibileTotale).toFixed(2)} ${Number(r.b.totale).toFixed(2)}`);
verifica('offerta numerata alla creazione', true, /^\d+\/\d{4}$/.test(r.b.numeroCompleto));
r = await A('POST', `/api/offerte/${OFF}/stato`, { stato: 'ACCETTATA' });
verifica('accettazione solo generando l\'ordine', 422, r.s);
r = await A('POST', `/api/offerte/${OFF}/stato`, { stato: 'INVIATA' });
verifica('offerta inviata', 'INVIATA', r.b.stato);

r = await A('POST', `/api/offerte/${OFF}/ordine`, { riferimentoCliente: 'ODA-77', dataConsegna: fra(10) });
verifica('ordine dall\'offerta', 201, r.s);
const ORD = r.b.id, RT = r.b.righe[0].id, RM = r.b.righe[1].id;
verifica('ordine aperto con riferimento all\'offerta', `APERTO ${OFF}`, `${r.b.stato} ${r.b.offertaId}`);
r = await A('GET', `/api/offerte/${OFF}`);
verifica('offerta accettata e collegata', `ACCETTATA ${ORD}`, `${r.b.stato} ${r.b.ordineId}`);
r = await A('POST', `/api/offerte/${OFF}/ordine`);
verifica('una sola volta', 422, r.s);

let g = await giac();
verifica('giacenza 10, impegnato 3, disponibile 7', '10 3 7', `${+g.giacenza} ${+g.impegnato} ${+g.disponibile}`);

// ------------------------------------------------------------------ DDT
r = await A('POST', '/api/ddt/da-ordini', { ordineIds: [ORD] });
verifica('DDT in bozza dall\'ordine', '201 2 BOZZA null', `${r.s} ${r.b.righe?.length} ${r.b.stato} ${r.b.numero}`);
const DDT1 = r.b.id;
const ddtBase = d => ({ ...d, righe: undefined });
let ddt = r.b;
r = await A('PUT', `/api/ddt/${DDT1}`, { ...ddtBase(ddt), numeroColli: 2, aspettoBeni: 'Scatole', righe: [{ ordineRigaId: RT, quantita: 5 }] });
verifica('bozza modificata (5 tavoli, oltre il residuo)', '200 1', `${r.s} ${r.b.righe?.length}`);
verifica('riga collegata all\'ordine', true, String(r.b.righe?.[0]?.riferimentoOrdine).startsWith('Ordine '));
r = await A('POST', `/api/ddt/${DDT1}/emetti`);
verifica('emissione bloccata oltre il residuo', 422, r.s); console.log(nota(r));
r = await A('PUT', `/api/ddt/${DDT1}`, { ...ddtBase(ddt), numeroColli: 2, righe: [{ ordineRigaId: RT, quantita: 2 }] });
r = await A('POST', `/api/ddt/${DDT1}/emetti`);
verifica('DDT emesso e numerato', 'EMESSO true', `${r.b.stato} ${r.b.numero != null}`);
const numDdt1 = r.b.numeroCompleto;

r = await A('GET', `/api/ordini-clienti/${ORD}`);
verifica('ordine evaso in parte (2 su 3)', 'PARZIALE 2 1', `${r.b.stato} ${+r.b.righe[0].quantitaEvasa} ${+r.b.righe[0].quantitaResidua}`);
g = await giac();
verifica('magazzino scaricato dal DDT: giacenza 8, impegnato 1', '8 1', `${+g.giacenza} ${+g.impegnato}`);
r = await A('GET', `/api/magazzino/movimenti?articoloId=${TAV}`);
const mov = r.b.find(m => m.ddtId === DDT1);
verifica('movimento collegato al DDT', true, !!mov);
r = await A('DELETE', `/api/magazzino/movimenti/${mov.id}`);
verifica('movimento del DDT non eliminabile a mano', 422, r.s);

r = await A('POST', `/api/ddt/${DDT1}/riapri`);
verifica('DDT riaperto mantiene il numero', `BOZZA ${numDdt1}`, `${r.b.stato} ${r.b.numeroCompleto}`);
g = await giac();
r = await A('GET', `/api/ordini-clienti/${ORD}`);
verifica('riapertura annulla scarico ed evasione', '10 APERTO', `${+g.giacenza} ${r.b.stato}`);
r = await A('POST', `/api/ddt/${DDT1}/emetti`);
verifica('riemesso con lo stesso numero', `EMESSO ${numDdt1}`, `${r.b.stato} ${r.b.numeroCompleto}`);

r = await A('POST', '/api/ddt', { data: oggi, destinatarioId: C2, righe: [{ ordineRigaId: RT, quantita: 1 }] });
verifica('ordine di un altro cliente rifiutato', 422, r.s); console.log(nota(r));
r = await A('POST', '/api/ddt', { data: oggi, destinatarioId: C1, vettore: 'Corriere Prova', trasportoACura: 'VETTORE',
  righe: [{ ordineRigaId: RT, quantita: 1 }, { descrizione: 'Imballo speciale', quantita: 1, prezzoUnitario: 15 }] });
verifica('secondo DDT manuale con riga libera', 201, r.s);
const DDT2 = r.b.id;
r = await A('POST', `/api/ddt/${DDT2}/emetti`);
verifica('secondo DDT emesso', 'EMESSO', r.b.stato);
r = await A('GET', `/api/ordini-clienti/${ORD}`);
verifica('tavoli consegnati, montaggio no: ancora parziale', 'PARZIALE 3 0', `${r.b.stato} ${+r.b.righe[0].quantitaEvasa} ${+r.b.righe[0].quantitaResidua}`);
r = await A('GET', `/api/ddt?daFatturare=true&destinatarioId=${C1}`);
verifica('due DDT da fatturare', 2, r.b.length);

// ------------------------------------------------------------------ fattura differita
r = await A('POST', '/api/fatture/da-ddt', { ddtIds: [DDT1, DDT2] });
verifica('fattura differita in bozza', '201 TD24 3', `${r.s} ${r.b.tipoDocumento} ${r.b.righe?.length}`);
let FAT = r.b.id, fattura = r.b;
verifica('righe con riferimento al DDT', numDdt1, r.b.righe[0].riferimentoDdt);
r = await A('GET', `/api/ddt/${DDT1}`);
verifica('DDT assegnato alla fattura', `FATTURATO ${FAT}`, `${r.b.stato} ${r.b.fatturaId}`);
r = await A('POST', '/api/fatture/da-ddt', { ddtIds: [DDT1] });
verifica('DDT già fatturato non si rifattura', 422, r.s);
r = await A('PUT', `/api/fatture/${FAT}`, { ...fattura, righe: fattura.righe.slice(1) });
verifica('le righe dei DDT non si tolgono dalla bozza', 422, r.s);
r = await A('PUT', `/api/fatture/${FAT}`, { ...fattura, causale: 'Fornitura novembre',
  righe: fattura.righe.map((x, i) => i === 0 ? { ...x, prezzoUnitario: 380 } : x) });
verifica('prezzo modificabile in bozza', '200 380', `${r.s} ${+r.b.righe?.[0]?.prezzoUnitario}`);
r = await A('DELETE', `/api/fatture/${FAT}`);
verifica('bozza eliminata', 204, r.s);
r = await A('GET', `/api/ddt/${DDT1}`);
verifica('DDT di nuovo da fatturare', 'EMESSO null', `${r.b.stato} ${r.b.fatturaId}`);

r = await A('POST', '/api/fatture/da-ddt', { ddtIds: [DDT2, DDT1] });
FAT = r.b.id;
r = await A('POST', `/api/fatture/${FAT}/emetti`);
verifica('fattura differita emessa', 'EMESSA', r.b.stato); console.log(nota(r));
r = await A('GET', `/api/fatture/${FAT}/xml`);
const xml = String(r.b);
verifica('XML con due blocchi DatiDDT', 2, (xml.match(/<DatiDDT>/g) || []).length);
verifica('XML tipo TD24', true, xml.includes('<TipoDocumento>TD24</TipoDocumento>'));
g = await giac();
verifica('nessun doppio scarico: giacenza 7', 7, +g.giacenza);
r = await A('POST', `/api/ddt/${DDT1}/riapri`);
verifica('DDT fatturato non si riapre', 422, r.s);

// ------------------------------------------------------------------ fattura immediata del residuo
r = await A('POST', '/api/fatture/da-ordini', { ordineIds: [ORD] });
verifica('fattura immediata del residuo (montaggio)', '201 TD01 1 2', `${r.s} ${r.b.tipoDocumento} ${r.b.righe?.length} ${+r.b.righe?.[0]?.quantita}`);
const FAT2 = r.b.id;
r = await A('GET', `/api/ordini-clienti/${ORD}`);
verifica('la bozza non evade', 'PARZIALE', r.b.stato);
r = await A('POST', `/api/fatture/${FAT2}/emetti`);
verifica('fattura immediata emessa', 'EMESSA', r.b.stato); console.log(nota(r));
r = await A('GET', `/api/ordini-clienti/${ORD}`);
verifica('ordine evaso', 'EVASO', r.b.stato);
r = await A('GET', `/api/ordini-clienti/righe-da-evadere?clienteId=${C1}`);
verifica('portafoglio del cliente vuoto', 0, r.b.length);
r = await A('DELETE', `/api/ordini-clienti/${ORD}`);
verifica('ordine evaso non si elimina', 422, r.s);
r = await A('POST', `/api/fatture/${FAT2}/riapri`);
r = await A('GET', `/api/ordini-clienti/${ORD}`);
verifica('riaprire la fattura riapre l\'evasione', 'PARZIALE', r.b.stato);
r = await A('POST', `/api/fatture/${FAT2}/emetti`);
verifica('riemessa', 'EMESSA', r.b.stato);

// ------------------------------------------------------------------ altri passaggi
r = await A('POST', '/api/offerte', { data: oggi, clienteId: C2, righe: [{ descrizione: 'Consulenza', quantita: 1, prezzoUnitario: 500 }] });
const OFF2 = r.b.id;
r = await A('POST', `/api/offerte/${OFF2}/stato`, { stato: 'RIFIUTATA', motivo: 'Prezzo alto' });
verifica('offerta rifiutata con motivo', 'RIFIUTATA Prezzo alto', `${r.b.stato} ${r.b.motivoRifiuto}`);
r = await A('DELETE', `/api/offerte/${OFF2}`);
verifica('offerta rifiutata eliminata', 204, r.s);

r = await A('POST', '/api/ordini-clienti', { data: oggi, clienteId: C2, righe: [{ articoloId: TAV, quantita: 4 }] });
verifica('ordine manuale', 201, r.s);
const ORD2 = r.b.id;
let ordine2 = r.b;
r = await A('PUT', `/api/ordini-clienti/${ORD2}`, { ...ordine2, righe: [...ordine2.righe, { articoloId: MON, quantita: 1 }] });
verifica('riga aggiunta mantenendo l\'id della prima', `2 ${ordine2.righe[0].id}`, `${r.b.righe?.length} ${r.b.righe?.[0]?.id}`);
r = await A('POST', `/api/ordini-clienti/${ORD2}/annulla`);
verifica('annullato', 'ANNULLATO', r.b.stato);
g = await giac();
verifica('ordine annullato non impegna', 0, +g.impegnato);
r = await A('POST', `/api/ordini-clienti/${ORD2}/riattiva`);
verifica('riattivato', 'APERTO', r.b.stato);
r = await A('POST', `/api/ordini-clienti/${ORD2}/chiudi`);
verifica('chiuso a saldo', 'EVASO', r.b.stato);
r = await A('DELETE', `/api/ordini-clienti/${ORD2}`);
verifica('ordine mai consegnato eliminato', 204, r.s);

// ------------------------------------------------------------------ permessi (azienda demo, sola lettura)
const TC = await login('commerciale'), TP = await login('produzione'), TL = await login('lettura');
r = await req('GET', '/api/offerte', TC);
verifica('commerciale vede le offerte demo', true, r.s === 200 && r.b.length >= 1);
r = await req('POST', '/api/offerte', TP, {});
verifica('produzione non crea offerte', 403, r.s);
r = await req('GET', '/api/ordini-clienti', TP);
verifica('produzione legge gli ordini', 200, r.s);
r = await req('POST', '/api/fatture/da-ddt', TP, { ddtIds: [1] });
verifica('produzione non fattura i DDT', 403, r.s);
r = await req('POST', '/api/ddt', TL, {});
verifica('sola lettura non crea DDT', 403, r.s);
r = await req('GET', '/api/auth/me', TP);
verifica('profilo con i nuovi moduli', 'LETTURA SCRITTURA',
  `${r.b.aziende?.[0]?.permessi?.VENDITE} ${r.b.aziende?.[0]?.permessi?.DDT}`);
r = await req('GET', '/api/ddt/causali', TC);
verifica('causali di trasporto come dati', 6, r.b.length);

r = await req('PUT', '/api/admin/tenants/' + T, TS, { ...azienda, attivo: false });
verifica('azienda di collaudo disattivata', 200, r.s);
console.log(`----- ${ok} OK, ${ko} KO`);
