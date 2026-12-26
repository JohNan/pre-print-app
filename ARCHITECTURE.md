# Technical Architecture

## 1. Module Layout
- `:toscale-core` — Pure Kotlin JVM module (`kotlin-jvm`, `kotlinx-serialization-json`, `kotlinx-coroutines-core`). Houses canonical millimetre geometry, paper definitions, cropping/rotation transforms, snapping, margin validation, and layout calculation logic with zero Android framework dependencies.
- `:app` — Android application module (`minSdk = 29`, `targetSdk = 36`, `compileSdk = 37`) following Clean Architecture + MVVM / Unidirectional Data Flow (UDF) with Jetpack Compose Material 3 and Koin DI.

## 2. Package Structure (`:app`)
```text
com.johnan.toscale
├── data
│   ├── media (MediaImporter, LoadedMedia, PDF page rendering & auto-trim detection)
│   ├── preferences (DataStore Preferences)
│   └── repository (PreferencesRepositoryImpl)
├── di (Koin appModule)
├── domain
│   ├── model (AppThemeMode, UserSettings)
│   └── repository (PreferencesRepository)
├── presentation
│   ├── crop (CropScreen)
│   ├── editor (EditorScreen, EditorViewModel, PaperCanvas)
│   ├── navigation (NavRoutes, AppNavHost)
│   ├── onboarding (OnboardingScreen, OnboardingViewModel)
│   ├── settings (SettingsScreen, SettingsViewModel)
│   └── theme (Color, Typography, AppTheme)
├── print (PrintRequest, PrintJobLauncher, PdfExportHelper)
└── service (ToScalePrintService, PrintServiceStatusHelper)
```

## 3. Canonical Coordinate Model (`:toscale-core`)
- All physical layout calculations operate strictly in **millimetres (`mm`)**, independent of screen density or bitmap resolution.
- `PaperSize` + `PaperOrientation` resolve to a canonical `SizeMm` sheet.
- `ImageTransform` stores rotation (90° steps) and normalized crop bounds (`NormalizedCropRect` in `0f..1f`).
- `PlacementState` represents the placed image bounds (`xMm`, `yMm`, `widthMm`, `heightMm`) on the paper sheet.
- `LayoutEngine` provides aspect-preserving fit/scale, 9-point `AlignmentAnchor` alignment, safe-margin validation (`MarginStatus`), drag snapping (`DragSnapResult` / `SnapGuide`), and dimension preservation when changing paper media (`adaptForPrintMediaChange`).
- Display conversion to `mm`, `cm`, or `in` (`MeasurementUnit`) happens solely at the UI boundary.

## 4. Hybrid Entry Points
1. **Direct App Launch**: Photo Picker (`ActivityResultContracts.PickVisualMedia`).
2. **Share / View Intents**: `ACTION_SEND` and `ACTION_VIEW` for `image/*` MIME types routed through `MainActivity` (`launchMode="singleTop"`, handled in both `onCreate` and `onNewIntent`).
3. **Virtual Print Service (`ToScalePrintService`)**: Registers the **ToScale** virtual printer (`android.printservice.PrintService`). Incoming print jobs are written to an app-private PDF with a strict 100 MB copy limit, optionally auto-launched when `SYSTEM_ALERT_WINDOW` is granted, or surfaced via a tap-to-open notification pointing to the unexported `IncomingPrintRouterActivity` (`exported="false"`), which hands off a one-time `SecureRandom` token via `IncomingPrintHandoff` to `MainActivity`.
4. **First-Run Setup Wizard Gating**: On first launch, `AppNavHost` routes through `OnboardingScreen` to guide enabling the **ToScale** print service, Notifications, and optional Instant Auto-Launch while preserving any preloaded Share/View/Print media in the activity-scoped `EditorViewModel`. Users can replay the wizard anytime from `SettingsScreen`.
5. **Security & Offline Isolation**: No `INTERNET`, network, or telemetry/Firebase SDK permissions are requested; `ACTION_VIEW` excludes `CATEGORY_BROWSABLE`; `MediaImporter` accepts only external `content://` URIs (blocking `file://` and self-owned authorities) with bounded stream copies (50 MB images / 100 MB PDFs) and image-dimension caps (20,000 px / 200 MP); explicit `data_extraction_rules.xml` and `backup_rules.xml` exclude all app data from cloud/device backups.

## 5. Image & PDF Pipeline
- Source images and PDF pages are imported into session files via `MediaImporter` (`ImageDecoder` / `PdfRenderer`).
- Multi-page PDFs expose page selection and optional white-margin auto-trim crop detection.
- Previews are decoded at bounded resolution for responsive Compose `Canvas` rendering while preserving exact physical placement geometry.
- Print and export (`PrintJobLauncher` / `PdfExportHelper`) render transformed images onto a `PdfDocument` sized in PostScript points (`1 in = 72 pt = 25.4 mm`) at the selected `OutputDpi` (`300` or `600 DPI`).
- Exported PDFs can be shared via `FileProvider` (`ACTION_SEND`, `application/pdf`) or saved via `ActivityResultContracts.CreateDocument("application/pdf")`.

## 6. UI, Edge-to-Edge & State Management
- Compose screens use Material 3 with optional dynamic color (Android 12+ / API 31+, enabled by default) and `AppThemeMode` (`SYSTEM`, `LIGHT`, `DARK`).
- `MainActivity` calls `enableEdgeToEdge()` and disables navigation bar contrast enforcement on API 29+.
- `Scaffold` inner padding is consumed via `consumeWindowInsets(innerPadding)` and the editor's numeric input panel applies `imePadding()` directly without double-applying insets.
- All user preferences persist in Jetpack DataStore Preferences and flow reactively through `PreferencesRepository.userSettingsFlow`.

## 7. CI/CD & Release Integration
- Runs entirely on `ubuntu-latest` GitHub-hosted runners (`.github/workflows/ci.yml`, `build-debug.yml`, `release.yml`, `release-drafter.yml`, `pages.yml`).
- Distributed via **GitHub Releases** only (`.github/workflows/release.yml` builds, signs, checksums, and attaches `ToScale-<version>.apk` on published releases/pre-releases).
- Static documentation site under `docs/` is deployed to GitHub Pages by `.github/workflows/pages.yml`.
- GitHub Sponsors support is configured via `.github/FUNDING.yml` and gated in-app by `BuildConfig.ALLOW_EXTERNAL_DONATIONS` (`true`).
- `main` branch protection requires pull requests and the `Quality Gate` CI status check (with `pull_request` `paths-ignore` removed in `.github/workflows/ci.yml` so docs PRs never hang), blocking force-pushes and branch deletion.
- `versionCode` (git commit count) and `versionName` (release tag or dev build suffix) are passed through `VERSION_CODE` / `VERSION_NAME` environment variables (defaulting locally to `1` and `1.0-dev`).
