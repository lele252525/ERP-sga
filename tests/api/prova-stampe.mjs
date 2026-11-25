// Prova dal vivo di stampe PDF, logo e riferimento delle note di credito.
// Scrive solo nell'azienda "collaudo-vendite" (riattivata e poi disattivata); sull'azienda demo solo letture.
import { writeFileSync, mkdirSync } from 'node:fs';
import { deflateSync, crc32 } from 'node:zlib';

const B = 'http://localhost:8080';
const T = 'collaudo-vendite';
const DIR = new URL('./pdf/', import.meta.url);
mkdirSync(DIR, { recursive: true });
let ok = 0, ko = 0;
const oggi = new Date().toISOString().slice(0, 10);
const fra = g => new Date(Date.now() + g * 864e5).toISOString().slice(0, 10);
const verifica = (d, a, o) => { if (String(a) === String(o)) { ok++; console.log('OK  ' + d); } else { ko++; console.log(`KO  ${d}: atteso [${a}] ottenuto [${o}]`); } };
const nota = r => (r.b && r.b.detail) ? '    → ' + r.b.detail : '';

async function req(m, u, t, c, ten, tipo) {
  const h = {};
  if (c !== undefined) h['Content-Type'] = tipo || 'application/json';
  if (t) h.Authorization = 'Bearer ' + t;
  if (ten) h['X-Tenant-ID'] = ten;
  const corpo = c === undefined ? undefined : (tipo ? c : JSON.stringify(c));
  const r = await fetch(B + u, { method: m, headers: h, body: corpo });
  const ct = r.headers.get('content-type') || '';
  let b;
  if (ct.includes('pdf') || ct.startsWith('image/')) b = Buffer.from(await r.arrayBuffer());
  else { const x = await r.text(); try { b = JSON.parse(x); } catch { b = x; } }
  return { s: r.status, b, ct, cd: r.headers.get('content-disposition') || '' };
}
const login = async u => (await req('POST', '/api/auth/login', null, { username: u, password: 'SgaDemo2026' })).b.token;

// PNG RGB disegnato a mano: fondo blu scuro con tre barre chiare
function png(w, h) {
  const righe = [];
  for (let y = 0; y < h; y++) {
    const r = Buffer.alloc(1 + w * 3);
    for (let x = 0; x < w; x++) {
      const barra = y > 20 && y < h - 20 && [[20, 60], [80, 120], [140, 180]].some(([a, b]) => x >= a && x < b);
      const c = barra ? [0xE8, 0xB0, 0x30] : [0x1B, 0x3A, 0x5C];
      c.forEach((v, i) => { r[1 + x * 3 + i] = v; });
    }
    righe.push(r);
  }
  const blocco = (tipo, dati) => {
    const l = Buffer.alloc(4); l.writeUInt32BE(dati.length);
    const td = Buffer.concat([Buffer.from(tipo), dati]);
    const c = Buffer.alloc(4); c.writeUInt32BE(crc32(td));
    return Buffer.concat([l, td, c]);
  };
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 2;
  return Buffer.concat([Buffer.from([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]), blocco('IHDR', ihdr),
    blocco('IDAT', deflateSync(Buffer.concat(righe))), blocco('IEND', Buffer.alloc(0))]);
}
const salva = (nome, r) => { if (Buffer.isBuffer(r.b)) writeFileSync(new URL(nome, DIR), r.b); };
const pdfValido = r => r.s === 200 && r.ct.includes('application/pdf') && Buffer.isBuffer(r.b) && r.b.subarray(0, 5).toString() === '%PDF-';

const TS = await login('admin');
const A = (m, u, c, tipo) => req(m, u, TS, c, T, tipo);
const azT = (await req('GET', '/api/admin/tenants', TS)).b.find(a => a.id === T);
let r = await req('PUT', '/api/admin/tenants/' + T, TS, { ...azT, attivo: true, ragioneSociale: 'Collaudo vendite S.r.l.',
  telefono: '02 1234567', email: 'info@collaudo.example', pec: 'collaudo@pec.example', iban: 'IT60X0542811101000000123456' });
