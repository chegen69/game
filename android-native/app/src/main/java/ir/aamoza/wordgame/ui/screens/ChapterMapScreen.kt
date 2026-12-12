package ir.aamoza.wordgame.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.aamoza.wordgame.domain.engine.PersianText
import ir.aamoza.wordgame.domain.model.ChapterDefinition
import ir.aamoza.wordgame.domain.model.GameEconomyConstants
import ir.aamoza.wordgame.domain.model.PlayerSnapshot
import ir.aamoza.wordgame.domain.model.WordCategory
import ir.aamoza.wordgame.ui.theme.DeepNavy
import ir.aamoza.wordgame.ui.theme.DeepTeal
import ir.aamoza.wordgame.ui.theme.EmeraldBright
import ir.aamoza.wordgame.ui.theme.EmeraldDeep
import ir.aamoza.wordgame.ui.theme.GoldAmber
import ir.aamoza.wordgame.ui.theme.GoldBright
import ir.aamoza.wordgame.ui.theme.GoldCream
import ir.aamoza.wordgame.ui.theme.IvoryText
import ir.aamoza.wordgame.ui.theme.MidnightBlue
import ir.aamoza.wordgame.ui.theme.MutedSlate
import ir.aamoza.wordgame.ui.theme.NavyBorder
import ir.aamoza.wordgame.ui.theme.NavyCard
import ir.aamoza.wordgame.ui.theme.ParchmentBottom
import ir.aamoza.wordgame.ui.theme.ParchmentTop
import ir.aamoza.wordgame.ui.theme.SlateText
import ir.aamoza.wordgame.ui.theme.SoftAqua
import ir.aamoza.wordgame.ui.theme.Turquoise
import ir.aamoza.wordgame.ui.theme.WarmGoldText
import kotlin.math.ceil

private const val LEVELS_PER_PAGE = 25

