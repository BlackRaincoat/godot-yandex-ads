# Godot Yandex Ads (Android)

[Русская версия](README.ru.md)

Android plugin for **Godot 4.6+** (v2 plugin architecture) that integrates
**Yandex Mobile Ads SDK 8.8.1**: interstitial, rewarded, app open and banner ads, with every SDK
event exposed as a Godot signal.

- Written in Kotlin, targets the current SDK 8.x API (`YandexAds`, `AdRequest`, loaders).
- All callbacks are forwarded, including `failed_to_show` and `impression` (with the raw
  impression JSON for revenue tracking) — no watchdog timers needed in game code.
- Every signal carries the ad unit id, so several ad units of one format work side by side.
- `YandexAds` autoload with a safe no-op fallback on desktop / editor: loads fail with
  code `-1`, so your game takes the same fallback path as with no fill.
- The SDK is pulled by Gradle at export time (not bundled), so you can bump it without
  rebuilding the plugin.

Tested with Godot 4.6.3, 4.7.2 and 4.8, SDK 8.8.1 (minSdk 24, compileSdk 36).

## Supported ad formats

| Yandex SDK format | Plugin |
|---|---|
| Interstitial | ✅ `load_interstitial` / `show_interstitial` |
| Rewarded | ✅ `load_rewarded` / `show_rewarded` |
| App open | ✅ `load_app_open` / `show_app_open` |
| Adaptive sticky banner | ✅ `load_banner` (default) |
| Adaptive inline banner | ✅ `load_banner` with `max_height_dp > 0` |
| Native, ad feed | ❌ need Android views laid out by the app, which Godot's own UI cannot provide |
| InStream | ❌ for apps with a video player |
| TV devices (CTV) | ❌ separate SDK |
| Offerwall (SDK 8.8+) | ❌ optional Yandex library that also pulls in the Tapjoy SDK |

## Installation

