@file:Suppress("FunctionName", "unused")

package io.github.godotyandexads

import android.app.Activity
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.FrameLayout
import com.yandex.mobile.ads.appopenad.AppOpenAd
import com.yandex.mobile.ads.appopenad.AppOpenAdEventListener
import com.yandex.mobile.ads.appopenad.AppOpenAdLoadListener
import com.yandex.mobile.ads.appopenad.AppOpenAdLoader
import com.yandex.mobile.ads.banner.BannerAdEventListener
import com.yandex.mobile.ads.banner.BannerAdSize
import com.yandex.mobile.ads.banner.BannerAdView
import com.yandex.mobile.ads.common.AdError
import com.yandex.mobile.ads.common.AdRequest
import com.yandex.mobile.ads.common.AdRequestError
import com.yandex.mobile.ads.common.ImpressionData
import com.yandex.mobile.ads.common.YandexAds
import com.yandex.mobile.ads.interstitial.InterstitialAd
import com.yandex.mobile.ads.interstitial.InterstitialAdEventListener
import com.yandex.mobile.ads.interstitial.InterstitialAdLoadListener
import com.yandex.mobile.ads.interstitial.InterstitialAdLoader
import com.yandex.mobile.ads.rewarded.Reward
import com.yandex.mobile.ads.rewarded.RewardedAd
import com.yandex.mobile.ads.rewarded.RewardedAdEventListener
import com.yandex.mobile.ads.rewarded.RewardedAdLoadListener
import com.yandex.mobile.ads.rewarded.RewardedAdLoader
import org.godotengine.godot.Godot
import org.godotengine.godot.plugin.GodotPlugin
import org.godotengine.godot.plugin.SignalInfo
import org.godotengine.godot.plugin.UsedByGodot
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Godot 4 Android plugin (v2 architecture) for Yandex Mobile Ads SDK 8.x.
 *
 * Methods annotated with [UsedByGodot] are called from Godot's thread; every SDK call is
 * re-posted to the Android UI thread, as the SDK requires. All signals carry the ad unit id
 * as the first argument so several ad units of the same format can be used at once.
 */
class GodotYandexAds(godot: Godot) : GodotPlugin(godot) {

	companion object {
		private const val TAG = "GodotYandexAds"
		private val STR: Class<*> = String::class.java
		private val INT: Class<*> = Int::class.javaObjectType

		private val SIGNALS = setOf(
			SignalInfo("initialized"),

			SignalInfo("interstitial_loaded", STR),
			SignalInfo("interstitial_failed_to_load", STR, INT, STR),
			SignalInfo("interstitial_shown", STR),
			SignalInfo("interstitial_failed_to_show", STR, STR),
			SignalInfo("interstitial_impression", STR, STR),
			SignalInfo("interstitial_clicked", STR),
			SignalInfo("interstitial_dismissed", STR),

			SignalInfo("rewarded_loaded", STR),
			SignalInfo("rewarded_failed_to_load", STR, INT, STR),
			SignalInfo("rewarded_shown", STR),
			SignalInfo("rewarded_failed_to_show", STR, STR),
			SignalInfo("rewarded_impression", STR, STR),
			SignalInfo("rewarded_clicked", STR),
			SignalInfo("rewarded_dismissed", STR),
			SignalInfo("rewarded_rewarded", STR, STR, INT),

			SignalInfo("app_open_loaded", STR),
			SignalInfo("app_open_failed_to_load", STR, INT, STR),
			SignalInfo("app_open_shown", STR),
			SignalInfo("app_open_failed_to_show", STR, STR),
			SignalInfo("app_open_impression", STR, STR),
			SignalInfo("app_open_clicked", STR),
			SignalInfo("app_open_dismissed", STR),

			SignalInfo("banner_loaded", STR),
			SignalInfo("banner_failed_to_load", STR, INT, STR),
			SignalInfo("banner_impression", STR, STR),
			SignalInfo("banner_clicked", STR),
		)
	}

