# CarEngineSynth (Android + Web Audio Preview)

แอปสร้างเสียงสังเคราะห์เครื่องยนต์แบบเรียลไทม์ (Active Sound Design) สำหรับรถยนต์ บนระบบ **Android (Kotlin + Jetpack Compose)** พร้อมหน้าเว็บจำลองเสียง **Web Audio Preview** ที่เปิดลองฟังเสียงได้ทันทีโดยไม่ต้องติดตั้งอะไรเพิ่ม

---

## ฟีเจอร์หลัก

- **เสียงเครื่องยนต์สังเคราะห์ 5 รูปแบบ** (Real-time DSP 44.1 kHz — ไม่ใช้ไฟล์เสียงลิขสิทธิ์ ไฟล์เล็ก ปรับรอบลื่นไหลไร้รอยต่อ):
  1. **V8 Muscle** — ทุ้ม แน่น กระหึ่มสไตล์อเมริกัน (Cross-plane rumble)
  2. **V10 Supercar** — รอบจัด แผดแหลมสะใจสไตล์ซูเปอร์คาร์
  3. **JDM Turbo** — เทอร์โบวี้ด โบว์ออฟ (BOV) และท่อตดปุ้งปั้ง (Pops & Bangs)
  4. **Flat-4 Boxer** — เสียงกระพือสูบนอนเป็นเอกลักษณ์
  5. **Cyber EV** — เสียงสังเคราะห์ล้ำอนาคตสไตล์รถไฟฟ้าสปอร์ต
- **จับการเร่งเครื่องและความเร็วด้วย Sensor Fusion (Accelerometer + GPS)**
  - ใช้ `TYPE_LINEAR_ACCELERATION` (~50 Hz) จับแรง G ตอนเหยียบคันเร่ง/เบรกแบบทันที ลดดีเลย์จาก GPS
  - ผสานกับความเร็ว GPS เพื่อคุมฐานความเร็วไม่ให้ค่าเพี้ยน (เมื่อเข้าอุโมงค์ยังทำงานต่อได้)
  - มี **เกียร์จำลอง 6 สปีด (Virtual Gearbox)** เลือกได้ทั้ง **A/T** และ **M/T** พร้อมอาการตัดรอบตอนเปลี่ยนเกียร์และ Rev-match ตอนลดเกียร์
  - มีโหมด **คันเร่งจำลอง (Manual Pedal)** ไว้กดเบิ้ลเครื่องทดสอบเสียงตอนจอดรถ
- **เชื่อมต่อระบบเสียงรถยนต์ได้ทุกแบบ**
  - รองรับ **สาย AUX**, **USB Audio**, **Bluetooth (A2DP)** และ **Android Auto** *(หมายเหตุ: Apple CarPlay ใช้ได้เฉพาะ iOS เท่านั้น ฝั่ง Android จะใช้ Android Auto แทน)*
  - แสดงสถานะช่องทางเสียงที่เชื่อมต่อพร้อมคำแนะนำดีเลย์โดยอัตโนมัติ
  - **เล่นคลอไปกับ Spotify / YouTube Music ได้** (ไม่แย่ง Audio Focus)
  - ทำงานต่อเนื่องในพื้นหลังผ่าน **Foreground Service** แม้เปิด Google Maps หรือปิดหน้าจอ

---

## โครงสร้างโปรเจกต์

