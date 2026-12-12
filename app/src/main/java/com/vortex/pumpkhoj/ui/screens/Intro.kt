package com.vortex.pumpkhoj.ui.screens

import com.vortex.pumpkhoj.ui.theme.sdp
import com.vortex.pumpkhoj.ui.theme.ssp
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.sin
import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortex.pumpkhoj.R
import com.vortex.pumpkhoj.data.AppStore
import com.vortex.pumpkhoj.ui.components.rememberHaptic
import com.vortex.pumpkhoj.ui.theme.LocalBrand
import com.vortex.pumpkhoj.ui.theme.Palettes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ---------------------------------------------------------------- splash

@Composable
fun SplashScreen(onDone: () -> Unit) {
    val brand = LocalBrand.current
    val scale = remember { Animatable(0.55f) }
    val textAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow)) }
        delay(250)
        textAlpha.animateTo(1f, tween(500))
        delay(900)
        onDone()
    }
    val pulse = rememberInfiniteTransition(label = "pulse")
    val ring by pulse.animateFloat(1f, 1.35f, infiniteRepeatable(tween(1200), RepeatMode.Restart), label = "ring")
    val ringAlpha by pulse.animateFloat(0.35f, 0f, infiniteRepeatable(tween(1200), RepeatMode.Restart), label = "ringA")

    Box(Modifier.fillMaxSize().background(brand.gradient), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.size(150.sdp).scale(ring).alpha(ringAlpha).clip(CircleShape).background(Color.White))
                Box(
                    Modifier.size(132.sdp).scale(scale.value).clip(RoundedCornerShape(40.sdp))
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(1.5.sdp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(40.sdp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painterResource(R.drawable.ic_logo), null, modifier = Modifier.size(84.sdp),
                        colorFilter = ColorFilter.tint(Color.White),
                    )
                }
            }
            Spacer(Modifier.height(28.sdp))
            Text(
                stringResource(R.string.app_name), color = Color.White, fontSize = 38.ssp, fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp, modifier = Modifier.alpha(textAlpha.value),
            )
            Text(
                "Find fuel · Track spend · Drive smart", color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodyLarge, modifier = Modifier.alpha(textAlpha.value),
            )
        }
        Text(
            "Free forever  •  No ads  •  No sign-in", color = Color.White.copy(alpha = 0.8f),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 32.sdp).alpha(textAlpha.value),
        )
    }
}

// ---------------------------------------------------------------- onboarding (no skip button by design)

private data class Page(val icon: ImageVector, val title: String, val body: String, val chips: List<Pair<ImageVector, String>>)

private val pages = listOf(
    Page(
        Icons.Rounded.LocalGasStation, "Fuel stops, found fast",
        "Petrol, diesel, CNG, LPG and EV chargers near you on a live map. One tap to navigate.",
        listOf(Icons.Rounded.EvStation to "EV · 0.8 km", Icons.Rounded.LocalGasStation to "CNG · 1.2 km"),
    ),
    Page(
        Icons.Rounded.Insights, "Every fill-up, tracked",
        "Log fuel in seconds. See monthly spend, real mileage and cost per km, all on your phone.",
        listOf(Icons.Rounded.Speed to "21.4 km/kg", Icons.Rounded.CurrencyRupee to "2,340 this month"),
    ),
    Page(
        Icons.Rounded.NotificationsActive, "Tools & renewals",
        "Trip cost, CNG savings and EV charge calculators, plus PUC, insurance and hydrotest reminders.",
        listOf(Icons.Rounded.Event to "PUC due in 12 days", Icons.Rounded.Route to "Trip: ₹640"),
    ),
    Page(
        Icons.Rounded.Palette, "Make it yours",
        "Pick a theme you love. You can change it anytime from the Theme Store in Settings.",
        emptyList(),
    ),
)

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onFinish() }

    BackHandler(enabled = pager.currentPage > 0) { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding(),
    ) {
        // Header: brand mark + step counter (deliberately no Skip action)
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.sdp, vertical = 16.sdp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.sdp).clip(RoundedCornerShape(11.sdp)).background(LocalBrand.current.gradient), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_logo), null, Modifier.size(22.sdp), colorFilter = ColorFilter.tint(Color.White))
            }
            Spacer(Modifier.width(10.sdp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Text(
                "${pager.currentPage + 1} / ${pages.size}", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        HorizontalPager(pager, Modifier.weight(1f)) { i ->
            val p = pages[i]
            Column(Modifier.fillMaxSize().padding(horizontal = 28.sdp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Illustration(p, index = i, isLast = i == pages.lastIndex)
                }
                Text(p.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.sdp))
                Text(
                    p.body, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.sdp))
            }
        }

        Row(Modifier.fillMaxWidth().padding(24.sdp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.sdp)) {
                repeat(pages.size) { i ->
                    val sel = i == pager.currentPage
                    val w by animateDpAsState(if (sel) 26.sdp else 8.sdp, label = "dot")
                    val c by animateColorAsState(
                        if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, label = "dotc",
                    )
                    Box(Modifier.height(8.sdp).width(w).clip(CircleShape).background(c))
                }
            }
            val last = pager.currentPage == pages.lastIndex
            Button(
                onClick = {
                    haptic()
                    if (last) permission.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                    ) else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                },
                shape = RoundedCornerShape(18.sdp),
                contentPadding = PaddingValues(horizontal = 26.sdp, vertical = 16.sdp),
            ) {
                Text(if (last) "Get started" else "Next", fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.sdp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(18.sdp))
            }
        }
    }
}

