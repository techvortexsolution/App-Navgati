package com.vortex.pumpkhoj.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.vortex.pumpkhoj.data.AppInfo
import com.vortex.pumpkhoj.data.AppStore
import com.vortex.pumpkhoj.data.Station
import com.vortex.pumpkhoj.data.StationApi
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import kotlin.math.floor
import kotlin.math.pow

/**
 * Where map images come from. Today: the free OpenStreetMap standard tiles, which are fine for light use
 * (https://operations.osmfoundation.org/policies/tiles/). Heavy use needs permission or another provider:
 * swap this for an XYZTileSource from a commercial/self-hosted tile server, keeping the attribution chip.
 */
object MapTiles {
    val source: org.osmdroid.tileprovider.tilesource.ITileSource = TileSourceFactory.MAPNIK
}

/** Map tile styling: a calmer light map, and a true dark map (invert + 180° hue keeps water blue, parks green). */
private object MapStyle {
    val light = ColorMatrixColorFilter(ColorMatrix().apply {
        setSaturation(0.55f)
        postConcat(ColorMatrix(floatArrayOf(
            0.96f, 0f, 0f, 0f, 10f,
            0f, 0.96f, 0f, 0f, 10f,
            0f, 0f, 0.96f, 0f, 12f,
            0f, 0f, 0f, 1f, 0f,
        )))
    })
    val dark = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
        -1f, 0f, 0f, 0f, 255f,
        0f, -1f, 0f, 0f, 255f,
        0f, 0f, -1f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f,
    )).apply {
        postConcat(ColorMatrix(floatArrayOf(
            -0.574f, 1.43f, 0.144f, 0f, 0f,
            0.426f, 0.43f, 0.144f, 0f, 0f,
            0.426f, 1.43f, -0.856f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )))
        postConcat(ColorMatrix().apply { setSaturation(0.45f) })
        postConcat(ColorMatrix(floatArrayOf(
            0.82f, 0f, 0f, 0f, 0f,
            0f, 0.84f, 0f, 0f, 0f,
            0f, 0f, 0.9f, 0f, 4f,
            0f, 0f, 0f, 1f, 0f,
        )))
    })
}

