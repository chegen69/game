package ir.aamoza.wordgame.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import ir.aamoza.wordgame.domain.engine.PersianText
import ir.aamoza.wordgame.domain.model.AudioSettings
import ir.aamoza.wordgame.domain.model.DailyProverb
import ir.aamoza.wordgame.domain.model.GameEconomyConstants
import ir.aamoza.wordgame.domain.model.PlayerSnapshot
import ir.aamoza.wordgame.domain.model.StoreMarket
import ir.aamoza.wordgame.domain.model.StorePackId
import ir.aamoza.wordgame.ui.components.CoinIcon
import ir.aamoza.wordgame.ui.components.PlayerAvatarBadge
import ir.aamoza.wordgame.ui.components.TreasureChestBadge
import ir.aamoza.wordgame.ui.theme.DeepNavy
import ir.aamoza.wordgame.ui.theme.DeepTeal
import ir.aamoza.wordgame.ui.theme.EmeraldBright
import ir.aamoza.wordgame.ui.theme.EmeraldDeep
import ir.aamoza.wordgame.ui.theme.GoldAmber
import ir.aamoza.wordgame.ui.theme.GoldBright
import ir.aamoza.wordgame.ui.theme.GoldCream
import ir.aamoza.wordgame.ui.theme.IvoryText
import ir.aamoza.wordgame.ui.theme.MidnightBlue
import ir.aamoza.wordgame.ui.theme.MintCyan
import ir.aamoza.wordgame.ui.theme.MutedSlate
import ir.aamoza.wordgame.ui.theme.NavyBorder
import ir.aamoza.wordgame.ui.theme.NavyCard
import ir.aamoza.wordgame.ui.theme.SlateText
import ir.aamoza.wordgame.ui.theme.SoftAqua
import ir.aamoza.wordgame.ui.theme.Turquoise
import ir.aamoza.wordgame.ui.theme.WarmGoldText
import ir.aamoza.wordgame.ui.viewmodel.VictorySummary

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun ModalFrame(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF0E4D64), NavyCard)))
                .border(2.dp, GoldAmber, RoundedCornerShape(26.dp))
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun ModalHeader(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    onClose: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = iconTint)
            Text(text = title, fontSize = 18.sp, fontWeight = FontWeight.Black, color = GoldCream)
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(DeepNavy)
                .clickable(onClick = onClose),
        ) {
            Icon(Icons.Default.Close, contentDescription = "بستن", tint = IvoryText, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun VictoryModal(
    summary: VictorySummary,
    adGatewayLabel: String,
    statusMessage: String?,
    onWatchRewardedAd: (Activity?) -> Unit,
    onNextLevel: () -> Unit,
    onBackHome: () -> Unit,
) {
    val activity = LocalContext.current.findActivity()

    ModalFrame(onDismiss = {}) {
        Row(
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
        ) {
            for (s in 1..3) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = if (s <= summary.stars) GoldBright else Color(0xFF334155),
                    modifier = Modifier
                        .size(40.dp)
                        .padding(horizontal = 4.dp),
                )
            }
        }

        Text(
            text = "عالی بود!",
            fontSize = 24.sp,
            fontWeight = FontWeight.Black,
            color = GoldCream,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = if (summary.isDaily) {
                "چالش روزانه با موفقیت کامل شد"
            } else {
                "مرحله ${PersianText.toPersianDigits(summary.levelId)} را با موفقیت گذراندید"
            },
            fontSize = 13.sp,
            color = Color(0xFFE2E8F0),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(DeepNavy.copy(alpha = 0.85f))
                    .border(1.dp, GoldAmber.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .padding(12.dp),
            ) {
                Text("پاداش سکه", fontSize = 11.sp, color = SoftAqua)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    CoinIcon(size = 20.dp)
                    Text(
                        text = "+${PersianText.toPersianDigits(summary.earnedCoins)}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = GoldBright,
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(DeepNavy.copy(alpha = 0.85f))
                    .border(1.dp, Turquoise.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .padding(12.dp),
            ) {
                Text(
                    text = if (summary.bestCombo >= 2) "بهترین کمبو / اضافی" else "واژه‌های اضافی",
                    fontSize = 11.sp,
                    color = SoftAqua,
                )
                Text(
                    text = if (summary.bestCombo >= 2) {
                        "${PersianText.toPersianDigits(summary.bestCombo)}× · ${PersianText.toPersianDigits(summary.bonusCount)}"
                    } else {
                        PersianText.toPersianDigits(summary.bonusCount)
                    },
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = IvoryText,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(DeepNavy.copy(alpha = 0.8f))
                .border(1.dp, GoldAmber.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                .padding(12.dp),
        ) {
            Text(
                text = "شعر و سخن بزرگان · ${summary.proverb.source}",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MintCyan,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "«${summary.proverb.text}»",
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                color = GoldCream,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        val isFinalLevel = !summary.isDaily && summary.levelId >= GameEconomyConstants.TOTAL_LEVELS
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.verticalGradient(listOf(EmeraldBright, EmeraldDeep)))
                .border(2.dp, GoldCream, RoundedCornerShape(16.dp))
                .clickable(onClick = if (isFinalLevel) onBackHome else onNextLevel),
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = when {
                    summary.isDaily -> "بازگشت به خانه"
                    isFinalLevel -> "پایان افتخارآمیز ماجراجویی"
                    else -> "ادامه به مرحله بعد"
                },
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
            )
        }

        if (!summary.isDaily && !isFinalLevel) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(NavyCard)
                    .border(1.dp, Turquoise.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onBackHome),
            ) {
                Text("بازگشت به خانه", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SlateText)
            }
        }

        if (!summary.isDaily && !isFinalLevel) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(DeepNavy.copy(alpha = 0.88f))
                    .border(1.dp, Color(0xFF2DD4BF).copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Videocam, contentDescription = null, tint = MintCyan, modifier = Modifier.size(15.dp))
                        Text(
                            "ویدیوی جایزه‌دار",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MintCyan,
                        )
                    }
                    Text(
                        text = "+${PersianText.toPersianDigits(GameEconomyConstants.DEFAULT_REWARDED_AD_COINS)} سکه رایگان${if (adGatewayLabel.isNotBlank()) " · $adGatewayLabel" else ""}",
                        fontSize = 10.sp,
                        color = SlateText,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF16A34A))
                        .clickable { onWatchRewardedAd(activity) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text("تماشا", fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color.White)
                }
            }
        }

        if (statusMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = statusMessage,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MintCyan,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun PauseModal(
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onMap: () -> Unit,
    onSettings: () -> Unit,
    onHome: () -> Unit,
) {
    ModalFrame(onDismiss = onResume) {
        ModalHeader("مکث بازی", Icons.Default.PlayArrow, GoldBright, onClose = onResume)

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.verticalGradient(listOf(EmeraldBright, EmeraldDeep)))
                    .border(1.5.dp, GoldCream, RoundedCornerShape(16.dp))
                    .clickable(onClick = onResume),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("ادامه بازی", fontSize = 15.sp, fontWeight = FontWeight.Black, color = Color.White)
            }

            PauseItemButton(Icons.Default.Refresh, "شروع مجدد مرحله", onRestart)
            PauseItemButton(Icons.Default.Map, "نقشه مراحل", onMap)
            PauseItemButton(Icons.Default.Settings, "تنظیمات", onSettings)

            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(DeepNavy)
                    .border(1.dp, GoldAmber.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onHome),
            ) {
                Icon(Icons.Default.Home, contentDescription = null, tint = SlateText, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("خانه", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SlateText)
            }
        }
    }
}

