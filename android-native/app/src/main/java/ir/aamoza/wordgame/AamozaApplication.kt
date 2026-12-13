package ir.aamoza.wordgame

import android.app.Application
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import ir.aamoza.wordgame.audio.AamozaSoundEngine
import ir.aamoza.wordgame.data.local.AamozaDatabase
import ir.aamoza.wordgame.data.local.AudioPreferencesStore
import ir.aamoza.wordgame.data.repository.PlayerGameRepository
import ir.aamoza.wordgame.data.repository.PurchaseRepository
import ir.aamoza.wordgame.data.repository.RewardedAdRepository
import ir.aamoza.wordgame.data.repository.TapsellRuntime
import ir.aamoza.wordgame.domain.engine.LevelRepository
import ir.aamoza.wordgame.security.AndroidKeystoreHmacProvider
import ir.aamoza.wordgame.security.HmacIntegrityGuard
import ir.aamoza.wordgame.security.ResilientHmacKeyProvider
import ir.aamoza.wordgame.security.SessionManager
import ir.aamoza.wordgame.security.TrustedClockGuard
import ir.tapsell.plus.TapsellPlus
import ir.tapsell.plus.TapsellPlusInitListener
import ir.tapsell.plus.model.AdNetworkError
import ir.tapsell.plus.model.AdNetworks

class AppContainer(app: Application) {
    val database: AamozaDatabase = AamozaDatabase.getInstance(app)
    val prefsStore: AudioPreferencesStore = AudioPreferencesStore(app)
    val levelRepository: LevelRepository = LevelRepository(app)

    val hmacGuard: HmacIntegrityGuard = HmacIntegrityGuard(
        ResilientHmacKeyProvider(
            primary = AndroidKeystoreHmacProvider(),
            // Software fallback (persisted once) keeps startup alive when the
            // device's AndroidKeyStore misbehaves — integrity recovers to a safe state.
            fallbackSecretProvider = { prefsStore.getOrCreateHmacFallbackSecretBlocking() },
        ),
    )
    val sessionManager: SessionManager = SessionManager(
        elapsedProvider = { SystemClock.elapsedRealtime() },
        wallProvider = { System.currentTimeMillis() },
    )
    val clockGuard: TrustedClockGuard = TrustedClockGuard(
        integrityGuard = hmacGuard,
        wallProvider = { System.currentTimeMillis() },
        elapsedProvider = { SystemClock.elapsedRealtime() },
        bootCountProvider = {
            runCatching {
                Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, -1)
            }.getOrDefault(-1)
        },
    )

    val playerRepository: PlayerGameRepository = PlayerGameRepository(
        appContext = app.applicationContext,
        db = database,
        prefsStore = prefsStore,
        levelRepository = levelRepository,
        integrityGuard = hmacGuard,
        clockGuard = clockGuard,
        sessionManager = sessionManager,
    )

    val purchaseRepository: PurchaseRepository = PurchaseRepository(
        gameRepository = playerRepository,
        sessionManager = sessionManager,
    )

    val rewardedAdRepository: RewardedAdRepository = RewardedAdRepository(
        gameRepository = playerRepository,
        sessionManager = sessionManager,
    )

    val soundEngine: AamozaSoundEngine = AamozaSoundEngine(app)
}

class AamozaApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        TapsellRuntime.markInitialized(false)
        TapsellPlus.initialize(
            this,
            BuildConfig.TAPSELL_APP_KEY,
            object : TapsellPlusInitListener {
                override fun onInitializeSuccess(adNetworks: AdNetworks) {
                    TapsellRuntime.markInitialized(true)
                    // Neutral tag, no network details — sensitive/verbose logs are stripped
                    // from release builds by R8 (see proguard-rules.pro).
                    Log.i("AamozaAds", "ad service ready")
                }

                override fun onInitializeFailed(adNetwork: AdNetworks, error: AdNetworkError) {
                    TapsellRuntime.markInitialized(false)
                    Log.i("AamozaAds", "ad service unavailable")
                }
            }
        )
    }
}
