package com.mapsd3.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import com.mapsd3.MainActivity
import com.mapsd3.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Home-screen "mini map" widget with the real device location.
 *
 * Every update runs through [goAsync] + a background thread, so neither widget broadcasts nor the
 * main thread are blocked by location lookups or tile downloads. The widget reads the app's
 * `mapsd3_prefs` / `map_style` preference and falls back to a themed radar placeholder whenever
 * there is no permission, no fix or no network/cache tiles.
 */
class MiniMapWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        startAsyncUpdate(context, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?,
    ) {
        startAsyncUpdate(context, intArrayOf(appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        // Widget refresh broadcasts are handled by the non-exported MiniMapWidgetRefreshReceiver;
        // only system app-widget actions reach this exported provider receiver.
        super.onReceive(context, intent)
    }

    private fun startAsyncUpdate(context: Context, widgetIds: IntArray) {
        if (widgetIds.isEmpty()) return
        val appContext = context.applicationContext
        val pendingResult = runCatching { goAsync() }.getOrNull()
        val thread = Thread({
            try {
                WidgetUpdateEngine.update(appContext, widgetIds)
            } catch (t: Throwable) {
                Log.w(TAG, "widget update failed", t)
            } finally {
                runCatching { pendingResult?.finish() }
            }
        }, "mapsd3-widget-update")
        thread.isDaemon = true
        thread.start()
    }

    companion object {
        private const val TAG = "MiniMapWidget"

        const val ACTION_APPWIDGET_UPDATE = "android.appwidget.action.APPWIDGET_UPDATE"
        const val ACTION_WIDGET_REFRESH = "com.mapsd3.widget.ACTION_REFRESH"

        /** Broadcasts [ACTION_WIDGET_REFRESH] to the non-exported refresh receiver. */
        @JvmStatic
        fun requestUpdate(context: Context) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, MiniMapWidgetRefreshReceiver::class.java).apply {
                action = ACTION_WIDGET_REFRESH
            }
            appContext.sendBroadcast(intent)
        }

        /** Re-renders every widget instance on a background thread (theme/location changes). */
        @JvmStatic
        fun updateAll(context: Context) {
            val appContext = context.applicationContext
            val ids = allWidgetIds(appContext)
            if (ids.isEmpty()) return
            val thread = Thread({
                try {
                    WidgetUpdateEngine.update(appContext, ids)
                } catch (t: Throwable) {
                    Log.w(TAG, "widget update failed", t)
                }
            }, "mapsd3-widget-update-all")
            thread.isDaemon = true
            thread.start()
        }

        internal fun allWidgetIds(context: Context): IntArray = runCatching {
            AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, MiniMapWidgetProvider::class.java))
        }.getOrDefault(IntArray(0))
    }
}

/**
 * Non-exported receiver for the widget's own refresh button and in-app refresh requests.
 * Keeping it out of the exported [MiniMapWidgetProvider] prevents other apps from triggering
 * background widget updates.
 */
class MiniMapWidgetRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != MiniMapWidgetProvider.ACTION_WIDGET_REFRESH) return
        val appContext = context.applicationContext
        val ids = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
            ?.takeIf { it.isNotEmpty() }
            ?: MiniMapWidgetProvider.allWidgetIds(appContext)
        if (ids.isEmpty()) return
        val pendingResult = runCatching { goAsync() }.getOrNull()
        val thread = Thread({
            try {
                WidgetUpdateEngine.update(appContext, ids)
            } catch (t: Throwable) {
                Log.w("MiniMapWidget", "widget refresh failed", t)
            } finally {
                runCatching { pendingResult?.finish() }
            }
        }, "mapsd3-widget-refresh")
        thread.isDaemon = true
        thread.start()
    }
}

/** Pixel size of one widget instance, derived from the launcher-provided dp options. */
internal data class WidgetPixelSize(
    val widthDp: Int,
    val heightDp: Int,
    val widthPx: Int,
    val heightPx: Int,
)

/**
 * Background update pipeline shared by [MiniMapWidgetProvider] and [MiniMapWidgetProvider.updateAll].
 * All methods here are blocking and must be called from a worker thread.
 */
internal object WidgetUpdateEngine {
    private const val TAG = "MiniMapWidget"

    const val DEFAULT_WIDGET_DP = 250
    const val MIN_BITMAP_PX = 300
    const val MAX_BITMAP_PX = 1200

    // Disjoint request-code ranges so every widget instance gets its own PendingIntent.
    private const val OPEN_REQUEST_BASE = 0x10000
    private const val REFRESH_REQUEST_BASE = 0x20000

