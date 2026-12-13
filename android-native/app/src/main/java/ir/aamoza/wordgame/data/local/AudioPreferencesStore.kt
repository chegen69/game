package ir.aamoza.wordgame.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ir.aamoza.wordgame.domain.model.AudioSettings
import ir.aamoza.wordgame.security.ClockAnchor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.map

private val Context.aamozaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aamoza_prefs",
    // Corrupted prefs file (bad shutdown/storage) must never wedge startup: start clean.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class AudioPreferencesStore(private val context: Context) {

    private object Keys {
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        val SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")

        val CLK_ANCHOR_WALL = longPreferencesKey("clk_anchor_wall")
        val CLK_ANCHOR_ELAPSED = longPreferencesKey("clk_anchor_elapsed")
        val CLK_HIGHEST_WALL = longPreferencesKey("clk_highest_wall")
        val CLK_BOOT_COUNT = intPreferencesKey("clk_boot_count")
        val CLK_SIGNATURE = stringPreferencesKey("clk_signature")

        val HMAC_FALLBACK_SECRET = stringPreferencesKey("hmac_fallback_secret")
    }

    val audioSettingsFlow: Flow<AudioSettings> = context.aamozaDataStore.data.map { prefs ->
        AudioSettings(
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
            musicVolume = (prefs[Keys.MUSIC_VOLUME] ?: 0.38f).coerceIn(0f, 1f),
            sfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
            sfxVolume = (prefs[Keys.SFX_VOLUME] ?: 0.70f).coerceIn(0f, 1f),
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
        )
    }

    suspend fun getAudioSettingsOnce(): AudioSettings = audioSettingsFlow.first()

    suspend fun updateAudioSettings(settings: AudioSettings) {
        context.aamozaDataStore.edit { prefs ->
            prefs[Keys.MUSIC_ENABLED] = settings.musicEnabled
            prefs[Keys.MUSIC_VOLUME] = settings.musicVolume.coerceIn(0f, 1f)
            prefs[Keys.SFX_ENABLED] = settings.sfxEnabled
            prefs[Keys.SFX_VOLUME] = settings.sfxVolume.coerceIn(0f, 1f)
            prefs[Keys.HAPTICS_ENABLED] = settings.hapticsEnabled
        }
    }

    /** Survivable clock-anchor read: any storage hiccup yields null (fresh anchor) instead of wedging bootstrap. */
    suspend fun getClockAnchor(): ClockAnchor? {
        val prefs = runCatching { context.aamozaDataStore.data.first() }.getOrNull() ?: return null
        val w = prefs[Keys.CLK_ANCHOR_WALL] ?: return null
        val e = prefs[Keys.CLK_ANCHOR_ELAPSED] ?: return null
        val h = prefs[Keys.CLK_HIGHEST_WALL] ?: return null
        val boot = prefs[Keys.CLK_BOOT_COUNT] ?: -1
        val sig = prefs[Keys.CLK_SIGNATURE] ?: return null
        return ClockAnchor(w, e, h, boot, sig)
    }

    suspend fun saveClockAnchor(anchor: ClockAnchor) {
        runCatching {
            context.aamozaDataStore.edit { prefs ->
                prefs[Keys.CLK_ANCHOR_WALL] = anchor.anchorWallMs
                prefs[Keys.CLK_ANCHOR_ELAPSED] = anchor.anchorElapsedMs
                prefs[Keys.CLK_HIGHEST_WALL] = anchor.highestTrustedWallMs
                prefs[Keys.CLK_BOOT_COUNT] = anchor.bootCount
                prefs[Keys.CLK_SIGNATURE] = anchor.signature
            }
        }
    }

    /**
     * Software HMAC fallback used only when AndroidKeyStore is unavailable on the
     * device. The secret is generated once and persisted so signatures remain
     * stable across runs; if even DataStore fails, a fresh secret is returned and
     * the integrity layer recovers to a safe state instead of blocking startup.
     */
    suspend fun getOrCreateHmacFallbackSecret(): ByteArray {
        val existing = runCatching {
            context.aamozaDataStore.data.first()[Keys.HMAC_FALLBACK_SECRET]
        }.getOrNull()
        if (existing != null) {
            val decoded = runCatching { android.util.Base64.decode(existing, android.util.Base64.NO_WRAP) }
                .getOrNull()
            if (decoded != null && decoded.size == 32) return decoded
        }
        val fresh = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }
        runCatching {
            context.aamozaDataStore.edit { prefs ->
                prefs[Keys.HMAC_FALLBACK_SECRET] =
                    android.util.Base64.encodeToString(fresh, android.util.Base64.NO_WRAP)
            }
        }
        return fresh
    }

    /**
     * Blocking variant for non-suspend call sites (HmacKeyProvider). Only ever
     * reached from background dispatchers and only when AndroidKeyStore failed.
     */
    fun getOrCreateHmacFallbackSecretBlocking(): ByteArray =
        kotlinx.coroutines.runBlocking { getOrCreateHmacFallbackSecret() }
}
