package ir.aamoza.wordgame

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.aamoza.wordgame.ui.components.AamozaEmblem
import ir.aamoza.wordgame.ui.components.PersianPalaceBackdrop
import ir.aamoza.wordgame.ui.screens.ChapterMapScreen
import ir.aamoza.wordgame.ui.screens.GamePlayScreen
import ir.aamoza.wordgame.ui.screens.PauseModal
import ir.aamoza.wordgame.ui.screens.ProfileModal
import ir.aamoza.wordgame.ui.screens.SettingsModal
import ir.aamoza.wordgame.ui.screens.ShopModal
import ir.aamoza.wordgame.ui.screens.TitleScreen
import ir.aamoza.wordgame.ui.screens.VictoryModal
import ir.aamoza.wordgame.ui.screens.WeeklyRewardModal
import ir.aamoza.wordgame.ui.theme.AamozaTheme
import ir.aamoza.wordgame.ui.theme.ErrorBorder
import ir.aamoza.wordgame.ui.theme.WarmGoldText
import ir.aamoza.wordgame.ui.viewmodel.ActiveModal
import ir.aamoza.wordgame.ui.viewmodel.GameViewModel
import ir.aamoza.wordgame.ui.viewmodel.ScreenRoute

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels {
        GameViewModel.Factory((application as AamozaApplication).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            AamozaTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                BackHandler(
                    enabled = state.activeModal != ActiveModal.NONE || state.route != ScreenRoute.TITLE
                ) {
                    when {
                        state.activeModal != ActiveModal.NONE && state.activeModal != ActiveModal.VICTORY -> {
                            viewModel.closeModal()
                        }
                        state.route == ScreenRoute.PLAYING -> {
                            viewModel.openModal(ActiveModal.PAUSE)
                        }
                        state.route == ScreenRoute.CHAPTERS -> {
                            viewModel.goHome()
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    PersianPalaceBackdrop()

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding(),
                    ) {
                        when {
                            state.tamperMessage != null -> {
                                Column(
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                ) {
                                    AamozaEmblem(compact = true)
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = state.tamperMessage ?: "",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ErrorBorder,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(modifier = Modifier.height(20.dp))
                                    androidx.compose.material3.Button(onClick = viewModel::retryBootstrap) {
                                        Text(
                                            text = "تلاش دوباره",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }

                            state.isLoading -> {
                                Column(
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    AamozaEmblem(compact = true)
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = "در حال آماده‌سازی دنیای عاموزا...",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = WarmGoldText,
                                    )
                                }
                            }

                            state.route == ScreenRoute.TITLE -> {
                                TitleScreen(
                                    snapshot = state.snapshot,
                                    musicEnabled = state.audioSettings.musicEnabled,
                                    onToggleMusic = viewModel::toggleMusic,
                                    onStartContinue = {
                                        viewModel.startOrContinueLevel(state.snapshot.unlockedLevel)
                                    },
                                    onOpenChapters = viewModel::openChapters,
                                    onOpenWeekly = { viewModel.openModal(ActiveModal.WEEKLY) },
                                    onOpenShop = { viewModel.openModal(ActiveModal.SHOP) },
                                    onOpenProfile = { viewModel.openModal(ActiveModal.PROFILE) },
                                    onOpenSettings = { viewModel.openModal(ActiveModal.SETTINGS) },
                                )
                            }

                            state.route == ScreenRoute.CHAPTERS -> {
                                ChapterMapScreen(
                                    chapters = state.chapters,
                                    snapshot = state.snapshot,
                                    onSelectLevel = { lvlId ->
                                        viewModel.startOrContinueLevel(lvlId)
                                    },
                                    onBack = viewModel::goHome,
                                    onButtonClickSound = viewModel::playClickSound,
                                )
                            }

                            state.route == ScreenRoute.PLAYING -> {
                                GamePlayScreen(
                                    state = state,
                                    onPause = { viewModel.openModal(ActiveModal.PAUSE) },
                                    onOpenShop = { viewModel.openModal(ActiveModal.SHOP) },
                                    onSelectionChange = viewModel::onPreviewWordChanged,
                                    onLetterHit = viewModel::onLetterSelected,
                                    onSubmitWord = viewModel::onSubmitSwipedWord,
                                    onUseHint = viewModel::useHint,
                                    getWordMeaning = viewModel::getWordMeaning,
                                )
                            }
                        }
                    }

                    // Active Modal Overlays
                    when (state.activeModal) {
                        ActiveModal.VICTORY -> {
                            state.victorySummary?.let { summary ->
                                VictoryModal(
                                    summary = summary,
                                    adGatewayLabel = state.adGatewayInfo.second,
                                    statusMessage = state.modalMessage,
                                    adsRemainingToday = state.snapshot.adsRemainingToday,
                                    isRewardDoubled = state.levelRewardDoubled,
                                    onDoubleReward = { act ->
                                        viewModel.watchAdToDoubleReward(act, summary.earnedCoins)
                                    },
                                    onNextLevel = {
                                        viewModel.startOrContinueLevel(viewModel.getNextLevelId())
                                    },
                                    onBackHome = viewModel::goHome,
                                )
                            }
                        }

                        ActiveModal.PAUSE -> {
                            PauseModal(
                                onResume = viewModel::closeModal,
                                onRestart = viewModel::restartCurrentLevel,
                                onMap = viewModel::openChapters,
                                onSettings = { viewModel.openModal(ActiveModal.SETTINGS) },
                                onHome = viewModel::goHome,
                            )
                        }

                        ActiveModal.WEEKLY -> {
                            WeeklyRewardModal(
                                snapshot = state.snapshot,
                                todayDateKey = state.todayDateKey,
                                proverb = state.dailyProverb,
                                statusMessage = state.modalMessage,
                                onClaimWeekly = viewModel::claimWeeklyReward,
                                onClose = viewModel::closeModal,
                            )
                        }

                        ActiveModal.SHOP -> {
                            ShopModal(
                                snapshot = state.snapshot,
                                providerInfo = state.purchaseProviderInfo,
                                adGatewayInfo = state.adGatewayInfo,
                                statusMessage = state.modalMessage,
                                isAdLoading = state.isAdLoading,
                                onWatchRewardedAd = { act -> viewModel.watchRewardedAd(act) },
                                onBuyPack = { act, pack -> viewModel.purchasePack(act, pack) },
                                onClose = viewModel::closeModal,
                            )
                        }

                        ActiveModal.PROFILE -> {
                            ProfileModal(
                                snapshot = state.snapshot,
                                statusMessage = state.modalMessage,
                                onSaveName = viewModel::savePlayerName,
                                onClose = viewModel::closeModal,
                            )
                        }

                        ActiveModal.SETTINGS -> {
                            SettingsModal(
                                audioSettings = state.audioSettings,
                                onUpdateAudio = viewModel::updateAudioSettings,
                                onClose = viewModel::closeModal,
                            )
                        }

                        ActiveModal.NONE -> Unit
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.onHostPause()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onHostResume()
    }
}