	@Volatile
	private var initialized = false

	// Fullscreen formats: one loader per ad unit, the loaded ad waits in `*Ready` until shown,
	// and stays referenced in `*Showing` until it is dismissed or fails to show.
	private val interstitialLoaders = HashMap<String, InterstitialAdLoader>()
	private val interstitialLoading: MutableSet<String> = ConcurrentHashMap.newKeySet()
	private val interstitialReady = ConcurrentHashMap<String, InterstitialAd>()
	private val interstitialShowing = HashMap<String, InterstitialAd>()

	private val rewardedLoaders = HashMap<String, RewardedAdLoader>()
	private val rewardedLoading: MutableSet<String> = ConcurrentHashMap.newKeySet()
	private val rewardedReady = ConcurrentHashMap<String, RewardedAd>()
	private val rewardedShowing = HashMap<String, RewardedAd>()

	private val appOpenLoaders = HashMap<String, AppOpenAdLoader>()
	private val appOpenLoading: MutableSet<String> = ConcurrentHashMap.newKeySet()
	private val appOpenReady = ConcurrentHashMap<String, AppOpenAd>()
	private val appOpenShowing = HashMap<String, AppOpenAd>()

	private var bannerLayer: FrameLayout? = null
	private val banners = HashMap<String, BannerAdView>()
	private val bannerHeights = ConcurrentHashMap<String, Int>()
	private val bannerSizes = HashMap<String, Pair<Int, Int>>() // (widthDp, maxHeightDp) requested

	override fun getPluginName(): String = BuildConfig.GODOT_PLUGIN_NAME

	override fun getPluginSignals(): Set<SignalInfo> = SIGNALS

	// ---------------------------------------------------------------------------------------------
	// Lifecycle
	// ---------------------------------------------------------------------------------------------