verifica('azienda di collaudo attiva', 200, r.s);

// ------------------------------------------------------------------ logo
r = await A('PUT', '/api/azienda/logo', Buffer.from('non sono un png'), 'image/png');
verifica('logo: testo spacciato per PNG rifiutato', 422, r.s); console.log(nota(r));
r = await A('PUT', '/api/azienda/logo', Buffer.from('ciao'), 'text/plain');
verifica('logo: formato non immagine rifiutato', 415, r.s);
const grande = Buffer.concat([png(10, 10), Buffer.alloc(1024 * 1024 + 10)]);
r = await A('PUT', '/api/azienda/logo', grande, 'image/png');
verifica('logo oltre 1 MB rifiutato', 422, r.s); console.log(nota(r));
const logo = png(360, 100);
r = await A('PUT', '/api/azienda/logo', logo, 'image/png');
verifica('logo PNG caricato', '200 image/png 360 100', `${r.s} ${r.b.tipo} ${r.b.larghezza} ${r.b.altezza}`);
r = await A('GET', '/api/azienda/logo');
verifica('logo riletto identico', `200 ${logo.length}`, `${r.s} ${r.b.length}`);

// ------------------------------------------------------------------ documenti
const suf = Date.now().toString(36).toUpperCase();
const art = async (codice, tipo, prezzo) => (await A('POST', '/api/articoli', { codice: codice + '-' + suf,
  descrizione: codice + ' di prova', tipo, unitaMisura: tipo === 'SERVIZIO' ? 'H' : 'PZ', prezzoVendita: prezzo,
  aliquotaIva: 22, prezzoAcquisto: 100 })).b.id;
const TAV = await art('TAV', 'PRODOTTO_FINITO', 390);
const MON = await art('MON', 'SERVIZIO', 35);
await A('POST', '/api/magazzino/movimenti', { articoloId: TAV, tipo: 'CARICO', causale: 'GIACENZA_INIZIALE', quantita: 100 });
const cliente = async (nome, piva) => (await A('POST', '/api/soggetti', { tipo: 'CLIENTE', denominazione: nome + ' ' + suf,
  partitaIva: piva, codiceFiscale: piva, indirizzo: 'Via Giuseppe Garibaldi', numeroCivico: '128/B', cap: '00100',
  comune: 'Roma', provincia: 'RM', nazione: 'IT', codiceDestinatario: 'ABC1234' })).b.id;
const C1 = await cliente('Arredamenti Bianchi & Figli S.n.c.', '12345678903');
const C2 = await cliente('Altro cliente', '11223344554');

const righe = [{ articoloId: TAV, quantita: 3, scontoPercentuale: 10 }, { articoloId: MON, quantita: 2.5 },
  { descrizione: 'Personalizzazione con incisione del logo sul piano, finitura “noce canaletto” – consegna al piano con montaggio incluso; colori à la carte: è possibile scegliere tra 12 tinte.', quantita: 1, prezzoUnitario: 120, aliquotaIva: 22 }];
for (let i = 1; i <= 34; i++) righe.push({ descrizione: `Ricambio n. ${i}`, quantita: i, prezzoUnitario: 0.0125 * i, aliquotaIva: i % 5 ? 22 : 10 });
r = await A('POST', '/api/offerte', { data: oggi, clienteId: C1, validaFino: fra(30), riferimentoCliente: 'RDO 2026/45',
  terminiConsegna: '4 settimane dalla conferma', note: 'Prezzi validi per l\'intera fornitura.\nTrasporto a nostro carico.', righe });
verifica('offerta di prova con 37 righe', 201, r.s);
const OFF = r.b.id;
r = await A('GET', `/api/offerte/${OFF}/pdf`);
verifica('PDF offerta', true, pdfValido(r));
verifica('nome file offerta', true, /inline; filename=".*Offerta_\d+-\d{4}\.pdf"/.test(r.cd) || r.cd.includes('Offerta_'));
salva('offerta.pdf', r);
r = await A('GET', `/api/offerte/${OFF}/pdf?scarica=true`);
verifica('con ?scarica=true si scarica', true, r.cd.startsWith('attachment'));

