# Godot Yandex Ads (Android)

[English version](README.md)

Android-плагин для **Godot 4.6+** (архитектура плагинов v2), подключающий
**Yandex Mobile Ads SDK 8.8.1**: полноэкранная (interstitial), rewarded-реклама, реклама при открытии
приложения (app open) и баннеры.
Все события SDK доступны как сигналы Godot.

- Kotlin, актуальный API SDK 8.x (`YandexAds`, `AdRequest`, загрузчики).
- Пробрасываются все колбэки, включая `failed_to_show` и `impression` (с сырым JSON
  impression-данных для учёта дохода) — сторожевые таймеры в коде игры не нужны.
- В каждом сигнале есть id рекламного блока, поэтому можно держать несколько блоков одного формата.
- Autoload `YandexAds` с безопасной заглушкой в редакторе / на ПК: загрузка завершается
  ошибкой с кодом `-1`, и игра идёт по той же ветке, что и при отсутствии рекламы.
- SDK подтягивается Gradle при экспорте (не вшит в AAR) — его можно обновить без пересборки плагина.

Проверено на Godot 4.6.3, 4.7.2 и 4.8, SDK 8.8.1 (minSdk 24, compileSdk 36).

## Поддерживаемые форматы рекламы

| Формат в SDK Яндекса | Плагин |
|---|---|
| Межстраничная (interstitial) | ✅ `load_interstitial` / `show_interstitial` |
| С вознаграждением (rewarded) | ✅ `load_rewarded` / `show_rewarded` |
| При открытии приложения (app open) | ✅ `load_app_open` / `show_app_open` |
| Адаптивный sticky-баннер | ✅ `load_banner` (по умолчанию) |
| Адаптивный inline-баннер | ✅ `load_banner` с `max_height_dp > 0` |
| Нативная, рекламная лента | ❌ нужны Android View, которые верстает приложение; интерфейс Godot этого не даёт |
| InStream | ❌ для приложений с видеоплеером |
| ТВ-устройства (CTV) | ❌ отдельный SDK |
| Offerwall (SDK 8.8+) | ❌ отдельная библиотека Яндекса, которая тянет ещё и SDK Tapjoy |

## Установка

