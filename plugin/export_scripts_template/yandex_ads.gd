extends Node
## Autoload wrapper around the GodotYandexAds Android plugin (Yandex Mobile Ads SDK 8.x).
##
## Added as the [code]YandexAds[/code] autoload when the editor plugin is enabled.
## Every signal carries the ad unit id first, so several ad units can be used at once.
## On platforms without the plugin (editor, desktop, iOS) every load fails with
## code [constant ERROR_NOT_AVAILABLE], so game code can take the same fallback path.

signal initialized

signal interstitial_loaded(ad_unit_id: String)
signal interstitial_failed_to_load(ad_unit_id: String, code: int, message: String)
signal interstitial_shown(ad_unit_id: String)
signal interstitial_failed_to_show(ad_unit_id: String, message: String)
signal interstitial_impression(ad_unit_id: String, impression_json: String)
signal interstitial_clicked(ad_unit_id: String)
signal interstitial_dismissed(ad_unit_id: String)

signal rewarded_loaded(ad_unit_id: String)
signal rewarded_failed_to_load(ad_unit_id: String, code: int, message: String)
signal rewarded_shown(ad_unit_id: String)
signal rewarded_failed_to_show(ad_unit_id: String, message: String)
signal rewarded_impression(ad_unit_id: String, impression_json: String)
signal rewarded_clicked(ad_unit_id: String)
signal rewarded_dismissed(ad_unit_id: String)
signal rewarded_rewarded(ad_unit_id: String, reward_type: String, amount: int)

signal app_open_loaded(ad_unit_id: String)
signal app_open_failed_to_load(ad_unit_id: String, code: int, message: String)
signal app_open_shown(ad_unit_id: String)
signal app_open_failed_to_show(ad_unit_id: String, message: String)
signal app_open_impression(ad_unit_id: String, impression_json: String)
signal app_open_clicked(ad_unit_id: String)
signal app_open_dismissed(ad_unit_id: String)

signal banner_loaded(ad_unit_id: String)
signal banner_failed_to_load(ad_unit_id: String, code: int, message: String)
signal banner_impression(ad_unit_id: String, impression_json: String)
signal banner_clicked(ad_unit_id: String)

const SINGLETON_NAME := "@PLUGIN_NAME@"
const ERROR_NOT_AVAILABLE := -1

## Yandex demo ad units: always fill, use them while developing.
const DEMO_INTERSTITIAL := "demo-interstitial-yandex"
const DEMO_REWARDED := "demo-rewarded-yandex"
const DEMO_APP_OPEN := "demo-appopenad-yandex"
const DEMO_BANNER := "demo-banner-yandex"

const _SIGNALS := [
	"initialized",
	"interstitial_loaded", "interstitial_failed_to_load", "interstitial_shown",
	"interstitial_failed_to_show", "interstitial_impression", "interstitial_clicked",
	"interstitial_dismissed",
	"rewarded_loaded", "rewarded_failed_to_load", "rewarded_shown",
	"rewarded_failed_to_show", "rewarded_impression", "rewarded_clicked",
	"rewarded_dismissed", "rewarded_rewarded",
	"app_open_loaded", "app_open_failed_to_load", "app_open_shown",
	"app_open_failed_to_show", "app_open_impression", "app_open_clicked",
	"app_open_dismissed",
	"banner_loaded", "banner_failed_to_load", "banner_impression", "banner_clicked",
]

var _plugin: Object = null


func _ready() -> void:
	if not Engine.has_singleton(SINGLETON_NAME):
		return
	_plugin = Engine.get_singleton(SINGLETON_NAME)
	# Re-emit every plugin signal from this node under the same name and arguments.
	var arity := {}
	for info: Dictionary in get_signal_list():
		arity[info.name] = info.args.size()
	for s: String in _SIGNALS:
		match arity[s]:
			0: _plugin.connect(s, func() -> void: emit_signal(s))
			1: _plugin.connect(s, func(a) -> void: emit_signal(s, a))
			2: _plugin.connect(s, func(a, b) -> void: emit_signal(s, a, b))
			3: _plugin.connect(s, func(a, b, c) -> void: emit_signal(s, a, b, c))


## True when running on Android with the plugin included in the export.
func is_available() -> bool:
	return _plugin != null


# --- SDK setup -----------------------------------------------------------------------------------

## Initializes the SDK (it also auto-initializes on app start). Emits [signal initialized].
## Call the consent / age setters before this.
func initialize() -> void:
	if _plugin:
		_plugin.initialize()


func is_initialized() -> bool:
	return _plugin.is_initialized() if _plugin else false


func get_sdk_version() -> String:
	return _plugin.get_sdk_version() if _plugin else ""


func set_user_consent(consent: bool) -> void:
	if _plugin:
		_plugin.set_user_consent(consent)


func set_age_restricted(restricted: bool) -> void:
	if _plugin:
		_plugin.set_age_restricted(restricted)


func set_location_tracking(enabled: bool) -> void:
	if _plugin:
		_plugin.set_location_tracking(enabled)


func enable_logging(enabled: bool) -> void:
	if _plugin:
		_plugin.enable_logging(enabled)


func enable_debug_error_indicator(enabled: bool) -> void:
	if _plugin:
		_plugin.enable_debug_error_indicator(enabled)


func show_debug_panel() -> void:
	if _plugin:
		_plugin.show_debug_panel()