	override fun onMainCreate(activity: Activity?): View? {
		if (activity == null) return null
		// Transparent full-screen layer above Godot's surface. It has no click listener,
		// so touches outside the banners fall through to the game.
		val layer = FrameLayout(activity)
		layer.layoutParams = ViewGroup.LayoutParams(
			ViewGroup.LayoutParams.MATCH_PARENT,
			ViewGroup.LayoutParams.MATCH_PARENT,
		)
		// Godot consumes window insets before they reach plugin views, so read the window's
		// root insets directly whenever the layer is laid out and keep banners in the safe area.
		layer.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> applySafeArea(v) }
		bannerLayer = layer
		return layer
	}

	override fun onMainDestroy() {
		for (view in banners.values) view.destroy()
		banners.clear()
		bannerHeights.clear()
		bannerSizes.clear()
		interstitialLoaders.values.forEach { it.cancelLoading() }
		rewardedLoaders.values.forEach { it.cancelLoading() }
		appOpenLoaders.values.forEach { it.cancelLoading() }
		interstitialReady.values.forEach { it.setAdEventListener(null) }
		rewardedReady.values.forEach { it.setAdEventListener(null) }
		appOpenReady.values.forEach { it.setAdEventListener(null) }
		interstitialReady.clear()
		rewardedReady.clear()
		appOpenReady.clear()
		bannerLayer = null
		super.onMainDestroy()
	}

	private fun ui(block: () -> Unit) {
		runOnUiThread {
			try {
				block()
			} catch (e: Throwable) {
				Log.e(TAG, "Unexpected error", e)
			}
		}
	}

	private fun emit(name: String, vararg args: Any) = emitSignal(name, *args)

	private fun request(adUnitId: String): AdRequest = AdRequest.Builder(adUnitId).build()

	private fun impressionJson(data: ImpressionData?): String = data?.rawData ?: ""

	// ---------------------------------------------------------------------------------------------
	// SDK setup
	// ---------------------------------------------------------------------------------------------

	/** Initializes the SDK (it also auto-initializes on app start). Emits `initialized`. */
	@UsedByGodot
	fun initialize() {
		val ctx = activity?.applicationContext ?: return
		ui {
			YandexAds.initialize(ctx) {
				initialized = true
				emit("initialized")
			}
		}
	}

	@UsedByGodot
	fun is_initialized(): Boolean = initialized

	@UsedByGodot
	fun get_sdk_version(): String = YandexAds.libraryVersion

	@UsedByGodot
	fun set_user_consent(consent: Boolean) = ui { YandexAds.setUserConsent(consent) }

	@UsedByGodot
	fun set_age_restricted(restricted: Boolean) = ui { YandexAds.setAgeRestricted(restricted) }

	@UsedByGodot
	fun set_location_tracking(enabled: Boolean) = ui { YandexAds.setLocationTracking(enabled) }

	@UsedByGodot
	fun enable_logging(enabled: Boolean) = ui { YandexAds.enableLogging(enabled) }

	@UsedByGodot
	fun enable_debug_error_indicator(enabled: Boolean) = ui { YandexAds.enableDebugErrorIndicator(enabled) }

	@UsedByGodot
	fun show_debug_panel() {
		val a = activity ?: return
		ui { YandexAds.showDebugPanel(a) }
	}

	// ---------------------------------------------------------------------------------------------
	// Interstitial
	// ---------------------------------------------------------------------------------------------

	/** Loads an interstitial. Emits `interstitial_loaded` or `interstitial_failed_to_load`. */
	@UsedByGodot
	fun load_interstitial(adUnitId: String) {
		val ctx = activity?.applicationContext ?: return
		if (interstitialReady.containsKey(adUnitId)) {
			emit("interstitial_loaded", adUnitId)
			return
		}
		if (!interstitialLoading.add(adUnitId)) return // already loading
		ui {
			val loader = interstitialLoaders.getOrPut(adUnitId) { InterstitialAdLoader(ctx) }
			loader.loadAd(request(adUnitId), object : InterstitialAdLoadListener {
				override fun onAdLoaded(ad: InterstitialAd) {
					interstitialLoading.remove(adUnitId)
					interstitialReady[adUnitId] = ad
					emit("interstitial_loaded", adUnitId)
				}

				override fun onAdFailedToLoad(error: AdRequestError) {
					interstitialLoading.remove(adUnitId)
					emit("interstitial_failed_to_load", adUnitId, error.code, error.description)
				}
			})
		}
	}

	@UsedByGodot
	fun is_interstitial_loaded(adUnitId: String): Boolean = interstitialReady.containsKey(adUnitId)

	@UsedByGodot
	fun is_interstitial_loading(adUnitId: String): Boolean = interstitialLoading.contains(adUnitId)

	/**
	 * Shows a loaded interstitial. Returns false (and emits `interstitial_failed_to_show`)
	 * if nothing is loaded for this ad unit. The ad is consumed: load again after it closes.
	 */
	@UsedByGodot
	fun show_interstitial(adUnitId: String): Boolean {
		val a = activity
		val ad = interstitialReady.remove(adUnitId)
		if (ad == null || a == null) {
			emit("interstitial_failed_to_show", adUnitId, if (ad == null) "Ad is not loaded" else "No activity")
			return false
		}
		ui {
			interstitialShowing[adUnitId] = ad
			ad.setAdEventListener(object : InterstitialAdEventListener {
				override fun onAdShown() = emit("interstitial_shown", adUnitId)

				override fun onAdFailedToShow(adError: AdError) {
					release()
					emit("interstitial_failed_to_show", adUnitId, adError.description)
				}

				override fun onAdDismissed() {
					release()
					emit("interstitial_dismissed", adUnitId)
				}

				override fun onAdClicked() = emit("interstitial_clicked", adUnitId)

				override fun onAdImpression(impressionData: ImpressionData?) =
					emit("interstitial_impression", adUnitId, impressionJson(impressionData))

				private fun release() {
					ad.setAdEventListener(null)
					if (interstitialShowing[adUnitId] === ad) interstitialShowing.remove(adUnitId)
				}
			})
			ad.show(a)
		}
		return true
	}

	/** Drops a loaded-but-unshown interstitial and cancels a pending load. */
	@UsedByGodot
	fun destroy_interstitial(adUnitId: String) {
		interstitialReady.remove(adUnitId)?.setAdEventListener(null)
		interstitialLoading.remove(adUnitId)
		ui { interstitialLoaders.remove(adUnitId)?.cancelLoading() }
	}

	// ---------------------------------------------------------------------------------------------
	// Rewarded
	// ---------------------------------------------------------------------------------------------

	/** Loads a rewarded ad. Emits `rewarded_loaded` or `rewarded_failed_to_load`. */
	@UsedByGodot
	fun load_rewarded(adUnitId: String) {
		val ctx = activity?.applicationContext ?: return
		if (rewardedReady.containsKey(adUnitId)) {
			emit("rewarded_loaded", adUnitId)
			return
		}
		if (!rewardedLoading.add(adUnitId)) return
		ui {
			val loader = rewardedLoaders.getOrPut(adUnitId) { RewardedAdLoader(ctx) }
			loader.loadAd(request(adUnitId), object : RewardedAdLoadListener {
				override fun onAdLoaded(ad: RewardedAd) {
					rewardedLoading.remove(adUnitId)
					rewardedReady[adUnitId] = ad
					emit("rewarded_loaded", adUnitId)
				}

				override fun onAdFailedToLoad(error: AdRequestError) {
					rewardedLoading.remove(adUnitId)
					emit("rewarded_failed_to_load", adUnitId, error.code, error.description)
				}
			})
		}
	}

	@UsedByGodot
	fun is_rewarded_loaded(adUnitId: String): Boolean = rewardedReady.containsKey(adUnitId)

	@UsedByGodot
	fun is_rewarded_loading(adUnitId: String): Boolean = rewardedLoading.contains(adUnitId)

	/** Shows a loaded rewarded ad. Returns false (and emits `rewarded_failed_to_show`) if not loaded. */
	@UsedByGodot
	fun show_rewarded(adUnitId: String): Boolean {
		val a = activity
		val ad = rewardedReady.remove(adUnitId)
		if (ad == null || a == null) {
			emit("rewarded_failed_to_show", adUnitId, if (ad == null) "Ad is not loaded" else "No activity")
			return false
		}
		ui {
			rewardedShowing[adUnitId] = ad
			ad.setAdEventListener(object : RewardedAdEventListener {
				override fun onAdShown() = emit("rewarded_shown", adUnitId)

				override fun onAdFailedToShow(adError: AdError) {
					release()
					emit("rewarded_failed_to_show", adUnitId, adError.description)
				}

				override fun onAdDismissed() {
					release()
					emit("rewarded_dismissed", adUnitId)
				}

				override fun onAdClicked() = emit("rewarded_clicked", adUnitId)

				override fun onAdImpression(impressionData: ImpressionData?) =
					emit("rewarded_impression", adUnitId, impressionJson(impressionData))

				override fun onRewarded(reward: Reward) =
					emit("rewarded_rewarded", adUnitId, reward.type, reward.amount)

				private fun release() {
					ad.setAdEventListener(null)
					if (rewardedShowing[adUnitId] === ad) rewardedShowing.remove(adUnitId)
				}
			})
			ad.show(a)
		}
		return true
	}

	@UsedByGodot
	fun destroy_rewarded(adUnitId: String) {
		rewardedReady.remove(adUnitId)?.setAdEventListener(null)
		rewardedLoading.remove(adUnitId)
		ui { rewardedLoaders.remove(adUnitId)?.cancelLoading() }
	}

	// ---------------------------------------------------------------------------------------------
	// App open
	// ---------------------------------------------------------------------------------------------

	/** Loads an app open ad. Emits `app_open_loaded` or `app_open_failed_to_load`. */
	@UsedByGodot
	fun load_app_open(adUnitId: String) {
		val ctx = activity?.applicationContext ?: return
		if (appOpenReady.containsKey(adUnitId)) {
			emit("app_open_loaded", adUnitId)
			return
		}
		if (!appOpenLoading.add(adUnitId)) return // already loading
		ui {
			val loader = appOpenLoaders.getOrPut(adUnitId) { AppOpenAdLoader(ctx) }
			loader.loadAd(request(adUnitId), object : AppOpenAdLoadListener {
				override fun onAdLoaded(ad: AppOpenAd) {
					appOpenLoading.remove(adUnitId)
					appOpenReady[adUnitId] = ad
					emit("app_open_loaded", adUnitId)
				}

				override fun onAdFailedToLoad(error: AdRequestError) {
					appOpenLoading.remove(adUnitId)
					emit("app_open_failed_to_load", adUnitId, error.code, error.description)
				}
			})
		}
	}

	@UsedByGodot
	fun is_app_open_loaded(adUnitId: String): Boolean = appOpenReady.containsKey(adUnitId)

	@UsedByGodot
	fun is_app_open_loading(adUnitId: String): Boolean = appOpenLoading.contains(adUnitId)

	/**
	 * Shows a loaded app open ad. Returns false (and emits `app_open_failed_to_show`)
	 * if nothing is loaded for this ad unit. The ad is consumed: load again after it closes.
	 */
	@UsedByGodot
	fun show_app_open(adUnitId: String): Boolean {
		val a = activity
		val ad = appOpenReady.remove(adUnitId)
		if (ad == null || a == null) {
			emit("app_open_failed_to_show", adUnitId, if (ad == null) "Ad is not loaded" else "No activity")
			return false
		}
		ui {
			appOpenShowing[adUnitId] = ad
			ad.setAdEventListener(object : AppOpenAdEventListener {
				override fun onAdShown() = emit("app_open_shown", adUnitId)

				override fun onAdFailedToShow(adError: AdError) {
					release()
					emit("app_open_failed_to_show", adUnitId, adError.description)
				}

				override fun onAdDismissed() {
					release()
					emit("app_open_dismissed", adUnitId)
				}

				override fun onAdClicked() = emit("app_open_clicked", adUnitId)

				override fun onAdImpression(impressionData: ImpressionData?) =
					emit("app_open_impression", adUnitId, impressionJson(impressionData))

				private fun release() {
					ad.setAdEventListener(null)
					if (appOpenShowing[adUnitId] === ad) appOpenShowing.remove(adUnitId)
				}
			})
			ad.show(a)
		}
		return true
	}

	/** Drops a loaded-but-unshown app open ad and cancels a pending load. */
	@UsedByGodot
	fun destroy_app_open(adUnitId: String) {
		appOpenReady.remove(adUnitId)?.setAdEventListener(null)
		appOpenLoading.remove(adUnitId)
		ui { appOpenLoaders.remove(adUnitId)?.cancelLoading() }
	}

	// ---------------------------------------------------------------------------------------------
	// Banner
	// ---------------------------------------------------------------------------------------------

	/**
	 * Creates (or refreshes) a banner and starts loading it. The banner is hidden until
	 * [show_banner] is called. Calling it again with a different size recreates the banner.
	 *
	 * @param position "top" or "bottom" (inside the safe area).
	 * @param maxHeightDp 0 → adaptive sticky banner; > 0 → adaptive inline banner of at most this height.
	 * @param widthDp 0 → full safe-area width; > 0 → this width, capped at the safe-area width.
	 */
	@UsedByGodot
	fun load_banner(adUnitId: String, position: String, maxHeightDp: Int, widthDp: Int) {
		val a = activity ?: return
		ui {
			val layer = bannerLayer ?: return@ui
			val safeWidth = safeWidthDp(a, layer)
			val width = if (widthDp > 0) minOf(widthDp, safeWidth) else safeWidth
			val size = width to maxOf(maxHeightDp, 0)
			var view = banners[adUnitId]
			var visible = false
			if (view != null && bannerSizes[adUnitId] != size) {
				// The SDK fixes a BannerAdView's size on its first load: recreate it to resize.
				visible = view.visibility == View.VISIBLE
				removeBanner(adUnitId)
				view = null
			}
			if (view == null) {
				view = BannerAdView(a)
				view.visibility = if (visible) View.VISIBLE else View.INVISIBLE
				view.setBannerAdEventListener(object : BannerAdEventListener {
					override fun onAdLoaded() {
						banners[adUnitId]?.let { v ->
							bannerHeights[adUnitId] = v.adSize?.getHeightInPixels(a) ?: 0
						}
						emit("banner_loaded", adUnitId)
					}

					override fun onAdFailedToLoad(error: AdRequestError) =
						emit("banner_failed_to_load", adUnitId, error.code, error.description)

					override fun onAdClicked() = emit("banner_clicked", adUnitId)

					override fun onImpression(impressionData: ImpressionData?) =
						emit("banner_impression", adUnitId, impressionJson(impressionData))
				})
				view.setAdSize(
					if (size.second > 0) BannerAdSize.inline(a, size.first, size.second)
					else BannerAdSize.sticky(a, size.first)
				)
				banners[adUnitId] = view
				bannerSizes[adUnitId] = size
				layer.addView(view)
			}
			view.layoutParams = FrameLayout.LayoutParams(
				ViewGroup.LayoutParams.WRAP_CONTENT,
				ViewGroup.LayoutParams.WRAP_CONTENT,
				Gravity.CENTER_HORIZONTAL or (if (position.equals("top", true)) Gravity.TOP else Gravity.BOTTOM),
			)
			view.loadAd(request(adUnitId))
		}
	}

	@UsedByGodot
	fun show_banner(adUnitId: String) = ui { banners[adUnitId]?.visibility = View.VISIBLE }

	@UsedByGodot
	fun hide_banner(adUnitId: String) = ui { banners[adUnitId]?.visibility = View.INVISIBLE }

	@UsedByGodot
	fun destroy_banner(adUnitId: String) = ui { removeBanner(adUnitId) }

	private fun removeBanner(adUnitId: String) {
		bannerHeights.remove(adUnitId)
		bannerSizes.remove(adUnitId)
		banners.remove(adUnitId)?.let { v ->
			bannerLayer?.removeView(v)
			v.destroy()
		}
	}

	/** Height of the loaded banner in physical pixels (0 if not loaded). */
	@UsedByGodot
	fun get_banner_height(adUnitId: String): Int = bannerHeights[adUnitId] ?: 0

	private fun applySafeArea(v: View) {
		val insets = v.rootWindowInsets ?: return
		val l: Int
		val t: Int
		val r: Int
		val b: Int
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
			val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
			l = i.left; t = i.top; r = i.right; b = i.bottom
		} else {
			@Suppress("DEPRECATION")
			val sw = intArrayOf(
				insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
				insets.systemWindowInsetRight, insets.systemWindowInsetBottom,
			)
			val c = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) insets.displayCutout else null
			l = maxOf(sw[0], c?.safeInsetLeft ?: 0)
			t = maxOf(sw[1], c?.safeInsetTop ?: 0)
			r = maxOf(sw[2], c?.safeInsetRight ?: 0)
			b = maxOf(sw[3], c?.safeInsetBottom ?: 0)
		}
		if (v.paddingLeft != l || v.paddingTop != t || v.paddingRight != r || v.paddingBottom != b) {
			v.post { v.setPadding(l, t, r, b) }
		}
	}

	private fun safeWidthDp(a: Activity, layer: View): Int {
		val metrics = a.resources.displayMetrics
		val widthPx = if (layer.width > 0) layer.width - layer.paddingLeft - layer.paddingRight
		else metrics.widthPixels
		return (widthPx / metrics.density).roundToInt()
	}
}
