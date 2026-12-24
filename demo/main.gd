extends Control
## Demo for the GodotYandexAds plugin: buttons for every call, every signal is logged on screen.

const INTERSTITIAL := YandexAds.DEMO_INTERSTITIAL
const REWARDED := YandexAds.DEMO_REWARDED
const APP_OPEN := YandexAds.DEMO_APP_OPEN
const BANNER := YandexAds.DEMO_BANNER

var _log: RichTextLabel
var _coins := 0
var _coins_label: Label
var _app_open_on_resume := false
var _fullscreen_ad_open := false


func _ready() -> void:
	_build_ui()
	for s: String in YandexAds._SIGNALS:
		YandexAds.connect(s, _on_any_signal.bind(s))
	YandexAds.rewarded_rewarded.connect(_on_rewarded)

	for format in ["interstitial", "rewarded", "app_open"]:
		YandexAds.connect(format + "_shown", func(_id: String) -> void: _fullscreen_ad_open = true)

	_add_log("available: %s, SDK %s" % [YandexAds.is_available(), YandexAds.get_sdk_version()])
	YandexAds.enable_logging(true)
	YandexAds.initialize()


func _notification(what: int) -> void:
	if what != NOTIFICATION_APPLICATION_RESUMED:
		return
	# Closing a fullscreen ad also resumes the game: don't answer it with another ad.
	if _fullscreen_ad_open:
		_fullscreen_ad_open = false
	elif _app_open_on_resume and YandexAds.is_app_open_loaded(APP_OPEN):
		_add_log("resumed -> show app open")
		YandexAds.show_app_open(APP_OPEN)


func _on_any_signal(a = null, b = null, c = null, d = null) -> void:
	# The bound signal name is always the last non-null argument.
	var args := [a, b, c, d].filter(func(x) -> bool: return x != null)
	var name: String = args.pop_back()
	var text := ", ".join(args.map(func(x) -> String: return str(x)))
	if text.length() > 160:
		text = text.substr(0, 160) + "…"
	_add_log("[b]%s[/b](%s)" % [name, text])


func _on_rewarded(_id: String, _type: String, amount: int) -> void:
	_coins += amount
	_coins_label.text = "Coins: %d" % _coins


func _add_log(line: String) -> void:
	var t := Time.get_time_string_from_system()
	_log.append_text("%s  %s\n" % [t, line])
	print_rich(line)


func _build_ui() -> void:
	var margin := MarginContainer.new()
	margin.set_anchors_preset(Control.PRESET_FULL_RECT)
	for side in ["left", "right"]:
		margin.add_theme_constant_override("margin_" + side, 24)
	margin.add_theme_constant_override("margin_top", 80)
	margin.add_theme_constant_override("margin_bottom", 200)
	add_child(margin)

	var box := VBoxContainer.new()
	box.add_theme_constant_override("separation", 12)
	margin.add_child(box)

	var title := Label.new()
	title.text = "Godot Yandex Ads demo"
	title.add_theme_font_size_override("font_size", 36)
	box.add_child(title)

	_coins_label = Label.new()
	_coins_label.text = "Coins: 0"
	_coins_label.add_theme_font_size_override("font_size", 28)
	box.add_child(_coins_label)

	_row(box, [
		["Load interstitial", func() -> void: YandexAds.load_interstitial(INTERSTITIAL)],
		["Show interstitial", func() -> void: _add_log("show -> %s" % YandexAds.show_interstitial(INTERSTITIAL))],
	])
	_row(box, [
		["Load rewarded", func() -> void: YandexAds.load_rewarded(REWARDED)],
		["Show rewarded", func() -> void: _add_log("show -> %s" % YandexAds.show_rewarded(REWARDED))],
	])
	_row(box, [
		["Load app open", func() -> void: YandexAds.load_app_open(APP_OPEN)],
		["Show app open", func() -> void: _add_log("show -> %s" % YandexAds.show_app_open(APP_OPEN))],
	])
	_row(box, [
		["App open on resume", func() -> void:
			_app_open_on_resume = not _app_open_on_resume
			_add_log("app open on resume = %s" % _app_open_on_resume)],
		["Is loaded?", func() -> void: _add_log("interstitial=%s rewarded=%s app_open=%s" % [
			YandexAds.is_interstitial_loaded(INTERSTITIAL), YandexAds.is_rewarded_loaded(REWARDED),
			YandexAds.is_app_open_loaded(APP_OPEN)])],
	])
	_row(box, [
		["Debug panel", func() -> void: YandexAds.show_debug_panel()],
	])
	_row(box, [
		["Banner bottom", func() -> void:
			YandexAds.load_banner(BANNER, "bottom")
			YandexAds.show_banner(BANNER)],
		["Banner top", func() -> void:
			YandexAds.load_banner(BANNER, "top")
			YandexAds.show_banner(BANNER)],
	])
	_row(box, [
		["Banner 320x100", func() -> void:
			YandexAds.load_banner(BANNER, "bottom", 100, 320)
			YandexAds.show_banner(BANNER)],
		["Banner height?", func() -> void: _add_log("banner height px = %d" % YandexAds.get_banner_height(BANNER))],
	])
	_row(box, [
		["Banner 320x50", func() -> void:
			YandexAds.load_banner(BANNER, "bottom", 50, 320)
			YandexAds.show_banner(BANNER)],
		["Banner 300x250", func() -> void:
			YandexAds.load_banner(BANNER, "bottom", 250, 300)
			YandexAds.show_banner(BANNER)],
	])
	_row(box, [
		["Hide banner", func() -> void: YandexAds.hide_banner(BANNER)],
		["Destroy banner", func() -> void: YandexAds.destroy_banner(BANNER)],
	])

	_log = RichTextLabel.new()
	_log.bbcode_enabled = true
	_log.scroll_following = true
	_log.size_flags_vertical = Control.SIZE_EXPAND_FILL
	_log.add_theme_font_size_override("normal_font_size", 18)
	_log.add_theme_font_size_override("bold_font_size", 18)
	box.add_child(_log)


func _row(parent: Container, buttons: Array) -> void:
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 12)
	parent.add_child(row)
	for spec: Array in buttons:
		var b := Button.new()
		b.text = spec[0]
		b.custom_minimum_size = Vector2(0, 72)
		b.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		b.add_theme_font_size_override("font_size", 24)
		b.pressed.connect(spec[1])
		row.add_child(b)
