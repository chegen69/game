package ir.aamoza.wordgame.data.repository

import android.app.Activity
import android.os.Handler
import android.os.Looper
import ir.aamoza.wordgame.domain.model.GameEconomyConstants
import ir.aamoza.wordgame.domain.model.PlayerSnapshot
import ir.aamoza.wordgame.security.SessionManager
import ir.tapsell.plus.AdRequestCallback
import ir.tapsell.plus.AdShowListener
import ir.tapsell.plus.TapsellPlus
import ir.tapsell.plus.model.TapsellPlusAdModel
import ir.tapsell.plus.model.TapsellPlusErrorModel
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

sealed class RewardedAdState {
    data object NotIntegratedYet : RewardedAdState()
    data object Loading : RewardedAdState()
    data object Ready : RewardedAdState()
    data class Failed(val reason: String) : RewardedAdState()
}

data class RewardedAdShowResult(
    val adSessionNonce: String,
    val completed: Boolean,
    val sdkReceiptId: String?,
    val failureReason: String? = null,
)

interface RewardedAdGateway {
    val networkLabel: String
    fun isSdkConfigured(): Boolean
    fun prepareRewardedAd(placementId: String)
    suspend fun showRewardedAd(
        activity: Activity,
        placementId: String,
        adSessionNonce: String,
    ): RewardedAdShowResult
}

/** Rewarded ad adapter. A reward is reported only by the SDK's onRewarded callback. */
class TapsellPlusRewardedAdGateway : RewardedAdGateway {
    // Never expose the ad network brand to players — the UI shows a neutral status label.
    override val networkLabel: String = "سرویس پاداش"

    override fun isSdkConfigured(): Boolean = TapsellRuntime.initialized

    override fun prepareRewardedAd(placementId: String) {
        // Tapsell Plus 2.x loads an ad through requestRewardedVideoAd immediately before display.
    }

    override suspend fun showRewardedAd(
        activity: Activity,
        placementId: String,
        adSessionNonce: String,
    ): RewardedAdShowResult = suspendCancellableCoroutine { continuation ->
        if (!TapsellRuntime.initialized) {
            continuation.resume(
                RewardedAdShowResult(adSessionNonce, false, null, "سرویس تبلیغ هنوز آماده نیست؛ چند لحظه بعد دوباره امتحان کنید.")
            )
            return@suspendCancellableCoroutine
        }

        val terminal = AtomicBoolean(false)
        val rewardConfirmed = AtomicBoolean(false)
        val mainHandler = Handler(Looper.getMainLooper())
        fun finish(result: RewardedAdShowResult) {
            if (terminal.compareAndSet(false, true) && continuation.isActive) {
                continuation.resume(result)
            }
        }

        continuation.invokeOnCancellation { terminal.set(true) }

        TapsellPlus.requestRewardedVideoAd(
            activity,
            placementId,
            object : AdRequestCallback() {
                override fun response(tapsellPlusAdModel: TapsellPlusAdModel) {
                    if (!continuation.isActive || terminal.get()) return
                    val responseId = tapsellPlusAdModel.responseId
                    if (responseId.isNullOrBlank()) {
                        finish(RewardedAdShowResult(adSessionNonce, false, null, "شناسه تبلیغ دریافتی خالی بود."))
                        return
                    }

                    TapsellPlus.showRewardedVideoAd(
                        activity,
                        responseId,
                        object : AdShowListener() {
                            override fun onOpened(adModel: TapsellPlusAdModel) = Unit

                            override fun onClosed(adModel: TapsellPlusAdModel) {
                                if (rewardConfirmed.get()) {
                                    // Video watched to the end and reward already verified: closing grants the prize.
                                    finish(RewardedAdShowResult(adSessionNonce, true, responseId))
                                } else {
                                    // Some networks fire onRewarded just after onClosed; allow a short grace window.
                                    mainHandler.postDelayed({
                                        finish(
                                            RewardedAdShowResult(
                                                adSessionNonce,
                                                rewardConfirmed.get(),
                                                responseId,
                                                if (rewardConfirmed.get()) null else "تبلیغ بسته شد و تأیید پاداش از شبکه دریافت نشد.",
                                            )
                                        )
                                    }, 800L)
                                }
                            }

                            override fun onRewarded(adModel: TapsellPlusAdModel) {
                                rewardConfirmed.set(true)
                                finish(RewardedAdShowResult(adSessionNonce, true, responseId))
                            }

                            override fun onError(errorModel: TapsellPlusErrorModel) {
                                finish(
                                    RewardedAdShowResult(
                                        adSessionNonce,
                                        rewardConfirmed.get(),
                                        responseId,
                                        if (rewardConfirmed.get()) null else describeTapsellError(errorModel.toString()),
                                    )
                                )
                            }
                        }
                    )
                }

                override fun error(message: String) {
                    finish(RewardedAdShowResult(adSessionNonce, false, null, describeTapsellError(message)))
                }
            }
        )
    }
}

