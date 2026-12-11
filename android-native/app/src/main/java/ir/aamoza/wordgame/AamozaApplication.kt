package ir.aamoza.wordgame

import android.app.Application
import android.os.SystemClock
import android.provider.Settings
import ir.aamoza.wordgame.audio.AamozaSoundEngine
import ir.aamoza.wordgame.data.local.AamozaDatabase
import ir.aamoza.wordgame.data.local.AudioPreferencesStore
import ir.aamoza.wordgame.data.repository.PlayerGameRepository
import ir.aamoza.wordgame.data.repository.PurchaseRepository
import ir.aamoza.wordgame.data.repository.RewardedAdRepository
import ir.aamoza.wordgame.domain.engine.LevelRepository
import ir.aamoza.wordgame.security.AndroidKeystoreHmacProvider
import ir.aamoza.wordgame.security.HmacIntegrityGuard
import ir.aamoza.wordgame.security.SessionManager
import ir.aamoza.wordgame.security.TrustedClockGuard

class AppContainer(app: Application) {
    val database: AamozaDatabase = AamozaDatabase.getInstance(app)
    val prefsStore: AudioPreferencesStore = AudioPreferencesStore(app)
    val levelRepository: LevelRepository = LevelRepository(app)

    val hmacGuard: HmacIntegrityGuard = HmacIntegrityGuard(AndroidKeystoreHmacProvider())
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
        // Note: When integrating Adivery SDK later, call:
        // Adivery.configure(this, "YOUR_ADIVERY_APP_ID")
    }
}
