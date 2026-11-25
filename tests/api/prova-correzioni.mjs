// Prova delle correzioni emerse dal manuale (solo letture e operazioni annullate sull'azienda demo).
const B = 'http://localhost:8080';
let ok = 0, ko = 0;
const verifica = (d, a, o) => { if (String(a) === String(o)) { ok++; console.log('OK  ' + d); } else { ko++; console.log(`KO  ${d}: atteso [${a}] ottenuto [${o}]`); } };
async function req(m, u, t, c, ten) {
  const h = { 'Content-Type': 'application/json' };
  if (t) h.Authorization = 'Bearer ' + t;
  if (ten) h['X-Tenant-ID'] = ten;
  const r = await fetch(B + u, { method: m, headers: h, body: c === undefined ? undefined : JSON.stringify(c) });
  const x = await r.text(); let b; try { b = JSON.parse(x); } catch { b = x; }
  return { s: r.status, b };
}
const login = async u => (await req('POST', '/api/auth/login', null, { username: u, password: 'SgaDemo2026' })).b.token;
const TA = await login('amministratore'), TC = await login('commerciale'), TS = await login('admin');
const T = 'collaudo-vendite';
const azT = (await req('GET', '/api/admin/tenants', TS)).b.find(a => a.id === T);
await req('PUT', '/api/admin/tenants/' + T, TS, { ...azT, attivo: true });

let r = await req('GET', '/api/registro-attivita?azione=ACCESSO&dimensione=50', TA, undefined, 'demo');
verifica('registro azienda mostra gli accessi', true, r.b.totaleElementi > 0 && r.b.contenuto.some(v => v.username === 'commerciale'));

r = await req('GET', '/api/fatture/conti-incasso', TC);
verifica('commerciale vede i conti di incasso', true, r.s === 200 && r.b.length >= 1 && r.b.every(c => c.liquidita));
r = await req('GET', '/api/contabilita/conti', TC);
verifica('ma non il piano dei conti', 403, r.s);

r = await req('GET', '/api/auth/me', TC);
const ruoli = (await req('GET', '/api/utenti/ruoli', TA, undefined, 'demo')).b;
verifica('nomi dei moduli come nel menu', true, JSON.stringify(ruoli).includes('Impostazioni azienda') && JSON.stringify(ruoli).includes('Controllo magazzino'));

r = await req('GET', '/api/offerte?q=1/' + new Date().getFullYear(), TC);
verifica('ricerca offerta per numero', true, r.s === 200 && r.b.some(o => o.numero === '1/' + new Date().getFullYear()));

const az = (await req('GET', '/api/azienda', TA, undefined, 'demo')).b;
r = await req('PUT', '/api/azienda', TA, { ...az, partitaIva: '01234567890' }, 'demo');
verifica('partita IVA azienda errata bloccata al salvataggio', 422, r.s); console.log('    → ' + r.b.detail);
if (r.s === 200) await req('PUT', '/api/azienda', TA, az, 'demo');

// Offerta di prova: bozza -> rifiutata -> bozza, poi eliminata
const clienti = (await req('GET', '/api/soggetti', TS, undefined, T)).b;
const cliente = clienti.find(s => s.tipo !== 'FORNITORE');
r = await req('POST', '/api/offerte', TS, { data: new Date().toISOString().slice(0, 10), clienteId: cliente.id, righe: [{ descrizione: 'Prova', quantita: 1, prezzoUnitario: 1 }] }, T);
const id = r.b.id;
await req('POST', `/api/offerte/${id}/stato`, TS, { stato: 'RIFIUTATA', motivo: 'prova' }, T);
r = await req('POST', `/api/offerte/${id}/stato`, TS, { stato: 'BOZZA' }, T);
verifica('offerta rifiutata torna in bozza', 'BOZZA null', `${r.b.stato} ${r.b.motivoRifiuto}`);
r = await req('DELETE', `/api/offerte/${id}`, TS, undefined, T);
verifica('offerta di prova eliminata', 204, r.s);

// Soggetto con prefisso IT: creato e poi eliminato
r = await req('POST', '/api/soggetti', TS, { tipo: 'CLIENTE', denominazione: 'Prova prefisso IT', partitaIva: 'IT 12345678903', indirizzo: 'Via X', cap: '00100', comune: 'Roma', provincia: 'RM', nazione: 'IT' }, T);
verifica('partita IVA con prefisso IT accettata', '201 12345678903', `${r.s} ${r.b.partitaIva}`);
if (r.s === 201) { r = await req('DELETE', `/api/soggetti/${r.b.id}`, TS, undefined, T); verifica('soggetto di prova eliminato', 204, r.s); }
await req("PUT", "/api/admin/tenants/" + T, TS, { ...azT, attivo: false });
console.log(`----- ${ok} OK, ${ko} KO`);
