# JARVIS Mobile Setup — APK install aur phone par use

Ye guide us user ke liye hai jo APK phone par install karke asal mein use
karna chahta hai. Do hisse hain: **(1) APK install**, **(2) backend PC par**
(sirf chat / registration ke liye — voice, OCR aur device info phone par
hi chalte hain, backend ke baghair bhi).

## 1. APK install karo (2 minute)

1. Is link par jao: https://github.com/zeeburgers00-glitch/JARVIS/releases/tag/mobile
2. `JARVIS-mobile.apk` download karo.
3. APK kholo → Android puchega "Install unknown apps?" → apne browser /
   file manager ko permission do → **Install**.
   (Ye normal sideload warning hai; APK debug-signed personal build hai.)
4. Home screen par **JARVIS** icon (naya orb wala) aa jayega. Android 8.0
   ya upar chalega (API 26+).

Har nayi build isi page par update hoti hai — wahi file dobara download
karke install karne se app update ho jata hai.

## 2. Backend apne PC par chalao (chat ke liye)

Phone se chat tabhi chalegi jab backend kahin reachable ho. Sab se asaan
tareeqa: PC aur phone **ek hi Wi-Fi** par hon.

### Step A — PC par backend start karo

- **Windows:** `backend\start.bat` double-click karo. Pehli dafa ye venv
  banayega, backend install karega, `.env` create karega, phir server
  `0.0.0.0:8000` par start ho jayega.
- **Linux/macOS:** `backend/` mein `./start.sh`

### Step B — `.env` mein token + LAN mode set karo

`backend\.env` file khol kar ye do lines add/set karo:

```ini
JARVIS_API_AUTH_TOKEN=kuch-bhi-lamba-random-text
JARVIS_ALLOW_INSECURE_LAN=true
```

- `JARVIS_ALLOW_INSECURE_LAN=true` sirf apni **trusted home Wi-Fi** par
  lagana. Ye phone ko HTTP par PC se baat karne deta hai. Public ya
  untrusted network par kabhi mat lagana, aur token hamesha lagana.
- Token wahi rakhna jo app mein daalo ge (Step C).

### Step C — PC ka IP aur app settings

1. PC par terminal: `ipconfig` (Windows) — IPv4 address dekho, maslan
   `192.168.1.10`.
2. Phone app kholo → **Backend connection** section:
   - Backend base URL: `http://192.168.1.10:8000/api/v1/` → **Save backend URL**
   - **Owner API token** mein wahi token likho → **Save token securely**
3. **Test backend connection** dabao → "Backend response: ok" aana chahiye.
4. (Optional) **Register this device** bhi daba sakte ho.

### Step D — AI chat ke liye model (aik dafa)

Chat ke liye backend ke paas koi model hona chahiye, warna app saaf error
degah "All eligible model providers failed" — ye bug nahi, configuration hai.

- **Cloud (asaan):** `.env` mein `JARVIS_GROQ_ENABLED=true` aur
  `JARVIS_GROQ_API_KEY=apni-key`, phir backend restart karo. App mein chat
  se pehle **"Allow cloud for this request"** switch ON karo.
  (Gemini bhi chalega: `JARVIS_GEMINI_ENABLED=true` + key.)
- **Local:** PC par llama.cpp-compatible server chalao aur
  `JARVIS_LOCAL_MODEL_ENABLED=true` set karo. Cloud switch OFF rakh sakte ho.

## 3. Backend ke baghair kya chalta hai?

APK install karte hi ye features **device par** chalte hain:

- Voice intelligence (sunna + bolna) — mic permission app khud mangega
- Vision OCR — image choose karo, text phone par hi read hota hai
- Device controls — battery/RAM/storage info, Wi-Fi/Bluetooth/Display
  settings shortcuts

Backend sirf AI chat, device registration aur health-check ke liye hai.

## 4. Apni APK khud build karna ho

JDK 17 + Android SDK 35 ke saath, `android/` folder mein:

```bash
./gradlew assembleDebug
```

APK yahan milega: `android/app/build/outputs/apk/debug/app-debug.apk`
(Windows par `gradlew.bat assembleDebug`).

## Security note

Ye LAN mode sirf personal/development use ke liye hai. Kisi ko bhi
asli (production) use ke liye backend ko **HTTPS** par rakho aur
`JARVIS_ALLOW_INSECURE_LAN` band rakho — release APK usi tarah strict hai.