# --- Interstitial --------------------------------------------------------------------------------

## Emits [signal interstitial_loaded] or [signal interstitial_failed_to_load].
func load_interstitial(ad_unit_id: String) -> void:
	if _plugin:
		_plugin.load_interstitial(ad_unit_id)
	else:
		interstitial_failed_to_load.emit.call_deferred(ad_unit_id, ERROR_NOT_AVAILABLE, "Yandex Ads is not available on this platform")


func is_interstitial_loaded(ad_unit_id: String) -> bool:
	return _plugin.is_interstitial_loaded(ad_unit_id) if _plugin else false


func is_interstitial_loading(ad_unit_id: String) -> bool:
	return _plugin.is_interstitial_loading(ad_unit_id) if _plugin else false


## Returns false and emits [signal interstitial_failed_to_show] if nothing is loaded.
## A shown ad is consumed: load the next one after [signal interstitial_dismissed].
func show_interstitial(ad_unit_id: String) -> bool:
	if _plugin:
		return _plugin.show_interstitial(ad_unit_id)
	interstitial_failed_to_show.emit.call_deferred(ad_unit_id, "Yandex Ads is not available on this platform")
	return false


func destroy_interstitial(ad_unit_id: String) -> void:
	if _plugin:
		_plugin.destroy_interstitial(ad_unit_id)


# --- Rewarded ------------------------------------------------------------------------------------

## Emits [signal rewarded_loaded] or [signal rewarded_failed_to_load].
func load_rewarded(ad_unit_id: String) -> void:
	if _plugin:
		_plugin.load_rewarded(ad_unit_id)
	else:
		rewarded_failed_to_load.emit.call_deferred(ad_unit_id, ERROR_NOT_AVAILABLE, "Yandex Ads is not available on this platform")


func is_rewarded_loaded(ad_unit_id: String) -> bool:
	return _plugin.is_rewarded_loaded(ad_unit_id) if _plugin else false


func is_rewarded_loading(ad_unit_id: String) -> bool:
	return _plugin.is_rewarded_loading(ad_unit_id) if _plugin else false


## Returns false and emits [signal rewarded_failed_to_show] if nothing is loaded.
## Grant the reward on [signal rewarded_rewarded], not on dismiss.
func show_rewarded(ad_unit_id: String) -> bool:
	if _plugin:
		return _plugin.show_rewarded(ad_unit_id)
	rewarded_failed_to_show.emit.call_deferred(ad_unit_id, "Yandex Ads is not available on this platform")
	return false


func destroy_rewarded(ad_unit_id: String) -> void:
	if _plugin:
		_plugin.destroy_rewarded(ad_unit_id)


# --- App open ------------------------------------------------------------------------------------

## Emits [signal app_open_loaded] or [signal app_open_failed_to_load].
func load_app_open(ad_unit_id: String) -> void:
	if _plugin:
		_plugin.load_app_open(ad_unit_id)
	else:
		app_open_failed_to_load.emit.call_deferred(ad_unit_id, ERROR_NOT_AVAILABLE, "Yandex Ads is not available on this platform")


func is_app_open_loaded(ad_unit_id: String) -> bool:
	return _plugin.is_app_open_loaded(ad_unit_id) if _plugin else false


func is_app_open_loading(ad_unit_id: String) -> bool:
	return _plugin.is_app_open_loading(ad_unit_id) if _plugin else false


## Returns false and emits [signal app_open_failed_to_show] if nothing is loaded.
## A shown ad is consumed: load the next one after [signal app_open_dismissed].
func show_app_open(ad_unit_id: String) -> bool:
	if _plugin:
		return _plugin.show_app_open(ad_unit_id)
	app_open_failed_to_show.emit.call_deferred(ad_unit_id, "Yandex Ads is not available on this platform")
	return false


func destroy_app_open(ad_unit_id: String) -> void:
	if _plugin:
		_plugin.destroy_app_open(ad_unit_id)


# --- Banner --------------------------------------------------------------------------------------

## Creates (or refreshes) a banner, hidden until [method show_banner].
## [param position] is [code]"top"[/code] or [code]"bottom"[/code] (inside the safe area).
## [param max_height_dp] 0 = adaptive sticky banner, > 0 = adaptive inline banner up to that height.
## [param width_dp] 0 = full safe-area width, > 0 = that width (capped at the safe-area width).
## Calling it again with a different size recreates the banner.
func load_banner(ad_unit_id: String, position: String = "bottom", max_height_dp: int = 0, width_dp: int = 0) -> void:
	if _plugin:
		_plugin.load_banner(ad_unit_id, position, max_height_dp, width_dp)
	else:
		banner_failed_to_load.emit.call_deferred(ad_unit_id, ERROR_NOT_AVAILABLE, "Yandex Ads is not available on this platform")


func show_banner(ad_unit_id: String) -> void:
	if _plugin:
		_plugin.show_banner(ad_unit_id)


func hide_banner(ad_unit_id: String) -> void:
	if _plugin:
		_plugin.hide_banner(ad_unit_id)


func destroy_banner(ad_unit_id: String) -> void:
	if _plugin:
		_plugin.destroy_banner(ad_unit_id)


## Banner height in physical screen pixels, 0 until loaded.
func get_banner_height(ad_unit_id: String) -> int:
	return _plugin.get_banner_height(ad_unit_id) if _plugin else 0