@Composable
private fun PauseItemButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MidnightBlue)
            .border(1.dp, Turquoise.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Icon(icon, contentDescription = null, tint = IvoryText, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.size(6.dp))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = IvoryText)
    }
}

@Composable
fun DailyChallengeModal(
    snapshot: PlayerSnapshot,
    dailyDateKey: String,
    proverb: DailyProverb,
    statusMessage: String?,
    onStartDaily: () -> Unit,
    onClaimWeekly: () -> Unit,
    onClose: () -> Unit,
) {
    val alreadyDoneDaily = snapshot.dailyChallengesCompleted.contains(dailyDateKey)
    val alreadyClaimedToday = snapshot.lastWeeklyClaimDate == dailyDateKey

    ModalFrame(onDismiss = onClose) {
        ModalHeader("چالش روزانه", Icons.Default.CalendarMonth, Color(0xFF2DD4BF), onClose)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(DeepNavy.copy(alpha = 0.85f))
                .border(1.dp, Turquoise.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                .padding(14.dp),
        ) {
            TreasureChestBadge(size = 64.dp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "هر روز یک معمای ویژه — جدا از ۵۰۰۰ مرحله اصلی؛ شمار مراحل شما را جلو نمی‌برد.",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = IvoryText,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "نخستین بردِ هر روز: ۶۵ سکه. بازی مجدد در همان روز فقط ۱۰ سکه دارد (مثل تکرار مراحل عادی). با عوض‌شدن تاریخ، پازل تازه و جایزه تازه می‌آید.",
                fontSize = 11.sp,
                color = SlateText,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.verticalGradient(listOf(EmeraldBright, EmeraldDeep)))
                    .border(1.dp, GoldCream, RoundedCornerShape(12.dp))
                    .clickable(onClick = onStartDaily),
            ) {
                Text(
                    text = if (alreadyDoneDaily) "بازی مجدد چالش امروز" else "شروع چالش امروز",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(DeepNavy.copy(alpha = 0.85f))
                .border(1.dp, GoldAmber.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                .padding(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("شعر و سخن بزرگان امروز", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MintCyan)
                Text(proverb.source, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WarmGoldText)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text("«${proverb.text}»", fontSize = 12.sp, fontWeight = FontWeight.Black, color = GoldCream)
            Spacer(modifier = Modifier.height(4.dp))
            Text(proverb.meaning, fontSize = 11.sp, color = SlateText)
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text("پاداش هفتگی حضور", fontSize = 14.sp, fontWeight = FontWeight.Black, color = WarmGoldText)
        Spacer(modifier = Modifier.height(8.dp))

        // 7-day grid (row 1: days 1..4, row 2: days 5..7)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            for (idx in 0..3) {
                WeeklyDayTile(idx, GameEconomyConstants.WEEKLY_REWARDS[idx], snapshot, alreadyClaimedToday, Modifier.weight(1f))
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            WeeklyDayTile(4, GameEconomyConstants.WEEKLY_REWARDS[4], snapshot, alreadyClaimedToday, Modifier.weight(1f))
            WeeklyDayTile(5, GameEconomyConstants.WEEKLY_REWARDS[5], snapshot, alreadyClaimedToday, Modifier.weight(1f))
            WeeklyDayTile(6, GameEconomyConstants.WEEKLY_REWARDS[6], snapshot, alreadyClaimedToday, Modifier.weight(2f))
        }

        Spacer(modifier = Modifier.height(12.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.verticalGradient(listOf(GoldAmber, Color(0xFFB45309))))
                .alpha(if (alreadyClaimedToday) 0.5f else 1f)
                .clickable(enabled = !alreadyClaimedToday, onClick = onClaimWeekly),
        ) {
            Text(
                text = if (alreadyClaimedToday) "پاداش امروز دریافت شده" else "دریافت پاداش امروز",
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                color = NavyCard,
            )
        }

        if (statusMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = statusMessage,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MintCyan,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun WeeklyDayTile(
    idx: Int,
    amount: Int,
    snapshot: PlayerSnapshot,
    alreadyClaimedToday: Boolean,
    modifier: Modifier,
) {
    val cycleClaimedCount = if (snapshot.weeklyDay >= 7 && !alreadyClaimedToday) 0 else snapshot.weeklyDay
    val claimed = idx < cycleClaimedCount
    val isNext = idx == snapshot.weeklyDay % 7 && !alreadyClaimedToday

    val (bg, borderCol, textCol) = when {
        claimed -> Triple(Color(0xFF14532D).copy(alpha = 0.75f), Color(0xFF4ADE80).copy(alpha = 0.6f), Color(0xFFBBF7D0))
        isNext -> Triple(Color(0xFF78350F).copy(alpha = 0.85f), Color(0xFFFBBF24), GoldCream)
        else -> Triple(DeepNavy.copy(alpha = 0.75f), NavyBorder, MutedSlate)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, borderCol, RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp),
    ) {
        Text("روز ${PersianText.toPersianDigits(idx + 1)}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = textCol)
        Text("+${PersianText.toPersianDigits(amount)}", fontSize = 12.sp, fontWeight = FontWeight.Black, color = textCol)
    }
}

@Composable
fun ShopModal(
    snapshot: PlayerSnapshot,
    providerInfo: Pair<StoreMarket, String>,
    adGatewayInfo: Pair<Boolean, String>,
    statusMessage: String?,
    isAdLoading: Boolean = false,
    onWatchRewardedAd: (Activity?) -> Unit,
    onBuyPack: (Activity?, StorePackId) -> Unit,
    onClose: () -> Unit,
) {
    val activity = LocalContext.current.findActivity()

    ModalFrame(onDismiss = onClose) {
        ModalHeader("فروشگاه سکه", Icons.Default.ShoppingBag, Color(0xFFFBBF24), onClose)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(DeepNavy.copy(alpha = 0.88f))
                .border(1.dp, GoldAmber.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .padding(12.dp),
        ) {
            TreasureChestBadge(size = 56.dp)
            Column {
                Text("گنجینه سکه عاموزا", fontSize = 13.sp, fontWeight = FontWeight.Black, color = GoldCream)
                Text(
                    text = "موجودی فعلی: ${PersianText.toPersianDigits(snapshot.coins)} سکه",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = GoldBright,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Rewarded Video Ad Card (Adivery-ready — grants 25 coins strictly via verified SDK callback)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(DeepNavy.copy(alpha = 0.88f))
                .border(1.dp, Color(0xFF2DD4BF).copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .padding(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = null, tint = MintCyan, modifier = Modifier.size(16.dp))
                        Text("ویدیوی جایزه‌دار (اختیاری)", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = MintCyan)
                    }
                    Text(
                        text = "+${PersianText.toPersianDigits(GameEconomyConstants.DEFAULT_REWARDED_AD_COINS)} سکه رایگان · باقیمانده امروز: ${PersianText.toPersianDigits(snapshot.adsRemainingToday)}",
                        fontSize = 11.sp,
                        color = SlateText,
                    )
                    if (isAdLoading) {
                        Text(
                            text = "در حال آماده‌سازی تبلیغ؛ لطفاً چند لحظه صبر کنید…",
                            fontSize = 10.sp,
                            color = MintCyan,
                        )
                    }
                    Text(
                        text = adGatewayInfo.second,
                        fontSize = 10.sp,
                        color = SoftAqua.copy(alpha = 0.8f),
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isAdLoading) Color(0xFF166534) else Color(0xFF16A34A))
                        .alpha(if (snapshot.adsRemainingToday > 0 || isAdLoading) 1f else 0.45f)
                        .clickable(enabled = snapshot.adsRemainingToday > 0 && !isAdLoading) {
                            onWatchRewardedAd(activity)
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        if (isAdLoading) "در حال دریافت…" else "تماشا",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Store Packs
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StorePackId.entries.forEach { pack ->
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (pack.popular) MidnightBlue else DeepNavy.copy(alpha = 0.84f))
                        .border(
                            1.5.dp,
                            if (pack.popular) Color(0xFFFBBF24) else Turquoise.copy(alpha = 0.5f),
                            RoundedCornerShape(16.dp),
                        )
                        .padding(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CoinIcon(size = 30.dp)
                        Column {
                            Text(pack.title, fontSize = 14.sp, fontWeight = FontWeight.Black, color = IvoryText)
                            Text(
                                text = "${PersianText.toPersianDigits(pack.coins)} سکه",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = GoldBright,
                            )
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.verticalGradient(listOf(GoldAmber, Color(0xFFD97706))))
                            .clickable { onBuyPack(activity, pack) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(pack.priceLabel, fontSize = 12.sp, fontWeight = FontWeight.Black, color = NavyCard)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.Shield, contentDescription = null, tint = SoftAqua, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.size(6.dp))
            Text(providerInfo.second, fontSize = 11.sp, color = SoftAqua, textAlign = TextAlign.Center)
        }

        if (statusMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = statusMessage,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = GoldCream,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun ProfileModal(
    snapshot: PlayerSnapshot,
    statusMessage: String?,
    onSaveName: (String) -> Unit,
    onClose: () -> Unit,
) {
    var nameInput by remember(snapshot.playerName) { mutableStateOf(snapshot.playerName) }
    val solvedCount = snapshot.levelStars.size

    ModalFrame(onDismiss = onClose) {
        ModalHeader("پروفایل بازیکن", Icons.Default.EmojiEvents, Color(0xFFFBBF24), onClose)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
        ) {
            PlayerAvatarBadge(size = 62.dp)
            OutlinedTextField(
                value = nameInput,
                onValueChange = { if (it.length <= 24) nameInput = it },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GoldAmber,
                    unfocusedBorderColor = Turquoise.copy(alpha = 0.6f),
                    focusedTextColor = IvoryText,
                    unfocusedTextColor = IvoryText,
                    focusedContainerColor = DeepNavy,
                    unfocusedContainerColor = DeepNavy,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(GoldAmber)
                    .clickable { onSaveName(nameInput) }
                    .padding(horizontal = 14.dp),
            ) {
                Text("ثبت", fontSize = 13.sp, fontWeight = FontWeight.Black, color = NavyCard)
            }
        }

        if (statusMessage != null) {
            Text(
                text = statusMessage,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MintCyan,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            StatCard(
                label = "مراحل حل‌شده",
                value = "${PersianText.toPersianDigits(solvedCount)} / ${PersianText.toPersianDigits(GameEconomyConstants.TOTAL_LEVELS)}",
                valueColor = IvoryText,
                borderColor = Turquoise.copy(alpha = 0.4f),
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = "سکه فعلی",
                value = PersianText.toPersianDigits(snapshot.coins),
                valueColor = GoldBright,
                borderColor = GoldAmber.copy(alpha = 0.4f),
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            StatCard(
                label = "واژه‌های کشف‌شده",
                value = PersianText.toPersianDigits(snapshot.totalWordsFound),
                valueColor = MintCyan,
                borderColor = Turquoise.copy(alpha = 0.4f),
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = "واژه‌های اضافی",
                value = PersianText.toPersianDigits(snapshot.totalBonusFound),
                valueColor = WarmGoldText,
                borderColor = Turquoise.copy(alpha = 0.4f),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    valueColor: Color,
    borderColor: Color,
    modifier: Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(DeepNavy.copy(alpha = 0.85f))
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(12.dp),
    ) {
        Text(label, fontSize = 11.sp, color = MutedSlate)
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.Black, color = valueColor, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun SettingsModal(
    audioSettings: AudioSettings,
    onUpdateAudio: (AudioSettings) -> Unit,
    onClose: () -> Unit,
) {
    var audioTab by remember { mutableStateOf(true) }

    ModalFrame(onDismiss = onClose) {
        ModalHeader("تنظیمات", Icons.Default.Settings, Color(0xFF2DD4BF), onClose)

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
                    .height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (audioTab) Turquoise else Color.Transparent)
                    .clickable { audioTab = true },
            ) {
                Text(
                    "صدا و لرزش",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (audioTab) DeepNavy else SlateText,
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (!audioTab) Turquoise else Color.Transparent)
                    .clickable { audioTab = false },
            ) {
                Text(
                    "قوانین و راهنما",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (!audioTab) DeepNavy else SlateText,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (audioTab) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DeepNavy.copy(alpha = 0.85f))
                        .border(1.dp, Turquoise.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                if (audioSettings.musicEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                contentDescription = null,
                                tint = if (audioSettings.musicEnabled) Color(0xFF2DD4BF) else MutedSlate,
                            )
                            Text("موسیقی پس‌زمینه", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = IvoryText)
                        }
                        Switch(
                            checked = audioSettings.musicEnabled,
                            onCheckedChange = { onUpdateAudio(audioSettings.copy(musicEnabled = it)) },
                            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF16A34A)),
                        )
                    }
                    Text(
                        text = "حجم موسیقی (${PersianText.toPersianDigits((audioSettings.musicVolume * 100).toInt())}٪)",
                        fontSize = 11.sp,
                        color = MutedSlate,
                    )
                    Slider(
                        value = audioSettings.musicVolume,
                        onValueChange = { onUpdateAudio(audioSettings.copy(musicVolume = it)) },
                        colors = SliderDefaults.colors(thumbColor = Color(0xFFFBBF24), activeTrackColor = Color(0xFFFBBF24)),
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DeepNavy.copy(alpha = 0.85f))
                        .border(1.dp, Turquoise.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                if (audioSettings.sfxEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                contentDescription = null,
                                tint = if (audioSettings.sfxEnabled) Color(0xFFFBBF24) else MutedSlate,
                            )
                            Text("افکت‌های صوتی", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = IvoryText)
                        }
                        Switch(
                            checked = audioSettings.sfxEnabled,
                            onCheckedChange = { onUpdateAudio(audioSettings.copy(sfxEnabled = it)) },
                            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF16A34A)),
                        )
                    }
                    Text(
                        text = "حجم افکت‌ها (${PersianText.toPersianDigits((audioSettings.sfxVolume * 100).toInt())}٪)",
                        fontSize = 11.sp,
                        color = MutedSlate,
                    )
                    Slider(
                        value = audioSettings.sfxVolume,
                        onValueChange = { onUpdateAudio(audioSettings.copy(sfxVolume = it)) },
                        colors = SliderDefaults.colors(thumbColor = Color(0xFFFBBF24), activeTrackColor = Color(0xFFFBBF24)),
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DeepNavy.copy(alpha = 0.85f))
                        .border(1.dp, Turquoise.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                ) {
                    Text("لرزش هنگام انتخاب حرف", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = IvoryText)
                    Switch(
                        checked = audioSettings.hapticsEnabled,
                        onCheckedChange = { onUpdateAudio(audioSettings.copy(hapticsEnabled = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF16A34A)),
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DeepNavy.copy(alpha = 0.85f))
                        .border(1.dp, Turquoise.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                ) {
                    Text("نحوه بازی عاموزا", fontSize = 13.sp, fontWeight = FontWeight.Black, color = GoldBright)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "انگشت خود را روی حروف دایره بکشید و آن‌ها را به هم متصل کنید تا واژه‌های پنهان جدول بالا را پیدا کنید. هر واژه اضافی معتبر فارسی نیز برای شما سکه جایزه دارد!",
                        fontSize = 12.sp,
                        color = Color(0xFFE2E8F0),
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DeepNavy.copy(alpha = 0.85f))
                        .border(1.dp, GoldAmber.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = MintCyan, modifier = Modifier.size(16.dp))
                        Text("حفاظت و امنیت امتیازها", fontSize = 13.sp, fontWeight = FontWeight.Black, color = MintCyan)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "تمامی سکه‌ها، مراحل حل‌شده و پیشرفت میان‌مرحله در دیتابیس محلی Room همراه با امضای سخت‌افزاری Android Keystore ذخیره و کنترل می‌شوند.",
                        fontSize = 12.sp,
                        color = Color(0xFFE2E8F0),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "تاریخ و ساعت مرجع بازی: چالش روزانه و پاداش روزانه هر شب با تغییر تاریخ تازه می‌شوند (به وقت جهانی؛ حدود ۳:۳۰ بامداد به وقت ایران). اگر ساعت یا تاریخ گوشی دستکاری شود، بازی آن را با لنگر زمانی سخت‌افزاری تشخیص می‌دهد و در آن روز پاداش دوباره پرداخت نمی‌شود؛ با ساعت درست، همه‌چیز عادی ادامه می‌یابد.",
                        fontSize = 11.sp,
                        color = Color(0xFFE2E8F0),
                    )
                }
            }
        }
    }
}