```text
CarEngineSynth/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/carenginesynth/app/
│       │   ├── MainActivity.kt
│       │   ├── audio/
│       │   │   ├── EngineProfile.kt         # ตั้งค่าเสียง 5 รูปแบบ
│       │   │   ├── EngineDspSynthesizer.kt  # เอนจินสังเคราะห์เสียง DSP
│       │   │   ├── EngineAudioPlayer.kt     # ตัวขับ AudioTrack low-latency
│       │   │   └── AudioOutputMonitor.kt    # ตรวจจับ AUX / USB / Bluetooth
│       │   ├── telemetry/
│       │   │   ├── DriveState.kt
│       │   │   ├── VirtualGearbox.kt        # เกียร์จำลอง 6 สปีด
│       │   │   └── SensorFusionTelemetry.kt # Accelerometer + GPS
│       │   ├── service/
│       │   │   └── EngineAudioService.kt    # Foreground Service พื้นหลัง
│       │   └── ui/
│       │       ├── theme/Theme.kt
│       │       ├── components/TachometerGauge.kt
│       │       └── DashboardScreen.kt
│       └── res/
│           ├── drawable/ic_engine.xml
│           ├── values/strings.xml, themes.xml
│           └── xml/automotive_app_desc.xml
├── web-preview/
│   └── index.html                           # เปิดลองฟังเสียงได้ทันทีในเบราว์เซอร์
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

---

## วิธีทดลองเสียงเครื่องยนต์ทันที (ไม่ต้องลง Android Studio)

1. ดับเบิลคลิกเปิดไฟล์ `web-preview/index.html` ด้วย **Chrome** หรือ **Edge**
2. กดปุ่ม **สตาร์ตเครื่องยนต์ (START)**
3. กดค้างที่ปุ่ม **เหยียบคันเร่ง** (หรือกดปุ่ม `Space` / `↑` บนคีย์บอร์ด)
4. กด `↓` เพื่อเบรก, `Q` / `E` เพื่อเปลี่ยนเกียร์ และ `1`–`5` เพื่อสลับเสียงเครื่องยนต์
5. ต่อสาย AUX หรือ Bluetooth เข้ากับลำโพง/เครื่องเสียงรถเพื่อลองฟังย่านเบสจริงได้ทันที

---

## วิธี Build ไฟล์ `.apk` ไปติดตั้งบนมือถือ Android

1. ติดตั้ง **Android Studio** (รุ่นล่าสุด) จากเว็บไซต์ทางการของ Google
2. เปิด Android Studio → เลือก **Open** → เลือกโฟลเดอร์ `C:\Users\panta\CarEngineSynth`
3. รอ Android Studio ซิงก์ Gradle และดาวน์โหลด SDK (API 35) ให้เสร็จ
4. หากต้องการติดตั้งลงมือถือทันที:
   - เปิด **Developer Options** และ **USB Debugging** บนมือถือ Android
   - เสียบสาย USB แล้วกดปุ่ม **Run (▶)**
5. หรือสร้างไฟล์ APK:
   - ไปที่เมนู **Build → Build Bundle(s) / APK(s) → Build APK(s)**
   - นำไฟล์ `app/build/outputs/apk/debug/app-debug.apk` ไปติดตั้งบนมือถือ

---

## วิธีใช้งานในรถยนต์

1. เชื่อมต่อเสียงมือถือกับรถ:
   - **สาย AUX / USB Audio / Android Auto:** ตอบสนองไวที่สุด (ดีเลย์ต่ำกว่า ~30 ms) แนะนำสำหรับการขับขี่จริง
   - **Bluetooth (A2DP):** สะดวกที่สุด แต่อาจมีดีเลย์ธรรมชาติ ~150–250 ms
2. วางมือถือบนแท่นจับมือถือในรถให้มั่นคง
3. เปิดแอป **CarEngineSynth** และอนุญาตสิทธิ์ **ตำแหน่ง (Location/GPS)** กับ **การแจ้งเตือน**
4. ตอนรถจอดนิ่ง กดปุ่ม **Calibrate ตอนจอดนิ่ง** 1 ครั้ง
5. เลือกเสียงที่ชอบ แล้วกด **สตาร์ตเครื่องยนต์ (START)**
   - เปิด Spotify / YouTube Music / Google Maps คลอไปด้วยได้ทันที

---

## หมายเหตุ

- ในเฟสต่อไปสามารถต่อยอดเพิ่มการอ่านค่า **OBD-II (Bluetooth/BLE)** เพื่ออ่านค่า RPM และตำแหน่งคันเร่งจริงจากกล่อง ECU ของรถได้
- **ความปลอดภัย:** ตั้งค่าเสียงและเลือกโปรไฟล์ให้เรียบร้อยก่อนออกรถ และเปิดความดังในระดับที่ยังได้ยินเสียงแตร/สัญญาณจราจรภายนอกรถชัดเจน
