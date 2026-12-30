# Offline-First Content Architecture for Hayah Gadida

Upgrade **Hayah Gadida – A New Life** in place to a genuine **Offline-First** architecture with bundled verified Islamic texts, a structured local **IndexedDB** database, instant diacritic-insensitive search, safe online content updates with integrity verification, and on-demand per-Surah Quran & Adhan audio downloads — while preserving every existing feature, design token, Qibla/GPS sensor workflow, dark mode, RTL support, and all 16 languages.

---

## User Review & Critical Decisions

> [!IMPORTANT]
> The decisions below reflect your Phase 1 answers alongside recommended defaults for skipped options. Please approve to begin implementation or request changes.

- **Confirmed — Hybrid Hadith Packaging**: Bundle **Nawawi’s 40 Hadith** and **Hadith Qudsi** (authentic core collections, Arabic + English) directly inside the app build for zero-latency offline access, and offer one-tap downloads of the full 9 canonical Hadith books (Bukhari, Muslim, Abu Dawud, Tirmidhi, Nasa’i, Ibn Majah, Muwatta Malik, plus updated Nawawi/Qudsi editions) into local IndexedDB storage.
- **Confirmed — Quran Text Bundled Edition**: Bundle the **complete verified Arabic Uthmani script** (all 114 Surahs, 6,236 Ayahs) directly in the app build to keep initial install size compact (~350–450 KB compressed). Optional translations (starting with Sahih International English) are downloadable on demand and saved permanently in IndexedDB.
- **Recommended Default (Q3 skipped) — Audio Downloads**: Keep all audio **excluded** from the app bundle. Support downloading individual **Surah MP3 recitations** (per reciter) and **Adhan voices** (Makkah, Madinah, Alafasy styles) into local device storage with live download progress, playback, pause, speed/repeat, and per-item deletion.
- **Recommended Default (Q4 skipped) — Content Updates**: Check upstream content versions automatically whenever connectivity is available and show clear update status with a **manual tap to apply**, plus an optional **Auto-update when online** user toggle. Every downloaded pack is validated before atomically replacing existing data.
- **Platform Note**: Because this workspace builds an installable Progressive Web App (PWA), storage uses **IndexedDB** (plus the Service Worker Cache API for bundled shell & offline JSON assets). The local database layer is structured behind a clean repository interface so it can later map cleanly to Capacitor SQLite/Preferences if wrapped into a native Android APK.

---

## 1. Overview & Core Concept

- **What It Does**: Transforms Hayah Gadida’s Islamic libraries from online-dependent API fetches into an instantly available, offline-capable personal sanctuary. Users can read all 114 Surahs in Uthmani Arabic, browse core authentic Hadith with references and authenticity grades, recite categorized Adhkar and Prophetic/Quranic Duas, search locally in milliseconds, and maintain bookmarks, favorites, reading progress, and counters with zero internet access.
- **Who Uses It**: Daily worshippers, travelers, and readers in low-connectivity environments who expect reliable spiritual resources alongside their smoking cessation, habit, finance, and Qibla tools.
- **Key Value**: Fast cold starts, zero blank error screens offline, full control over device storage (text packs and audio are explicitly managed by the user), and verifiable content integrity with safe rollback-free updates.

---

## 2. User Experience & Visual Design

### Key User Flows

1. **Instant Offline Quran Reading & Search**:
   - Opening the Quran tab immediately lists all 114 Surahs from the bundled Uthmani dataset with zero network loading.
   - Tapping any Surah opens all verses instantaneously with exact Juz and Page metadata, adjustable Arabic font size, ayah bookmarking, copy, and a **Resume Last Read** button tracking exact Surah + Ayah number.
   - Searching searches both Surah names and **full-text verses across all 6,236 Ayahs** locally in IndexedDB, ignoring Arabic tashkeel (diacritics) for effortless Arabic matching.
   - A lightweight toggle lets the user download/enable the English Sahih translation into IndexedDB without bloating the initial bundle.

2. **Core Offline Hadith + Downloadable Full Books**:
   - Opening the Hadith tab immediately shows the bundled **Nawawi’s 40** and **Hadith Qudsi** collections (Arabic & English) with full references and authenticity grades.
   - All 9 canonical collections display clear unboxed local status (`Bundled`, `Downloaded`, or `Available to download`), letting users download any full book into IndexedDB with live progress, search locally (ignoring tashkeel or jumping by Hadith number), bookmark, favorite, and delete downloaded books to reclaim space.

