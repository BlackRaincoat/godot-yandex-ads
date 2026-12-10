# Godot Asset Library submission

Form: https://godotengine.org/asset-library/asset/submit

Published: https://godotengine.org/asset-library/asset/5615 (asset id 5615, approved 2026-11-21)

| Field | Value |
|---|---|
| Asset Name | Godot Yandex Ads (Android) |
| Category | Tools |
| Godot version | 4.6 |
| Version | 1.1.0 |
| Repository host | Custom |
| Repository URL | https://github.com/BlackRaincoat/godot-yandex-ads |
| Issues URL | https://github.com/BlackRaincoat/godot-yandex-ads/issues |
| Download URL | https://github.com/BlackRaincoat/godot-yandex-ads/releases/download/v1.1.0/GodotYandexAds-1.1.0.zip |
| Icon URL | https://raw.githubusercontent.com/BlackRaincoat/godot-yandex-ads/main/.assetlib/icon.png |
| License | MIT |
| Preview 1 | Image, https://raw.githubusercontent.com/BlackRaincoat/godot-yandex-ads/main/.assetlib/screenshot-demo.png (same URL as thumbnail) |

"Custom" is used because the addon ships prebuilt Android AARs that are not committed to git;
the release ZIP contains `addons/GodotYandexAds/` ready to drop into a project.

## Description

```
Android plugin for Yandex Mobile Ads SDK 8.7.1 (Godot 4.6+, v2 Android plugin, Kotlin).

Features:
- Interstitial, rewarded and banner ads.
- Every SDK event is a signal: loaded, failed_to_load(code, message), shown, failed_to_show(message), impression(json), clicked, dismissed, rewarded(type, amount), banner_loaded / banner_clicked.
- Every signal carries the ad unit id, so several ad units of one format can be used at once.
- Banners are placed at the top or bottom inside the safe area (status bar, navigation bar and camera cutout are respected).
- YandexAds autoload with a safe fallback in the editor and on desktop: loads fail with code -1, so your game takes the same path as with no fill.
- Banner width and maximum height can be set in dp (adaptive sticky or inline banners).
- The SDK is pulled by Gradle at export time, it is not bundled into the plugin (the Yandex Maven repository is added automatically).

Setup: enable the plugin (it adds the YandexAds autoload), install the Android build template and enable "Use Gradle Build" in the Android export preset.

Quick start:
  YandexAds.load_interstitial("demo-interstitial-yandex")
  YandexAds.interstitial_loaded.connect(func(id): YandexAds.show_interstitial(id))

Includes migration notes from noctisalamandra/godot-yandex-ads-android. Documentation in English and Russian in the repository README.

Android only. Tested with Godot 4.6.3 and 4.7.2 on Android 17.
```

## Updating a release

Pending for the next edit: the live description still says "Tested with Godot 4.6.3"; the next
edit should use the Description above ("Tested with Godot 4.6.3 and 4.7.2"). Submit only one edit at a
time: a second edit while one is pending is rejected as a duplicate.

1. Bump `pluginVersion` in `plugin/build.gradle.kts`, run `./gradlew assemble :plugin:zipAddon`.
2. Tag, `gh release create vX.Y.Z plugin/build/dist/GodotYandexAds-X.Y.Z.zip`.
3. In the Asset Library, edit https://godotengine.org/asset-library/asset/5615: new Version and Download URL.