@Composable
private fun Illustration(p: Page, index: Int, isLast: Boolean) {
    val brand = LocalBrand.current
    val primary = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surfaceContainerLowest
    val outline = MaterialTheme.colorScheme.outlineVariant
    val float = rememberInfiniteTransition(label = "float")
    val dy by float.animateFloat(-6f, 6f, infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "dy")
    val sweep by float.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "sweep")

    // Scales to the space available: small phones, landscape, foldables and tablets.
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight, 340.sdp)
        val k = side / 300.sdp
        Box(Modifier.size(side), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val density = this.density * k // scene strokes/radii scale with the illustration
                val c = center
                val r = size.minDimension / 2
                drawCircle(primary.copy(alpha = 0.06f), r, c)
                drawCircle(primary.copy(alpha = 0.08f), r * 0.76f, c)
                // dashed orbit with a travelling dot
                drawCircle(primary.copy(alpha = 0.25f), r * 0.93f, c, style = Stroke(1.5f * density, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 12f))))
                val a = Math.toRadians(sweep * 360.0 - 90)
                drawCircle(primary, 5f * density, Offset(c.x + r * 0.93f * cos(a).toFloat(), c.y + r * 0.93f * sin(a).toFloat()))

                // Scene card behind the hero tile
                val w = size.width * 0.62f; val h = size.height * 0.44f
                val tl = Offset(c.x - w / 2, c.y - h / 2 + 18f * density)
                drawRoundRect(Color.Black.copy(alpha = 0.06f), tl + Offset(0f, 6f * density), Size(w, h), CornerRadius(26f * density))
                drawRoundRect(surface, tl, Size(w, h), CornerRadius(26f * density))
                drawRoundRect(outline.copy(alpha = 0.6f), tl, Size(w, h), CornerRadius(26f * density), style = Stroke(1f * density))
                val pad = 16f * density
                when (index) {
                    0 -> { // mini map: roads, a route and pins
                        val road = outline.copy(alpha = 0.9f)
                        for (i in 1..3) drawLine(road, Offset(tl.x + pad, tl.y + h * i / 4), Offset(tl.x + w - pad, tl.y + h * i / 4), 3f * density, StrokeCap.Round)
                        for (i in 1..3) drawLine(road, Offset(tl.x + w * i / 4, tl.y + pad), Offset(tl.x + w * i / 4, tl.y + h - pad), 3f * density, StrokeCap.Round)
                        val route = Path().apply {
                            moveTo(tl.x + w * 0.18f, tl.y + h * 0.78f)
                            cubicTo(tl.x + w * 0.4f, tl.y + h * 0.8f, tl.x + w * 0.45f, tl.y + h * 0.3f, tl.x + w * 0.8f, tl.y + h * 0.25f)
                        }
                        drawPath(route, brand.gradient, style = Stroke(5f * density, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), -sweep * 48f)))
                        listOf(0.18f to 0.78f, 0.8f to 0.25f, 0.62f to 0.7f).forEachIndexed { i, (px, py) ->
                            val col = listOf(Color(0xFF10B981), Color(0xFF3B82F6), Color(0xFFF59E0B))[i]
                            drawCircle(Color.White, 9f * density, Offset(tl.x + w * px, tl.y + h * py))
                            drawCircle(col, 6.5f * density, Offset(tl.x + w * px, tl.y + h * py))
                        }
                    }
                    1 -> { // spend bars + mileage line
                        val vals = listOf(0.45f, 0.7f, 0.55f, 0.85f, 0.6f, 0.95f)
                        val bw = (w - pad * 2) / (vals.size * 1.7f)
                        vals.forEachIndexed { i, v ->
                            val x = tl.x + pad + i * bw * 1.7f
                            val bh = (h - pad * 2) * v * (0.85f + 0.15f * sin((sweep * 6.28f) + i).toFloat())
                            drawRoundRect(if (i == vals.lastIndex) brand.gradient else Brush.verticalGradient(listOf(primary.copy(0.35f), primary.copy(0.18f))),
                                Offset(x, tl.y + h - pad - bh), Size(bw, bh), CornerRadius(6f * density))
                        }
                        val line = Path()
                        vals.forEachIndexed { i, v ->
                            val x = tl.x + pad + i * bw * 1.7f + bw / 2; val y = tl.y + pad + (h - pad * 2) * (1 - v) * 0.6f
                            if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
                        }
                        drawPath(line, brand.end, style = Stroke(3f * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    2 -> { // calendar grid with a due day
                        val cols = 7; val rows = 4
                        val cw = (w - pad * 2) / cols; val ch = (h - pad * 2.6f) / rows
                        drawRoundRect(brand.gradient, tl, Size(w, pad * 1.4f), CornerRadius(26f * density, 26f * density))
                        for (rI in 0 until rows) for (cI in 0 until cols) {
                            val o = Offset(tl.x + pad + cI * cw + cw * 0.2f, tl.y + pad * 2f + rI * ch + ch * 0.2f)
                            val due = rI == 2 && cI == 4
                            drawRoundRect(if (due) primary else outline.copy(alpha = 0.55f), o, Size(cw * 0.6f, ch * 0.6f), CornerRadius(4f * density))
                            if (due) drawCircle(primary.copy(alpha = 0.25f * (1 - sweep)), cw * (0.5f + sweep * 0.6f), o + Offset(cw * 0.3f, ch * 0.3f))
                        }
                    }
                    else -> { // theme swatches fanned out
                        Palettes.take(5).forEachIndexed { i, pal ->
                            val x = tl.x + pad + i * (w - pad * 2) / 5f
                            drawRoundRect(Brush.verticalGradient(listOf(pal.primary, pal.secondary)), Offset(x, tl.y + pad), Size((w - pad * 2) / 5f - 6f * density, h - pad * 2), CornerRadius(10f * density))
                        }
                    }
                }
            }
            Box(
                Modifier.size(104.sdp * k).offset(y = (-58).sdp * k + dy.sdp).shadow(18.sdp, RoundedCornerShape(34.sdp * k), spotColor = primary)
                    .clip(RoundedCornerShape(34.sdp * k)).background(brand.gradient),
                contentAlignment = Alignment.Center,
            ) { Icon(p.icon, null, tint = Color.White, modifier = Modifier.size(50.sdp * k)) }

            p.chips.forEachIndexed { i, (icon, text) ->
                val align = if (i == 0) Alignment.TopStart else Alignment.BottomEnd
                Surface(
                    Modifier.align(align).padding(top = 20.sdp * k, bottom = 28.sdp * k).offset(y = (if (i == 0) -dy else dy).sdp * 0.6f),
                    shape = RoundedCornerShape(16.sdp), color = surface, shadowElevation = 8.sdp,
                ) {
                    Row(Modifier.padding(horizontal = 12.sdp, vertical = 9.sdp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, tint = primary, modifier = Modifier.size(18.sdp))
                        Spacer(Modifier.width(6.sdp))
                        Text(text, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            if (isLast) {
                // Live palette picker: tapping re-themes the whole onboarding instantly.
                val haptic = rememberHaptic()
                Row(
                    Modifier.align(Alignment.BottomCenter).shadow(8.sdp, RoundedCornerShape(24.sdp)).clip(RoundedCornerShape(24.sdp))
                        .background(surface).padding(10.sdp),
                    horizontalArrangement = Arrangement.spacedBy(8.sdp),
                ) {
                    Palettes.forEach { pal ->
                        val sel = AppStore.settings.paletteId == pal.id
                        Box(
                            Modifier.size(if (sel) 30.sdp else 26.sdp).clip(CircleShape)
                                .background(Brush.linearGradient(listOf(pal.primary, pal.secondary)))
                                .border(if (sel) 3.sdp else 0.sdp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                .clickable { haptic(); AppStore.updateSettings { it.copy(paletteId = pal.id, dynamicColor = false) } },
                        )
                    }
                }
            }
        }
    }
}
