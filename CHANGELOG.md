# Changelog

## 1.2.0 — 2026-12-24

- Yandex Mobile Ads SDK 8.8.1. `banner_impression` now arrives for the demo banner unit too.
- App open ads: `load_app_open()`, `is_app_open_loaded()`, `is_app_open_loading()`,
  `show_app_open()`, `destroy_app_open()`, `app_open_*` signals and `DEMO_APP_OPEN`.
- README: table of supported ad formats.
- Demo: app open buttons and showing an app open ad when the game is resumed.
- Tested with Godot 4.6.3, 4.7.2 and 4.8.

## 1.1.0 — 2026-12-07

- Yandex Mobile Ads SDK 8.7.1. Since 8.7.0 the SDK is published only to the Yandex Maven
  repository `https://ads.maven.yandex.net/`; the export plugin now adds it to the game's Gradle
  build (`_get_android_dependencies_maven_repos`).
- `load_banner()` gets a `width_dp` parameter (0 = full safe-area width).
- Calling `load_banner()` again with a different size recreates the banner (the SDK fixes the
  size of a banner view on its first load).
- Demo: inline 320×100 banner and a banner height button.

## 1.0.0 — 2026-11-20

- First release: interstitial, rewarded and banner ads on Yandex Mobile Ads SDK 8.6.0.