object TapsellRuntime {
    @Volatile
    var initialized: Boolean = false
        private set

    fun markInitialized(value: Boolean) {
        initialized = value
    }
}

/**
 * Maps raw English SDK/network errors to clear Persian messages so players never see
 * strings like "Ad Networks Returned Error" in the game UI.
 */
internal fun describeTapsellError(raw: String?): String {
    val msg = raw?.lowercase() ?: return "پخش تبلیغ ناموفق بود؛ کمی بعد دوباره امتحان کنید."
    return when {
        "returned error" in msg || "no fill" in msg || "nofill" in msg || "no_ad" in msg ->
            "در حال حاضر تبلیغی موجود نیست؛ چند لحظه بعد دوباره امتحان کنید."
        "network" in msg || "timeout" in msg || "timed out" in msg || "connection" in msg || "socket" in msg ->
            "خطای شبکه؛ اتصال اینترنت را بررسی کنید و دوباره امتحان کنید."
        "init" in msg || "not initialized" in msg || "setup" in msg ->
            "اتصال سرویس تبلیغ آماده نیست؛ کمی بعد دوباره امتحان کنید."
        else -> "پخش تبلیغ ناموفق بود؛ کمی بعد دوباره امتحان کنید."
    }
}

sealed class RewardedAdClaimOutcome {
    data class Granted(val awardedCoins: Int, val snapshot: PlayerSnapshot) : RewardedAdClaimOutcome()
    data class Rejected(val message: String) : RewardedAdClaimOutcome()
}

/**
 * Enforces an active session, daily quota, single-use nonce/receipt, and SDK-confirmed reward.
 * Rewards a fixed [GameEconomyConstants.DEFAULT_REWARDED_AD_COINS] amount per verified view.
 */
/** Max wait for Tapsell request+show callback before surfacing a timeout message. */
private const val AD_REQUEST_TIMEOUT_MS = 25_000L

