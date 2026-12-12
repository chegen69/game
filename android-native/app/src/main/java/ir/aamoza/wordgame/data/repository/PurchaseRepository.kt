package ir.aamoza.wordgame.data.repository

import android.app.Activity
import ir.aamoza.wordgame.BuildConfig
import ir.aamoza.wordgame.domain.model.PlayerSnapshot
import ir.aamoza.wordgame.domain.model.StoreMarket
import ir.aamoza.wordgame.domain.model.StorePackId
import ir.aamoza.wordgame.security.SessionManager
import java.util.UUID

data class NativeStoreReceipt(
    val market: StoreMarket,
    val productId: StorePackId,
    val developerPayload: String,
    val purchaseToken: String,
    val orderId: String?,
    val packageName: String,
)

data class PurchaseOutcome(
    val pack: StorePackId,
    val market: StoreMarket,
    val awardedCoins: Int,
    val snapshot: PlayerSnapshot,
    val message: String,
)

/**
 * Contract for official Iranian Android store billing SDKs:
 * - Cafe Bazaar (Poolakey SDK)
 * - Myket IAB SDK
 */
interface StoreBillingProvider {
    val market: StoreMarket
    val displayLabel: String
    val isReady: Boolean
    suspend fun launchPurchase(
        activity: Activity,
        pack: StorePackId,
        developerPayload: String,
    ): NativeStoreReceipt
}

/**
 * Server-side / cryptographic receipt verification contract.
 * Production release builds MUST verify Cafe Bazaar / Myket purchaseTokens against
 * your backend server (which calls Bazaar/Myket Developer REST APIs with your secret key),
 * NEVER trusting a raw client receipt alone.
 */
interface ReceiptVerifier {
    suspend fun verifyReceipt(receipt: NativeStoreReceipt): Result<Unit>
}

class UnconfiguredStoreBillingProvider(
    override val market: StoreMarket,
    override val displayLabel: String,
) : StoreBillingProvider {
    override val isReady: Boolean = false

    override suspend fun launchPurchase(
        activity: Activity,
        pack: StorePackId,
        developerPayload: String,
    ): NativeStoreReceipt {
        throw IllegalStateException("درگاه پرداخت واقعی $displayLabel هنوز متصل نشده است.")
    }
}

/**
 * Default verifier enforcing real backend/RSA signature validation in release builds.
 */
class StrictReceiptVerifier : ReceiptVerifier {
    override suspend fun verifyReceipt(receipt: NativeStoreReceipt): Result<Unit> {
        if (receipt.market == StoreMarket.PREVIEW) {
            return if (BuildConfig.ALLOW_PREVIEW_PURCHASE) {
                Result.success(Unit)
            } else {
                Result.failure(SecurityException("پرداخت آزمایشی در نسخه انتشار غیرفعال است."))
            }
        }
        if (receipt.purchaseToken.length < 16 || receipt.developerPayload.isBlank()) {
            return Result.failure(SecurityException("رسید پرداخت نامعتبر است."))
        }
        // TODO: Send receipt.purchaseToken + developerPayload to your backend verification API
        // which validates via Cafe Bazaar / Myket Developer API before returning success.
        return Result.failure(
            IllegalStateException("تایید سرور فروشگاه برای ${receipt.market.name} پیکربندی نشده است.")
        )
    }
}

class PurchaseRepository(
    private val gameRepository: PlayerGameRepository,
    private val sessionManager: SessionManager,
    private val billingProvider: StoreBillingProvider? = null,
    private val receiptVerifier: ReceiptVerifier = StrictReceiptVerifier(),
    private val allowPreviewPurchase: Boolean = BuildConfig.ALLOW_PREVIEW_PURCHASE,
) {

    fun getProviderInfo(): Pair<StoreMarket, String> {
        if (billingProvider != null && billingProvider.isReady) {
            return billingProvider.market to billingProvider.displayLabel
        }
        return if (allowPreviewPurchase) {
            StoreMarket.PREVIEW to "پرداخت آزمایشی (فقط نسخه دیباگ — در نسخه انتشار غیرفعال)"
        } else {
            StoreMarket.BAZAAR to "پرداخت امن کافه‌بازار / مایکت"
        }
    }

    suspend fun purchasePack(activity: Activity?, pack: StorePackId): PurchaseOutcome {
        val session = sessionManager.getOrRenewSession()
        require(sessionManager.isSessionValid(session.sessionId)) {
            "نشست کاربری منقضی شده است."
        }

        val developerPayload = "aamoza:${pack.sku}:${session.sessionId}:${UUID.randomUUID()}"

        val receipt: NativeStoreReceipt = when {
            billingProvider != null && billingProvider.isReady -> {
                requireNotNull(activity) { "امکان باز کردن صفحه پرداخت بدون Activity وجود ندارد." }
                billingProvider.launchPurchase(activity, pack, developerPayload)
            }
            allowPreviewPurchase -> {
                NativeStoreReceipt(
                    market = StoreMarket.PREVIEW,
                    productId = pack,
                    developerPayload = developerPayload,
                    purchaseToken = "debug_preview_${UUID.randomUUID()}",
                    orderId = "dbg_${System.currentTimeMillis()}",
                    packageName = "ir.aamoza.wordgame",
                )
            }
            else -> {
                throw IllegalStateException("درگاه پرداخت فروشگاه در این نسخه فعال نیست و خرید آزمایشی مسدود شده است.")
            }
        }

        val verification = receiptVerifier.verifyReceipt(receipt)
        if (verification.isFailure) {
            throw verification.exceptionOrNull() ?: SecurityException("تایید رسید ناموفق بود.")
        }

        val uniqueReceiptKey = "iap:${receipt.market.name}:${receipt.purchaseToken}"
        val updatedSnapshot = gameRepository.creditVerifiedCoins(
            amount = pack.coins,
            reason = "iap_${receipt.market.name.lowercase()}",
            uniqueNonce = uniqueReceiptKey,
            scope = "purchase",
        )

        return PurchaseOutcome(
            pack = pack,
            market = receipt.market,
            awardedCoins = pack.coins,
            snapshot = updatedSnapshot,
            message = "خرید با موفقیت تایید شد (+${pack.coins} سکه).",
        )
    }
}