    fun update(context: Context, widgetIds: IntArray) {
        val appWidgetManager = AppWidgetManager.getInstance(context) ?: return
        val density = context.resources.displayMetrics.density.takeIf { it > 0f } ?: 1f
        val palette = readPalette(context)
        val location = WidgetLocationProvider.fetch(context)
        val center = location.location?.let { WidgetLatLon(it.latitude, it.longitude) }
        val loader = WidgetTileLoader(context)
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

        for (widgetId in widgetIds) {
            try {
                val options = runCatching { appWidgetManager.getAppWidgetOptions(widgetId) }.getOrNull()
                val size = widgetSize(options, density)
                val zoom = WidgetTileMath.widgetZoom(size.widthDp, size.heightDp)

                var tiles: Map<WidgetTile, Bitmap> = emptyMap()
                var offline = false
                if (center != null) {
                    val fractional = WidgetTileMath.lonLatToFractionalTile(center.longitude, center.latitude, zoom)
                    val requested = WidgetTileMath.visibleTiles(
                        centerX = fractional.x,
                        centerY = fractional.y,
                        widthPx = size.widthPx,
                        heightPx = size.heightPx,
                        zoom = zoom,
                        tileSize = WidgetTileMath.TILE_SIZE,
                    ).map { placement -> WidgetTile(zoom, placement.tileX, placement.tileY) }
                    val outcome = loader.load(requested)
                    tiles = outcome.bitmaps
                    offline = outcome.offline
                }

                val bitmap = WidgetMapRenderer.render(
                    widthPx = size.widthPx,
                    heightPx = size.heightPx,
                    center = center,
                    zoom = zoom,
                    tiles = tiles,
                    palette = palette,
                    density = density,
                )
                val views = buildRemoteViews(
                    context = context,
                    widgetId = widgetId,
                    bitmap = bitmap,
                    center = center,
                    permissionGranted = location.permissionGranted,
                    offline = offline,
                    timeFormat = timeFormat,
                )
                appWidgetManager.updateAppWidget(widgetId, views)
            } catch (t: Throwable) {
                Log.w(TAG, "failed to update widget $widgetId", t)
            }
        }
    }

    fun widgetSize(options: Bundle?, density: Float): WidgetPixelSize {
        val widthDp = (options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0)
            .takeIf { it > 0 } ?: DEFAULT_WIDGET_DP
        val heightDp = (options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0)
            .takeIf { it > 0 } ?: DEFAULT_WIDGET_DP
        return WidgetPixelSize(
            widthDp = widthDp,
            heightDp = heightDp,
            widthPx = (widthDp * density).roundToInt().coerceIn(MIN_BITMAP_PX, MAX_BITMAP_PX),
            heightPx = (heightDp * density).roundToInt().coerceIn(MIN_BITMAP_PX, MAX_BITMAP_PX),
        )
    }

    fun readPalette(context: Context): WidgetPalette {
        val prefs = context.getSharedPreferences(WidgetThemes.KEY_PREFS, Context.MODE_PRIVATE)
        val mapStyle = runCatching { prefs.getInt(WidgetThemes.KEY_MAP_STYLE, WidgetThemes.STYLE_AUTO) }
            .getOrDefault(WidgetThemes.STYLE_AUTO)
        val themeMode = runCatching { prefs.getString(WidgetThemes.KEY_THEME_MODE, "SYSTEM") }.getOrNull()
        val systemNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        return WidgetThemes.paletteFor(mapStyle, WidgetThemes.effectiveDark(themeMode, systemNight))
    }

    private fun buildRemoteViews(
        context: Context,
        widgetId: Int,
        bitmap: Bitmap,
        center: WidgetLatLon?,
        permissionGranted: Boolean,
        offline: Boolean,
        timeFormat: SimpleDateFormat,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_mini_map)
        views.setImageViewBitmap(R.id.widget_map_image, bitmap)
        views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_title_default))

        val coordsText: String
        val updatedText: String
        if (center == null) {
            coordsText = context.getString(
                if (permissionGranted) R.string.widget_locating else R.string.widget_need_permission,
            )
            updatedText = context.getString(R.string.widget_no_location)
        } else {
            coordsText = String.format(Locale.US, "%.3f, %.3f", center.latitude, center.longitude)
            updatedText = if (offline) {
                context.getString(R.string.widget_offline)
            } else {
                context.getString(R.string.widget_updated, timeFormat.format(Date()))
            }
        }
        views.setTextViewText(R.id.widget_coords, coordsText)
        views.setTextViewText(R.id.widget_updated, updatedText)
        views.setTextViewText(R.id.widget_attribution, context.getString(R.string.widget_attribution))
        views.setContentDescription(R.id.widget_refresh, context.getString(R.string.widget_refresh_content_description))

        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        // Tap on the map/root opens the app.
        val openIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            OPEN_REQUEST_BASE + widgetId,
            openIntent,
            flags,
        )
        views.setOnClickPendingIntent(R.id.widget_root, openPendingIntent)
        views.setOnClickPendingIntent(R.id.widget_map_image, openPendingIntent)

        // The non-exported refresh receiver updates this widget without going through the exported provider.
        val refreshIntent = Intent(context, MiniMapWidgetRefreshReceiver::class.java).apply {
            action = MiniMapWidgetProvider.ACTION_WIDGET_REFRESH
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(widgetId))
        }
        val refreshPendingIntent = PendingIntent.getBroadcast(
            context,
            REFRESH_REQUEST_BASE + widgetId,
            refreshIntent,
            flags,
        )
        views.setOnClickPendingIntent(R.id.widget_refresh, refreshPendingIntent)
        return views
    }
}
