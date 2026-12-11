package ir.aamoza.wordgame.data.repository

import android.app.Activity
import ir.aamoza.wordgame.domain.model.GameEconomyConstants
import ir.aamoza.wordgame.domain.model.PlayerSnapshot
import ir.aamoza.wordgame.security.SessionManager
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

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

/**
 * Clean abstraction for Rewarded Video Ad Networks (designed specifically for Adivery Android SDK).
 * IMPORTANT: Coins are NEVER granted unless [showRewardedAd] confirms `completed == true` from
 * the official SDK completion callback.
 */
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

/**
 * Placeholder adapter ready for Adivery SDK integration without bundling any ad SDK yet.
 *
 * Integration instructions when adding Adivery later:
 * 1. Add Adivery Gradle dependency (`com.adivery:sdk:...`) in `app/build.gradle.kts`.
 * 2. Initialize `Adivery.configure(application, ADIVERY_APP_ID)` in `AamozaApplication`.
 * 3. Inside `prepareRewardedAd`, call `Adivery.prepareRewardedAd(context, placementId)`.
 * 4. Inside `showRewardedAd`, use `suspendCancellableCoroutine` with `Adivery.showAd(placementId)`
 *    and Adivery listener `onRewardedAdClosed(placementId, isRewarded)`:
 *      - Only return `RewardedAdShowResult(nonce, completed = isRewarded, sdkReceiptId = ...)`
 *      - If user closes early (`!isRewarded`) or `onError`, return `completed = false`.
 */
class AdiveryReadyAdGateway : RewardedAdGateway {
    override val networkLabel: String = "ادیوری (آماده اتصال SDK)"

    override fun isSdkConfigured(): Boolean = false

    override fun prepareRewardedAd(placementId: String) {
        // Intentional no-op until official Adivery SDK is installed.
    }

    override suspend fun showRewardedAd(
        activity: Activity,
        placementId: String,
        adSessionNonce: String,
    ): RewardedAdShowResult {
        return RewardedAdShowResult(
            adSessionNonce = adSessionNonce,
            completed = false,
            sdkReceiptId = null,
            failureReason = "SDK تبلیغاتی ادیوری هنوز به پروژه متصل نشده است. پس از اتصال، جایزه تنها با تایید تکمیل واقعی تبلیغ اعطا می‌شود.",
        )
    }
}

sealed class RewardedAdClaimOutcome {
    data class Granted(val awardedCoins: Int, val snapshot: PlayerSnapshot) : RewardedAdClaimOutcome()
    data class Rejected(val message: String) : RewardedAdClaimOutcome()
}

/**
 * Coordinates Rewarded Video lifecycle & anti-spoofing invariants:
 * 1. Validates active expiring session & remaining daily quota.
 * 2. Mints a single-use server/local `adSessionNonce` bound to the ad request.
 * 3. Invokes [RewardedAdGateway.showRewardedAd] (real SDK display).
 * 4. Awards [rewardCoins] (default 25) ONLY if:
 *    - SDK callback confirms `completed == true` with matching `adSessionNonce`
 *    - `adSessionNonce` & `sdkReceiptId` were never redeemed before (Room single-use check)
 *    - Daily limit ([dailyAdLimit]) has not been exceeded (checked against [TrustedClockGuard])
 * 5. Never grants coins on cancellation, error, or fake call.
 */
class RewardedAdRepository(
    private val gameRepository: PlayerGameRepository,
    private val sessionManager: SessionManager,
    private val adGateway: RewardedAdGateway = AdiveryReadyAdGateway(),
    var rewardCoins: Int = GameEconomyConstants.DEFAULT_REWARDED_AD_COINS,
    var dailyAdLimit: Int = GameEconomyConstants.DEFAULT_DAILY_AD_LIMIT,
    var defaultPlacementId: String = "ADIVERY_REWARDED_PLACEMENT_ID",
) {
    private val adMutex = Mutex()
    private val issuedPendingNonces = HashSet<String>()

    fun getGatewayInfo(): Pair<Boolean, String> = adGateway.isSdkConfigured() to adGateway.networkLabel

    fun preloadAd() {
        if (adGateway.isSdkConfigured()) {
            adGateway.prepareRewardedAd(defaultPlacementId)
        }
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
            return RewardedAdClaimOutcome.Rejected(
                "سیستم تبلیغات ادیوری آماده اتصال است، اما SDK آن هنوز نصب نشده است (سکه آزمایشی اعطا نمی‌شود)."
            )
        }

        val requestNonce = "ad:${session.sessionId}:${UUID.randomUUID()}"
        issuedPendingNonces.add(requestNonce)

        val showResult = try {
            adGateway.showRewardedAd(activity, defaultPlacementId, requestNonce)
        } catch (err: Throwable) {
            issuedPendingNonces.remove(requestNonce)
            return RewardedAdClaimOutcome.Rejected(err.message ?: "خطا در نمایش تبلیغ.")
        }

        // Strict verification: must match exact pending nonce and confirm genuine SDK reward callback
        val nonceStillPending = issuedPendingNonces.remove(showResult.adSessionNonce)
        if (!nonceStillPending || showResult.adSessionNonce != requestNonce) {
            return RewardedAdClaimOutcome.Rejected("درخواست نامعتبر یا تکراری تبلیغ شناسایی شد.")
        }

        if (!showResult.completed) {
            return RewardedAdClaimOutcome.Rejected(
                showResult.failureReason ?: "تبلیغ تا پایان تماشا نشد؛ سکه‌ای اضافه نگردید."
            )
        }

        val uniqueClaimKey = if (!showResult.sdkReceiptId.isNullOrBlank()) {
            "ad:receipt:${showResult.sdkReceiptId}"
        } else {
            requestNonce
        }

        return try {
            val today = gameRepository.getTrustedDateKey()
            val updated = gameRepository.creditVerifiedCoins(
                amount = rewardCoins,
                reason = "rewarded_ad_adivery",
                uniqueNonce = uniqueClaimKey,
                scope = "ad",
                incrementAdCountForDate = today,
                maxDailyAds = dailyAdLimit,
            )
            RewardedAdClaimOutcome.Granted(rewardCoins, updated)
        } catch (err: Throwable) {
            RewardedAdClaimOutcome.Rejected(err.message ?: "خطا در ثبت پاداش تبلیغ.")
        }
    }
}
