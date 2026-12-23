<p align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.png" width="96" alt="Material Calc icon">
</p>

<h1 align="center">Material Calc</h1>

<p align="center"><em>A small, private, offline calculator for Android, built with Material 3 Expressive.</em></p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0--or--later-blue.svg" alt="License: GPL-3.0-or-later"></a>
  <a href="https://developer.android.com"><img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&amp;logoColor=white" alt="Android 8.0+"></a>
  <img src="https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&amp;logoColor=white" alt="Kotlin 2.2.10">
  <img src="https://img.shields.io/badge/Compose%20Material%203-Expressive-6750A4" alt="Jetpack Compose Material 3 Expressive">
</p>

## Preview

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/featureGraphic.png" alt="Material Calc feature graphic" width="480">
</p>

Real in-app screenshots have not been captured yet, and none are mocked. Screenshots will be added to `fastlane/metadata/android/en-US/images/phoneScreenshots/` once captured.

## Download

<p align="center">
  <a href="https://github.com/material-apps/material-calc/releases">
    <img src="https://img.shields.io/badge/GitHub-Releases-2EA44F?style=for-the-badge&amp;logo=github&amp;logoColor=white" alt="GitHub Releases">
  </a>
</p>

<p align="center">Android 8.0+ · signed release APK · SHA-256 checksums in release assets</p>

<p align="center">No APK has been published yet. Release builds run in CI (GitHub Actions) and signed APKs will appear on GitHub Releases once v1.0.0 is tagged. There is no F-Droid listing yet.</p>

## Privacy

- **No permissions**, including no internet access. The app makes no network requests.
- **No accounts, ads, analytics, tracking, cloud sync, or background services.**
- Calculations, history, memory, ANS, angle unit, and settings stay on this device in app-private storage. Android cloud backup is disabled. Nothing is uploaded or shared.
- History export and import happen only when you choose a file through the system file picker.

The same policy is shown in the app under Settings → About → Privacy policy.

## Features

- Material 3 Expressive UI with Dynamic Color on Android 12+ and 22 theme color presets
- Standard and scientific calculation with expression-based input and a live preview as you type
- Exact decimal arithmetic for `+ − × ÷`, percentages, integer powers, and factorials, with up to 12 significant digits and scientific notation for very large or small results
- Percent semantics for addition, subtraction, multiplication, and division (for example `50+10%` = 55, `200−15%` = 170, `200×10%` = 20)
- Scientific functions: sin, cos, tan and inverse sin⁻¹, cos⁻¹, tan⁻¹ (INV), ln, log₁₀, √, ∛, x², xʸ, 1/x, n!, π, e, parentheses, implicit multiplication, and ANS
- Degrees or radians, with a DEG/RAD chip on the scientific keypad
- History: newest first, up to 200 calculations, tap to reuse a result, delete one entry, or clear all after confirmation
- JSON export and import of history through the system file picker; importing replaces history after a confirmation showing the entry count
- ANS (last answer) stored across restarts, reusable from the scientific keypad, and clearable in Settings → Data; a persisted memory value with an always-visible Memory button in the calculator utility row (selected while memory is non-zero) opening Store/Add/Subtract/Recall/Clear actions
- Settings: Dynamic Color, 22 theme color presets, System/Light/Dark theme, scientific keypad by default, angle unit, decimal separator (Auto/Point/Comma), digit grouping, haptics, app language, history export/import, and Clear ANS
- Responsive layouts: single-column portrait keypad, two-column keypad in landscape and medium widths, and a two-pane calculator + history layout on expanded windows
- 20 languages, including right-to-left Arabic and Urdu, with the system language as the default
- Accessibility: content descriptions on icon-only controls, button/switch roles, 48dp touch targets, and result announcements on `=`
- Adaptive launcher icon with a themed monochrome layer

## Support

<p align="center">
  <a href="https://github.com/material-apps/material-calc/issues">
    <img src="https://img.shields.io/badge/Report%20an%20issue-GitHub%20Issues-2EA44F?style=for-the-badge&amp;logo=github&amp;logoColor=white" alt="Report an issue">
  </a>
</p>

Report bugs and request features on the [GitHub issue tracker](https://github.com/material-apps/material-calc/issues). For security issues, please email [potata@tuta.io](mailto:potata@tuta.io) privately instead of opening a public issue.

## Translations

**Languages:** English · العربية · বাংলা · Deutsch · Español · Français · हिन्दी · Indonesia · Italiano · 日本語 · 한국어 · Nederlands · Polski · Português · Русский · Türkçe · اردو · Tiếng Việt · 简体中文 · 繁體中文

Most non-English translations are machine-generated, so some wording may be imperfect. Corrections are welcome. License bodies and legal copyright lines remain in English.

## Contributing

Any contribution is welcome: report a bug, suggest a feature, fix a translation, improve the docs, send a PR, or just star the repo. There is no formal process and no CLA.

Keep the privacy rules intact: no analytics, no internet permission, no tracking, and no unnecessary dependencies. For code changes, use JDK 21 (CI and release workflows use Temurin 21; the bytecode target remains Java 17), Android SDK 37, and Gradle 9.6.1, then run unit tests and build a debug APK (CI provides Gradle 9.6.1; this repository has no Gradle wrapper, so use an installed Gradle):

```bash
gradle testDebugUnitTest assembleDebug
```

The CI workflow runs `gradle testDebugUnitTest lintRelease assembleRelease` with the signing secrets. Release builds run in GitHub Actions. For security issues, please email [potata@tuta.io](mailto:potata@tuta.io) privately instead of opening a public issue.

## License

GPL-3.0-or-later. See [LICENSE](LICENSE). Copyright (C) 2026 Material Apps contributors.

Third-party components, bundled fonts (Unbounded and Inter under SIL OFL 1.1), Material Symbols glyphs, and license texts are listed in [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md). Full license texts are bundled in the app under Settings → About → Licenses.
