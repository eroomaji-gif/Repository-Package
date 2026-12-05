#!/usr/bin/env node
// เตรียมของที่ต้องฝังในแอป (รันครั้งเดียวบนคอมที่ใช้ build): node setup.mjs
//   1) ดาวน์โหลด libnode.so (nodejs-mobile) ไปไว้ที่ app/libnode/bin/<abi>/
//   2) ติดตั้ง tiktok-live-connector ด้วย npm แล้วคัดลอกโฟลเดอร์ nodejs/ ไปไว้ใน assets ของแอป
// ต้องมี Node.js 18+ และต่ออินเทอร์เน็ต
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const ROOT = path.dirname(fileURLToPath(import.meta.url));
const VERSION = process.env.NODEJS_MOBILE_VERSION || 'v18.20.4';
const LIBNODE_URL = process.env.LIBNODE_URL ||
  `https://github.com/nodejs-mobile/nodejs-mobile/releases/download/${VERSION}/nodejs-mobile-${VERSION}-android.zip`;
const LIB_DIR = path.join(ROOT, 'app', 'libnode', 'bin');
const ASSET_DIR = path.join(ROOT, 'app', 'src', 'main', 'assets', 'nodejs-project');
const NEED = ['arm64-v8a', 'armeabi-v7a'];

/** แตก zip เฉพาะรายการที่ pick(name) คืนปลายทางให้ (ไม่พึ่งโปรแกรมภายนอก) */
export function unzip(buf, pick) {
  let e = buf.length - 22;
  while (e >= 0 && buf.readUInt32LE(e) !== 0x06054b50) e--;
  if (e < 0) throw new Error('ไฟล์ที่ได้ไม่ใช่ zip');
  const count = buf.readUInt16LE(e + 10);
  let p = buf.readUInt32LE(e + 16);
  let n = 0;
  for (let i = 0; i < count; i++) {
    if (buf.readUInt32LE(p) !== 0x02014b50) throw new Error('zip เสียหาย');
    const method = buf.readUInt16LE(p + 10);
    const csize = buf.readUInt32LE(p + 20);
    const nlen = buf.readUInt16LE(p + 28), elen = buf.readUInt16LE(p + 30), clen = buf.readUInt16LE(p + 32);
    const off = buf.readUInt32LE(p + 42);
    const name = buf.toString('utf8', p + 46, p + 46 + nlen);
    p += 46 + nlen + elen + clen;
    const dest = pick(name);
    if (!dest) continue;
    const start = off + 30 + buf.readUInt16LE(off + 26) + buf.readUInt16LE(off + 28);
    const raw = buf.subarray(start, start + csize);
    const data = method === 0 ? raw : zlib.inflateRawSync(raw);
    fs.mkdirSync(path.dirname(dest), { recursive: true });
    fs.writeFileSync(dest, data);
    n++;
  }
  return n;
}

const libPick = name => {
  const m = name.match(/(?:^|\/)bin\/([^/]+)\/libnode\.so$/);
  return m ? path.join(LIB_DIR, m[1], 'libnode.so') : null;
};

async function getLibnode() {
  if (NEED.every(a => fs.existsSync(path.join(LIB_DIR, a, 'libnode.so')))) {
    console.log('✓ มี libnode.so อยู่แล้ว ข้ามขั้นตอนดาวน์โหลด');
    return;
  }
  let buf;
  const local = process.argv.find(a => a.startsWith('--libnode-zip='));
  if (local) {
    buf = fs.readFileSync(local.split('=')[1]);
  } else {
    console.log('… ดาวน์โหลด', LIBNODE_URL);
    const res = await fetch(LIBNODE_URL);
    if (!res.ok) {
      throw new Error(`ดาวน์โหลดไม่สำเร็จ (HTTP ${res.status}). ดาวน์โหลดไฟล์ nodejs-mobile-*-android.zip เองจาก ` +
        'https://github.com/nodejs-mobile/nodejs-mobile/releases แล้วรัน: node setup.mjs --libnode-zip=path/to/file.zip');
    }
    buf = Buffer.from(await res.arrayBuffer());
  }
  const n = unzip(buf, libPick);
  const missing = NEED.filter(a => !fs.existsSync(path.join(LIB_DIR, a, 'libnode.so')));
  if (missing.length) throw new Error(`ใน zip ไม่พบ libnode.so ของ: ${missing.join(', ')}`);
  console.log(`✓ แตก libnode.so แล้ว ${n} ไฟล์ -> app/libnode/bin/`);
}

function buildNodeProject() {
  fs.rmSync(ASSET_DIR, { recursive: true, force: true });
  fs.mkdirSync(ASSET_DIR, { recursive: true });
  for (const f of ['package.json', 'main.mjs', 'server.mjs']) {
    fs.copyFileSync(path.join(ROOT, 'nodejs', f), path.join(ASSET_DIR, f));
  }
  console.log('… npm install (tiktok-live-connector และไลบรารีที่ใช้)');
  const r = spawnSync('npm', ['install', '--omit=dev', '--omit=optional', '--no-audit', '--no-fund'],
    { cwd: ASSET_DIR, stdio: 'inherit', shell: true });
  if (r.status !== 0) throw new Error('npm install ไม่สำเร็จ (ต้องติดตั้ง Node.js และต่ออินเทอร์เน็ต)');
  if (!fs.existsSync(path.join(ASSET_DIR, 'node_modules', 'tiktok-live-connector'))) {
    throw new Error('ไม่พบ node_modules/tiktok-live-connector หลัง npm install');
  }
  console.log('✓ เตรียมโค้ด Node สำหรับฝังในแอปแล้ว -> app/src/main/assets/nodejs-project/');
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  try {
    await getLibnode();
    buildNodeProject();
    console.log('\nเสร็จแล้ว: เปิดโปรเจกต์ด้วย Android Studio (ติดตั้ง NDK + CMake เมื่อถูกถาม) แล้ว Run ได้เลย');
  } catch (e) {
    console.error('\n✗', e.message);
    process.exit(1);
  }
}