await A('POST', `/api/offerte/${OFF}/stato`, { stato: 'INVIATA' });
r = await A('POST', `/api/offerte/${OFF}/ordine`, { riferimentoCliente: 'ODA-77', dataRiferimentoCliente: oggi, dataConsegna: fra(10) });
const ORD = r.b.id;
r = await A('GET', `/api/ordini-clienti/${ORD}/pdf`);
verifica('PDF conferma d\'ordine', true, pdfValido(r));
salva('ordine.pdf', r);

r = await A('POST', '/api/ddt/da-ordini', { ordineIds: [ORD] });
const DDT = r.b.id;
r = await A('GET', `/api/ddt/${DDT}/pdf`);
verifica('PDF DDT in bozza (nome "bozza")', true, pdfValido(r) && r.cd.includes('bozza'));
salva('ddt-bozza.pdf', r);
const ddt = { ...r.b, righe: undefined };
let d = (await A('GET', `/api/ddt/${DDT}`)).b;
r = await A('PUT', `/api/ddt/${DDT}`, { ...d, righe: d.righe.slice(0, 5).map(x => ({ ordineRigaId: x.ordineRigaId, quantita: x.quantita })),
  trasportoACura: 'VETTORE', vettore: 'Trasporti Veloci S.p.A. - Via del Porto 4, Genova', porto: 'FRANCO', aspettoBeni: 'Scatole su bancale',
  numeroColli: 4, pesoLordo: 182.5, pesoNetto: 170, dataOraTrasporto: new Date().toISOString(),
  destinazioneDenominazione: 'Cantiere Bianchi', destinazioneIndirizzo: 'Via dei Lavori 7', destinazioneCap: '00133',
  destinazioneComune: 'Roma', destinazioneProvincia: 'RM', destinazioneNazione: 'IT' });
verifica('DDT completato con i dati del trasporto', 200, r.s); if (r.s !== 200) console.log(JSON.stringify(r.b).slice(0, 400));
r = await A('POST', `/api/ddt/${DDT}/emetti`);
verifica('DDT emesso', 'EMESSO', r.b.stato); console.log(nota(r));
r = await A('GET', `/api/ddt/${DDT}/pdf`);
verifica('PDF DDT emesso', true, pdfValido(r) && r.cd.includes('DDT_'));
salva('ddt.pdf', r);

r = await A('POST', '/api/fatture/da-ddt', { ddtIds: [DDT] });
verifica('fattura differita dal DDT', 201, r.s);
const FAT = r.b.id;
r = await A('GET', `/api/fatture/${FAT}/pdf`);
verifica('PDF fattura in bozza', true, pdfValido(r));
salva('fattura-bozza.pdf', r);
r = await A('POST', `/api/fatture/${FAT}/emetti`);
verifica('fattura emessa', 'EMESSA', r.b.stato); console.log(nota(r));
const fattura = r.b;
r = await A('GET', `/api/fatture/${FAT}/pdf`);
verifica('PDF fattura di cortesia', true, pdfValido(r) && r.cd.includes('Fattura-differita_'));
salva('fattura.pdf', r);

// ------------------------------------------------------------------ nota di credito
const ncBase = { tipoDocumento: 'TD04', data: oggi, clienteId: C1, condizioniPagamento: 'TP02', modalitaPagamento: 'MP05',
  scaricaMagazzino: false, righe: [{ descrizione: 'Abbuono per graffio sul piano', quantita: 1, prezzoUnitario: 50, aliquotaIva: 22 }] };