@Composable
fun OsmMap(
    state: ExploreState,
    stations: List<Station>,
    dark: Boolean,
    accent: Color,
    onSelect: (Station) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val icons = remember { HashMap<String, BitmapDrawable>() }
    val map = remember {
        Configuration.getInstance().apply {
            // OSM tile usage policy: identify the app clearly, at most 2 download connections,
            // honour server cache headers (osmdroid default), never bulk-download areas.
            userAgentValue = AppInfo.userAgent(ctx)
            tileDownloadThreads = 2
            tileFileSystemCacheMaxBytes = 200L * 1024 * 1024
            tileFileSystemCacheTrimBytes = 160L * 1024 * 1024
            osmdroidBasePath = ctx.cacheDir.resolve("osm")
            osmdroidTileCache = ctx.cacheDir.resolve("osm/tiles")
        }
        MapView(ctx).apply {
            setTileSource(MapTiles.source)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            isVerticalMapRepetitionEnabled = false
            minZoomLevel = 4.0
            maxZoomLevel = 19.0
            controller.setZoom(state.zoom)
            controller.setCenter(GeoPoint(state.centerLat, state.centerLon))
            addMapListener(object : MapListener {
                override fun onScroll(event: ScrollEvent?): Boolean { sync(); return false }
                override fun onZoom(event: ZoomEvent?): Boolean { sync(); return false }
                private fun sync() {
                    val c = mapCenter
                    state.centerLat = c.latitude
                    state.centerLon = c.longitude
                    state.zoom = zoomLevelDouble
                    state.movedAway = state.hasSearched &&
                        StationApi.haversineKm(c.latitude, c.longitude, state.searchLat, state.searchLon) > AppStore.settings.radiusKm * 0.6
                }
            })
        }
    }

    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> map.onResume()
                Lifecycle.Event.ON_PAUSE -> map.onPause()
                else -> {}
            }
        }
        lifecycle.addObserver(obs)
        map.onResume()
        onDispose {
            lifecycle.removeObserver(obs)
            map.onPause()
            map.onDetach()
        }
    }

    LaunchedEffect(state.cameraTick) {
        val t = state.cameraTarget ?: return@LaunchedEffect
        map.controller.animateTo(GeoPoint(t.first, t.second), t.third, 650L)
    }

    val zoomBucket = state.zoom.toInt()
    val noteCount = AppStore.notes.size
    LaunchedEffect(stations, state.selected?.id, state.myLat, state.myLon, accent, zoomBucket, noteCount) {
        map.overlays.removeAll { it is Marker }
        val density = ctx.resources.displayMetrics.density
        fun icon(key: String, make: () -> Bitmap) = icons.getOrPut("${com.vortex.pumpkhoj.ui.theme.UiScale.size}_$key") { BitmapDrawable(ctx.resources, make()) }

        val myLat = state.myLat
        val myLon = state.myLon
        if (myLat != null && myLon != null) {
            map.overlays.add(Marker(map).apply {
                position = GeoPoint(myLat, myLon)
                icon = icon("me_${accent.toArgb()}") { meDot(ctx, accent.toArgb()) }
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                setInfoWindow(null)
            })
        }

        // Zoom-aware grid clustering: ~64dp cells; individual pins from zoom 15.
        val z = map.zoomLevelDouble
        val cellDeg = 360.0 / (256.0 * 2.0.pow(z)) * 64.0 * com.vortex.pumpkhoj.ui.theme.UiScale.size
        val selectedId = state.selected?.id
        val groups: Collection<List<Station>> = if (z >= 15.0) stations.map { listOf(it) }
        else stations.groupBy { s ->
            if (s.id == selectedId) s.id else "${floor(s.lat / cellDeg).toLong()}_${floor(s.lon / cellDeg).toLong()}"
        }.values

        groups.forEach { g ->
            if (g.size == 1) {
                val s = g[0]
                val sel = s.id == selectedId
                val f = s.fuels.firstOrNull()
                val glyph = if (s.fuels.size > 1 && f?.name == "PETROL") "P/D" else f?.glyph ?: "F"
                val badge = AppStore.latestNote(s.id)?.takeIf { System.currentTimeMillis() - it.time < 30L * 86_400_000 }?.status?.argb?.toInt()
                val color = (f?.argb ?: 0xFF64748B).toInt()
                map.overlays.add(Marker(map).apply {
                    position = GeoPoint(s.lat, s.lon)
                    icon = icon("p_${color}_${glyph}_${sel}_$badge") { pin(ctx, color, glyph, sel, badge) }
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    setInfoWindow(null)
                    setOnMarkerClickListener { _, _ -> onSelect(s); true }
                })
            } else {
                val lat = g.sumOf { it.lat } / g.size
                val lon = g.sumOf { it.lon } / g.size
                map.overlays.add(Marker(map).apply {
                    position = GeoPoint(lat, lon)
                    icon = icon("c_${accent.toArgb()}_${g.size.coerceAtMost(99)}") { cluster(ctx, accent.toArgb(), g.size) }
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    setInfoWindow(null)
                    setOnMarkerClickListener { _, _ ->
                        state.moveCamera(lat, lon, (map.zoomLevelDouble + 2.0).coerceAtMost(17.0)); true
                    }
                })
            }
        }
        map.invalidate()
    }

    AndroidView(factory = { map }, modifier = modifier, update = { m ->
        m.overlayManager.tilesOverlay.setColorFilter(if (dark) MapStyle.dark else MapStyle.light)
        m.overlayManager.tilesOverlay.loadingBackgroundColor = if (dark) 0xFF1A1F1E.toInt() else 0xFFEFF2F1.toInt()
        m.overlayManager.tilesOverlay.loadingLineColor = android.graphics.Color.TRANSPARENT
    })
}

