package ir.aamoza.wordgame.ui.viewmodel

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import ir.aamoza.wordgame.AppContainer
import ir.aamoza.wordgame.BuildConfig
import ir.aamoza.wordgame.data.repository.HintExecutionResult
import ir.aamoza.wordgame.data.repository.RewardedAdClaimOutcome
import ir.aamoza.wordgame.domain.engine.PersianText
import ir.aamoza.wordgame.domain.engine.WordEvaluator
import ir.aamoza.wordgame.domain.model.ActivePuzzleProgress
import ir.aamoza.wordgame.domain.model.AudioSettings
import ir.aamoza.wordgame.domain.model.ChapterDefinition
import ir.aamoza.wordgame.domain.model.DailyProverb
import ir.aamoza.wordgame.domain.model.GameEconomyConstants
import ir.aamoza.wordgame.domain.model.HintType
import ir.aamoza.wordgame.domain.model.LevelDefinition
import ir.aamoza.wordgame.domain.model.PlayerSnapshot
import ir.aamoza.wordgame.domain.model.StoreMarket
import ir.aamoza.wordgame.domain.model.StorePackId
import ir.aamoza.wordgame.domain.model.WordCheckOutcome
import ir.aamoza.wordgame.domain.model.WordMeaningInfo
import ir.aamoza.wordgame.security.TamperDetectedError
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class ScreenRoute { TITLE, CHAPTERS, PLAYING }

enum class ActiveModal { NONE, PAUSE, VICTORY, WEEKLY, SHOP, PROFILE, SETTINGS }

enum class FeedbackTone { SUCCESS, BONUS, ERROR, INFO }

data class FeedbackBanner(
    val text: String,
    val tone: FeedbackTone,
)

data class VictorySummary(
    val levelId: Int,
    val earnedCoins: Int,
    val stars: Int,
    val bonusCount: Int,
    val bestCombo: Int,
    val proverb: DailyProverb,
)

data class AamozaUiState(
    val isLoading: Boolean = true,
    val snapshot: PlayerSnapshot = PlayerSnapshot(),
    val audioSettings: AudioSettings = AudioSettings(),
    val chapters: List<ChapterDefinition> = emptyList(),
    val route: ScreenRoute = ScreenRoute.TITLE,
    val activeModal: ActiveModal = ActiveModal.NONE,
    val currentLevel: LevelDefinition? = null,
    val currentChapter: ChapterDefinition? = null,
    val todayDateKey: String = "",
    val dailyProverb: DailyProverb = DailyProverb("", "", ""),
    val wheelLetters: List<String> = emptyList(),
    val foundAnswers: List<String> = emptyList(),
    val foundBonusWords: List<String> = emptyList(),
    val revealedLetters: Map<Int, Set<Int>> = emptyMap(),
    val hintsUsed: Int = 0,
    val comboStreak: Int = 0,
    val bestCombo: Int = 0,
    val activePreviewWord: String = "",
    val recentlyFoundWord: String? = null,
    val feedback: FeedbackBanner? = null,
    val shakeErrorTick: Int = 0,
    val victorySummary: VictorySummary? = null,
    val modalMessage: String? = null,
    val isSubmittingComplete: Boolean = false,
    val isBusyHint: Boolean = false,
    val isAdLoading: Boolean = false,
    val levelRewardDoubled: Boolean = false,
    val purchaseProviderInfo: Pair<StoreMarket, String> = StoreMarket.BAZAAR to "",
    val adGatewayInfo: Pair<Boolean, String> = false to "",
    val tamperMessage: String? = null,
)

class GameViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(AamozaUiState())
    val uiState: StateFlow<AamozaUiState> = _uiState.asStateFlow()

    private var completionNonce: String = UUID.randomUUID().toString()

    init {
        viewModelScope.launch {
            container.prefsStore.audioSettingsFlow.collect { audio ->
                container.soundEngine.applySettings(audio)
                _uiState.update { it.copy(audioSettings = audio) }
            }
        }
        bootstrapGame()
    }

    private fun bootstrapGame() {
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isLoading = true, tamperMessage = null) }
                container.levelRepository.ensureLoaded()
                val snapshot = container.playerRepository.initializeOrLoadSnapshot()
                val dateKey = container.playerRepository.getTrustedDateKey()
                val level = container.levelRepository.getLevel(snapshot.unlockedLevel)
                val chapter = container.levelRepository.getChapterForLevel(level.id)
                val proverb = container.levelRepository.getDailyProverb(dateKey)

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        snapshot = snapshot,
                        chapters = container.levelRepository.getChapters(),
                        currentLevel = level,
                        currentChapter = chapter,
                        todayDateKey = dateKey,
                        dailyProverb = proverb,
                        purchaseProviderInfo = container.purchaseRepository.getProviderInfo(),
                        adGatewayInfo = container.rewardedAdRepository.getGatewayInfo(),
                    )
                }
                // Optional startup services: content is already loaded and the UI state
                // is final — their failure must never surface the load-error screen.
                runCatching { container.soundEngine.startBackgroundMusic() }
                runCatching { container.rewardedAdRepository.preloadAd() }
            } catch (err: TamperDetectedError) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        tamperMessage = err.message ?: "خطای یکپارچگی داده‌ها شناسایی شد.",
                    )
                }
            } catch (err: Throwable) {
                // Level/asset load failure or unexpected storage error: keep the game
                // recoverable instead of crashing — the player can retry bootstrap.
                // Version + technical cause (class + short message, no sensitive data)
                // are shown so a single player screenshot pins down the exact failure.
                val cause = err.cause ?: err
                val detail = (cause.message ?: "").take(90)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        tamperMessage = "بارگذاری فایل‌های بازی ناموفق بود. لطفاً دوباره تلاش کنید؛ اگر مشکل ادامه داشت، نسخه بازی را از مایکت به‌روزرسانی کنید." +
                            " (نسخه ${BuildConfig.VERSION_NAME} — کد خطا: ${cause.javaClass.simpleName}${if (detail.isNotBlank()) ": $detail" else ""})",
                    )
                }
            }
        }
    }

    /** Re-runs the startup sequence after a recoverable error screen. */
    fun retryBootstrap() {
        bootstrapGame()
    }

    fun startOrContinueLevel(levelId: Int) {
        viewModelScope.launch {
            container.soundEngine.playButtonClick()
            container.soundEngine.startBackgroundMusic()
            val today = container.playerRepository.getTrustedDateKey()
            val level = container.levelRepository.getLevel(levelId)
            val chapter = container.levelRepository.getChapterForLevel(level.id)
            val saved = container.playerRepository.loadSavedPuzzleState(level.id, false, "")

            completionNonce = UUID.randomUUID().toString()

            _uiState.update {
                it.copy(
                    route = ScreenRoute.PLAYING,
                    activeModal = ActiveModal.NONE,
                    currentLevel = level,
                    currentChapter = chapter,
                    dailyProverb = container.levelRepository.getDailyProverb(today),
                    wheelLetters = level.letters,
                    foundAnswers = saved?.foundAnswers ?: emptyList(),
                    foundBonusWords = saved?.foundBonusWords ?: emptyList(),
                    revealedLetters = saved?.revealedLetters ?: emptyMap(),
                    hintsUsed = saved?.hintsUsed ?: 0,
                    comboStreak = saved?.comboStreak ?: 0,
                    bestCombo = saved?.bestCombo ?: 0,
                    activePreviewWord = "",
                    recentlyFoundWord = null,
                    feedback = null,
                    victorySummary = null,
                    isSubmittingComplete = false,
                    levelRewardDoubled = false,
                )
            }
        }
    }

    fun restartCurrentLevel() {
        val state = _uiState.value
        val level = state.currentLevel ?: return
        viewModelScope.launch {
            container.soundEngine.playButtonClick()
            container.playerRepository.clearActivePuzzleState(level.id, false, "")
            completionNonce = UUID.randomUUID().toString()
            _uiState.update {
                it.copy(
                    activeModal = ActiveModal.NONE,
                    wheelLetters = level.letters,
                    foundAnswers = emptyList(),
                    foundBonusWords = emptyList(),
                    revealedLetters = emptyMap(),
                    hintsUsed = 0,
                    comboStreak = 0,
                    bestCombo = 0,
                    activePreviewWord = "",
                    recentlyFoundWord = null,
                    feedback = null,
                    isSubmittingComplete = false,
                )
            }
        }
    }

    fun openChapters() {
        container.soundEngine.playButtonClick()
        _uiState.update { it.copy(route = ScreenRoute.CHAPTERS, activeModal = ActiveModal.NONE) }
    }

    fun goHome() {
        container.soundEngine.playButtonClick()
        _uiState.update { it.copy(route = ScreenRoute.TITLE, activeModal = ActiveModal.NONE) }
    }

    fun openModal(modal: ActiveModal) {
        container.soundEngine.playButtonClick()
        _uiState.update { it.copy(activeModal = modal, modalMessage = null) }
    }

    fun closeModal() {
        container.soundEngine.playButtonClick()
        _uiState.update { it.copy(activeModal = ActiveModal.NONE, modalMessage = null) }
    }

    fun toggleMusic() {
        val current = _uiState.value.audioSettings
        updateAudioSettings(current.copy(musicEnabled = !current.musicEnabled))
    }

    fun updateAudioSettings(next: AudioSettings) {
        viewModelScope.launch {
            container.prefsStore.updateAudioSettings(next)
        }
    }

    fun onPreviewWordChanged(word: String) {
        _uiState.update { it.copy(activePreviewWord = word) }
    }

    fun onLetterSelected(stepIdx: Int) {
        container.soundEngine.playLetterSelect(stepIdx)
    }

    fun onSubmitSwipedWord(rawWord: String) {
        val state = _uiState.value
        val level = state.currentLevel ?: return
        if (state.isSubmittingComplete) return

        container.soundEngine.playWordConnect()
        val outcome = WordEvaluator.evaluateSwipedWord(
            level = level,
            rawWord = rawWord,
            foundAnswers = state.foundAnswers,
            foundBonusWords = state.foundBonusWords,
            lexiconByNormalized = container.levelRepository.getLexiconMap(),
        )

        when (outcome) {
            is WordCheckOutcome.Answer -> {
                val nextAnswers = state.foundAnswers + outcome.matchedWord
                val nextCombo = state.comboStreak + 1
                val nextBest = maxOf(state.bestCombo, nextCombo)
                container.soundEngine.playCorrectWord()

                val msg = if (nextCombo >= 2) {
                    "آفرین! «${outcome.matchedWord}» · کمبو ${PersianText.toPersianDigits(nextCombo)}×"
                } else {
                    "آفرین! «${outcome.matchedWord}» پیدا شد"
                }

                _uiState.update {
                    it.copy(
                        foundAnswers = nextAnswers,
                        comboStreak = nextCombo,
                        bestCombo = nextBest,
                        recentlyFoundWord = outcome.matchedWord,
                        activePreviewWord = "",
                    )
                }
                showTempFeedback(msg, FeedbackTone.SUCCESS)

                val progress = ActivePuzzleProgress(
                    levelId = level.id,
                    isDaily = false,
                    dailyDateKey = "",
                    foundAnswers = nextAnswers,
                    foundBonusWords = state.foundBonusWords,
                    revealedLetters = state.revealedLetters,
                    hintsUsed = state.hintsUsed,
                    comboStreak = nextCombo,
                    bestCombo = nextBest,
                )
                viewModelScope.launch {
                    container.playerRepository.saveActivePuzzleState(progress)
                    if (nextAnswers.size == level.answers.size) {
                        completeCurrentLevel(nextAnswers, state.foundBonusWords.size, state.hintsUsed, nextBest)
                    }
                }
            }

            is WordCheckOutcome.AlreadyFound -> {
                _uiState.update { it.copy(recentlyFoundWord = outcome.matchedWord, activePreviewWord = "") }
                showTempFeedback("واژه «${outcome.matchedWord}» قبلاً پیدا شده است", FeedbackTone.INFO)
            }

            is WordCheckOutcome.Bonus -> {
                val nextBonus = state.foundBonusWords + outcome.matchedWord
                val nextCombo = state.comboStreak + 1
                val nextBest = maxOf(state.bestCombo, nextCombo)
                container.soundEngine.playBonusWord()

                _uiState.update {
                    it.copy(
                        foundBonusWords = nextBonus,
                        comboStreak = nextCombo,
                        bestCombo = nextBest,
                        activePreviewWord = "",
                    )
                }

                viewModelScope.launch {
                    val progress = ActivePuzzleProgress(
                        levelId = level.id,
                        isDaily = false,
                        dailyDateKey = "",
                        foundAnswers = state.foundAnswers,
                        foundBonusWords = nextBonus,
                        revealedLetters = state.revealedLetters,
                        hintsUsed = state.hintsUsed,
                        comboStreak = nextCombo,
                        bestCombo = nextBest,
                    )
                    container.playerRepository.saveActivePuzzleState(progress)
                    runCatching {
                        container.playerRepository.grantBonusWord(
                            levelId = level.id,
                            word = outcome.matchedWord,
                            isDaily = false,
                            dailyDateKey = "",
                            currentBonusCountInLevel = state.foundBonusWords.size,
                        )
                    }.onSuccess { (awarded, snap) ->
                        _uiState.update { it.copy(snapshot = snap) }
                        val msg = if (awarded > 0) {
                            "واژه اضافی «${outcome.matchedWord}» (+${PersianText.toPersianDigits(awarded)} سکه)"
                        } else {
                            "واژه اضافی «${outcome.matchedWord}» ثبت شد"
                        }
                        showTempFeedback(msg, FeedbackTone.BONUS)
                    }
                }
            }

            is WordCheckOutcome.AlreadyBonus -> {
                _uiState.update { it.copy(activePreviewWord = "") }
                showTempFeedback("این واژه اضافی قبلاً ثبت شده است", FeedbackTone.INFO)
            }

            WordCheckOutcome.Invalid -> {
                container.soundEngine.playInvalidWord()
                _uiState.update {
                    it.copy(
                        comboStreak = 0,
                        activePreviewWord = "",
                        shakeErrorTick = it.shakeErrorTick + 1,
                    )
                }
                showTempFeedback("این واژه در جدول مرحله نیست", FeedbackTone.ERROR)
            }
        }
    }

    fun useHint(hintType: HintType) {
        val state = _uiState.value
        val level = state.currentLevel ?: return
        if (state.isBusyHint || state.isSubmittingComplete) return

        container.soundEngine.playButtonClick()
        if (state.snapshot.coins < hintType.cost) {
            showTempFeedback("سکه کافی ندارید! از فروشگاه سکه تهیه کنید", FeedbackTone.ERROR)
            _uiState.update { it.copy(activeModal = ActiveModal.SHOP) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusyHint = true) }
            try {
                when (
                    val res = container.playerRepository.useHint(
                        hintType = hintType,
                        levelId = level.id,
                        foundAnswers = state.foundAnswers,
                        revealedIndices = state.revealedLetters,
                        isDaily = false,
                        dailyDateKey = "",
                    )
                ) {
                    is HintExecutionResult.Shuffled -> {
                        container.soundEngine.playCoinReward()
                        _uiState.update {
                            it.copy(
                                snapshot = res.snapshot,
                                wheelLetters = it.wheelLetters.shuffled(),
                            )
                        }
                        showTempFeedback("چیدمان حروف مخلوط شد", FeedbackTone.INFO)
                    }

                    is HintExecutionResult.LetterRevealed -> {
                        container.soundEngine.playCoinReward()
                        val updatedMap = state.revealedLetters.toMutableMap()
                        val existing = updatedMap[res.answerIndex].orEmpty()
                        updatedMap[res.answerIndex] = existing + res.letterIndex
                        val nextHints = state.hintsUsed + 1

                        _uiState.update {
                            it.copy(
                                snapshot = res.snapshot,
                                revealedLetters = updatedMap,
                                hintsUsed = nextHints,
                            )
                        }
                        container.playerRepository.saveActivePuzzleState(
                            ActivePuzzleProgress(
                                levelId = level.id,
                                isDaily = false,
                                dailyDateKey = "",
                                foundAnswers = state.foundAnswers,
                                foundBonusWords = state.foundBonusWords,
                                revealedLetters = updatedMap,
                                hintsUsed = nextHints,
                                comboStreak = state.comboStreak,
                                bestCombo = state.bestCombo,
                            )
                        )
                        showTempFeedback("یک حرف «${res.letter}» آشکار شد", FeedbackTone.SUCCESS)
                    }

                    is HintExecutionResult.WordRevealed -> {
                        container.soundEngine.playCorrectWord()
                        val nextAnswers = if (state.foundAnswers.contains(res.word)) {
                            state.foundAnswers
                        } else {
                            state.foundAnswers + res.word
                        }
                        val nextHints = state.hintsUsed + 1
                        _uiState.update {
                            it.copy(
                                snapshot = res.snapshot,
                                foundAnswers = nextAnswers,
                                hintsUsed = nextHints,
                                recentlyFoundWord = res.word,
                            )
                        }
                        container.playerRepository.saveActivePuzzleState(
                            ActivePuzzleProgress(
                                levelId = level.id,
                                isDaily = false,
                                dailyDateKey = "",
                                foundAnswers = nextAnswers,
                                foundBonusWords = state.foundBonusWords,
                                revealedLetters = state.revealedLetters,
                                hintsUsed = nextHints,
                                comboStreak = state.comboStreak,
                                bestCombo = state.bestCombo,
                            )
                        )
                        showTempFeedback("واژه «${res.word}» آشکار شد", FeedbackTone.SUCCESS)
                        if (nextAnswers.size == level.answers.size) {
                            completeCurrentLevel(nextAnswers, state.foundBonusWords.size, nextHints, state.bestCombo)
                        }
                    }
                }
            } catch (err: Throwable) {
                showTempFeedback(err.message ?: "خطا در استفاده از راهنما", FeedbackTone.ERROR)
            } finally {
                _uiState.update { it.copy(isBusyHint = false) }
            }
        }
    }

    private suspend fun completeCurrentLevel(
        finalAnswers: List<String>,
        bonusCount: Int,
        hintsUsed: Int,
        bestCombo: Int,
    ) {
        val state = _uiState.value
        val level = state.currentLevel ?: return
        if (state.isSubmittingComplete) return

        _uiState.update { it.copy(isSubmittingComplete = true) }
        container.soundEngine.playLevelComplete()

        try {
            val res = container.playerRepository.completeLevel(
                levelId = level.id,
                foundAnswers = finalAnswers,
                hintsUsed = hintsUsed,
                isDaily = false,
                dailyDateKey = "",
                completionNonce = completionNonce,
            )
            delay(400L)
            _uiState.update {
                it.copy(
                    isSubmittingComplete = false,
                    snapshot = res.snapshot,
                    activeModal = ActiveModal.VICTORY,
                    victorySummary = VictorySummary(
                        levelId = level.id,
                        earnedCoins = res.earnedCoins,
                        stars = res.stars,
                        bonusCount = bonusCount,
                        bestCombo = bestCombo,
                        proverb = state.dailyProverb,
                    ),
                )
            }
        } catch (err: Throwable) {
            _uiState.update { it.copy(isSubmittingComplete = false) }
            showTempFeedback(err.message ?: "خطا در ثبت مرحله", FeedbackTone.ERROR)
        }
    }

    fun claimWeeklyReward() {
        viewModelScope.launch {
            runCatching {
                container.playerRepository.claimWeeklyReward()
            }.onSuccess { res ->
                container.soundEngine.playCoinReward()
                _uiState.update {
                    it.copy(
                        snapshot = res.snapshot,
                        modalMessage = "پاداش روز ${PersianText.toPersianDigits(res.dayNumber)} دریافت شد (+${PersianText.toPersianDigits(res.awardedCoins)} سکه)",
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(modalMessage = err.message ?: "خطا در دریافت پاداش") }
            }
        }
    }

    fun savePlayerName(name: String) {
        viewModelScope.launch {
            runCatching {
                container.playerRepository.updatePlayerName(name)
            }.onSuccess { snap ->
                _uiState.update { it.copy(snapshot = snap, modalMessage = "نام ذخیره شد") }
            }.onFailure { err ->
                _uiState.update { it.copy(modalMessage = err.message ?: "خطا در ذخیره نام") }
            }
        }
    }

    fun purchasePack(activity: Activity?, pack: StorePackId) {
        viewModelScope.launch {
            _uiState.update { it.copy(modalMessage = null) }
            runCatching {
                container.purchaseRepository.purchasePack(activity, pack)
            }.onSuccess { res ->
                container.soundEngine.playCoinReward()
                _uiState.update { it.copy(snapshot = res.snapshot, modalMessage = res.message) }
            }.onFailure { err ->
                _uiState.update { it.copy(modalMessage = err.message ?: "خرید ناموفق بود") }
            }
        }
    }

    fun watchRewardedAd(activity: Activity?) {
        if (activity == null) {
            _uiState.update { it.copy(modalMessage = "امکان باز کردن تبلیغ در این پنجره وجود ندارد.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(modalMessage = null, isAdLoading = true) }
            when (val outcome = container.rewardedAdRepository.requestAndShowRewardedAd(activity)) {
                is RewardedAdClaimOutcome.Granted -> {
                    container.soundEngine.playCoinReward()
                    _uiState.update {
                        it.copy(
                            snapshot = outcome.snapshot,
                            modalMessage = "+${PersianText.toPersianDigits(outcome.awardedCoins)} سکه جایزه به حساب شما اضافه شد!",
                        )
                    }
                }
                is RewardedAdClaimOutcome.Rejected -> {
                    _uiState.update { it.copy(modalMessage = outcome.message) }
                }
            }
            _uiState.update { it.copy(isAdLoading = false) }
        }
    }

    fun watchAdToDoubleReward(activity: Activity?, earnedCoins: Int) {
        if (activity == null) {
            _uiState.update { it.copy(modalMessage = "امکان باز کردن تبلیغ در این پنجره وجود ندارد.") }
            return
        }
        if (_uiState.value.levelRewardDoubled || earnedCoins <= 0) return
        viewModelScope.launch {
            _uiState.update { it.copy(modalMessage = null, isAdLoading = true) }
            when (val outcome = container.rewardedAdRepository.requestAndShowRewardedAd(activity, rewardOverride = earnedCoins)) {
                is RewardedAdClaimOutcome.Granted -> {
                    container.soundEngine.playCoinReward()
                    _uiState.update {
                        it.copy(
                            snapshot = outcome.snapshot,
                            levelRewardDoubled = true,
                            modalMessage = "جایزه مرحله دو برابر شد! (+${PersianText.toPersianDigits(outcome.awardedCoins)} سکه)",
                        )
                    }
                }
                is RewardedAdClaimOutcome.Rejected -> {
                    _uiState.update { it.copy(modalMessage = outcome.message) }
                }
            }
            _uiState.update { it.copy(isAdLoading = false) }
        }
    }

    fun getWordMeaning(word: String): WordMeaningInfo {
        return container.levelRepository.getWordMeaning(word, _uiState.value.currentLevel?.category)
    }

    fun getNextLevelId(): Int {
        val cur = _uiState.value.currentLevel?.id ?: 1
        return (cur + 1).coerceAtMost(GameEconomyConstants.TOTAL_LEVELS)
    }

    fun onHostPause() = container.soundEngine.onHostPause()
    fun onHostResume() = container.soundEngine.onHostResume()
    fun playClickSound() = container.soundEngine.playButtonClick()

    private fun showTempFeedback(text: String, tone: FeedbackTone) {
        _uiState.update { it.copy(feedback = FeedbackBanner(text, tone)) }
        viewModelScope.launch {
            delay(1800L)
            _uiState.update { cur ->
                if (cur.feedback?.text == text) cur.copy(feedback = null) else cur
            }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GameViewModel(container) as T
        }
    }
}