@Composable
fun ChapterMapScreen(
    chapters: List<ChapterDefinition>,
    snapshot: PlayerSnapshot,
    onSelectLevel: (Int) -> Unit,
    onBack: () -> Unit,
    onButtonClickSound: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedChapter by remember { mutableStateOf<ChapterDefinition?>(null) }
    var pageIndex by remember { mutableIntStateOf(0) }

    BackHandler(enabled = selectedChapter != null) {
        selectedChapter = null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        // Header
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(DeepTeal)
                    .border(2.dp, GoldAmber, RoundedCornerShape(14.dp))
                    .clickable {
                        onButtonClickSound()
                        if (selectedChapter != null) {
                            selectedChapter = null
                        } else {
                            onBack()
                        }
                    },
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "بازگشت",
                    tint = IvoryText,
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = selectedChapter?.title ?: "انتخاب فصل و نقشه",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    color = IvoryText,
                )
                Text(
                    text = selectedChapter?.let {
                        "مراحل ${PersianText.toPersianDigits(it.startLevel)} تا ${PersianText.toPersianDigits(it.endLevel)}"
                    } ?: "${PersianText.toPersianDigits(GameEconomyConstants.TOTAL_LEVELS)} مرحله ماجراجویی",
                    fontSize = 12.sp,
                    color = SoftAqua,
                )
            }

            Spacer(modifier = Modifier.size(44.dp))
        }

        val currentChapter = selectedChapter
        if (currentChapter == null) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(chapters, key = { it.id }) { ch ->
                    val isUnlocked = snapshot.unlockedLevel >= ch.startLevel
                    val completedInChapter = (minOf(snapshot.unlockedLevel - 1, ch.endLevel) - ch.startLevel + 1)
                        .coerceAtLeast(0)
                    val totalInChapter = ch.endLevel - ch.startLevel + 1

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (isUnlocked) {
                                    Brush.horizontalGradient(listOf(NavyCard.copy(alpha = 0.95f), MidnightBlue.copy(alpha = 0.95f)))
                                } else {
                                    Brush.horizontalGradient(listOf(NavyCard.copy(alpha = 0.72f), NavyCard.copy(alpha = 0.72f)))
                                }
                            )
                            .border(
                                2.dp,
                                if (isUnlocked) GoldAmber.copy(alpha = 0.8f) else Color(0xFF334155),
                                RoundedCornerShape(18.dp),
                            )
                            .alpha(if (isUnlocked) 1f else 0.85f)
                            .clickable {
                                onButtonClickSound()
                                selectedChapter = ch
                                val clamped = snapshot.unlockedLevel.coerceIn(ch.startLevel, ch.endLevel)
                                pageIndex = (clamped - ch.startLevel) / LEVELS_PER_PAGE
                            }
                            .padding(14.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(DeepNavy)
                                .border(1.dp, Turquoise.copy(alpha = 0.6f), RoundedCornerShape(16.dp)),
                        ) {
                            if (isUnlocked) {
                                ChapterCategoryIcon(ch.category)
                            } else {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = MutedSlate)
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = ch.title,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = IvoryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${PersianText.toPersianDigits(completedInChapter)} / ${PersianText.toPersianDigits(totalInChapter)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = GoldBright,
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = ch.subtitle,
                                fontSize = 12.sp,
                                color = SlateText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        } else {
            val totalInChapter = currentChapter.endLevel - currentChapter.startLevel + 1
            val totalPages = ceil(totalInChapter / LEVELS_PER_PAGE.toDouble()).toInt().coerceAtLeast(1)
            val startOffset = pageIndex * LEVELS_PER_PAGE
            val startId = currentChapter.startLevel + startOffset
            val count = minOf(LEVELS_PER_PAGE, totalInChapter - startOffset)
            val levelIds = remember(currentChapter.id, pageIndex) {
                List(count) { i -> startId + i }
            }

            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(levelIds, key = { it }) { lvlId ->
                        val unlocked = lvlId <= snapshot.unlockedLevel
                        val isCurrent = lvlId == snapshot.unlockedLevel
                        val stars = snapshot.levelStars[lvlId] ?: 0

                        val bg = when {
                            isCurrent -> Brush.verticalGradient(listOf(EmeraldBright, EmeraldDeep))
                            unlocked -> Brush.verticalGradient(listOf(ParchmentTop, ParchmentBottom))
                            else -> Brush.verticalGradient(listOf(NavyCard.copy(alpha = 0.8f), NavyCard.copy(alpha = 0.8f)))
                        }
                        val borderCol = when {
                            isCurrent -> GoldCream
                            unlocked -> Color(0xFFD97706)
                            else -> NavyBorder
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(bg)
                                .border(2.dp, borderCol, RoundedCornerShape(16.dp))
                                .clickable(enabled = unlocked) {
                                    onButtonClickSound()
                                    onSelectLevel(lvlId)
                                },
                        ) {
                            if (unlocked) {
                                Text(
                                    text = PersianText.toPersianDigits(lvlId),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (isCurrent) Color.White else NavyCard,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.padding(top = 2.dp),
                                ) {
                                    for (s in 1..3) {
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = null,
                                            tint = when {
                                                s <= stars -> GoldAmber
                                                isCurrent -> Color.White.copy(alpha = 0.4f)
                                                else -> MutedSlate.copy(alpha = 0.5f)
                                            },
                                            modifier = Modifier.size(11.dp),
                                        )
                                    }
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = MutedSlate,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = PersianText.toPersianDigits(lvlId),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MutedSlate,
                                )
                            }
                        }
                    }
                }

                if (totalPages > 1) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NavyCard)
                                .border(1.dp, Turquoise.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                .alpha(if (pageIndex > 0) 1f else 0.4f)
                                .clickable(enabled = pageIndex > 0) {
                                    onButtonClickSound()
                                    pageIndex = (pageIndex - 1).coerceAtLeast(0)
                                }
                                .padding(horizontal = 12.dp),
                        ) {
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = IvoryText, modifier = Modifier.size(16.dp))
                            Text("صفحه قبل", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = IvoryText)
                        }

                        Text(
                            text = "صفحه ${PersianText.toPersianDigits(pageIndex + 1)} از ${PersianText.toPersianDigits(totalPages)}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = WarmGoldText,
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NavyCard)
                                .border(1.dp, Turquoise.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                .alpha(if (pageIndex < totalPages - 1) 1f else 0.4f)
                                .clickable(enabled = pageIndex < totalPages - 1) {
                                    onButtonClickSound()
                                    pageIndex = (pageIndex + 1).coerceAtMost(totalPages - 1)
                                }
                                .padding(horizontal = 12.dp),
                        ) {
                            Text("صفحه بعد", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = IvoryText)
                            Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = IvoryText, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterCategoryIcon(category: WordCategory) {
    when (category) {
        WordCategory.NATURE -> Icon(Icons.Default.Eco, contentDescription = null, tint = Color(0xFF4ADE80))
        WordCategory.CITIES -> Icon(Icons.Default.Explore, contentDescription = null, tint = Color(0xFF38BDF8))
        WordCategory.HISTORY -> Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = Color(0xFFFBBF24))
        WordCategory.FOOD -> Icon(Icons.Default.Restaurant, contentDescription = null, tint = Color(0xFFFB7185))
        WordCategory.GENERAL -> Icon(Icons.Default.MenuBook, contentDescription = null, tint = Color(0xFF2DD4BF))
    }
}
