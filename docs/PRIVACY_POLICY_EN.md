# Privacy Policy — QIWAM (قِوام) App

> **Last updated:** December 26, 2026  
> **Version:** 1.0.0  
> **Package:** `me.rn0x.qiwam`  
> **Scope:** This policy explains how the QIWAM Android app handles your data. It matches the “Privacy Policy” screen shown inside the app.

## 1. One-line summary
**QIWAM runs on your device: it does not collect your data, does not send it to any server, and does not require an account or an internet connection for daily use.**

## 2. What data does the app store?
The app stores the following data **locally only**, inside its private storage on your device:
- **Profile:** name/nickname, gender, age, height, current and target weight, goal, rate of change, activity level, number of meals, and workout location.
- **Your logs:** meals (including meals analyzed from photos, text descriptions, and voice), water, steps and daily activity, exercises and their weights, body measurements, and progress photos.
- **Your content:** meal plan, AI coach chat history, custom products and foods, reminders and settings, and your achievements and points.

**Storage location:** the app’s database and private files inside the app’s protected storage on your device. There is no cloud copy and no automatic external sync.

## 3. Permissions: what we request and why
| Permission | Purpose | Required? | Alternative if declined |
|---|---|---|---|
| Camera | Photograph meals for analysis and scan barcodes optically | No | Manual entry, searching the food database, and manual barcode entry |
| Physical activity (`ACTIVITY_RECOGNITION`) | Read the step sensor to count your steps in the background and update the ongoing notification | No | Log walking manually on the “Progress” screen |
| Notifications (`POST_NOTIFICATIONS`) | Reminders for water, meals, movement, exercise, and sleep; the ongoing daily-activity notification; and error/success alerts | No | All other features continue to work without reminders |
| Microphone (`RECORD_AUDIO`) | Record a voice description of a meal when the Whisper speech-to-text model is downloaded | No | Type the meal description as text |
| Health Connect (read steps) | Read today’s total step count after you grant permission to sync your activity inside the app | No | Local sensor counting or manual walking entry |

**What QIWAM never requests:** location, contacts, SMS/messages, call logs, or external storage permission. Photos are picked through Android’s official photo picker without any extra permissions.

### Health Connect
- Only **today’s steps** are read after you grant step-read permission, and the result is stored inside the app’s database on your device.
- Health Connect data is never sent to any server, never shared with any third party, and never used for advertising or tracking.
- The app does not write any health data to Health Connect without your permission.
- You can revoke the permission at any time from Health Connect settings or the app settings; manual walking entry remains available.
- A prominent disclosure is shown before the permission is requested inside the app.

## 4. Internet and local models
- The app works **offline** for core features: the food database (9,038 items), the barcode product library (hundreds of thousands of products bundled locally), the exercise library (177 exercises), training plans, meal tables, the local knowledge coach, reminders, and reports. The bundled food segmentation model (FoodSeg103) is included inside the app.
- **Barcode product library:** barcode search, category browsing, and name search all happen entirely on your device using a bundled database (sources: Open Food Facts under ODbL and USDA FoodData Central Branded Foods under CC0). Neither the scanned barcode nor any query is sent to the internet.
- The connection is used **only** when you choose to download the optional large AI models from official Hugging Face links:
  - Gemma 4 E2B (Google’s model + vision encoder mmproj) — about 3.91 GB.
  - Whisper Small (speech-to-text) — about 190 MB.
- During download, no personal data, photos, or texts are transmitted; the request only downloads the model file, which is then stored in the app’s private folder on your device.
- There is no usage analytics, tracking, or advertising of any kind.

## 5. Backup and sharing
- The backup file (JSON) is created locally by the app when you request it, and only you choose where to save or share it. The app never uploads it anywhere.
- Restoring a backup replaces the current data with the contents of the file you selected.
- Reports (PDF) and share cards are generated locally on your device and are not sent to any service; you share them only if you choose to, through your device’s apps.

## 6. Deleting and controlling your data
- You can edit or delete your data from: **Settings → Reset data** (deletes the profile, meals, measurements, photos, exercises, plans, and settings from the app).
- Downloaded models (Gemma/Whisper) are also deleted when you clear the app’s data from system settings or uninstall the app.
- Deletion is permanent and cannot be undone; we recommend exporting a backup before deleting if you wish to keep your data.

## 7. Ads, analytics, and children
- No ads, no tracking tools, no usage statistics, and no selling or sharing of data with any third party.
- The app is intended for personal use by users aged 13 and older and does not collect data from children under 13.

## 8. Data security and your responsibility
- Data protection relies on your device’s protection (screen lock, encryption, and Android). We recommend using a secure screen lock and not sharing your device with untrusted people.
- We cannot guarantee continuity if your device is lost or app data is deleted; keep regular backups in a safe place.

## 9. Medical disclaimer
QIWAM is an educational and personal-tracking tool. It is not a medical device and is not a substitute for diagnosis or consultation with a physician or dietitian, especially with chronic conditions, pregnancy, or medications.

## 10. Policy changes
Any update to this policy appears on this page inside the app and in the project files, with the “Last updated” date and version updated. Continuing to use the app after an update means you have reviewed the updated policy.

## 11. Contact
For questions, suggestions, or bug reports:
- **Rayan Al-Malki (rn0x)** — Developer of QIWAM
- WhatsApp: +966553556010
- Email: rn0x.me@gmail.com

---

> **Published version:** `https://rn0x.github.io/qiwam/privacy-en.html` (English) · `https://rn0x.github.io/qiwam/privacy.html` (Arabic)  
> The Arabic version in `docs/PRIVACY_POLICY.md` is the reference version.
