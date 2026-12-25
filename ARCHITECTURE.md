# Technical Architecture

## 1. Module Layout
- `:core` — Pure Kotlin JVM module (`kotlin-jvm`, `kotlinx-serialization-json`, `kotlinx-coroutines-core`). Houses pure domain/computation logic with zero Android framework dependencies.
- `:app` — Android application module following Clean Architecture + MVVM / Unidirectional Data Flow (UDF).

## 2. Package Structure (`:app`)
```text
com.johnan.template
├── data
│   ├── local (Room Database, Entities, DAOs)
│   ├── preferences (DataStore Preferences)
│   └── repository (Repository implementations)
├── di (Koin modules)
├── domain
│   ├── model (Domain models)
│   └── repository (Repository interfaces)
├── presentation
│   ├── home (HomeScreen, HomeViewModel, HomeUiState)
│   ├── navigation (NavRoutes, AppNavHost)
│   ├── settings (SettingsScreen, SettingsViewModel)
│   └── theme (Color, Typography, AppTheme)
└── service (PlayInAppUpdateCoordinator / InAppUpdateController)
```

## 3. Room Schema & Migration Policy
- Schema export is enabled via `androidx.room` Gradle plugin (`app/schemas/`).
- `minSdk = 33` ships SQLite 3.32. Never use `ALTER TABLE ... DROP COLUMN` (requires SQLite 3.35+); use the table-rebuild pattern (`CREATE TABLE ..._new`, `INSERT INTO ... SELECT`, `DROP TABLE`, `ALTER TABLE ... RENAME`) for column removals in production migrations.
- Add Robolectric migration tests whenever incrementing the Room database version.

## 4. CI/CD & Release Integration
- Uses `JohNan/android-workflows@v1` for `build-debug`, `android-release`, `android-pre-release`, `release-drafter`, and `publish-store-listings`.
- `versionCode` and `versionName` are injected from `VERSION_CODE` and `VERSION_NAME` environment variables (defaulting locally to `1` and `1.0-dev`).
