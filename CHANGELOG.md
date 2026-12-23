# Changelog

All notable changes to Material Calc are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

No unreleased changes yet.

## [1.0.0] - 2026-12-24

First public release of Material Calc, version 1.0.0 (version code 10000):
a small, private, offline calculator for Android built with Material 3
Expressive.

### Added

- Calculator engine with exact decimal arithmetic (`BigDecimal`, 34-digit
  intermediate precision, so `0.1+0.2` = `0.3`), standard operator precedence
  and associativity, implicit multiplication (`2(3+4)` = 14, `2π`), and
  percent semantics in additive and multiplicative contexts (`50+10%` = 55,
  `200−15%` = 170, `200×10%` = 20).
- Scientific functions: sin, cos, tan with INV for sin⁻¹, cos⁻¹, tan⁻¹,
  ln, log₁₀, √, ∛, x², xʸ, 1/x, n!, π, e, parentheses, and DEG/RAD angle
  units.
- Expression-based input with a live preview as you type, auto-closing
  parentheses on `=`, result continuation after `=`, Backspace to restore the
  previous expression, long-press ⌫ to clear, and long-press the result to
  copy it.
- Result formatting with 12 significant digits, plain or scientific notation
  as appropriate, optional digit grouping, and Auto/Point/Comma decimal
  separators.
- History: newest-first list capped at 200 entries, tap an entry to reuse its
  value, delete a single entry, clear all with confirmation, and JSON export
  and import through the system file picker with validation and a replace
  confirmation.
- ANS stores the last result across restarts, reusable from the scientific
  keypad and clearable from Settings → Data; a memory value persists across
  restarts with an always-visible Memory button in the calculator utility row
  (selected while non-zero) for Store, Add, Subtract, Recall, and Clear.
- Material 3 Expressive UI: Dynamic Color on Android 12+, 22 theme color
  presets, System/Light/Dark theme, Unbounded and Inter typography, shape
  tokens, and expressive motion for the scientific keypad.
- Settings for appearance, scientific keypad by default, angle unit, decimal
  separator, digit grouping, haptics, app language, history export/import,
  Clear ANS, and About.
- Responsive layouts: two-column keypad in landscape and medium widths, a
  two-pane calculator and history layout on expanded windows, and readable
  content widths on Settings, About, Licenses, and History.
- About and Licenses screens with the privacy policy, source link, issue
  tracker, and bundled open-source license texts.
- 20 locales (English, العربية, বাংলা, Deutsch, Español, Français, हिन्दी,
  Indonesia, Italiano, 日本語, 한국어, Nederlands, Polski, Português, Русский,
  Türkçe, اردو, Tiếng Việt, 简体中文, 繁體中文), with right-to-left support.
- Accessibility: content descriptions for icon-only controls, button and
  switch roles, 48dp touch targets, and result/error announcements on `=`.
- Adaptive launcher icon with a monochrome themed layer, plus store icon and
  feature graphic.
- Privacy by design: zero permissions (including no internet access), no
  accounts, ads, analytics, tracking, cloud sync, or background services.
  Calculations and settings stay on the device in app-private storage, with
  Android backup disabled.

[Unreleased]: https://github.com/material-apps/material-calc/compare/v1.0.0...HEAD
[1.0.0]: https://github.com/material-apps/material-calc/releases/tag/v1.0.0
