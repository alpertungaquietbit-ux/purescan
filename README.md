# PureScan — Offline, Ad-Free & Watermark-Free Android PDF Scanner & Toolbox

**Developer:** QuietBit Studio  
**Package / Application ID:** `com.quietbit.purescan`  
**Minimum SDK:** 24 (Android 7.0) • **Target / Compile SDK:** 35 (Android 15)

PureScan is a 100% offline, privacy-first Android PDF Document Scanner & Toolbox built with **Kotlin**, **Jetpack Compose (Material 3 + True OLED Black)**, **Clean Architecture + MVVM**, **Hilt**, **Room**, **Preferences DataStore**, **Google ML Kit Document Scanner**, **Google ML Kit Bundled Text Recognition v2**, **PDFBox-Android**, and **Google Play Billing**.

---

## Key Highlights

- **Zero Ads & Zero Trackers:** No AdMob, no Firebase Analytics, and `com.google.android.gms.permission.AD_ID` explicitly removed via manifest merger rules.
- **100% On-Device Offline Processing:** Every scan, filter, PDF merge/split/compression, signature overlay, encryption/unlock, and OCR pass runs locally on the phone.
- **Speed-First Navigation:** Two clean tabs (**Documents**, **Tools**) with a prominent center **Camera Scan FAB** to launch scanning in 1 tap.
- **Bilingual Support:** Full **Turkish (`values-tr`)** and **English (`values`)** resources plus instant in-app language switching.

---

## Architecture

```text
com.quietbit.purescan
├── PureScanApp.kt               # @HiltAndroidApp + PDFBoxResourceLoader.init()
├── MainActivity.kt              # Edge-to-edge Compose host + AppCompat per-app locale support
├── di/                          # Hilt modules (Database, DataStore, Storage dirs, Bindings)
├── domain/
│   ├── model/                   # Immutable domain models & enums
│   ├── repository/              # Clean domain contracts (Document, Settings, PdfEngine, Ocr, Billing)
│   └── usecase/                 # NamingTemplateFormatter, PageRangeParser, Merge/Split/Compress/Encrypt/OCR/Sign
├── data/
│   ├── local/                   # Room (PureScanDatabase, Entities, DAO), UriFileImporter, AppIconManager
│   ├── pdf/                     # ImageFilterProcessor (OOM-safe sampling & ColorMatrix) + PdfEngineImpl
│   ├── ocr/                     # MlKitOcrService (bundled offline Text Recognition v2)
│   ├── billing/                 # PlayBillingRepositoryImpl (pro_lifetime_unlock & tip_coffee + debug mock)
│   └── repository/              # DocumentRepositoryImpl & SettingsRepositoryImpl
└── ui/
    ├── theme/                   # Material 3 Light, Dark & True OLED Black (#000000) color schemes
    ├── navigation/              # PureScanAppRoot + Center Camera Scan FAB + ML Kit Scanner launcher
    ├── documents/               # Search, sort, folders, preview cards, empty state
    ├── tools/                   # 2-column grid (Merge, Split, Compress, Image->PDF, Batch OCR, Encrypt/Unlock)
    ├── editor/                  # Filters, contrast, 90° rotate, drag-and-drop reorder, 1-sheet PDF save
    ├── viewer/                  # Pinch-to-zoom PDF viewer + Share, Sign, Compress, Edit actions
    ├── signature/               # Touch Bezier signature pad -> transparent PNG -> interactive page placement
    └── settings/                # Theme, custom icons, quality, naming template, language, Pro, Privacy Pledge
```

---

## Build, Test & Static Analysis Commands

```powershell
# Run unit, Room DAO, PDF engine, and Robolectric Compose UI tests
.\gradlew.bat test

# Run Android Lint static analysis
.\gradlew.bat lint

# Build Debug APK
.\gradlew.bat assembleDebug

# Build Release Android App Bundle (.aab) with R8 shrinking & obfuscation
.\gradlew.bat bundleRelease
```

See [`playstore/RELEASE_CHECKLIST.md`](playstore/RELEASE_CHECKLIST.md) for `keytool` signing instructions, Data Safety form responses, and Play Store listing assets.