r = await A('POST', '/api/fatture', ncBase);
verifica('nota di credito in bozza senza riferimento', 201, r.s);
const NC = r.b.id;
r = await A('POST', `/api/fatture/${NC}/emetti`);
verifica('emissione bloccata senza la fattura rettificata', 422, r.s); console.log(nota(r));
r = await A('PUT', `/api/fatture/${NC}`, { ...ncBase, fatturaCollegataNumero: '15/2025' });
verifica('numero senza data rifiutato', 422, r.s); console.log(nota(r));
const F2 = (await A('POST', '/api/fatture', { ...ncBase, tipoDocumento: 'TD01', clienteId: C2 })).b.id;
await A('POST', `/api/fatture/${F2}/emetti`);
r = await A('PUT', `/api/fatture/${NC}`, { ...ncBase, fatturaCollegataId: F2 });
verifica('fattura di un altro cliente rifiutata', 422, r.s); console.log(nota(r));
r = await A('PUT', `/api/fatture/${NC}`, { ...ncBase, fatturaCollegataId: FAT });
verifica('riferimento preso dalla fattura del gestionale', `200 ${fattura.numeroCompleto} ${fattura.data}`,
  `${r.s} ${r.b.fatturaCollegataNumero} ${r.b.fatturaCollegataData}`);
r = await A('POST', `/api/fatture/${NC}/emetti`);
verifica('nota di credito emessa', 'EMESSA', r.b.stato); console.log(nota(r));
r = await A('GET', `/api/fatture/${NC}/xml`);
verifica('XML con DatiFattureCollegate', true, String(r.b).replace(/>\s+</g, '><').includes(`<DatiFattureCollegate><IdDocumento>${fattura.numeroCompleto}</IdDocumento>`));
r = await A('GET', `/api/fatture/${NC}/pdf`);
verifica('PDF nota di credito', true, pdfValido(r) && r.cd.includes('Nota-di-credito_'));
salva('nota-credito.pdf', r);
r = await A('PUT', `/api/fatture/${F2}`, { ...ncBase, tipoDocumento: 'TD01', clienteId: C2, fatturaCollegataNumero: '1/2025', fatturaCollegataData: '2025-01-10' });
verifica('fattura emessa non modificabile (controllo esistente)', 422, r.s);

// ------------------------------------------------------------------ permessi e isolamento (azienda demo, sole letture)
r = await req('GET', `/api/fatture/${FAT}/pdf`, TS, undefined, 'demo');
verifica('fattura di un\'altra azienda: non trovata', 404, r.s);
r = await A('GET', '/api/fatture/99999999/pdf');
verifica('fattura inesistente: 404', 404, r.s);
const TL = await login('lettura'), TP = await login('produzione'), TC = await login('commerciale');
const fatDemo = (await req('GET', '/api/fatture', TL, undefined, 'demo')).b;
const offDemo = (await req('GET', '/api/offerte', TL, undefined, 'demo')).b;
if (fatDemo.length) {
  r = await req('GET', `/api/fatture/${fatDemo[0].id}/pdf`, TL, undefined, 'demo');
  verifica('Sola lettura stampa le fatture', true, pdfValido(r));
  salva('fattura-demo.pdf', r);
} else {
  r = await req('GET', `/api/offerte/${offDemo[0].id}/pdf`, TL, undefined, 'demo');
  verifica('Sola lettura stampa (offerta: la demo non ha fatture)', true, pdfValido(r));
}
// Il permesso si controlla prima di cercare il documento: 403 anche con un id qualsiasi
r = await req('GET', `/api/fatture/${fatDemo[0]?.id ?? 1}/pdf`, TP, undefined, 'demo');
verifica('Produzione non stampa le fatture', 403, r.s);
r = await req('GET', `/api/offerte/${offDemo[0].id}/pdf`, TP, undefined, 'demo');
verifica('Produzione stampa le offerte (consultazione)', true, pdfValido(r));
r = await req('PUT', '/api/azienda/logo', TC, logo, 'demo', 'image/png');
verifica('Commerciale non cambia il logo', 403, r.s);
r = await req('GET', '/api/azienda/logo', TL, undefined, 'demo');
verifica('azienda demo senza logo: 204', 204, r.s);

await req('PUT', '/api/admin/tenants/' + T, TS, { ...azT, attivo: false });
console.log(`----- ${ok} OK, ${ko} KO`);
