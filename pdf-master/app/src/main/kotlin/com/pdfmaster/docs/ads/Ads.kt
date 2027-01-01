package com.pdfmaster.docs.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.pdfmaster.docs.BuildConfig
import com.pdfmaster.docs.data.SettingsStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Everything about advertising. Ads appear in two places only: a labelled banner inside the Home list, and rarely a
 * full-screen ad after the user has closed a finished result. Every failure simply means that no ad is shown.
 */
@Singleton
class Ads @Inject constructor(@ApplicationContext private val context: Context, private val settings: SettingsStore, private val scope: CoroutineScope) {
    private val consent: ConsentInformation by lazy { UserMessagingPlatform.getConsentInformation(context) }
    private val started = AtomicBoolean()
    private val _ready = MutableStateFlow(false)
    private val _options = MutableStateFlow(false)
    private var full: InterstitialAd? = null
    private var loadedAt = 0L
    private var loading = false

    /** True once consent was handled and the SDK runs. */
    val ready: StateFlow<Boolean> = _ready
    /** True where the law requires a way to change the consent later. */
    val optionsRequired: StateFlow<Boolean> = _options
    val enabled: Boolean get() = BuildConfig.AD_BANNER.isNotEmpty() || BuildConfig.AD_INTERSTITIAL.isNotEmpty()

    /** Asks for consent where required, and only then starts the ad SDK. */
    fun start(activity: Activity) {
        if (!enabled) return
        try {
            consent.requestConsentInfoUpdate(activity, ConsentRequestParameters.Builder().build(), {
                if (!activity.isFinishing) UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { initialise() }
            }, { initialise() })
            // Consent from an earlier session is enough to begin.
            initialise()
        } catch (e: RuntimeException) {
            Log.w(TAG, "Consent unavailable: ${e.javaClass.simpleName}")
        }
    }

    private fun initialise() {
        _options.value = consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (!consent.canRequestAds() || !started.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            runCatching { MobileAds.initialize(context) { _ready.value = true } }.onFailure { started.set(false) }
        }
    }

    fun showPrivacyOptions(activity: Activity, done: (failed: Boolean) -> Unit) =
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { done(it != null) }

    /** Prepares a full-screen ad while a result is on screen, if one could be due afterwards. */
    fun prepare(activity: Activity) {
        scope.launch(Dispatchers.Main) {
            if (!_ready.value || BuildConfig.AD_INTERSTITIAL.isEmpty() || loading || !due()) return@launch
            if (full != null && System.currentTimeMillis() - loadedAt < 50 * 60_000) return@launch
            loading = true
            InterstitialAd.load(activity.applicationContext, BuildConfig.AD_INTERSTITIAL, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) { full = ad; loadedAt = System.currentTimeMillis(); loading = false }
                override fun onAdFailedToLoad(e: LoadAdError) { full = null; loading = false }
            })
        }
    }

    private suspend fun due(): Boolean {
        val (finished, last) = settings.adState()
        return finished >= MIN_JOBS && System.currentTimeMillis() - last >= MIN_PAUSE
    }

    /** Runs [next] immediately, or after a full-screen ad when one is due and already loaded. Never waits for an ad. */
    fun afterResult(activity: Activity?, next: () -> Unit) {
        val ad = full
        if (ad == null || activity == null) return next()
        scope.launch(Dispatchers.Main) {
            if (!due() || activity.isFinishing || activity.isDestroyed) return@launch next()
            full = null
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() = next()
                override fun onAdFailedToShowFullScreenContent(e: AdError) = next()
            }
            withContext(Dispatchers.IO) { settings.adShown(System.currentTimeMillis()) }
            ad.show(activity)
        }
    }

    companion object {
        private const val TAG = "PdfMasterAds"
        /** At least this many finished documents and this much time lie between two full-screen ads. */
        const val MIN_JOBS = 4
        const val MIN_PAUSE = 5 * 60_000L
    }
}

/** Labelled banner for browsing screens. Takes no space until an ad has really loaded. */
@Composable
fun BannerAd(ads: Ads, modifier: Modifier = Modifier) {
    val ready by ads.ready.collectAsStateWithLifecycle()
    if (!ready || BuildConfig.AD_BANNER.isEmpty()) return
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val width = maxWidth.value.toInt().coerceAtMost(728)
        val context = LocalContext.current
        var loaded by remember { mutableStateOf(false) }
        val view = remember(width) {
            AdView(context).apply {
                adUnitId = BuildConfig.AD_BANNER
                setAdSize(AdSize.getInlineAdaptiveBannerAdSize(width, 100))
                adListener = object : AdListener() {
                    override fun onAdLoaded() { loaded = true }
                    override fun onAdFailedToLoad(e: LoadAdError) { loaded = false }
                }
                loadAd(AdRequest.Builder().build())
            }
        }
        LifecycleResumeEffect(view) {
            view.resume()
            onPauseOrDispose { view.pause() }
        }
        DisposableEffect(view) { onDispose { view.destroy() } }
        if (loaded) Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Advertisement", Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AndroidView({ view })
        }
    }
}