3. **Categorized Adhkar & New Prophetic/Quranic Dua Library**:
   - Preserves the existing **14-category Adhkar library** with persistent IndexedDB counters, daily completion tracking, search, copy, and reset.
   - Adds a dedicated **Dua Library** sub-tab inside the Islamic Sanctuary, organized into authentic categories (Quranic Rabbana Duas, Morning/Evening & Guidance, Forgiveness & Tawbah, Patience & Strength, Family & Provision, Health & Protection, Travel & Gratitude), with full Arabic text, transliteration, English/Arabic meanings, verified source references, favorites, and instant local search.

4. **Offline Audio Downloads & Player**:
   - Reciter selection stays unified with the existing great reciters (Alafasy, Abdul Basit, Al-Husary, Al-Minshawi, Maher Al-Muaiqly, Al-Sudais, Al-Shuraim, Al-Shatri).
   - Users can download individual **Surah recordings** (full-Surah MP3 streams from the Islamic Network CDN) and **Adhan voices** (public-domain recordings such as Mishary Alafasy Fajr, Makkah, and Madinah styles) directly to device storage.
   - Downloaded audio plays **offline** from local Blob/Cache storage via object URLs with play, pause, seek bar, playback speed, repeat, and safe cleanup on unmount.

5. **Offline Storage & Updates Center**:
   - Adds an integrated **Offline Library & Storage** panel (accessible directly from the Islamic Sanctuary and Preferences) showing:
     - Connectivity state and bundled content verification summary (all 114 Surahs / 6,236 Ayahs, core Hadith count, Adhkar count, Dua count, 16 languages).
     - **Content Updates**: Automatic check when online (with manual "Check for Updates" button), version/changelog info for available updates, optional "Auto-update when online" toggle, and atomic update progress.
     - **Audio & Pack Storage**: Exact device storage used (`navigator.storage.estimate()` where supported plus tracked byte totals), list of downloaded Hadith books, Quran translations, Surah audio files, and Adhan voices, with play/pause and delete actions for each recording plus a confirmed clear-downloads action.

### Visual Identity & Theme

- **Aesthetic Direction**: Strictly preserves Hayah Gadida’s existing calm, high-trust **Premium Emerald** aesthetic (`#064E3B` primary emerald, `#059669` accent, `#D4AE5F` warm gold reserved for subtle Kaaba/spiritual cues, `#F6F8F7` light canvas, `#07110E` deep forest dark canvas).
- **Typography & Script Discipline**: Existing display/body typography paired with dedicated Arabic/Quranic script styling (`font-quran`), generous line height (`2.1–2.25`) for vocalized Uthmani script, and `tabular-nums` on every counter, verse number, download percentage, and megabyte total.
- **Anti-Slop & Mobile Touch Discipline**:
  - **Zero static pill clutter**: Content statuses (`Bundled`, `Offline Ready`, `Verified`) and source references render as quiet unboxed inline text separated by `·`.
  - **No thick left accent borders** or decorative pulsing status dots.
  - **Single-level card elevation**, hairline borders (`#DAE3DE` light / `#1E352C` dark), `>= 44px` touch targets, full RTL/LTR mirroring, and dark/light `dark:*` parity throughout.
  - **Sticky cap preserved**: Mobile top bar + bottom navigation stay unchanged within the existing compact height budget.

### Interactive Feedback & Motion

- Smooth, non-blocking linear progress bars (`<= 200ms` transitions) for book, translation, and audio downloads.
- Honest inline states for every operation: idle, downloading (with percentage/MB and cancel support), verifying checksum/schema, complete, offline-unavailable, storage-quota-exceeded, and corrupted/failed download recovery (existing data stays untouched).
- Toast-free inline confirmations for deletions (reusing the existing confirmation modal for destructive actions like deleting downloaded packs or clearing audio storage).

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1 — Native IndexedDB Engine (No Heavy ORM)**
  - *Chosen Approach*: Build a clean, strongly typed Promise wrapper around native browser **IndexedDB** (schema versioning, atomic readwrite transactions, indexed lookups, compound keys, Blob storage) with a graceful fallback notice if unavailable in private browsing.
  - *Why*: Zero extra bundle bloat, native support for multi-megabyte JSON records and binary MP3 Blobs, reliable multi-store transactions for atomic updates, and straightforward future swapping to Capacitor SQLite/Filesystem if packaged as an APK.
  - *Alternatives Considered*: `localStorage` (fails quickly at ~5 MB limit, synchronous blocking, cannot store binary audio Blobs).

- **Decision 2 — Build-Time Bundled Verified Texts + Atomic Seed**
  - *Chosen Approach*: Fetch real verified **Quran Uthmani Arabic** (`api.alquran.cloud/v1/quran/quran-uthmani`) and core authentic Hadith (`fawazahmed0/hadith-api`: Nawawi 40 + Hadith Qudsi, Arabic & English) during setup as static local JSON assets bundled into the production build and precached by the Service Worker. Compute real **SHA-256 digests** into a static local content manifest. On first launch, seed IndexedDB in a transaction so instant full-text search and reading work offline immediately without re-downloading.
  - *Why*: Guarantees authentic, never-fabricated text, keeps initial download compact (~450 KB gzipped), and ensures 100% offline availability even before the first user click.
  - *Alternatives Considered*: Runtime-only API caching (fails on first offline launch); bundling all 9 full Hadith books (60–100 MB initial download, prohibitive for web/PWA install).

