package ir.aamoza.wordgame.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import ir.aamoza.wordgame.domain.engine.PersianText
import ir.aamoza.wordgame.domain.model.HintType
import ir.aamoza.wordgame.domain.model.WordMeaningInfo
import ir.aamoza.wordgame.ui.components.AnswerBoard
import ir.aamoza.wordgame.ui.components.CoinIcon
import ir.aamoza.wordgame.ui.components.LetterWheel
import ir.aamoza.wordgame.ui.theme.DeepNavy
import ir.aamoza.wordgame.ui.theme.DeepTeal
import ir.aamoza.wordgame.ui.theme.EmeraldDeep
import ir.aamoza.wordgame.ui.theme.ErrorBorder
import ir.aamoza.wordgame.ui.theme.ErrorCrimson
import ir.aamoza.wordgame.ui.theme.GoldAmber
import ir.aamoza.wordgame.ui.theme.GoldBright
import ir.aamoza.wordgame.ui.theme.IvoryText
import ir.aamoza.wordgame.ui.theme.MintCyan
import ir.aamoza.wordgame.ui.theme.MutedSlate
import ir.aamoza.wordgame.ui.theme.NavyBorder
import ir.aamoza.wordgame.ui.theme.NavyCard
import ir.aamoza.wordgame.ui.theme.SlateText
import ir.aamoza.wordgame.ui.theme.SoftAqua
import ir.aamoza.wordgame.ui.theme.Turquoise
import ir.aamoza.wordgame.ui.theme.WarmGoldText
import ir.aamoza.wordgame.ui.viewmodel.AamozaUiState
import ir.aamoza.wordgame.ui.viewmodel.FeedbackTone
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GamePlayScreen(
    state: AamozaUiState,
    onPause: () -> Unit,
    onOpenShop: () -> Unit,
    onSelectionChange: (String) -> Unit,
    onLetterHit: (Int) -> Unit,
    onSubmitWord: (String) -> Unit,
    onUseHint: (HintType) -> Unit,
    getWordMeaning: (String) -> WordMeaningInfo,
    modifier: Modifier = Modifier,
) {
    val level = state.currentLevel ?: return
    val chapter = state.currentChapter

    var showDrawer by remember { mutableStateOf(false) }
    var drawerTabMeanings by remember { mutableStateOf(false) }
    var selectedWordForMeaning by remember { mutableStateOf<String?>(null) }

    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(state.shakeErrorTick) {
        if (state.shakeErrorTick > 0) {
            val steps = listOf(-14f, 14f, -10f, 10f, -6f, 6f, 0f)
            for (target in steps) {
                shakeOffset.animateTo(target, animationSpec = tween(42))
            }
        }
    }

    val progressFraction = (state.foundAnswers.size.toFloat() / level.answers.size.coerceAtLeast(1).toFloat())
        .coerceIn(0f, 1f)

    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        // Top HUD
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(DeepTeal)
                    .border(2.dp, GoldAmber, RoundedCornerShape(14.dp))
                    .clickable(onClick = onPause),
            ) {
                Icon(Icons.Default.Pause, contentDescription = "مکث بازی", tint = IvoryText)
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
            ) {
                Text(
                    text = if (state.isDailyChallenge) "چالش روزانه" else "مرحله ${PersianText.toPersianDigits(level.id)}",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = IvoryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (state.isDailyChallenge) {
                        "پاداش ویژه ۶۵ سکه"
                    } else {
                        "${chapter?.title ?: ""} · ${level.difficulty}"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = SoftAqua,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(NavyCard.copy(alpha = 0.9f))
                    .border(2.dp, GoldAmber, RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenShop)
                    .padding(horizontal = 12.dp),
            ) {
                CoinIcon(size = 20.dp)
                Text(
                    text = PersianText.toPersianDigits(state.snapshot.coins),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    color = GoldBright,
                )
            }
        }

        // Progress bar + AnswerBoard
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            ) {
                Text(
                    text = "${PersianText.toPersianDigits(state.foundAnswers.size)} از ${PersianText.toPersianDigits(level.answers.size)} واژه",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MintCyan,
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(NavyCard)
                        .border(1.dp, Turquoise.copy(alpha = 0.4f), RoundedCornerShape(50)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progressFraction)
                            .background(Brush.horizontalGradient(listOf(Color(0xFFFBBF24), Color(0xFF2DD4BF))))
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(NavyCard.copy(alpha = 0.75f))
                        .border(1.dp, GoldAmber.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .clickable {
                            selectedWordForMeaning = null
                            drawerTabMeanings = state.foundAnswers.isNotEmpty()
                            showDrawer = true
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.MenuBook,
                        contentDescription = "فرهنگ واژه‌ها و کلمات اضافی",
                        tint = MintCyan,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = PersianText.toPersianDigits(state.foundBonusWords.size),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = WarmGoldText,
                    )
                }
            }

            AnswerBoard(
                answers = level.answers,
                foundAnswers = state.foundAnswers,
                revealedLetters = state.revealedLetters,
                recentlyFoundWord = state.recentlyFoundWord,
                onSelectSolvedWord = { word ->
                    selectedWordForMeaning = word
                    drawerTabMeanings = true
                    showDrawer = true
                },
            )
        }

        // Live Word Preview / Feedback Strip
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp),
        ) {
            val fb = state.feedback
            when {
                state.activePreviewWord.isNotEmpty() -> {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.verticalGradient(listOf(GoldBright, Color(0xFFD97706))))
                            .border(2.dp, Color(0xFFFFFBEB), RoundedCornerShape(14.dp))
                            .padding(horizontal = 20.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = state.activePreviewWord,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Black,
                            color = NavyCard,
                        )
                    }
                }

                fb != null -> {
                    val (bgCol, textCol, borderCol) = when (fb.tone) {
                        FeedbackTone.SUCCESS -> Triple(Color(0xFF16A34A), Color.White, Color(0xFF86EFAC))
                        FeedbackTone.BONUS -> Triple(DeepTeal, Color(0xFFFEF08A), Color(0xFF2DD4BF))
                        FeedbackTone.ERROR -> Triple(ErrorCrimson.copy(alpha = 0.95f), Color(0xFFFEE2E2), ErrorBorder)
                        FeedbackTone.INFO -> Triple(NavyCard.copy(alpha = 0.95f), WarmGoldText, GoldAmber.copy(alpha = 0.6f))
                    }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                            .clip(RoundedCornerShape(14.dp))
                            .background(bgCol)
                            .border(1.dp, borderCol, RoundedCornerShape(14.dp))
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = fb.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = textCol,
                        )
                    }
                }

                else -> {
                    Text(
                        text = "انگشت خود را روی حروف بکشید تا واژه بسازید",
                        fontSize = 12.sp,
                        color = MutedSlate,
                    )
                }
            }
        }

        // Lower Letter Wheel & 3 Hints
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            LetterWheel(
                letters = state.wheelLetters,
                disabled = state.isSubmittingComplete,
                onSelectionChange = onSelectionChange,
                onLetterHit = onLetterHit,
                onSubmitWord = onSubmitWord,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                HintControlButton(
                    icon = Icons.Default.Lightbulb,
                    iconTint = Color(0xFFFBBF24),
                    title = "یک حرف",
                    costText = "${PersianText.toPersianDigits(HintType.LETTER.cost)} سکه",
                    costColor = GoldBright,
                    topColor = Color(0xFF134E6F),
                    bottomColor = Color(0xFF0B2948),
                    borderColor = GoldAmber.copy(alpha = 0.8f),
                    enabled = !state.isBusyHint,
                    onClick = { onUseHint(HintType.LETTER) },
                    modifier = Modifier.weight(1f),
                )

                HintControlButton(
                    icon = Icons.Default.Shuffle,
                    iconTint = MintCyan,
                    title = "چیدمان",
                    costText = "${PersianText.toPersianDigits(HintType.SHUFFLE.cost)} سکه",
                    costColor = SoftAqua,
                    topColor = DeepTeal,
                    bottomColor = Color(0xFF083344),
                    borderColor = Color(0xFF2DD4BF).copy(alpha = 0.7f),
                    enabled = !state.isBusyHint,
                    onClick = { onUseHint(HintType.SHUFFLE) },
                    modifier = Modifier.weight(1f),
                )

                HintControlButton(
                    icon = Icons.Default.AutoFixHigh,
                    iconTint = Color(0xFFFBBF24),
                    title = "یک کلمه",
                    costText = "${PersianText.toPersianDigits(HintType.WORD.cost)} سکه",
                    costColor = GoldBright,
                    topColor = Color(0xFF134E6F),
                    bottomColor = Color(0xFF0B2948),
                    borderColor = GoldAmber.copy(alpha = 0.8f),
                    enabled = !state.isBusyHint,
                    onClick = { onUseHint(HintType.WORD) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    // Word Meanings & Bonus Drawer Dialog
    if (showDrawer) {
        Dialog(onDismissRequest = { showDrawer = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(NavyCard)
                    .border(2.dp, GoldAmber, RoundedCornerShape(24.dp))
                    .padding(18.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.MenuBook, contentDescription = null, tint = Color(0xFF2DD4BF))
                        Text(
                            text = "فرهنگ واژه‌های مرحله",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = GoldBright,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(NavyBorder)
                            .clickable { showDrawer = false }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text("بستن", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }

                // Segmented tabs
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(DeepNavy)
                        .padding(4.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (drawerTabMeanings) Turquoise else Color.Transparent)
                            .clickable { drawerTabMeanings = true },
                    ) {
                        Text(
                            text = "معنی واژه‌ها (${PersianText.toPersianDigits(state.foundAnswers.size)})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (drawerTabMeanings) DeepNavy else SlateText,
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (!drawerTabMeanings) GoldAmber else Color.Transparent)
                            .clickable { drawerTabMeanings = false },
                    ) {
                        Text(
                            text = "واژه‌های اضافی (${PersianText.toPersianDigits(state.foundBonusWords.size)})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (!drawerTabMeanings) DeepNavy else SlateText,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (drawerTabMeanings) {
                    val words = remember(selectedWordForMeaning, state.foundAnswers) {
                        buildList {
                            selectedWordForMeaning?.let { add(it) }
                            addAll(state.foundAnswers)
                        }.distinct()
                    }
                    if (words.isEmpty()) {
                        Text(
                            text = "پس از پیدا کردن هر واژه، روی آن در جدول بزنید تا معنی و توضیحات فارسی آن نمایش داده شود.",
                            fontSize = 13.sp,
                            color = SlateText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                        )
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            words.forEach { w ->
                                val info = getWordMeaning(w)
                                val isFocused = w == selectedWordForMeaning
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isFocused) Color(0xFF0E4D64) else DeepNavy.copy(alpha = 0.85f))
                                        .border(
                                            1.dp,
                                            if (isFocused) Color(0xFFFBBF24) else Turquoise.copy(alpha = 0.4f),
                                            RoundedCornerShape(14.dp),
                                        )
                                        .padding(12.dp),
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = info.word,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Black,
                                            color = GoldBright,
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(DeepTeal)
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = info.categoryLabel,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = SoftAqua,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(text = info.meaning, fontSize = 12.sp, color = Color(0xFFE2E8F0))
                                }
                            }
                        }
                    }
                } else {
                    if (state.foundBonusWords.isEmpty()) {
                        Text(
                            text = "هر واژه معتبر فارسی دیگری که با این حروف بسازید، اینجا ذخیره می‌شود و ۳ سکه جایزه دارد!",
                            fontSize = 13.sp,
                            color = SlateText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                        )
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                state.foundBonusWords.forEach { w ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(DeepTeal)
                                            .border(1.dp, Color(0xFF2DD4BF).copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                            .clickable {
                                                selectedWordForMeaning = w
                                                drawerTabMeanings = true
                                            }
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = w,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IvoryText,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "برای مشاهده معنی، روی هر واژه ضربه بزنید.",
                                fontSize = 11.sp,
                                color = MutedSlate,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HintControlButton(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    costText: String,
    costColor: Color,
    topColor: Color,
    bottomColor: Color,
    borderColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(2.dp, borderColor, RoundedCornerShape(14.dp))
            .alpha(if (enabled) 1f else 0.5f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.size(6.dp))
        Column {
            Text(text = title, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = IvoryText)
            Text(text = costText, fontSize = 10.sp, color = costColor)
        }
    }
}
