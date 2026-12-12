package ir.aamoza.wordgame.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.aamoza.wordgame.domain.engine.PersianText
import ir.aamoza.wordgame.domain.model.GameEconomyConstants
import ir.aamoza.wordgame.domain.model.PlayerSnapshot
import ir.aamoza.wordgame.ui.components.AamozaEmblem
import ir.aamoza.wordgame.ui.components.CoinIcon
import ir.aamoza.wordgame.ui.components.ElderAndCatHeroArtwork
import ir.aamoza.wordgame.ui.components.PlayerAvatarBadge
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
import ir.aamoza.wordgame.ui.theme.NavyCard
import ir.aamoza.wordgame.ui.theme.SlateText
import ir.aamoza.wordgame.ui.theme.SoftAqua
import ir.aamoza.wordgame.ui.theme.Turquoise
import ir.aamoza.wordgame.ui.theme.WarmGoldText

@Composable
fun TitleScreen(
    snapshot: PlayerSnapshot,
    musicEnabled: Boolean,
    onToggleMusic: () -> Unit,
    onStartContinue: () -> Unit,
    onOpenChapters: () -> Unit,
    onOpenWeekly: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isReturning = snapshot.unlockedLevel > 1 || snapshot.totalWordsFound > 0

    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        // Top Player & Coins Header
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(NavyCard.copy(alpha = 0.9f))
                    .border(2.dp, Turquoise.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenProfile)
                    .padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
            ) {
                PlayerAvatarBadge(size = 40.dp)
                Column {
                    Text(
                        text = snapshot.playerName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = IvoryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 105.dp),
                    )
                    Text(
                        text = "مرحله ${PersianText.toPersianDigits(snapshot.unlockedLevel)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MintCyan,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(NavyCard.copy(alpha = 0.9f))
                        .border(
                            2.dp,
                            if (musicEnabled) Turquoise.copy(alpha = 0.8f) else Color(0xFF475569),
                            RoundedCornerShape(16.dp),
                        )
                        .clickable(onClick = onToggleMusic),
                ) {
                    Icon(
                        imageVector = if (musicEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        contentDescription = if (musicEnabled) "قطع موسیقی" else "پخش موسیقی",
                        tint = if (musicEnabled) MintCyan else MutedSlate,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(NavyCard.copy(alpha = 0.9f))
                        .border(2.dp, GoldAmber, RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenShop)
                        .padding(horizontal = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = Color(0xFF4ADE80),
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = PersianText.toPersianDigits(snapshot.coins),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        color = GoldBright,
                    )
                    CoinIcon(size = 20.dp)
                }
            }
        }

        // Centerpiece Emblem & Hero Art
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(vertical = 8.dp),
        ) {
            AamozaEmblem()
            ElderAndCatHeroArtwork(
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .height(172.dp),
            )
            Text(
                text = "${PersianText.toPersianDigits(GameEconomyConstants.TOTAL_LEVELS)} مرحله کلمه‌سازی اصیل فارسی · فصل‌های متنوع",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = WarmGoldText.copy(alpha = 0.95f),
            )
        }

        // Navigation Menu
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Primary Play CTA
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .shadow(10.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.verticalGradient(listOf(EmeraldBright, EmeraldDeep)))
                    .border(2.dp, GoldCream, RoundedCornerShape(16.dp))
                    .clickable(onClick = onStartContinue),
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = if (isReturning) {
                        "ادامه بازی (مرحله ${PersianText.toPersianDigits(snapshot.unlockedLevel)})"
                    } else {
                        "شروع بازی"
                    },
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                MenuTileButton(
                    icon = Icons.Default.Map,
                    iconTint = Color(0xFFFBBF24),
                    label = "نقشه ماجراجویی",
                    topColor = DeepTeal,
                    bottomColor = Color(0xFF0B2948),
                    borderColor = GoldAmber.copy(alpha = 0.85f),
                    onClick = onOpenChapters,
                    modifier = Modifier.weight(1f),
                )
                MenuTileButton(
                    icon = Icons.Default.CardGiftcard,
                    iconTint = Color(0xFF2DD4BF),
                    label = "پاداش هفتگی",
                    topColor = DeepTeal,
                    bottomColor = Color(0xFF0B2948),
                    borderColor = GoldAmber.copy(alpha = 0.85f),
                    onClick = onOpenWeekly,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                MenuTileButton(
                    icon = Icons.Default.ShoppingBag,
                    iconTint = GoldBright,
                    label = "فروشگاه",
                    topColor = MidnightBlue,
                    bottomColor = NavyCard,
                    borderColor = Turquoise.copy(alpha = 0.7f),
                    onClick = onOpenShop,
                    modifier = Modifier.weight(1f),
                )
                MenuTileButton(
                    icon = Icons.Default.Person,
                    iconTint = MintCyan,
                    label = "پروفایل",
                    topColor = MidnightBlue,
                    bottomColor = NavyCard,
                    borderColor = Turquoise.copy(alpha = 0.7f),
                    onClick = onOpenProfile,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(NavyCard.copy(alpha = 0.9f))
                    .border(1.dp, Turquoise.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenSettings),
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    tint = SoftAqua,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = "تنظیمات و راهنمای بازی",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlateText,
                )
            }
        }
    }
}

@Composable
private fun MenuTileButton(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    topColor: Color,
    bottomColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(2.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.size(6.dp))
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = IvoryText,
            maxLines = 1,
        )
    }
}