1. В редакторе откройте **AssetLib**, найдите **Godot Yandex Ads** и установите
   ([страница ассета](https://godotengine.org/asset-library/asset/5615)). Или скачайте
   `GodotYandexAds-<версия>.zip` из Releases и распакуйте в проект так, чтобы получилось
   `res://addons/GodotYandexAds/`. (Или соберите сами — см. ниже.)
2. **Проект → Настройки проекта → Плагины** → включите **Godot Yandex Ads**. Будет добавлен
   autoload `YandexAds`.
3. **Проект → Установить шаблон сборки Android…**
4. В пресете экспорта Android включите **Gradle Build → Use Gradle Build** и разрешения
   **Internet** и **Access Network State** (манифест SDK их тоже добавляет).
5. Экспортируйте. При первом экспорте скачается SDK. С версии 8.7.0 Яндекс публикует SDK
   только в своём Maven-репозитории `https://ads.maven.yandex.net/` (не в Maven Central);
   плагин сам добавляет этот репозиторий в сборку Gradle. Остальные зависимости SDK
   по-прежнему берутся из Maven Central.

## Быстрый старт

```gdscript
const INTERSTITIAL := "demo-interstitial-yandex"   # замените на свои R-M-XXXXXX-Y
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
	print("Награда: ", amount, " ", type)
```

App open (показ, когда игрок возвращается в игру):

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
	if _fullscreen_ad_open:  # закрытие рекламы тоже возобновляет игру
		_fullscreen_ad_open = false
	elif YandexAds.is_app_open_loaded(APP_OPEN):
		YandexAds.show_app_open(APP_OPEN)
```

Баннер:

```gdscript
YandexAds.load_banner("demo-banner-yandex", "bottom")  # адаптивный sticky на всю ширину безопасной зоны
YandexAds.show_banner("demo-banner-yandex")

# Inline-баннер шириной 320 dp и высотой не больше 100 dp:
YandexAds.load_banner("demo-banner-yandex", "bottom", 100, 320)
```

## API (autoload `YandexAds`)

| Метод | Описание |
|---|---|
| `is_available() -> bool` | `true` на Android, если плагин попал в экспорт. |
| `initialize()` | Инициализирует SDK, затем сигнал `initialized`. SDK также инициализируется сам при старте; настройки согласия задавайте раньше. |
| `is_initialized() -> bool`, `get_sdk_version() -> String` | |
| `set_user_consent(bool)`, `set_age_restricted(bool)`, `set_location_tracking(bool)` | Приватность (GDPR / COPPA). |
| `enable_logging(bool)`, `enable_debug_error_indicator(bool)`, `show_debug_panel()` | Отладка. |
| `load_interstitial(id)` | Загрузка; сигнал `interstitial_loaded` / `interstitial_failed_to_load`. Повторный вызов во время загрузки игнорируется. |
| `is_interstitial_loaded(id)`, `is_interstitial_loading(id)` | |
| `show_interstitial(id) -> bool` | Показывает и «расходует» загруженную рекламу. `false` + `interstitial_failed_to_show`, если загружать нечего. |
| `destroy_interstitial(id)` | Выбрасывает загруженную рекламу / отменяет загрузку. |
| `load_rewarded(id)`, `is_rewarded_loaded(id)`, `is_rewarded_loading(id)`, `show_rewarded(id) -> bool`, `destroy_rewarded(id)` | То же для rewarded. |
| `load_app_open(id)`, `is_app_open_loaded(id)`, `is_app_open_loading(id)`, `show_app_open(id) -> bool`, `destroy_app_open(id)` | То же для app open. Сам плагин эту рекламу не показывает: момент показа выбираете вы. |
| `load_banner(id, position = "bottom", max_height_dp = 0, width_dp = 0)` | Создаёт или обновляет баннер. `position`: `"top"` / `"bottom"` (внутри безопасной зоны). `max_height_dp = 0` — адаптивный sticky, `> 0` — адаптивный inline не выше заданного. `width_dp = 0` — во всю ширину безопасной зоны, `> 0` — заданная ширина (не шире безопасной зоны). Повторный вызов с другим размером пересоздаёт баннер. Скрыт до `show_banner`. |
| `show_banner(id)`, `hide_banner(id)`, `destroy_banner(id)` | |
| `get_banner_height(id) -> int` | Высота баннера в физических пикселях, 0 до загрузки. |

Константы: `DEMO_INTERSTITIAL`, `DEMO_REWARDED`, `DEMO_APP_OPEN`, `DEMO_BANNER` (демо-блоки Яндекса, всегда
отдают рекламу), `ERROR_NOT_AVAILABLE = -1`.

## Сигналы

Первый аргумент всех сигналов — `ad_unit_id: String`.

| Interstitial | Rewarded | App open | Баннер |
|---|---|---|---|
| `interstitial_loaded(id)` | `rewarded_loaded(id)` | `app_open_loaded(id)` | `banner_loaded(id)` |
| `interstitial_failed_to_load(id, code: int, message)` | `rewarded_failed_to_load(id, code, message)` | `app_open_failed_to_load(id, code, message)` | `banner_failed_to_load(id, code, message)` |
| `interstitial_shown(id)` | `rewarded_shown(id)` | `app_open_shown(id)` | |
| `interstitial_failed_to_show(id, message)` | `rewarded_failed_to_show(id, message)` | `app_open_failed_to_show(id, message)` | |
| `interstitial_impression(id, json)` | `rewarded_impression(id, json)` | `app_open_impression(id, json)` | `banner_impression(id, json)` |
| `interstitial_clicked(id)` | `rewarded_clicked(id)` | `app_open_clicked(id)` | `banner_clicked(id)` |
| `interstitial_dismissed(id)` | `rewarded_dismissed(id)` | `app_open_dismissed(id)` | |
| | `rewarded_rewarded(id, type: String, amount: int)` | | |

Плюс `initialized()`. `json` — это `ImpressionData.rawData` (может быть пустым). Коды ошибок —
`AdRequestError.code` из SDK; `-1` — плагин недоступен.

Обычный сценарий: `load → loaded → show → shown → impression → (clicked) → dismissed`
или `show → failed_to_show`. После `dismissed` или `failed_to_show` реклама израсходована —
загружайте следующую. Награду выдавайте по `rewarded_rewarded`, а не по `rewarded_dismissed`.

## Миграция с `noctisalamandra/godot-yandex-ads-android`

1. Удалите `res://addons/GodotAndroidYandexAds/` и его ноду / autoload `YandexAds`
   (там объявлен `class_name YandexAds`, он конфликтует с именем autoload этого плагина).
2. Установите этот плагин. Имя синглтона теперь `GodotYandexAds`.
3. id блоков передаются в каждый вызов, а не через экспортируемые свойства. `api_key` больше нет
   (SDK его не использовал).

| noctis | этот плагин |
|---|---|
| `init()` / `api_key` | `initialize()` |
| `load_interstitial()` | `load_interstitial(id)` |
| `show_interstitial()` | `show_interstitial(id)` |
| `load_rewarded_video()` / `show_rewarded_video()` | `load_rewarded(id)` / `show_rewarded(id)` |
| `is_rewarded_video_loaded()` | `is_rewarded_loaded(id)` |
| `load_banner()` + `banner_on_top`, `banner_width`, `banner_height` | `load_banner(id, "top" или "bottom", banner_height, banner_width)` (сначала высота в dp, потом ширина) |
| `get_banner_dimension()` | `get_banner_height(id)` |
| `interstitial_loaded` | `interstitial_loaded(id)` |
| `interstitial_failed_to_load(code)` | `interstitial_failed_to_load(id, code, message)` |
| `interstitial_closed` | `interstitial_dismissed(id)` |
| `rewarded_video_loaded` / `rewarded_video_failed_to_load(code)` | `rewarded_loaded(id)` / `rewarded_failed_to_load(id, code, message)` |
| `rewarded_video_closed` | `rewarded_dismissed(id)` |
| `rewarded(currency, amount)` | `rewarded_rewarded(id, type, amount)` |
| `banner_loaded` / `banner_failed_to_load(code)` | `banner_loaded(id)` / `banner_failed_to_load(id, code, message)` |
| — | **новое:** `*_shown`, `*_failed_to_show`, `*_impression`, `*_clicked`, `initialized` |

Раз `*_failed_to_show` и `*_dismissed` приходят всегда, можно убрать сторожевые таймеры
на «реклама так и не закрылась» и сброс залипшего флага «занято» после неудачного показа.

## Известные особенности

- **Предупреждение Play Console про устаревший edge-to-edge API** в классах `yads.*` идёт из
  самого SDK Яндекса (8.8.1 всё ещё вызывает `Window.setStatusBarColor/setNavigationBarColor`).
  Плагин это исправить не может; это предупреждение, а не отказ в публикации.
- В SDK есть lint-проверка `YandexAdsSdkOutdatedVersion`, которая ругается на устаревший SDK в
  release-сборке. В шаблоне сборки Godot стоит `abortOnError false`, поэтому по умолчанию экспорт не
  падает. Если ваш изменённый шаблон всё же падает на ней — обновите версию SDK в `export_plugin.gd`
  (`YANDEX_ADS_DEPENDENCY`) или отключите проверку в `android/build/build.gradle`:
  `android { lint { disable 'YandexAdsSdkOutdatedVersion' } }`.
- Версия SDK задаётся одной строкой в `addons/GodotYandexAds/export_plugin.gd`
  (`YANDEX_ADS_DEPENDENCY`). С плагином работает любая 8.x; версии до 8.6.0 есть и на Maven
  Central, более новые — только в репозитории Яндекса.
- SDK добавляет в итоговый манифест `com.google.android.gms.permission.AD_ID`, `INTERNET`,
  `ACCESS_NETWORK_STATE` и `<queries>` для Google Play, Custom Tabs и https-браузеров.
- С SDK 8.8.1 `banner_impression` приходит и для демо-блока `demo-banner-yandex`. С SDK 8.6.0 и 8.7.1
  на тестовом устройстве он не приходил, поэтому не полагайтесь на него, если закрепили старую версию SDK.
- Все вызовы SDK идут на UI-потоке Android; сигналы доставляются в главный цикл Godot.

## Сборка из исходников

Нужны JDK 17 и Android SDK (compileSdk 36).

```bash
./gradlew assemble            # AAR + скрипты -> demo/addons/GodotYandexAds/
./gradlew :plugin:zipAddon    # zip для релиза -> plugin/build/dist/
```

Версии (плагина, Godot, SDK) — в начале `plugin/build.gradle.kts`.

### Демо

`demo/` — проект Godot 4.6 с кнопками на все вызовы и журналом событий на экране, на демо-блоках
Яндекса. После `./gradlew assemble` откройте его в Godot, установите шаблон сборки Android
и запустите на устройстве через one-click deploy.

## Лицензия

MIT, см. [LICENSE](LICENSE). Yandex Mobile Ads SDK распространяется Яндексом на его собственных условиях.
