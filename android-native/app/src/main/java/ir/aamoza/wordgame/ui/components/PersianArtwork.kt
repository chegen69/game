package ir.aamoza.wordgame.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.aamoza.wordgame.R
import ir.aamoza.wordgame.ui.theme.BronzeDark
import ir.aamoza.wordgame.ui.theme.DeepNavy
import ir.aamoza.wordgame.ui.theme.DeepTeal
import ir.aamoza.wordgame.ui.theme.GoldAmber
import ir.aamoza.wordgame.ui.theme.GoldBright
import ir.aamoza.wordgame.ui.theme.GoldCream
import ir.aamoza.wordgame.ui.theme.IvoryText
import ir.aamoza.wordgame.ui.theme.NavyCard
import ir.aamoza.wordgame.ui.theme.Turquoise
import ir.aamoza.wordgame.ui.theme.WarmGoldText

@Composable
fun PersianPalaceBackdrop(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.persian_palace_garden_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to DeepNavy.copy(alpha = 0.74f),
                        0.45f to NavyCard.copy(alpha = 0.54f),
                        1.0f to DeepNavy.copy(alpha = 0.86f),
                    )
                )
        )
    }
}

@Composable
fun AamozaEmblem(compact: Boolean = false, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(if (compact) 180.dp else 236.dp)
                .height(if (compact) 82.dp else 104.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                val shieldPath = Path().apply {
                    moveTo(w * 0.08f, h * 0.38f)
                    cubicTo(w * 0.08f, h * 0.16f, w * 0.28f, h * 0.08f, w * 0.5f, h * 0.08f)
                    cubicTo(w * 0.72f, h * 0.08f, w * 0.92f, h * 0.16f, w * 0.92f, h * 0.38f)
                    lineTo(w * 0.88f, h * 0.70f)
                    cubicTo(w * 0.85f, h * 0.86f, w * 0.69f, h * 0.96f, w * 0.5f, h * 0.96f)
                    cubicTo(w * 0.31f, h * 0.96f, w * 0.15f, h * 0.86f, w * 0.12f, h * 0.70f)
                    close()
                }

                drawPath(
                    path = shieldPath,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF14B8A6), DeepTeal, NavyCard),
                    ),
                )
                drawPath(
                    path = shieldPath,
                    brush = Brush.verticalGradient(listOf(GoldCream, GoldAmber, Color(0xFFB45309))),
                    style = Stroke(width = 4.dp.toPx()),
                )

                // Top crown diamond gem
                val gem = Path().apply {
                    moveTo(w * 0.5f, h * 0.01f)
                    lineTo(w * 0.545f, h * 0.11f)
                    lineTo(w * 0.5f, h * 0.20f)
                    lineTo(w * 0.455f, h * 0.11f)
                    close()
                }
                drawPath(path = gem, color = GoldAmber)
                drawPath(path = gem, color = Color(0xFF78350F), style = Stroke(width = 1.5.dp.toPx()))

                // Inner Latin ribbon backing
                val pillW = w * 0.48f
                val pillH = h * 0.21f
                val pillLeft = (w - pillW) / 2f
                val pillTop = h * 0.70f
                drawRoundRect(
                    color = NavyCard,
                    topLeft = Offset(pillLeft, pillTop),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
                )
                drawRoundRect(
                    color = GoldAmber,
                    topLeft = Offset(pillLeft, pillTop),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
                    style = Stroke(width = 1.8.dp.toPx()),
                )
            }

            Text(
                text = "عاموزا",
                fontSize = if (compact) 28.sp else 36.sp,
                fontWeight = FontWeight.Black,
                color = GoldCream,
                modifier = Modifier.offset(y = if (compact) (-6).dp else (-9).dp),
            )

            Text(
                text = "AAMOZA",
                fontSize = if (compact) 9.sp else 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.5.sp,
                color = IvoryText,
                modifier = Modifier.offset(y = if (compact) 24.dp else 31.dp),
            )
        }

        if (!compact) {
            Box(
                modifier = Modifier
                    .offset(y = (-4).dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.verticalGradient(listOf(BronzeDark, Color(0xFF451A03))))
                    .border(1.dp, GoldAmber, RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "بازی کلمه‌سازی و ماجراجویی بی‌پایان",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GoldCream,
                )
            }
        }
    }
}

@Composable
fun ElderAndCatHeroArtwork(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .border(3.dp, GoldAmber, RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(DeepTeal, NavyCard))),
    ) {
        Image(
            painter = painterResource(id = R.drawable.hero_elder_and_cat),
            contentDescription = "استاد دانا و گربه بازیگوش در باغ فیروزه‌ای عاموزا",
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, DeepNavy.copy(alpha = 0.65f))))
        )
    }
}

@Composable
fun PlayerAvatarBadge(size: Dp = 42.dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(id = R.drawable.adventurer_boy_avatar),
        contentDescription = "تصویر پروفایل بازیکن",
        contentScale = ContentScale.Crop,
        alignment = Alignment.TopCenter,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(DeepTeal)
            .border(2.dp, GoldAmber, CircleShape),
    )
}

@Composable
fun TreasureChestBadge(size: Dp = 64.dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(id = R.drawable.aamoza_treasure_chest),
        contentDescription = "صندوق گنجینه سکه",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(16.dp))
            .background(DeepNavy)
            .border(2.dp, GoldAmber, RoundedCornerShape(16.dp)),
    )
}

@Composable
fun CoinIcon(size: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        drawCircle(color = GoldAmber, radius = r, center = c)
        drawCircle(color = Color(0xFF78350F), radius = r, center = c, style = Stroke(width = r * 0.14f))
        drawCircle(color = GoldBright, radius = r * 0.72f, center = c)
        drawCircle(color = Color(0xFFD97706), radius = r * 0.72f, center = c, style = Stroke(width = r * 0.10f))
        // Inner 4-point star
        val star = Path().apply {
            val sr = r * 0.42f
            val ir = r * 0.17f
            moveTo(c.x, c.y - sr)
            lineTo(c.x + ir, c.y - ir)
            lineTo(c.x + sr, c.y)
            lineTo(c.x + ir, c.y + ir)
            lineTo(c.x, c.y + sr)
            lineTo(c.x - ir, c.y + ir)
            lineTo(c.x - sr, c.y)
            lineTo(c.x - ir, c.y - ir)
            close()
        }
        drawPath(path = star, color = Color(0xFFB45309).copy(alpha = 0.75f))
    }
}
