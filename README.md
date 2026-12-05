# TikLive Reader (Android) — รันครบในแอปเดียว ไม่ต้องมีโฮสต์

อ่านแชตไลฟ์ TikTok ออกเสียง + เล่นเสียงเอฟเฟกต์/มีม
`server.mjs` เดิม (tiktok-live-connector) ถูกฝังและรันอยู่ในแอปเองด้วย Node.js ฝังตัว (nodejs-mobile)
แอปต่อเข้า `127.0.0.1:3917` ในเครื่อง → ไม่ต้องมีเซิร์ฟเวอร์/โฮสต์ ใช้แค่อินเทอร์เน็ตบนมือถือ

```
TikLiveReaderAndroid/
├─ setup.mjs               ← รันครั้งเดียวก่อน build (โหลด libnode + npm install)
├─ nodejs/                 ← โค้ด Node ที่ฝังในแอป (server.mjs เดิม แก้ 1 บรรทัดให้รับ sign key + main.mjs)
└─ app/                    ← แอป Android (Kotlin + Jetpack Compose)
   ├─ src/main/cpp/        JNI: เรียก node::Start()
   └─ java/com/chang/tiklive/
      ├─ NodeBridge.kt     แตกโค้ด Node จาก assets แล้วสตาร์ท Node ใน thread แยก
      ├─ MainActivity.kt   หน้าจอ 4 แท็บ: เชื่อมต่อ / เสียงอ่าน / เสียงเอฟเฟกต์ / ข้อความ
      ├─ LiveHub.kt        ศูนย์กลาง: สถานะ, จัดการเหตุการณ์ (chat/gift/follow/join)
      ├─ SocketClient.kt   WebSocket ไป server + ต่อใหม่อัตโนมัติ
      ├─ Speaker.kt        อ่านออกเสียงไทย (TextToSpeech) + คิว + คำที่ไม่อ่าน
      ├─ SoundBoard.kt     เสียงเอฟเฟกต์/มีม (ของขวัญ, คำในแชต, !คำสั่ง, ติดตาม, เข้าห้อง)
      ├─ LiveService.kt    Foreground service ให้ทำงานต่อได้ตอนปิดจอ
      └─ Settings.kt       ค่าตั้งค่า
```

## วิธี build (ทำบนคอมครั้งเดียว ได้ไฟล์ APK ไปลงมือถือ)

ต้องมี: **Node.js 18+** และ **Android Studio** (Koala ขึ้นไป) และอินเทอร์เน็ต

1. เปิดเทอร์มินัลในโฟลเดอร์นี้ แล้วพิมพ์ `node setup.mjs`
   - โหลด `libnode.so` (arm64-v8a, armeabi-v7a) จาก nodejs-mobile ไปไว้ที่ `app/libnode/bin/`
   - รัน `npm install` แล้วใส่โค้ด Node ลง `app/src/main/assets/nodejs-project/`
   - ถ้าดาวน์โหลดอัตโนมัติไม่ได้ ให้โหลด `nodejs-mobile-*-android.zip` เองจาก
     https://github.com/nodejs-mobile/nodejs-mobile/releases แล้วรัน
     `node setup.mjs --libnode-zip=ไฟล์.zip`
2. เปิดโปรเจกต์ด้วย Android Studio รอ Gradle sync (ถ้าถามให้ติดตั้ง **NDK** และ **CMake** ให้กดติดตั้ง)
3. เสียบมือถือแล้วกด Run ▶ หรือ Build > Build APK(s) → `app/build/outputs/apk/debug/app-debug.apk`

> ถ้าข้าม `setup.mjs` แอปจะ build ได้แต่ไม่มี Node ในตัว (ปิดสวิตช์ "ใช้เซิร์ฟเวอร์ในแอป" แล้วชี้ไปเซิร์ฟเวอร์ภายนอกได้)

## build บน GitHub Actions (ไม่ต้องใช้คอม)

อัปโหลดโปรเจกต์ขึ้น GitHub (branch `main`) แล้วเปิดแท็บ Actions > Build APK > Run workflow
เสร็จแล้วดาวน์โหลดไฟล์ `TikLiveReader-debug-apk` จากหน้า run (ไฟล์ workflow อยู่ที่ `.github/workflows/build-apk.yml`)

## ใช้งาน

แท็บ "เชื่อมต่อ" → ใส่ชื่อ TikTok ที่กำลังไลฟ์ → เชื่อมต่อ (ครั้งแรกรอ 10–30 วินาทีให้ Node แตกไฟล์และเริ่มทำงาน)
ปุ่มทดสอบใช้ได้โดยไม่ต้องไลฟ์ ถ้าไม่ได้ยินเสียงไทย ให้ติดตั้งข้อมูลเสียงไทยใน
การตั้งค่า > ตัวอ่านออกเสียง (Google) ถ้าเชื่อมต่อไลฟ์ไม่ได้ ลองใส่ Sign API key ในแอป
(ขอคีย์ฟรีตามเอกสารของ tiktok-live-connector)

ดู log ของ Node ได้ใน logcat (tag: `TikNode`)

## ข้อจำกัด

- ยังไม่ได้ทดสอบ build/รันบนเครื่องจริง (ผู้เขียนไม่มี Android SDK/เครือข่ายในสภาพแวดล้อมที่เขียน)
- `tiktok-live-connector` ไม่เป็นทางการ อาจพังเมื่อ TikTok เปลี่ยนระบบ — แก้ด้วยการรัน `node setup.mjs` ใหม่หลังอัปเดตไลบรารี
- Node เริ่มได้ครั้งเดียวต่อโปรเซส ถ้ามันหยุดให้ปิดแอปแล้วเปิดใหม่
- เอฟเฟกต์ภาพบนจอ (tapfx) ของเว็บเดิมยังไม่ได้ทำในแอป
- APK จะใหญ่ขึ้นราว 40–60 MB เพราะมี Node ฝังอยู่
