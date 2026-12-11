package ir.aamoza.wordgame.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.aamoza.wordgame.domain.engine.CrosswordLayoutEngine
import ir.aamoza.wordgame.domain.engine.PersianText
import ir.aamoza.wordgame.domain.model.CrosswordMode
import ir.aamoza.wordgame.ui.theme.DeepNavy
import ir.aamoza.wordgame.ui.theme.GoldAmber
import ir.aamoza.wordgame.ui.theme.NavyCard
import ir.aamoza.wordgame.ui.theme.ParchmentBottom
import ir.aamoza.wordgame.ui.theme.ParchmentTop
import ir.aamoza.wordgame.ui.theme.Turquoise
import ir.aamoza.wordgame.ui.theme.WarmGoldText
import kotlin.math.max

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnswerBoard(
    answers: List<String>,
    foundAnswers: List<String>,
    revealedLetters: Map<Int, Set<Int>>,
    recentlyFoundWord: String?,
    onSelectSolvedWord: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val foundNormSet = remember(foundAnswers) {
        foundAnswers.map { PersianText.normalizePersian(it) }.toSet()
    }
    val recentNorm = remember(recentlyFoundWord) {
        recentlyFoundWord?.let { PersianText.normalizePersian(it) }
    }
    val layout = remember(answers) { CrosswordLayoutEngine.buildCrosswordLayout(answers) }

    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(NavyCard.copy(alpha = 0.78f))
            .border(1.dp, GoldAmber.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        val availableWidth = maxWidth
        val (tileDp, fontSp, radiusDp) = remember(layout, answers, availableWidth) {
            val (baseTile, baseFont, baseRadius) = if (layout.mode == CrosswordMode.ROWS) {
                val maxLen = answers.maxOfOrNull { PersianText.splitPersianLetters(it).size } ?: 3
                if (answers.size >= 6 || maxLen >= 6) Triple(32.dp, 17.sp, 8.dp)
                else Triple(38.dp, 20.sp, 11.dp)
            } else {
                val maxDim = max(layout.cols, layout.rows)
                when {
                    layout.rows >= 7 || layout.cols >= 9 || maxDim >= 9 -> Triple(28.dp, 15.sp, 7.dp)
                    layout.rows >= 5 || layout.cols >= 7 -> Triple(32.dp, 17.sp, 9.dp)
                    layout.rows >= 4 || layout.cols >= 5 -> Triple(36.dp, 19.sp, 10.dp)
                    else -> Triple(40.dp, 21.sp, 11.dp)
                }
            }
            val effectiveCols = if (layout.mode == CrosswordMode.CROSSWORD) {
                layout.cols.coerceAtLeast(1)
            } else {
                answers.maxOfOrNull { PersianText.splitPersianLetters(it).size }?.coerceAtLeast(1) ?: 1
            }
            val gapsDp = 4.dp * (effectiveCols - 1).coerceAtLeast(0)
            val maxFitTile = ((availableWidth - gapsDp) / effectiveCols).coerceAtLeast(22.dp)
            val finalTile = minOf(baseTile, maxFitTile)
            val finalFont = if (finalTile < baseTile) (finalTile.value * 0.54f).sp else baseFont
            Triple(finalTile, finalFont, baseRadius)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
        if (layout.mode == CrosswordMode.CROSSWORD) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (r in 0 until layout.rows) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (c in 0 until layout.cols) {
                            val cell = layout.cellMap[r to c]
                            if (cell == null) {
                                Spacer(modifier = Modifier.size(tileDp))
                            } else {
                                val solvedList = cell.memberships.filter {
                                    foundNormSet.contains(PersianText.normalizePersian(it.word))
                                }
                                val isSolved = solvedList.isNotEmpty()
                                val isHintRevealed = !isSolved && cell.memberships.any { m ->
                                    revealedLetters[m.answerIndex]?.contains(m.charIndex) == true
                                }
                                val isJustFound = recentNorm != null && cell.memberships.any { m ->
                                    PersianText.normalizePersian(m.word) == recentNorm
                                }
                                AnswerTile(
                                    char = cell.displayLetter,
                                    isSolved = isSolved,
                                    isHintRevealed = isHintRevealed,
                                    isJustFound = isJustFound,
                                    tileSize = tileDp,
                                    fontSize = fontSp,
                                    cornerRadius = radiusDp,
                                    onClick = solvedList.firstOrNull()?.let { m ->
                                        { onSelectSolvedWord(m.word) }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (layout.unplacedWords.isNotEmpty()) {
                HorizontalDivider(color = Turquoise.copy(alpha = 0.25f))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    for (item in layout.unplacedWords) {
                        val letters = PersianText.splitPersianLetters(item.word)
                        val normWord = PersianText.normalizePersian(item.word)
                        val isSolved = foundNormSet.contains(normWord)
                        val revealed = revealedLetters[item.answerIndex].orEmpty()
                        val isJustFound = recentNorm == normWord

                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            letters.forEachIndexed { idx, ch ->
                                AnswerTile(
                                    char = ch,
                                    isSolved = isSolved,
                                    isHintRevealed = !isSolved && revealed.contains(idx),
                                    isJustFound = isJustFound,
                                    tileSize = tileDp,
                                    fontSize = fontSp,
                                    cornerRadius = radiusDp,
                                    onClick = if (isSolved) { { onSelectSolvedWord(item.word) } } else null,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val useTwoCols = answers.size >= 5
            FlowRow(
                maxItemsInEachRow = if (useTwoCols) 2 else 1,
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                answers.forEachIndexed { wordIdx, word ->
                    val letters = PersianText.splitPersianLetters(word)
                    val normWord = PersianText.normalizePersian(word)
                    val isSolved = foundNormSet.contains(normWord)
                    val revealed = revealedLetters[wordIdx].orEmpty()
                    val isJustFound = recentNorm == normWord

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        letters.forEachIndexed { idx, ch ->
                            AnswerTile(
                                char = ch,
                                isSolved = isSolved,
                                isHintRevealed = !isSolved && revealed.contains(idx),
                                isJustFound = isJustFound,
                                tileSize = tileDp,
                                fontSize = fontSp,
                                cornerRadius = radiusDp,
                                onClick = if (isSolved) { { onSelectSolvedWord(word) } } else null,
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun AnswerTile(
    char: String,
    isSolved: Boolean,
    isHintRevealed: Boolean,
    isJustFound: Boolean,
    tileSize: Dp,
    fontSize: TextUnit,
    cornerRadius: Dp,
    onClick: (() -> Unit)?,
) {
    val scale by animateFloatAsState(
        targetValue = if (isJustFound) 1.08f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "tilePop",
    )

    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = when {
        isSolved -> Brush.verticalGradient(listOf(Color(0xFFFFFBEA), ParchmentBottom))
        isHintRevealed -> Brush.verticalGradient(listOf(Color(0xFFFBE29A), WarmGoldText.copy(alpha = 0.85f)))
        else -> Brush.verticalGradient(listOf(Color(0xFF07162E), Color(0xFF07162E)))
    }
    val borderColor = when {
        isSolved || isHintRevealed -> GoldAmber
        else -> Turquoise.copy(alpha = 0.55f)
    }
    val textColor = when {
        isSolved -> Color(0xFF1A1206)
        isHintRevealed -> Color(0xFF4E2600)
        else -> Color.Transparent
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(tileSize)
            .scale(scale)
            .clip(shape)
            .background(bgBrush)
            .border(1.5.dp, borderColor, shape)
            .let { mod ->
                if (isSolved && onClick != null) mod.clickable(onClick = onClick) else mod
            },
    ) {
        if (isSolved || isHintRevealed) {
            Text(
                text = char,
                fontSize = fontSize,
                fontWeight = FontWeight.ExtraBold,
                color = textColor,
            )
        }
    }
}