class RewardedAdRepository(
    private val gameRepository: PlayerGameRepository,
    private val sessionManager: SessionManager,
    private val adGateway: RewardedAdGateway = TapsellPlusRewardedAdGateway(),
    var rewardCoins: () -> Int = { GameEconomyConstants.DEFAULT_REWARDED_AD_COINS },
    var dailyAdLimit: Int = GameEconomyConstants.DEFAULT_DAILY_AD_LIMIT,
    var defaultPlacementId: String = ir.aamoza.wordgame.BuildConfig.TAPSELL_REWARDED_ZONE_ID,
) {
    private val adMutex = Mutex()
    private val issuedPendingNonces = HashSet<String>()

    /**
     * Returns (isReady, player-facing status). The ad network brand is intentionally
     * never shown — players see only a neutral "reward service" status.
     */
    fun getGatewayInfo(): Pair<Boolean, String> {
        val ready = adGateway.isSdkConfigured()
        return ready to if (ready) {
            "سرویس پاداش فعال است"
        } else {
            "سرویس پاداش در حال آماده‌سازی است…"
        }
    }

    fun preloadAd() {
        if (adGateway.isSdkConfigured()) adGateway.prepareRewardedAd(defaultPlacementId)
    }

    /**
     * Enforces an active session, daily quota, single-use nonce/receipt, and SDK-confirmed reward.
     * Grants [rewardOverride] coins when supplied (level-reward doubling); otherwise the fixed
     * [GameEconomyConstants.DEFAULT_REWARDED_AD_COINS] amount per verified view.
     */
    suspend fun requestAndShowRewardedAd(activity: Activity, rewardOverride: Int? = null): RewardedAdClaimOutcome = adMutex.withLock {
        val session = sessionManager.getOrRenewSession()
        if (!sessionManager.isSessionValid(session.sessionId)) {
            return RewardedAdClaimOutcome.Rejected("نشست کاربری منقضی شده است.")
        }

        val remaining = gameRepository.getRemainingAdsToday(dailyAdLimit)
        if (remaining <= 0) {
            return RewardedAdClaimOutcome.Rejected("سقف دریافت سکه تبلیغ امروز پر شده است.")
        }

        if (!adGateway.isSdkConfigured()) {
            return RewardedAdClaimOutcome.Rejected("اتصال سرویس تبلیغ آماده نیست؛ هیچ سکه‌ای اعطا نشد.")
        }

        val requestNonce = "ad:${session.sessionId}:${UUID.randomUUID()}"
        issuedPendingNonces.add(requestNonce)

        val showResult = try {
            val firstAttempt = withTimeout(AD_REQUEST_TIMEOUT_MS) {
                adGateway.showRewardedAd(activity, defaultPlacementId, requestNonce)
            }
            if (!firstAttempt.completed && firstAttempt.failureReason?.contains("موجود نیست") == true) {
                // Transient ad-network "no fill": retry once automatically before failing
                delay(1500)
                withTimeout(AD_REQUEST_TIMEOUT_MS) {
                    adGateway.showRewardedAd(activity, defaultPlacementId, requestNonce)
                }
            } else {
                firstAttempt
            }
        } catch (err: TimeoutCancellationException) {
            issuedPendingNonces.remove(requestNonce)
            return RewardedAdClaimOutcome.Rejected("دریافت تبلیغ بیش از حد طول کشید؛ اینترنت را بررسی کنید و دوباره امتحان کنید.")
        } catch (err: Throwable) {
            issuedPendingNonces.remove(requestNonce)
            return RewardedAdClaimOutcome.Rejected(err.message ?: "خطا در نمایش تبلیغ.")
        }

        val nonceStillPending = issuedPendingNonces.remove(showResult.adSessionNonce)
        if (!nonceStillPending || showResult.adSessionNonce != requestNonce) {
            return RewardedAdClaimOutcome.Rejected("درخواست نامعتبر یا تکراری تبلیغ شناسایی شد.")
        }

        if (!showResult.completed) {
            return RewardedAdClaimOutcome.Rejected(
                showResult.failureReason ?: "تبلیغ کامل نشد؛ سکه‌ای اضافه نگردید."
            )
        }

        val uniqueClaimKey = if (!showResult.sdkReceiptId.isNullOrBlank()) {
            "ad:receipt:${showResult.sdkReceiptId}"
        } else {
            requestNonce
        }
        val awardedCoins = (rewardOverride ?: rewardCoins()).coerceIn(1, 500)

        return try {
            val today = gameRepository.getTrustedDateKey()
            val updated = gameRepository.creditVerifiedCoins(
                amount = awardedCoins,
                reason = "rewarded_ad",
                uniqueNonce = uniqueClaimKey,
                scope = "ad",
                incrementAdCountForDate = today,
                maxDailyAds = dailyAdLimit,
            )
            RewardedAdClaimOutcome.Granted(awardedCoins, updated)
        } catch (err: Throwable) {
            RewardedAdClaimOutcome.Rejected(err.message ?: "خطا در ثبت پاداش تبلیغ.")
        }
    }
}
