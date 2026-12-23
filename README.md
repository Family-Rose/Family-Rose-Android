# Family Rose Android

[![Android CI](https://github.com/Family-Rose/Family-Rose-Android/actions/workflows/android-ci.yml/badge.svg)](https://github.com/Family-Rose/Family-Rose-Android/actions/workflows/android-ci.yml)
[![Release](https://img.shields.io/github/v/release/Family-Rose/Family-Rose-Android?color=d88c9a)](https://github.com/Family-Rose/Family-Rose-Android/releases)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF.svg)](https://kotlinlang.org)
[![API](https://img.shields.io/badge/API-26%2B-3DDC84.svg)](https://developer.android.com)

An offline-first, native **Kotlin + Jetpack Compose** Android companion for families and individuals combining a **Persian / Hijri / Gregorian triple calendar**, live **weather & prayer times**, a **persistent customizable notification bar**, a **40-day habit & avoidance matrix**, **daily worship & chelleh tracking**, a **full-screen Adhan overlay with live Qibla compass**, and a **Pomodoro study mode with a 22-sound multi-track ambient mixer**.

> **Zero Google Play Services required.** Local data lives in SQLite (`Room`) with an offline sync queue backed by optional **Supabase** authentication and family isolation (RLS).

---

## Key Features

- **Persistent Status Notification (`CalendarStatusService`)**
  - Displays Jalali & Hijri dates, city & current temperature, a **today-to-tomorrow-night** rain/weather forecast (via [Open-Meteo](https://open-meteo.com/), no API key required), next prayer countdown progress bar, and quick action buttons (`Study Mode`, `Quick Worship`).
  - 5 color themes (`Dynamic by Prayer & Weather`, `Midnight Rose`, `Emerald`, `Royal Navy`, `Golden`).
  - Automatically refreshes at midnight and after device reboot.
- **Triple Calendar & Personal Events (`CalendarSlide`)**
  - Side-by-side **Jalali (Solar Hijri)**, **Hijri (Lunar, with ±2 day offset)**, and **Gregorian** dates with official occasions.
  - Color-coded personal events (birthdays, anniversaries, reminders) with per-event notification alerts.
- **40-Day Scrollable Discipline Matrix (`DisciplineMatrixSlide`)**
  - Sticky habit/title column with horizontal scrolling across 40 days per sheet and automatic multi-period pagination.
  - Built-in **Emergency Calm** guided breathing dialog to protect habit-breaking streaks.
- **Daily Worship, Chellehs & Qada Bank (`DailyWorshipSlide`)**
  - 5 daily prayers (`on_time`, `completed`, `qada`, `missed`) with day modes (`normal`, `travel`, and `excused` for female profiles).
  - 40-day *Chelleh* builder (`do` and `avoid` tracks), Qada prayer bank with one-tap full Qada day, fasting logs, and daily tasks.
- **Full-Screen Adhan Overlay & Offline Audio (`AdhanActivity`)**
  - Wakes over the lock screen (`USE_FULL_SCREEN_INTENT`) with a prayer-horizon gradient, live audio waveform, **real-time sensor Qibla compass**, prayer virtue countdown, short Dua, and quick actions (`Logged On-Time`, `Praying Now`, `Snooze 15m`).
  - **5 bundled offline Adhans** (Iranian traditional, Makkah, Madinah, Mishary Al-Afasy Fajr, Ahmed Al-Imadi) + Dua after Adhan, plus optional separate Fajr tone and custom device ringtone picker.
  - Interactive **30-minute follow-up notification** asking whether the prayer was performed, with direct `Completed` / `Qada` action buttons.
- **Study / Focus Mode & Ambient Sound Mixer (`StudyFocusSlide`)**
  - Pomodoro timer (`15/5`, `25/5`, `50/10`) with daily focus-minute tracking and a foreground media service (`StudyAmbientService`).
  - **22 bundled ambient loops** (Nature, Water, Cozy, Night, City, Travel, Focus) with category filter counters, 4 **Quick Mixes**, individual volume sliders, and saved custom playlists. Automatically pauses during Adhan playback.
  - Android **Quick Settings Tile** (`FamilyRoseTileService`) for one-tap focus sound toggling and next-prayer preview.
- **Liquid Glass UI & Theme Studio (`GlassComponents`, `ThemeStudioDialog`)**
  - Built with [`dev.chrisbanes.haze`](https://github.com/chrisbanes/haze) (`1.5.4`), specular directional rim highlights, drifting ambient orbs, and graceful fallbacks on older Android versions.
  - 4 presets (`Liquid Glass`, `Dusty Rose`, `Desert Sand`, `Lavender`), dark/light mode, glass intensity slider, squircle/rounded corners, and custom accent color.
- **Account & Family Sync (`AccountAndFamilySheet`, `SyncRepository`)**
  - Full offline-first operation without requiring sign-in.
  - Optional Supabase sync: email Sign In / Sign Up, create a family or join via invite code, manage members, and edit profile details.

---

## Architecture

```mermaid
flowchart LR
    UI["Jetpack Compose UI (RTL + Liquid Glass)"] --> Repo["SyncRepository (Offline-First)"]
    Repo --> Room["Room SQLite + SyncQueueEntity"]
    Repo --> Worker["WorkManager SyncWorker"]
    Worker --> Supa["Supabase REST / Auth / RLS"]
    UI --> Svc["CalendarStatusService & StudyAmbientService"]
    Svc --> Weather["Open-Meteo Weather API"]
    Svc --> Prayer["Tehran Geophysics Offline Calculator"]
    Svc --> Adhan["AdhanActivity + Qibla Compass"]
```

### Project Structure

```text
app/src/main/java/ir/familyrose/app/
├── data/
│   ├── local/        # Room entities, DAOs, AppDatabase, SessionPrefs
│   ├── remote/       # SupabaseApi (OkHttp + kotlinx.serialization), WeatherApi
│   └── sync/         # SyncRepository (offline queue + pull/merge), SyncWorker
├── service/          # CalendarStatusService, StudyAmbientService, FamilyRoseTileService
├── ui/               # MainActivity, Calendar, Matrix, Worship, Study, Adhan, Theme & Account dialogs
└── util/             # PersianDateUtil, CityAndPrayerUtil, AudioCatalog
```

---

## Tech Stack

| Layer | Libraries & Standards |
| --- | --- |
| Language & UI | Kotlin `2.0.21`, Jetpack Compose (BOM `2024.12.01`), Material 3, RTL layout |
| Glass & Motion | `dev.chrisbanes.haze:haze:1.5.4` with tiered API 26–35 fallback |
| Local Persistence | Room `2.6.1` (KSP), SharedPreferences (`SessionPrefs`) |
| Background & Audio | Foreground Services (`specialUse`, `mediaPlayback`), AlarmManager, WorkManager `2.10.0`, MediaPlayer (OGG Vorbis) |
| Networking | OkHttp `4.12.0`, Kotlinx Serialization `1.7.3`, Open-Meteo API, optional Supabase |

---

## Build from Source

### Prerequisites
- JDK **17**
- Android SDK (`compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`)

### Steps

```bash
git clone https://github.com/Family-Rose/Family-Rose-Android.git
cd Family-Rose-Android
```

Optionally create `local.properties` (gitignored) to point to your own Supabase project:

```properties
sdk.dir=/path/to/Android/Sdk
SUPABASE_URL=https://YOUR_PROJECT.supabase.co
SUPABASE_ANON_KEY=YOUR_PUBLISHABLE_OR_ANON_KEY
```

Then build the debug APK:

```bash
./gradlew assembleDebug
```

Output APK: `app/build/outputs/apk/debug/app-debug.apk`.

### Optional Supabase Setup
Apply [`supabase_personal_events.sql`](supabase_personal_events.sql) to add the `personal_events` table with Row Level Security (RLS) policies and Realtime publication.

---

## Permissions Explained

- `POST_NOTIFICATIONS` / `FOREGROUND_SERVICE_SPECIAL_USE`: Persistent calendar, weather, and prayer bar.
- `FOREGROUND_SERVICE_MEDIA_PLAYBACK`: Background ambient sound mixer and study timer.
- `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM`: Accurate Adhan and 30-minute prayer follow-up reminders.
- `USE_FULL_SCREEN_INTENT` / `WAKE_LOCK`: Showing the Adhan screen with Qibla compass over the lock screen.
- `RECEIVE_BOOT_COMPLETED`: Restoring scheduled alarms and persistent bar after reboot.
- `INTERNET` / `ACCESS_NETWORK_STATE`: Weather updates and optional Supabase sync.

---

## Contributing & Security

- Contributions, bug reports, and feature ideas are welcome! See [CONTRIBUTING.md](CONTRIBUTING.md).
- To report security vulnerabilities privately, see [SECURITY.md](SECURITY.md).
- Third-party audio assets and licenses are documented in [THIRD_PARTY_AUDIO_NOTICES.md](THIRD_PARTY_AUDIO_NOTICES.md).

---

## فارسی (خلاصه)

**Family Rose Android** یک اپلیکیشن بومی اندروید (`Kotlin + Jetpack Compose + Room`) با کارکرد **آفلاین-اول** است که تقویم سه‌گانه (**شمسی، قمری و میلادی**)، **نوار اعلان دائمی رنگی همراه با آب‌وهوا تا فردا شب**، **اوقات شرعی آفلاین و صفحهٔ تمام‌صفحهٔ اذان با قبله‌نما**، **جدول ۴۰ روزهٔ نظم و ترک عادت**، **پیگیری نماز، چله، قضا و روزه**، **حالت مطالعه با میکسر ۲۲ صدای محیطی** و **تم شیشه‌ای `Liquid Glass`** را یکجا ارائه می‌دهد. فایل‌های نصب آماده در بخش [Releases](https://github.com/Family-Rose/Family-Rose-Android/releases) قرار دارند.

## License

Code in this repository is licensed under the [MIT License](LICENSE). Bundled third-party audio assets keep their respective upstream licenses listed in [THIRD_PARTY_AUDIO_NOTICES.md](THIRD_PARTY_AUDIO_NOTICES.md).
