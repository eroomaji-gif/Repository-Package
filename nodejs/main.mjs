// จุดเริ่มต้นเมื่อรันในแอป: ฟังเฉพาะในเครื่อง (127.0.0.1) พอร์ต 3917 แล้วเปิด server.mjs เดิม
process.env.HOST = '127.0.0.1';
process.env.PORT = process.env.PORT || '3917';
await import('./server.mjs');