1. In the editor open **AssetLib**, search for **Godot Yandex Ads** and install it
   ([asset page](https://godotengine.org/asset-library/asset/5615)). Or download
   `GodotYandexAds-<version>.zip` from Releases and extract it into your project so that you
   get `res://addons/GodotYandexAds/`. (Or build it yourself, see below.)
2. **Project → Project Settings → Plugins** → enable **Godot Yandex Ads**. This adds the
   `YandexAds` autoload.
3. **Project → Install Android Build Template…**
4. In the Android export preset enable **Gradle Build → Use Gradle Build**, and the
   **Internet** and **Access Network State** permissions (the SDK manifest also adds them).
5. Export. The first export downloads the SDK. Since 8.7.0 Yandex publishes the SDK only to
   its own Maven repository `https://ads.maven.yandex.net/` (not Maven Central); the plugin
   adds this repository to the Gradle build automatically. Its other dependencies still come
   from Maven Central.

Requirements: Godot 4.6+ with the Gradle build, Android min SDK 24 (Godot's default).

## Quick start

```gdscript
const INTERSTITIAL := "demo-interstitial-yandex"   # replace with your R-M-XXXXXX-Y ids
const REWARDED := "demo-rewarded-yandex"

func _ready() -> void:
	YandexAds.rewarded_rewarded.connect(_on_reward)
	YandexAds.interstitial_dismissed.connect(func(_id): YandexAds.load_interstitial(INTERSTITIAL))
	YandexAds.interstitial_failed_to_show.connect(func(_id, _msg): YandexAds.load_interstitial(INTERSTITIAL))
	YandexAds.initialize()
	YandexAds.load_interstitial(INTERSTITIAL)
	YandexAds.load_rewarded(REWARDED)

func on_level_completed() -> void:
	if YandexAds.is_interstitial_loaded(INTERSTITIAL):
		YandexAds.show_interstitial(INTERSTITIAL)

func _on_reward(_id: String, type: String, amount: int) -> void:
	print("Reward: ", amount, " ", type)
```

App open (shown when the player returns to the game):

```gdscript
const APP_OPEN := "demo-appopenad-yandex"
var _fullscreen_ad_open := false

func _ready() -> void:
	for format in ["interstitial", "rewarded", "app_open"]:
		YandexAds.connect(format + "_shown", func(_id): _fullscreen_ad_open = true)
	YandexAds.app_open_dismissed.connect(func(_id): YandexAds.load_app_open(APP_OPEN))
	YandexAds.load_app_open(APP_OPEN)

func _notification(what: int) -> void:
	if what != NOTIFICATION_APPLICATION_RESUMED:
		return
	if _fullscreen_ad_open:  # closing an ad also resumes the game
		_fullscreen_ad_open = false
	elif YandexAds.is_app_open_loaded(APP_OPEN):
		YandexAds.show_app_open(APP_OPEN)
```

Banner:

```gdscript
YandexAds.load_banner("demo-banner-yandex", "bottom")  # adaptive sticky, full safe-area width
YandexAds.show_banner("demo-banner-yandex")

# Inline banner 320 dp wide, at most 100 dp high:
YandexAds.load_banner("demo-banner-yandex", "bottom", 100, 320)
```

## API (`YandexAds` autoload)

| Method | Description |
|---|---|
| `is_available() -> bool` | `true` on Android with the plugin exported. |
| `initialize()` | Initializes the SDK, emits `initialized`. The SDK also auto-initializes on start; call consent setters first. |
| `is_initialized() -> bool`, `get_sdk_version() -> String` | |
| `set_user_consent(bool)`, `set_age_restricted(bool)`, `set_location_tracking(bool)` | Privacy settings (GDPR / COPPA). |
| `enable_logging(bool)`, `enable_debug_error_indicator(bool)`, `show_debug_panel()` | Debug helpers. |
| `load_interstitial(id)` | Load; emits `interstitial_loaded` / `interstitial_failed_to_load`. No-op while a load for this id is running. |
| `is_interstitial_loaded(id)`, `is_interstitial_loading(id)` | |
| `show_interstitial(id) -> bool` | Shows and consumes the loaded ad. `false` + `interstitial_failed_to_show` if nothing is loaded. |
| `destroy_interstitial(id)` | Drops a loaded ad / cancels a load. |
| `load_rewarded(id)`, `is_rewarded_loaded(id)`, `is_rewarded_loading(id)`, `show_rewarded(id) -> bool`, `destroy_rewarded(id)` | Same for rewarded. |
| `load_app_open(id)`, `is_app_open_loaded(id)`, `is_app_open_loading(id)`, `show_app_open(id) -> bool`, `destroy_app_open(id)` | Same for app open ads. The plugin never shows them by itself: you decide when. |
| `load_banner(id, position = "bottom", max_height_dp = 0, width_dp = 0)` | Creates or refreshes a banner. `position`: `"top"` / `"bottom"` (inside the safe area). `max_height_dp = 0` → adaptive sticky, `> 0` → adaptive inline up to that height. `width_dp = 0` → full safe-area width, `> 0` → that width (capped at the safe-area width). Calling it again with a different size recreates the banner. Hidden until `show_banner`. |
| `show_banner(id)`, `hide_banner(id)`, `destroy_banner(id)` | |
| `get_banner_height(id) -> int` | Banner height in physical pixels, 0 until loaded. |

Constants: `DEMO_INTERSTITIAL`, `DEMO_REWARDED`, `DEMO_APP_OPEN`, `DEMO_BANNER` (Yandex demo units that always fill),
`ERROR_NOT_AVAILABLE = -1`.

## Signals

All signals start with `ad_unit_id: String`.

| Interstitial | Rewarded | App open | Banner |
|---|---|---|---|
| `interstitial_loaded(id)` | `rewarded_loaded(id)` | `app_open_loaded(id)` | `banner_loaded(id)` |
| `interstitial_failed_to_load(id, code: int, message)` | `rewarded_failed_to_load(id, code, message)` | `app_open_failed_to_load(id, code, message)` | `banner_failed_to_load(id, code, message)` |
| `interstitial_shown(id)` | `rewarded_shown(id)` | `app_open_shown(id)` | |
| `interstitial_failed_to_show(id, message)` | `rewarded_failed_to_show(id, message)` | `app_open_failed_to_show(id, message)` | |
| `interstitial_impression(id, json)` | `rewarded_impression(id, json)` | `app_open_impression(id, json)` | `banner_impression(id, json)` |
| `interstitial_clicked(id)` | `rewarded_clicked(id)` | `app_open_clicked(id)` | `banner_clicked(id)` |
| `interstitial_dismissed(id)` | `rewarded_dismissed(id)` | `app_open_dismissed(id)` | |
| | `rewarded_rewarded(id, type: String, amount: int)` | | |

Plus `initialized()`. `json` is `ImpressionData.rawData` (may be empty). Error codes are
`AdRequestError.code` values from the SDK; `-1` means the plugin is not available.

Typical fullscreen flow: `load → loaded → show → shown → impression → (clicked) → dismissed`,
or `show → failed_to_show`. After `dismissed` or `failed_to_show` the ad is gone — load the next one.
Grant rewards on `rewarded_rewarded`, not on `rewarded_dismissed`.

## Migrating from `noctisalamandra/godot-yandex-ads-android`

1. Delete `res://addons/GodotAndroidYandexAds/` and remove its `YandexAds` node / autoload
   (it declares `class_name YandexAds`, which clashes with this plugin's autoload name).
2. Install this plugin as above. The singleton name is now `GodotYandexAds`.
3. Ad unit ids are passed per call instead of via exported properties. `api_key` is gone
   (it was unused by the SDK).

| noctis | this plugin |
|---|---|
| `init()` / `api_key` | `initialize()` |
| `load_interstitial()` | `load_interstitial(id)` |
| `show_interstitial()` | `show_interstitial(id)` |
| `load_rewarded_video()` / `show_rewarded_video()` | `load_rewarded(id)` / `show_rewarded(id)` |
| `is_rewarded_video_loaded()` | `is_rewarded_loaded(id)` |
| `load_banner()` + `banner_on_top`, `banner_width`, `banner_height` | `load_banner(id, "top" or "bottom", banner_height, banner_width)` (height in dp first, then width) |
| `get_banner_dimension()` | `get_banner_height(id)` |
| `interstitial_loaded` | `interstitial_loaded(id)` |
| `interstitial_failed_to_load(code)` | `interstitial_failed_to_load(id, code, message)` |
| `interstitial_closed` | `interstitial_dismissed(id)` |
| `rewarded_video_loaded` / `rewarded_video_failed_to_load(code)` | `rewarded_loaded(id)` / `rewarded_failed_to_load(id, code, message)` |
| `rewarded_video_closed` | `rewarded_dismissed(id)` |
| `rewarded(currency, amount)` | `rewarded_rewarded(id, type, amount)` |
| `banner_loaded` / `banner_failed_to_load(code)` | `banner_loaded(id)` / `banner_failed_to_load(id, code, message)` |
| — | **new:** `*_shown`, `*_failed_to_show`, `*_impression`, `*_clicked`, `initialized` |

With `*_failed_to_show` and `*_dismissed` always delivered you can drop watchdog timers
that guarded against an ad that never closes or a "busy" flag stuck after a failed show.

## Known notes

- **Play Console "edge-to-edge deprecated API" warning** in `yads.*` classes comes from inside
  the Yandex SDK (8.8.1 still calls `Window.setStatusBarColor/setNavigationBarColor`). The plugin
  cannot fix it; it is a warning, not a rejection.
- The SDK ships a lint check `YandexAdsSdkOutdatedVersion` that flags an outdated SDK in release
  builds. Godot's build template sets `abortOnError false`, so it does not break exports by default.
  If your customized template does fail on it, update the SDK version in `export_plugin.gd`
  (`YANDEX_ADS_DEPENDENCY`) or disable the check in `android/build/build.gradle`:
  `android { lint { disable 'YandexAdsSdkOutdatedVersion' } }`.
- The SDK version is a single line in `addons/GodotYandexAds/export_plugin.gd`
  (`YANDEX_ADS_DEPENDENCY`). Any 8.x release works with this plugin; versions up to 8.6.0 are
  also on Maven Central, newer ones only in the Yandex repository.
- The SDK adds `com.google.android.gms.permission.AD_ID`, `INTERNET`, `ACCESS_NETWORK_STATE` and
  `<queries>` entries for Google Play, Custom Tabs and https browsers to the merged manifest.
- `banner_impression` arrives for the `demo-banner-yandex` unit with SDK 8.8.1. With SDK 8.6.0 and
  8.7.1 it was not seen on a test device, so do not rely on it if you pin an older SDK version.
- All SDK calls are made on the Android UI thread; signals are delivered to Godot's main loop.

## Building from source

Requirements: JDK 17, Android SDK (compileSdk 36).

```bash
./gradlew assemble            # AARs + scripts -> demo/addons/GodotYandexAds/
./gradlew :plugin:zipAddon    # release zip   -> plugin/build/dist/
```

Versions (plugin, Godot, SDK) live at the top of `plugin/build.gradle.kts`.

### Demo

`demo/` is a Godot 4.6 project with buttons for every call and an on-screen event log, using
the Yandex demo units. After `./gradlew assemble` open it in Godot, install the Android build
template, and run on a device with one-click deploy.

## License

MIT, see [LICENSE](LICENSE). Yandex Mobile Ads SDK is distributed by Yandex under its own terms.
