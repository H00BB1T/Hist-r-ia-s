package com.example.data.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.domain.service.AdDisplayOutcome
import com.example.domain.service.AdMonetizationManager
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

class FamilyAdManager(
    context: Context,
    initialTestAdsEnabled: Boolean = true
) : AdMonetizationManager {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val initStarted = AtomicBoolean(false)
    private val initCompleted = CompletableDeferred<Boolean>()

    @Volatile
    private var testAdsRequested: Boolean = initialTestAdsEnabled

    override val isTestAdsEnabled: Boolean
        get() = BuildConfig.DEBUG || testAdsRequested

    private val interstitialUnitId: String
        get() = if (isTestAdsEnabled) {
            TEST_INTERSTITIAL_ID
        } else {
            appContext.getString(R.string.admob_story_interstitial_id)
        }

    private val rewardedUnitId: String
        get() = if (isTestAdsEnabled) {
            TEST_REWARDED_ID
        } else {
            appContext.getString(R.string.admob_image_rewarded_id)
        }

    @Volatile
    private var cachedInterstitial: InterstitialAd? = null

    @Volatile
    private var cachedRewarded: RewardedAd? = null

    @Volatile
    private var lastInterstitialError: String? = null

    @Volatile
    private var lastRewardedError: String? = null

    override fun warmUp() {
        if (!initStarted.compareAndSet(false, true)) return
        scope.launch(Dispatchers.Main.immediate) {
            runCatching {
                val requestConfiguration = RequestConfiguration.Builder()
                    .setTagForChildDirectedTreatment(RequestConfiguration.TAG_FOR_CHILD_DIRECTED_TREATMENT_TRUE)
                    .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
                    .build()
                MobileAds.setRequestConfiguration(requestConfiguration)
                MobileAds.initialize(appContext) {
                    if (!initCompleted.isCompleted) {
                        initCompleted.complete(true)
                    }
                    scope.launch(Dispatchers.Main) {
                        preloadInterstitial()
                        preloadRewarded()
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "MobileAds warmUp skipped: ${err.message}")
                if (!initCompleted.isCompleted) {
                    initCompleted.complete(false)
                }
            }
        }
    }

    override fun setTestAdsEnabled(enabled: Boolean) {
        val previousEffective = isTestAdsEnabled
        testAdsRequested = enabled
        val newEffective = isTestAdsEnabled
        if (previousEffective != newEffective) {
            cachedInterstitial = null
            cachedRewarded = null
            lastInterstitialError = null
            lastRewardedError = null
            if (initCompleted.isCompleted) {
                scope.launch(Dispatchers.Main) {
                    preloadInterstitial()
                    preloadRewarded()
                }
            }
        }
    }

    override fun openAdInspector(activity: Activity?, onResult: (String) -> Unit) {
        if (activity == null) {
            onResult("Tela ativa indisponível para abrir o Ad Inspector.")
            return
        }
        warmUp()
        scope.launch(Dispatchers.Main) {
            val ready = ensureInitialized()
            if (!ready) {
                onResult("SDK do Google Mobile Ads ainda não inicializou.")
                return@launch
            }
            runCatching {
                MobileAds.openAdInspector(activity) { error ->
                    if (error == null) {
                        onResult("Ad Inspector fechado.")
                    } else {
                        onResult("Ad Inspector (${error.code}): ${error.message}")
                    }
                }
            }.onFailure { e ->
                onResult("Não foi possível abrir o Ad Inspector: ${e.message}")
            }
        }
    }

    private suspend fun ensureInitialized(): Boolean {
        warmUp()
        return withTimeoutOrNull(INIT_TIMEOUT_MS) {
            initCompleted.await()
        } ?: false
    }

    override suspend fun showStoryCreationInterstitial(activity: Activity?): AdDisplayOutcome {
        if (activity == null) {
            return AdDisplayOutcome.Unavailable("Tela ativa indisponível para exibir anúncio.")
        }
        ensureInitialized()
        return withContext(Dispatchers.Main) {
            val ad = cachedInterstitial ?: loadInterstitialWithTimeout()
            if (ad == null) {
                val detail = lastInterstitialError?.let { " ($it)" }.orEmpty()
                return@withContext AdDisplayOutcome.Unavailable(
                    "Não foi possível carregar o anúncio intersticial agora$detail."
                )
            }
            cachedInterstitial = null
            lastInterstitialError = null
            suspendCancellableCoroutine<AdDisplayOutcome> { cont ->
                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        preloadInterstitial()
                        if (cont.isActive) cont.resume(AdDisplayOutcome.Completed)
                    }

                    override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                        preloadInterstitial()
                        if (cont.isActive) {
                            cont.resume(
                                AdDisplayOutcome.Unavailable(
                                    "Falha ao exibir anúncio (${adError.code}): ${adError.message}"
                                )
                            )
                        }
                    }
                }
                ad.show(activity)
            }
        }
    }

    override suspend fun showRewardedAd(activity: Activity?): AdDisplayOutcome {
        if (activity == null) {
            return AdDisplayOutcome.Unavailable("Tela ativa indisponível para exibir anúncio premiado.")
        }
        ensureInitialized()
        return withContext(Dispatchers.Main) {
            val ad = cachedRewarded ?: loadRewardedWithTimeout()
            if (ad == null) {
                val detail = lastRewardedError?.let { " ($it)" }.orEmpty()
                return@withContext AdDisplayOutcome.Unavailable(
                    "Anúncio premiado indisponível no momento$detail."
                )
            }
            cachedRewarded = null
            lastRewardedError = null
            suspendCancellableCoroutine<AdDisplayOutcome> { cont ->
                var rewardEarned = false
                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        preloadRewarded()
                        if (cont.isActive) {
                            cont.resume(
                                if (rewardEarned) AdDisplayOutcome.Completed
                                else AdDisplayOutcome.DismissedBeforeReward
                            )
                        }
                    }

                    override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                        preloadRewarded()
                        if (cont.isActive) {
                            cont.resume(
                                AdDisplayOutcome.Unavailable(
                                    "Falha ao exibir anúncio (${adError.code}): ${adError.message}"
                                )
                            )
                        }
                    }
                }
                ad.show(activity) {
                    rewardEarned = true
                }
            }
        }
    }

    private fun buildFamilyAdRequest(): AdRequest = AdRequest.Builder().build()

    private fun formatLoadError(error: LoadAdError): String = when (error.code) {
        AdRequest.ERROR_CODE_INTERNAL_ERROR -> "código 0: erro interno do SDK"
        AdRequest.ERROR_CODE_INVALID_REQUEST -> "código 1: requisição inválida / ID incorreto"
        AdRequest.ERROR_CODE_NETWORK_ERROR -> "código 2: sem conexão de rede"
        AdRequest.ERROR_CODE_NO_FILL ->
            if (isTestAdsEnabled) "código 3: sem anúncio de teste disponível"
            else "código 3: sem preenchimento (app ainda não publicado no Google Play)"
        else -> "código ${error.code}: ${error.message}"
    }

    private fun preloadInterstitial() {
        if (cachedInterstitial != null) return
        val unitId = interstitialUnitId
        runCatching {
            InterstitialAd.load(
                appContext,
                unitId,
                buildFamilyAdRequest(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        if (interstitialUnitId == unitId) {
                            cachedInterstitial = ad
                            lastInterstitialError = null
                        }
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        val formatted = formatLoadError(error)
                        lastInterstitialError = formatted
                        Log.w(TAG, "Interstitial preload failed [$unitId]: $formatted")
                    }
                }
            )
        }
    }

    private fun preloadRewarded() {
        if (cachedRewarded != null) return
        val unitId = rewardedUnitId
        runCatching {
            RewardedAd.load(
                appContext,
                unitId,
                buildFamilyAdRequest(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        if (rewardedUnitId == unitId) {
                            cachedRewarded = ad
                            lastRewardedError = null
                        }
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        val formatted = formatLoadError(error)
                        lastRewardedError = formatted
                        Log.w(TAG, "Rewarded preload failed [$unitId]: $formatted")
                    }
                }
            )
        }
    }

    private suspend fun loadInterstitialWithTimeout(): InterstitialAd? {
        val unitId = interstitialUnitId
        return withTimeoutOrNull(AD_LOAD_TIMEOUT_MS) {
            suspendCancellableCoroutine<InterstitialAd?> { cont ->
                runCatching {
                    InterstitialAd.load(
                        appContext,
                        unitId,
                        buildFamilyAdRequest(),
                        object : InterstitialAdLoadCallback() {
                            override fun onAdLoaded(ad: InterstitialAd) {
                                lastInterstitialError = null
                                if (cont.isActive) cont.resume(ad)
                            }

                            override fun onAdFailedToLoad(error: LoadAdError) {
                                val formatted = formatLoadError(error)
                                lastInterstitialError = formatted
                                Log.w(TAG, "Interstitial load failed [$unitId]: $formatted")
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    )
                }.onFailure { err ->
                    lastInterstitialError = err.message
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    private suspend fun loadRewardedWithTimeout(): RewardedAd? {
        val unitId = rewardedUnitId
        return withTimeoutOrNull(AD_LOAD_TIMEOUT_MS) {
            suspendCancellableCoroutine<RewardedAd?> { cont ->
                runCatching {
                    RewardedAd.load(
                        appContext,
                        unitId,
                        buildFamilyAdRequest(),
                        object : RewardedAdLoadCallback() {
                            override fun onAdLoaded(ad: RewardedAd) {
                                lastRewardedError = null
                                if (cont.isActive) cont.resume(ad)
                            }

                            override fun onAdFailedToLoad(error: LoadAdError) {
                                val formatted = formatLoadError(error)
                                lastRewardedError = formatted
                                Log.w(TAG, "Rewarded load failed [$unitId]: $formatted")
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    )
                }.onFailure { err ->
                    lastRewardedError = err.message
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    companion object {
        private const val TAG = "FamilyAdManager"
        private const val INIT_TIMEOUT_MS = 10_000L
        private const val AD_LOAD_TIMEOUT_MS = 15_000L
        const val TEST_INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"
        const val TEST_REWARDED_ID = "ca-app-pub-3940256099942544/5224354917"
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
