# Minimal PDF Reader 📄⚡

A blazing-fast, featherweight (~4 MB), zero-bloat native Android PDF reader built with **Kotlin** and **Jetpack Compose**. Designed with an ultra-clean **Nothing OS** minimalist aesthetic and optimized for 120Hz AMOLED displays.

---

## ✨ Features

- **🚀 Instant WhatsApp & System Integration:** Registered OS-level Intent Filters (`ACTION_VIEW`, `ACTION_SEND`) to open PDFs directly when tapped in WhatsApp, Gmail, Telegram, or File Managers.
- **⚡ Featherweight Native Engine:** Powered by Android's built-in `PdfRenderer` with custom LRU bitmap caching—no bulky 30 MB C++ third-party bloatware.
- **🖤 True AMOLED Dark Mode:** Instant one-tap color inversion using hardware GPU color matrices—saves battery on OLED screens with pure `#000000` blacks and zero re-rendering overhead.
- **📜 Butter-Smooth 120Hz Scrubber:** Continuous, fractional scroll position tracking with a refined, ultra-slim 2.5dp micro-scrubber bar that glides with pixel precision.
- **🔍 In-Document Text Search:** Integrated CMap and glyph decoding engine (`pdfbox-android`) to accurately find words and phrases across font-subsetted documents with match counters and jump navigation.
- **📱 Chromeless Reading Canvas:** Auto-hiding translucent glass HUD for distraction-free reading with fluid pinch-to-zoom and pan gestures.

---

## 🛠️ Tech Stack & Architecture

- **Language:** Kotlin 2.0
- **UI Framework:** Jetpack Compose + Material 3 (Edge-to-Edge)
- **PDF Engine:** Android Native `android.graphics.pdf.PdfRenderer`
- **Text Search Engine:** `com.tom-roush:pdfbox-android` (CMap & Unicode stripper)
- **Memory Optimization:** Custom memory-constrained `LruCache` to prevent Out-Of-Memory crashes on multi-hundred-page documents.
- **Target OS:** Android 8.0+ (API 26+) through Android 15 (API 35)

---

## 🚀 Building & Running

1. Clone the repository:
   ```bash
   git clone https://github.com/sufiyaanEX/minimal-pdf-reader.git
   ```
2. Open the project in **Android Studio** (Ladybug or newer).
3. Connect your Android device with **USB Debugging** enabled.
4. Click **Run ▶** (`Shift + F10`).
