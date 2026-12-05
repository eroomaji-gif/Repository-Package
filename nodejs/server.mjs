// ตัวรับเหตุการณ์ไลฟ์ TikTok -> ส่งต่อเข้าหน้าเว็บผ่าน WebSocket
// ใช้ไลบรารี tiktok-live-connector (ไม่เป็นทางการ อาจพังเมื่อ TikTok เปลี่ยนระบบ)
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { WebSocketServer } from 'ws';
import * as TL from 'tiktok-live-connector';

const DIR = path.dirname(fileURLToPath(import.meta.url));
const PUB = path.join(DIR, 'public');
const SETF = path.join(DIR, 'settings.json');
const PORT = +process.env.PORT || 3000;
const HOST = process.env.HOST || '127.0.0.1'; // ฟังเฉพาะเครื่องนี้ ไม่เปิดให้คนอื่นเข้า
const MIME = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.json': 'application/json; charset=utf-8', '.png': 'image/png' };

let settings = {};
try { settings = JSON.parse(fs.readFileSync(SETF, 'utf8')); } catch {}

const server = http.createServer((req, res) => {
  let p = decodeURIComponent(new URL(req.url, 'http://x').pathname);
  if (p === '/') p = '/index.html';
  const f = path.normalize(path.join(PUB, p));
  if (!f.startsWith(PUB)) { res.writeHead(403); return res.end(); }
  fs.readFile(f, (e, d) => {
    if (e) { res.writeHead(404); return res.end('not found'); }
    res.writeHead(200, { 'Content-Type': MIME[path.extname(f)] || 'application/octet-stream' });
    res.end(d);
  });
});

const wss = new WebSocketServer({ server });
const send = (ws, o) => { if (ws.readyState === 1) ws.send(JSON.stringify(o)); };
const all = o => wss.clients.forEach(c => send(c, o));

let conn = null;
let status = { state: 'idle', user: '', msg: '' };
const setStatus = (state, user = status.user, msg = '') => { status = { state, user, msg }; all({ type: 'status', ...status }); };

const E = TL.WebcastEvent || {};
const C = TL.ControlEvent || {};
const nm = d => (d.user && (d.user.nickname || d.user.uniqueId)) || d.nickname || d.uniqueId || 'ผู้ชม';

async function disconnect() {
  if (conn) { try { conn.disconnect(); } catch {} conn = null; }
  setStatus('idle');
}

async function connect(user) {
  user = String(user || '').replace(/^@/, '').trim();
  if (!user) return;
  await disconnect();
  const opt = {};
  if (process.env.SIGN_API_KEY) opt.signApiKey = process.env.SIGN_API_KEY;
  const c = conn = new TL.TikTokLiveConnection(user, opt);
  const on = (ev, fb, fn) => c.on(ev || fb, d => { try { fn(d || {}); } catch (e) { console.error(e); } });

  on(E.CHAT, 'chat', d => all({ type: 'chat', name: nm(d), text: d.comment || '' }));
  on(E.GIFT, 'gift', d => {
    const g = d.giftDetails || {};
    if ((d.giftType === 1 || g.giftType === 1) && !d.repeatEnd) return; // กำลังรัวของขวัญ รอให้จบก่อน
    const count = d.repeatCount || 1;
    const dia = (d.diamondCount || g.diamondCount || 0) * count;
    all({ type: 'gift', name: nm(d), gift: d.giftName || g.giftName || 'ของขวัญ', count, diamonds: dia });
  });
  on(E.FOLLOW, 'follow', d => all({ type: 'follow', name: nm(d) }));
  on(E.MEMBER, 'member', d => all({ type: 'join', name: nm(d) }));
  on(E.LIKE, 'like', d => all({ type: 'like', name: nm(d), count: d.likeCount || 1 }));
  on(E.STREAM_END, 'streamEnd', () => setStatus('ended', user, 'ไลฟ์จบแล้ว'));
  on(C.DISCONNECTED, 'disconnected', () => { if (conn === c) setStatus('idle', user, 'ตัดการเชื่อมต่อ'); });
  on(C.ERROR, 'error', e => console.error('connector error:', e && (e.message || e)));

  setStatus('connecting', user);
  try {
    await c.connect();
    if (conn === c) setStatus('connected', user);
  } catch (e) {
    if (conn === c) { conn = null; setStatus('error', user, (e && (e.message || String(e))) || 'เชื่อมต่อไม่ได้ (ต้องกำลังไลฟ์อยู่)'); }
  }
}

wss.on('connection', ws => {
  send(ws, { type: 'settings', data: settings });
  send(ws, { type: 'status', ...status });
  ws.on('message', raw => {
    let m; try { m = JSON.parse(raw); } catch { return; }
    if (m.type === 'connect') { if (m.signApiKey) process.env.SIGN_API_KEY = String(m.signApiKey); connect(m.user); }
    else if (m.type === 'disconnect') disconnect();
    else if (m.type === 'settings' && m.data && typeof m.data === 'object') {
      settings = m.data;
      try { fs.writeFileSync(SETF, JSON.stringify(settings, null, 2)); } catch {}
      wss.clients.forEach(c => { if (c !== ws) send(c, { type: 'settings', data: settings }); });
    }
  });
});

process.on('unhandledRejection', e => console.error('unhandled:', e && (e.message || e)));
server.listen(PORT, HOST, () => console.log(`เปิดที่ http://${HOST === '127.0.0.1' ? 'localhost' : HOST}:${PORT}`));
  
