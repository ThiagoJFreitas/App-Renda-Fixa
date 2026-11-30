package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

/**
 * Manages preloaded full-screen dismissible Google AdMob Interstitial ads.
 *
 * Designed to stay unobtrusive:
 * - Preloads in the background so tapping "Simular" never freezes or shows a spinner.
 * - Enforces a minimum cooldown ([cooldownMs], default 90 seconds) between full-screen ads
 *   so repeated simulations never feel spammy.
 * - Automatically skipped and cleared when the user owns the R$ 9,90 ad-free upgrade.
 */
class InterstitialAdManager(
    context: Context,
    private val adUnitId: String,
    private val cooldownMs: Long = DEFAULT_COOLDOWN_MS
) {
    private val appContext = context.applicationContext
    private var interstitialAd: InterstitialAd? = null
    private var isLoading: Boolean = false
    private var lastShownElapsedMs: Long = 0L

    fun preload(isAdFree: Boolean) {
        if (isAdFree) {
            clear()
            return
        }
        if (interstitialAd != null || isLoading) return

        isLoading = true
        val request = AdRequest.Builder().build()
        InterstitialAd.load(
            appContext,
            adUnitId,
            request,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    isLoading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Interstitial failed to load: ${error.message}")
                    interstitialAd = null
                    isLoading = false
                }
            }
        )
    }

    /**
     * Shows the full-screen dismissible ad if loaded, not ad-free, and outside the cooldown window.
     * Always invokes [onCompleted] cleanly once the user closes the ad with X (or immediately if skipped).
     */
    fun showIfReady(
        activity: Activity?,
        isAdFree: Boolean,
        onCompleted: () -> Unit
    ) {
        if (isAdFree || activity == null) {
            onCompleted()
            return
        }

        val now = SystemClock.elapsedRealtime()
        val inCooldown = lastShownElapsedMs > 0L && (now - lastShownElapsedMs) < cooldownMs
        val ad = interstitialAd

        if (ad == null || inCooldown) {
            preload(isAdFree = false)
            onCompleted()
            return
        }

        interstitialAd = null
        lastShownElapsedMs = now

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                preload(isAdFree = false)
                onCompleted()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.w(TAG, "Interstitial failed to show: ${adError.message}")
                preload(isAdFree = false)
                onCompleted()
            }
        }

        runCatching {
            ad.show(activity)
        }.onFailure { err ->
            Log.w(TAG, "Error showing interstitial: ${err.message}")
            preload(isAdFree = false)
            onCompleted()
        }
    }

    fun clear() {
        interstitialAd = null
        isLoading = false
    }

    companion object {
        private const val TAG = "InterstitialAdMgr"
        const val DEFAULT_COOLDOWN_MS = 90_000L // 90 seconds between full-screen ads
    }
}
