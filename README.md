# AndroidAppTemplate

Clean Architecture Android bootstrap template modeled on `JohNan`'s production Compose apps.

## Stack
- **Build & Tooling**: AGP 9.5.1 (built-in Kotlin), Kotlin 2.4.21, KSP 2.3.13, Gradle 9.9.1, Java 21, `compileSdk = 37`, `targetSdk = 36`, `minSdk = 33`
- **UI**: Jetpack Compose BOM `2026.09.00`, Material 3, Navigation Compose `2.10.2`
- **DI**: Koin `4.2.2`
- **Data**: Room `2.8.5` (schema export enabled), DataStore Preferences `1.3.0`, `kotlinx-serialization-json` `1.12.0`
- **Updates & Telemetry**: Play In-App Updates (`app-update-ktx`), conditional Firebase Analytics & Crashlytics (applied when `app/google-services.json` exists)
- **CI/CD & Quality**: `ktlint` `14.2.0`, `mise.toml`, `JohNan/android-workflows@v1`, Gradle Play Publisher, Dependabot, Roborazzi

## Quick Start

1. Create a repo from this GitHub template (or copy its contents) and run:
   ```bash
   ./scripts/bootstrap.sh \
     --app-name "MyApp" \
     --package "com.johnan.myapp" \
     --application-id "com.johnan.myapp" \
     --core-module "my-core"
   ```
2. Remove `scripts/bootstrap.sh` once customized.
3. Verify locally with `mise`:
   ```bash
   mise trust
   mise run fmt
   mise run verify
   ```

## `mise` Tasks
- `mise run fmt` — Run `ktlintFormat`
- `mise run lint` — Run `ktlintCheck`
- `mise run test` — Run `:core:test` and `:app:testDebugUnitTest`
- `mise run build` — Assemble debug APK
- `mise run verify` — Run `ktlintCheck`, unit tests, and `assembleDebug`