- **Decision 3 — Full-Surah Audio Downloads (Not Per-Ayah Bundling)**
  - *Chosen Approach*: Stream/download Quran recitations **per Surah** from `cdn.islamic.network/quran/audio-surah/128/{reciter}/{surah}.mp3` (keeping existing per-ayah playback available when online while adding full-Surah offline audio downloads). Store downloaded audio files as **binary Blobs** in IndexedDB paired with metadata (reciter, surah/adhan name, byte size, downloaded date, MIME type).
  - *Why*: Downloading 114 Surah files is far faster, cleaner to manage, and more reliable for offline listening than downloading 6,236 tiny ayah MP3 files. Adhan recordings use public-domain CORS-enabled MP3s from verified open archives.

- **Decision 4 — Strict Verification Before Atomic Content Replacement**
  - *Chosen Approach*: Every content pack update or download runs a two-stage gate before touching live data: (1) schema & invariant check (e.g., Quran has exactly 114 Surahs and 6,236 Ayahs; Hadith items have valid numbers and non-empty text), plus (2) **SHA-256 integrity hash** via Web Crypto API (`crypto.subtle.digest`) recorded and matched against the manifest when supplied. Only after passing validation does a single IndexedDB readwrite transaction swap the pack records and update the metadata table. If fetch, parse, quota, or validation fails, the existing valid records remain completely untouched.

- **Decision 5 — Safe Automatic Update Check Without Silent Disruption**
  - *Chosen Approach*: Check the lightweight upstream/manifest version info on app launch when online and when the browser `online` event fires. Surface available updates in the Offline Library panel (with an optional subtle indicator in the Islamic Sanctuary tab). Users control whether updates apply manually or automatically in the background.

---

## 4. Technical Architecture & Data Strategy

### System Architecture Diagram

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                          App Shell & Views                              │
│  ┌──────────────┐  ┌──────────────────┐  ┌──────────────┐  ┌─────────┐ │
│  │ Quran Reader │  │ Hadith Library   │  │ Adhkar & Dua │  │ Offline │ │
│  │ + Surah Audio│  │ (Core + 9 Books) │  │ + Counters   │  │ Manager │ │
│  └──────┬───────┘  └────────┬─────────┘  └──────┬───────┘  └────┬────┘ │
└─────────┼───────────────────┼───────────────────┼───────────────┼──────┘
          │                   │                   │               │
          ▼                   ▼                   ▼               ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                  Offline-First Domain Services                          │
│  ┌────────────────┐  ┌────────────────────┐  ┌───────────────────────┐ │
│  │ Content Sync & │  │ Local Search Index │  │ Audio Download Manager│ │
│  │ Integrity Gate │  │ (Tashkeel-stripped │  │ (AbortController,     │ │
│  │ (SHA-256 +     │  │  cross-Quran/Hadith│  │  streaming progress,  │ │
│  │  Schema Check) │  │  /Adhkar/Dua)      │  │  Blob Object URLs)    │ │
│  └───────┬────────┘  └─────────┬──────────┘  └──────────┬────────────┘ │
└──────────┼─────────────────────┼────────────────────────┼──────────────┘
           │                     │                        │
           ▼                     ▼                        ▼
┌─────────────────────────────────────────────────────────────────────────┐
│              Unified IndexedDB Store (hayah_gadida_db v1)               │
│  • meta_packs        (version, sha256, itemCount, byteSize, updatedAt)  │
│  • quran_surahs      (114 Surahs metadata)                              │
│  • quran_ayahs       (6,236 Uthmani ayahs + searchText, by surah/juz)   │
│  • quran_translations(downloaded translations keyed by edition+ayah)    │
│  • hadith_items      (bundled core + downloaded full books + searchText)│
│  • adhkar_items      (complete categorized Adhkar + searchText)         │
│  • dua_items         (complete categorized Dua library + searchText)    │
│  • user_library      (bookmarks, favorites, reading progress, counters) │
│  • user_prefs        (autoUpdate, selectedReciter, selectedAdhan, etc.) │
│  • audio_blobs       (Surah & Adhan MP3 Blobs + size/duration metadata) │
└───────────────────────────────┬─────────────────────────────────────────┘
                                │ (seeded once offline from)
                                ▼
