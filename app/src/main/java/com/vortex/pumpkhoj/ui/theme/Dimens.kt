package com.vortex.pumpkhoj.ui.theme

import android.content.res.Resources
import android.util.TypedValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Responsive sizing backed by Intuit's sdp / ssp libraries.
 *
 * The libraries ship one `values-swXXXdp` bucket per 30dp of smallest width, and in each bucket
 * `_Nsdp = N × bucket / 300`. We read the bucket the system picked (`_300sdp`, `_100ssp`) and turn
 * it into a single scale factor relative to [REFERENCE_DP], the width the UI was designed on.
 *
 *  - `16.sdp` = 16dp on a 390dp-wide phone, ~14.8dp on a 360dp phone, ~23dp on a 600dp tablet.
 *  - `14.ssp` = the same for text; the user's font-size setting is still applied on top (accessibility).
 *
 * Use `.sdp` / `.ssp` for every literal size in UI code. Use plain `.dp` only for hairlines
 * (≤ 2dp borders/dividers would also scale, which is fine) or values computed from layout.
 */
object UiScale {
    /** Width (dp) the design was drawn for. Matches the reference test phone's sdp bucket (sw390). */
    const val REFERENCE_DP = 390f
    private const val MIN = 0.75f   // sw300 watch-size phones
    private const val MAX = 1.5f    // keep tablets from looking like a magnified phone

    /** Current factors, also readable from non-Compose code (map pin bitmaps). */
    @Volatile var size = 1f; private set
    @Volatile var text = 1f; private set

    fun update(res: Resources): Pair<Float, Float> {
        val tv = TypedValue()
        res.getValue(com.intuit.sdp.R.dimen._300sdp, tv, true)
        val sdpBucket = TypedValue.complexToFloat(tv.data)          // e.g. 390.0 on sw390
        res.getValue(com.intuit.ssp.R.dimen._100ssp, tv, true)
        val sspBucket = TypedValue.complexToFloat(tv.data) * 3f     // _100ssp × 3 = bucket width
        size = (sdpBucket / REFERENCE_DP).coerceIn(MIN, MAX)
        text = (sspBucket / REFERENCE_DP).coerceIn(MIN, MAX)
        return size to text
    }
}

val LocalSdpScale = staticCompositionLocalOf { 1f }
val LocalSspScale = staticCompositionLocalOf { 1f }

/** Provided once at the app root; recomputed when the window's smallest width changes (fold/unfold, resize). */
@Composable
fun ProvideUiScale(content: @Composable () -> Unit) {
    val res = LocalContext.current.resources
    val sw = LocalConfiguration.current.smallestScreenWidthDp
    val (s, t) = remember(sw) { UiScale.update(res) }
    CompositionLocalProvider(LocalSdpScale provides s, LocalSspScale provides t, content = content)
}

val Int.sdp: Dp @Composable @ReadOnlyComposable get() = Dp(this * LocalSdpScale.current)
val Double.sdp: Dp @Composable @ReadOnlyComposable get() = Dp(this.toFloat() * LocalSdpScale.current)
val Float.sdp: Dp @Composable @ReadOnlyComposable get() = Dp(this * LocalSdpScale.current)

val Int.ssp: TextUnit @Composable @ReadOnlyComposable get() = (this * LocalSspScale.current).sp
val Double.ssp: TextUnit @Composable @ReadOnlyComposable get() = (this.toFloat() * LocalSspScale.current).sp
