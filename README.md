<p align="center">
  <a href="https://johnan.github.io/toscale/">
    <img src="docs/assets/readme-hero.png" alt="ToScale — Exact-size printing for Android" width="100%">
  </a>
</p>

# ToScale

**Android thinks every image deserves to be a full-page poster. Your ink cartridge disagrees.**

Android's built-in print dialog gives you zero control over physical print size or placement—small photos get blown up, clipped, or dropped at mystery scale, and giant PDF margins stay right where they are. **ToScale** fixes that: share an image, pick a photo, or print through the **ToScale** virtual printer to crop, scale, and place content at exact physical dimensions (`mm`, `cm`, or `in`) before ink hits paper or you export a print-ready PDF.

- **[Website & User Guide](https://johnan.github.io/toscale/)**
- **[Download Latest Release APK](https://github.com/JohNan/toscale/releases/latest)**

## Features
- **First-Run Setup Wizard**: Guides you through enabling the **ToScale** print service, granting Notifications (Android 13+), and enabling optional Instant Auto-Launch—replayable anytime from Settings.
- **Exact Physical Layout**: Canonical millimetre coordinate engine (`:toscale-core`) supporting 7 paper sizes, Portrait/Landscape orientation, custom safe margins, and 300/600 DPI output.
- **Interactive Paper Canvas**: Elevated aspect-accurate sheet preview with 1-finger drag, 2-finger pinch zoom, magnetic snap guides with haptic feedback, dashed safe-margin overlays, and live physical dimension readouts.
- **Numeric Controls & Alignment**: Scale slider, exact `W`, `H`, `%`, `X`, and `Y` inputs, `Fit Safe` / `Fit Page`, 90° rotation, and 3×3 alignment grid.
- **Crop & Rotate Editor**: Draggable corner handles and crop interior, rule-of-thirds overlay, and preset aspect ratios (`Free`, `1:1`, `4:3`, `3:2`, `16:9`, `ISO 1:√2`, `ISO √2:1`).
- **Virtual Print Service**: Intercept print jobs from any app via the **ToScale** virtual printer, step through multi-page PDFs, and optionally auto-trim surrounding white margins.
- **PDF Export & Share**: Save print-ready PDFs via Storage Access Framework or share directly via `FileProvider`.
- **Material 3 UI**: Edge-to-edge layout with System/Light/Dark theme modes and Material You dynamic color support.

## Stack
- **Build & Tooling**: AGP 9.5.3 (built-in Kotlin), Kotlin 2.4.21, Gradle, Java 21, `compileSdk = 37`, `targetSdk = 36`, `minSdk = 29`
- **UI**: Jetpack Compose BOM `2026.11.01`, Material 3, Navigation Compose `2.10.2`
- **DI**: Koin `4.2.2`
- **Data**: DataStore Preferences `1.3.0`, `kotlinx-serialization-json` `1.13.0`, Coroutines `1.11.0`
- **Distribution & Privacy**: GitHub Releases APK distribution, MIT-licensed, zero `INTERNET` permission (100% offline, no analytics/telemetry SDKs)
- **Quality & Testing**: `ktlint` `14.2.0`, JUnit 4, MockK, Turbine, Robolectric, Roborazzi

## Modules
- `:toscale-core` — Pure Kotlin JVM domain & layout geometry engine
- `:app` — Android Compose UI, media import, PDF/print pipeline, and virtual print service

See [ARCHITECTURE.md](ARCHITECTURE.md) for package structure and design details.

## License
[MIT](LICENSE)

## Support Development
If ToScale saves your ink cartridge from another surprise poster, you can support ongoing open-source development via [GitHub Sponsors](https://github.com/sponsors/JohNan).

## Quick Start
Verify locally with `mise`:
```bash
mise trust
mise run fmt
mise run verify
```

## `mise` Tasks
- `mise run fmt` — Run `ktlintFormat`
- `mise run lint` — Run `ktlintCheck`
- `mise run test` — Run `:toscale-core:test` and `:app:testDebugUnitTest`
- `mise run build` — Assemble debug APK
- `mise run verify` — Run `ktlintCheck`, unit tests, and `assembleDebug`