┌─────────────────────────────────────────────────────────────────────────┐
│       Bundled Static Offline Assets (Service Worker Precached)          │
│  • Verified Quran Uthmani JSON (114 Surahs / 6,236 Ayahs)               │
│  • Verified Core Hadith JSON (Nawawi 40 + Hadith Qudsi, AR & EN)        │
│  • Complete Categorized Adhkar & Dua Datasets                           │
│  • All 16 Bundled UI Translation Dictionaries                           │
│  • Local Content Manifest (versions, counts, SHA-256 checksums)         │
└─────────────────────────────────────────────────────────────────────────┘
```

### Data Model & Key Stores

- **Bundled Content Packs** (`meta_packs`): Tracks every pack ID (Quran Uthmani, each Hadith book, optional translations, Adhkar, Duas), its source, current version string, verified status, SHA-256 digest, record count, byte size, and last updated timestamp.
- **Scripture & Text Stores**:
  - `quran_surahs` and `quran_ayahs` store pre-normalized Arabic `searchText` (diacritics/tashkeel stripped and Alef variants normalized) so searching all 6,236 Ayahs executes cleanly offline.
  - `quran_translations` keeps optional downloaded translations separate so updating or removing a translation never modifies the bundled Uthmani Arabic text.
  - `hadith_items` stores entries indexed by `[collection, editionLang]`, `hadithnumber`, and normalized search text, preserving original source names, references, and authenticity grades verbatim from the verified dataset.
  - `adhkar_items` and `dua_items` store categorized records with Arabic text, transliteration, Arabic/English meanings, verified references, and repeat counts.
- **Personal User State** (`user_library` & `user_prefs`): Mirrors existing `localStorage` bookmarks, Adhkar counters, and preferences into IndexedDB on first migration **without losing any existing user progress** (bookmarks, favorites, Quran reading progress down to Surah + Ayah, Hadith bookmarks, Dua/Adhkar favorites, daily Adhkar counters, auto-update preference, and audio preferences).
- **Audio Storage** (`audio_blobs`): Stores downloaded Surah and Adhan MP3 files as binary Blobs with tracking metadata so users can inspect sizes, play offline, pause, seek, or delete individual files anytime.

### Interactive Component & State Mapping

- **Quran Library View**: Loads Surah index and verses directly from IndexedDB (`quran_surahs`, `quran_ayahs`, optional `quran_translations`). Exposes full-text search across all 6,236 Ayahs, reading progress persistence (Surah + Ayah resume), bookmark toggles, optional translation download/remove toggle, and integrated **Per-Surah Offline Audio Download & Playback** controls (alongside existing ayah streaming when online).
- **Hadith Library View**: Loads bundled core books (`nawawi`, `qudsi`) instantly from IndexedDB; displays download buttons with progress bars for the remaining 7 full canonical collections; performs instant local diacritic-insensitive search and Hadith number jump; handles bookmarking and favorite toggles stored in `user_library`.
- **Adhkar & Dua Views**: Both read from IndexedDB with instant search and category filters. Existing Adhkar counters stay completely intact and sync into `user_library` + existing app state backup export/import. The new Dua sub-tab supports favorites, search, copy, and category browsing.
- **Offline Library & Storage Manager**: Displays connectivity status, verified bundled pack health, update checker (triggered automatically on reconnect and manually anytime), auto-update toggle, storage quota breakdown, downloadable Hadith books & Quran translations, and full audio manager (Surah recitations + Adhan voice downloads, test playback/pause, and delete).
- **App Shell & Backup Compatibility**: Existing backup export/import, navigation, Qibla/GPS, recovery tracker, habits, finance, guidance, dark mode, RTL/LTR layout, and all 16 language translations remain preserved and seamlessly extended with localized strings for every new offline/update/audio control.

### Key Sequences & Integrity Guarantees

1. **First Launch / Offline Boot**: App detects empty or older `meta_packs` version → loads bundled static JSON assets from Service Worker precache → verifies invariants & counts → seeds IndexedDB in atomic transactions → migrates any existing `localStorage` bookmarks/counters/reading pointers → UI renders immediately offline with zero external requests.
2. **Download / Content Update**: Fetch with `AbortController` and `ReadableStream` progress → parse JSON → run structural invariant validation (exact Surah/Ayah counts or valid Hadith array) → compute SHA-256 digest via Web Crypto → if valid, atomically replace target store in one IndexedDB readwrite transaction and update `meta_packs`; if anything fails, keep existing data intact and show a clear retryable message.
3. **Audio Download & Offline Playback**: User taps Download on a Surah or Adhan voice → streaming fetch with byte progress & cancel button → verify MIME/non-empty audio bytes and check available storage quota → save Blob in `audio_blobs` → playback checks `audio_blobs` first and creates/revokes an Object URL safely; falls back to online stream only when not downloaded and online.
