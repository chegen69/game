package ir.aamoza.wordgame.data.repository

import android.app.Activity
import ir.aamoza.wordgame.domain.model.GameEconomyConstants
import ir.aamoza.wordgame.domain.model.PlayerSnapshot
import ir.aamoza.wordgame.security.SessionManager
import ir.tapsell.plus.AdRequestCallback
import ir.tapsell.plus.AdShowListener
import ir.tapsell.plus.TapsellPlus
import ir.tapsell.plus.model.TapsellPlusAdModel
import ir.tapsell.plus.model.TapsellPlusErrorModel
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.random.Random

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

/** Tapsell Plus adapter. A reward is reported only by the SDK's onRewarded callback. */
class TapsellPlusRewardedAdGateway : RewardedAdGateway {
    override val networkLabel: String = "تپسل پلاس"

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
                RewardedAdShowResult(adSessionNonce, false, null, "تپسل هنوز راه‌اندازی نشده است.")
            )
            return@suspendCancellableCoroutine
        }

        val terminal = AtomicBoolean(false)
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
                                finish(
                                    RewardedAdShowResult(
                                        adSessionNonce,
                                        false,
                                        responseId,
                                        "تبلیغ بدون دریافت تأیید پاداش بسته شد."
                                    )
                                )
                            }

                            override fun onRewarded(adModel: TapsellPlusAdModel) {
                                finish(RewardedAdShowResult(adSessionNonce, true, responseId))
                            }

                            override fun onError(errorModel: TapsellPlusErrorModel) {
                                finish(
                                    RewardedAdShowResult(
                                        adSessionNonce,
                                        false,
                                        responseId,
                                        errorModel.toString()
                                    )
                                )
                            }
                        }
                    )
                }

                override fun error(message: String) {
                    finish(RewardedAdShowResult(adSessionNonce, false, null, message))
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

sealed class RewardedAdClaimOutcome {
    data class Granted(val awardedCoins: Int, val snapshot: PlayerSnapshot) : RewardedAdClaimOutcome()
    data class Rejected(val message: String) : RewardedAdClaimOutcome()
}

/**
 * Enforces an active session, daily quota, single-use nonce/receipt, and SDK-confirmed reward.
 * The coin amount is chosen independently for each successfully rewarded view.
 */
class RewardedAdRepository(
    private val gameRepository: PlayerGameRepository,
    private val sessionManager: SessionManager,
    private val adGateway: RewardedAdGateway = TapsellPlusRewardedAdGateway(),
    var rewardCoins: () -> Int = { Random.nextInt(5, 11) },
    var dailyAdLimit: Int = GameEconomyConstants.DEFAULT_DAILY_AD_LIMIT,
    var defaultPlacementId: String = ir.aamoza.wordgame.BuildConfig.TAPSELL_REWARDED_ZONE_ID,
) {
    private val adMutex = Mutex()
    private val issuedPendingNonces = HashSet<String>()

    fun getGatewayInfo(): Pair<Boolean, String> = adGateway.isSdkConfigured() to adGateway.networkLabel

    fun preloadAd() {
        if (adGateway.isSdkConfigured()) adGateway.prepareRewardedAd(defaultPlacementId)
    }

    suspend fun requestAndShowRewardedAd(activity: Activity): RewardedAdClaimOutcome = adMutex.withLock {
        val session = sessionManager.getOrRenewSession()
        if (!sessionManager.isSessionValid(session.sessionId)) {
            return RewardedAdClaimOutcome.Rejected("نشست کاربری منقضی شده است.")
        }

        val remaining = gameRepository.getRemainingAdsToday(dailyAdLimit)
        if (remaining <= 0) {
            return RewardedAdClaimOutcome.Rejected("سقف دریافت سکه تبلیغ امروز پر شده است.")
        }

        if (!adGateway.isSdkConfigured()) {
            return RewardedAdClaimOutcome.Rejected("اتصال تپسل آماده نیست؛ هیچ سکه‌ای اعطا نشد.")
        }

        val requestNonce = "ad:${session.sessionId}:${UUID.randomUUID()}"
        issuedPendingNonces.add(requestNonce)

        val showResult = try {
            adGateway.showRewardedAd(activity, defaultPlacementId, requestNonce)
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
        val awardedCoins = rewardCoins().coerceIn(5, 10)

        return try {
            val today = gameRepository.getTrustedDateKey()
            val updated = gameRepository.creditVerifiedCoins(
                amount = awardedCoins,
                reason = "rewarded_ad_tapsell",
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
