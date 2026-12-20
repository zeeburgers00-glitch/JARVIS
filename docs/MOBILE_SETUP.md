# JARVIS Mobile Setup — APK install aur phone par use

Ye guide us user ke liye hai jo APK phone par install karke asal mein use
karna chahta hai. Do hisse hain: **(1) APK install**, **(2) backend PC par**
(sirf chat / registration ke liye — voice, OCR aur device info phone par
hi chalte hain, backend ke baghair bhi).

## 1. APK install karo (2 minute)

1. Is link par jao: https://github.com/zeeburgers00-glitch/JARVIS/releases/tag/mobile
2. `ORION-AI.apk` download karo. (`JARVIS-mobile.apk` legacy filename bhi isi build ka alias hai.)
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

Important: agar Backend URL `https://localhost.invalid/api/v1/` dikh raha hai,
to ye sirf placeholder hai—koi live API server nahi. Backend use karne ke liye
apna real reachable HTTPS URL save karo.

Asaan raasta: PC backend ke baghair direct provider API key use karo.

1. Settings → **AI Provider API** mein provider choose karo: **Groq, Google
   Gemini, OpenAI, OpenRouter, ya DeepSeek**.
2. **Get [provider] API key** dabao, provider ki website par apne account mein
   sign in karke apni key banao.
3. ORION mein wapas aa kar key paste karo → **Save API key** → **Test provider
   connection**. Har provider ki key alag encrypted store hoti hai; provider
   switch karne se doosri key overwrite nahi hoti.
4. Home/Settings mein **Use provider API for voice and chat** ON karo. Ye
   switch tabhi active hota hai jab selected provider ki key saved ho. OFF
   karne par direct provider ko request nahi bheji jaati.

API accounts ya secret keys APK mein pre-login/preloaded nahi ho sakte: tum
apni provider account key ek dafa app mein save karoge. Keys Android Keystore
AES-GCM se encrypt hoti hain; GitHub/source code mein commit nahi hoti.

Backend ke liye model configured na ho to app "All eligible model providers
failed" dikhayegi—ye model/server configuration ka issue hai.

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

## 5. Phase 1 (v0.3.0) — nayi simple UI aur bina-server API mode

App ki pehli screen ab boht simple hai: **bara JARVIS orb + ek ON button**.
ON dabao, bolo — JARVIS sunega, jawab dega aur bolega. Chat, Settings aur
Action Log neeche chhote buttons ke peeche hain.

### Bina PC server ke API lagao (Direct Key Mode)
Sirf aik dafa apni **free Groq API key** lagani hai, phir chat/voice jawab
bina PC ke chalenge:

1. `console.groq.com` par free account banao → **API Keys** → **Create API Key**.
2. App mein **Settings** kholo → `Groq (free tier)` select karo.
3. "Provider API key" mein key paste karke **Save API key** dabao.
   Key sirf is phone mein Android Keystore se encrypted save hoti hai —
   APK ya GitHub mein kabhi nahi jati.
4. Settings mein **Use provider API for voice and chat** switch ON karo
   (yehi switch Home aur Chat par bhi nazar aata hai). Permission tumhari
   choice ke mutabiq app restart ke baad bhi yaad rahegi; default OFF hai.
5. **Test provider connection** dabao. "Connected" aane ke baad Home par
   **ON** dabao aur bolo, maslan: *"Hello, who are you?"*
   Chat screen ka **Allow cloud for this request** switch bhi isi consent ko
   control karta hai. OFF karne par provider API ko request nahi bheji jayegi.

Settings mein **Test provider connection** dabao. "Connected" aane se pehle
voice/chat ko provider response nahi milega.

Gemini (free tier) aur OpenAI (paid) bhi wahin se select ho sakte hain.
Agar koi key na lagao to app pehle wale backend-server tareeqe par chalti hai
(Section 2) — jo raasta pehle set hai wahi pehle koshish hoga.