/** px for a design-dp value, scaled like `.sdp` so pins match the rest of the UI on every screen size. */
private fun dp(ctx: Context, v: Float) = v * ctx.resources.displayMetrics.density * com.vortex.pumpkhoj.ui.theme.UiScale.size

/** Teardrop pin with soft shadow, fuel glyph and optional status badge (your private note). */
private fun pin(ctx: Context, color: Int, glyph: String, selected: Boolean, badge: Int?): Bitmap {
    val s = if (selected) 1.28f else 1f
    val w = dp(ctx, 40f * s).toInt()
    val h = dp(ctx, 50f * s).toInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val cx = w / 2f
    val r = dp(ctx, 15f * s)
    val cy = r + dp(ctx, 4f)
    // ground shadow
    p.color = 0x33000000
    c.drawOval(cx - r * 0.5f, h - dp(ctx, 5f), cx + r * 0.5f, h - dp(ctx, 1f), p)
    // body: circle + tail as one path
    val path = Path().apply {
        addCircle(cx, cy, r, Path.Direction.CW)
        moveTo(cx - r * 0.62f, cy + r * 0.72f)
        quadTo(cx, cy + r * 1.9f, cx, h - dp(ctx, 3f))
        quadTo(cx, cy + r * 1.9f, cx + r * 0.62f, cy + r * 0.72f)
        close()
    }
    p.setShadowLayer(dp(ctx, 3f), 0f, dp(ctx, 1.5f), 0x40000000)
    p.color = android.graphics.Color.WHITE
    c.drawPath(path, p)
    p.clearShadowLayer()
    p.color = color
    c.drawCircle(cx, cy, r - dp(ctx, 2.6f), p)
    p.color = android.graphics.Color.WHITE
    p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    p.textAlign = Paint.Align.CENTER
    p.textSize = dp(ctx, if (glyph.length > 2) 9.5f * s else 13f * s)
    c.drawText(glyph, cx, cy - (p.descent() + p.ascent()) / 2, p)
    if (badge != null) {
        val br = dp(ctx, 5.5f * s)
        val bx = cx + r * 0.72f
        val by = cy - r * 0.72f
        p.color = android.graphics.Color.WHITE
        c.drawCircle(bx, by, br + dp(ctx, 1.6f), p)
        p.color = badge
        c.drawCircle(bx, by, br, p)
    }
    return bmp
}

private fun cluster(ctx: Context, color: Int, count: Int): Bitmap {
    val size = dp(ctx, if (count >= 50) 54f else if (count >= 10) 46f else 40f).toInt()
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val r = size / 2f
    p.color = color; p.alpha = 60
    c.drawCircle(r, r, r, p)
    p.alpha = 255
    p.setShadowLayer(dp(ctx, 2f), 0f, dp(ctx, 1f), 0x40000000)
    p.color = android.graphics.Color.WHITE
    c.drawCircle(r, r, r * 0.74f, p)
    p.clearShadowLayer()
    p.color = color
    c.drawCircle(r, r, r * 0.74f - dp(ctx, 2.5f), p)
    p.color = android.graphics.Color.WHITE
    p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    p.textAlign = Paint.Align.CENTER
    p.textSize = dp(ctx, if (count >= 100) 11f else 13f)
    c.drawText(if (count > 99) "99+" else "$count", r, r - (p.descent() + p.ascent()) / 2, p)
    return bmp
}

private fun meDot(ctx: Context, color: Int): Bitmap {
    val size = dp(ctx, 34f).toInt()
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = color; p.alpha = 55
    c.drawCircle(size / 2f, size / 2f, size / 2f, p)
    p.alpha = 255
    p.setShadowLayer(dp(ctx, 2f), 0f, dp(ctx, 1f), 0x50000000)
    p.color = android.graphics.Color.WHITE
    c.drawCircle(size / 2f, size / 2f, dp(ctx, 8.5f), p)
    p.clearShadowLayer()
    p.color = color
    c.drawCircle(size / 2f, size / 2f, dp(ctx, 6f), p)
    return bmp
}