### Updates
Home screen par **Update check** dabao — app GitHub par mojood `mobile`
release ki latest `ORION-AI.apk` check karega. Purane installed app versions
ke liye release mein `JARVIS-mobile.apk` compatibility alias bhi publish hota
hai. Agar nayi APK publish ho chuki hai to download button aa jayega; wahan se
browser khul kar APK download ho jayegi.

### Action Log
**Log** button dabao to pata chalta hai JARVIS ne kya suna, kya jawab diya,
aur kab kya hua — sab sirf is phone mein save hota hai.

## 6. Phase 2 (v0.4.0) — awaz se phone commands (bina AI ke, foran)

Home par **ON** dabao aur ye bolo — JARVIS pehle local command check karta
hai; agar match na ho to wahi baat AI ko jati hai (Phase 1 wala tareeqa):

- **App kholo:** "Open YouTube" / "WhatsApp kholo" / "Camera kholo"
- **WiFi/Bluetooth settings:** "WiFi kholo" / "Bluetooth kholo"
  (Android ki pabandi hai ke app WiFi khud ON/OFF nahi kar sakti — settings
  screen khul jati hai, wahan se toggle karna hota hai)
- **Torch:** "Torch ON karo" / "Torch band karo"
- **Volume:** "Volume barhao" / "Volume kam karo" / "Awaz band karo" /
  "Volume full karo"
- **Alarm:** "Alarm lagao 7 baje" / "Alarm lagao 7:30 pm" / "saat baje alarm"
- **Call:** "Call karo Ahmed ko" / "Ahmed ko call karo"
  → Pehle Contacts + Call permissions mangega, phir **confirmation dialog**
  ayega: "Call karein? Ahmed — 0300..." — **Call karo** dabane par hi call
  lagegi. Bina aapki haan ke koi call nahi lagti.
- **Waqt/tareekh/battery:** "Waqt kya hai?" / "Aaj ki date batao" /
  "Battery kitni hai?"
- **Sab band:** "Jarvis stop" / "Band karo" — bolna aur sunna dono foran ruk
  jayenge.

**Foreground service:** ON dabate hi screen par "JARVIS active hai"
notification aa jati hai jisme **STOP** button hota hai — kabhi bhi band kar
sakti hain. (Hamesha sunte rehne wala wake-word isi service mein Phase 6
mein ayega; Phase 2 mein sunna ON dabane se shuru hota hai.)

Har command Action Log mein likhi jati hai — **Log** button se check karo.

## 7. Phase M2 — Accessibility phone control (tap, type, scroll, screen read)

Pehli baar phone par ye steps karo (sirf ek baar):

1. JARVIS app kholo aur ON dabao (mic permission Allow karo).
2. Bolo: **"Accessibility ON karo"** — system Accessibility settings khulengi.
3. List mein **JARVIS Accessibility** dhoondo → tap karke **ON** karo →
   dialog aaye to **Allow** karo. (Ye Android ki apni safety warning hai;
   service sirf tumhare voice commands par kaam karti hai, khud kuch nahi karti.)
4. Wapas JARVIS mein aao. Ab ye commands chalegi:
   - **"Tap karo Settings"** / **"Settings par tap karo"** — screen par naam wala button tap hoga
   - **"Likho hello duniya"** — pehle text box par tap karo, phir ye bolo
   - **"Neeche scroll karo"** / **"Upar scroll karo"**
   - **"Wapas jao"** (Back), **"Home par jao"**
   - **"Screen par kya hai"** — JARVIS screen ke labels parh kar sunayega
5. Band karna ho to Settings > Accessibility > JARVIS Accessibility > OFF,
   ya bolo **"Jarvis stop"**.

Safety: pay/buy/send/delete/install/password/OTP/bank/transfer wale buttons
JARVIS khud tap nahi karega — woh tumhein bole ga ke tum khud tap karo.
