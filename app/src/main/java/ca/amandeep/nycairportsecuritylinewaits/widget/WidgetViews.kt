package ca.amandeep.nycairportsecuritylinewaits.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import ca.amandeep.nycairportsecuritylinewaits.MainActivity
import ca.amandeep.nycairportsecuritylinewaits.R
import ca.amandeep.nycairportsecuritylinewaits.util.ConnectionState
import ca.amandeep.nycairportsecuritylinewaits.util.currentConnectivityState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.Duration.Companion.minutes

private val clock = DateTimeFormatter.ofPattern("h:mm a 'ET'", Locale.US).withZone(ZoneId.of("America/New_York"))

internal fun Context.renderWidget(id: Int, state: WidgetState) {
    val manager = AppWidgetManager.getInstance(this)
    val options = manager.getAppWidgetOptions(id)
    val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160)
    val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 160)
    val open = Intent(this, MainActivity::class.java)
        .setAction(Intent.ACTION_VIEW)
        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        .putExtra("airport", state.airport.shortCode)
        .putExtra("terminal", state.terminal)
    val generation = state.airport.refreshGeneration()
    val refresh = Intent(this, AirportWidget::class.java)
        .setAction(AirportWidget.REFRESH)
        .setIdentifier("${state.airport.shortCode}:$generation")
        .putExtra(AirportWidget.EXTRA_REFRESH_AIRPORT, state.airport.shortCode)
        .putExtra(AirportWidget.EXTRA_REFRESH_GENERATION, generation)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
    val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    val openAction = PendingIntent.getActivity(this, id, open, flags)
    val refreshAction = PendingIntent.getBroadcast(this, id, refresh, flags)

    fun layout(w: Int, h: Int) = widgetContent(state, w, h, state.refreshFeedback(id)).apply {
        setOnClickPendingIntent(R.id.widget_root, openAction)
        setOnClickPendingIntent(R.id.widget_refresh, refreshAction)
    }

    // Newer launchers can switch between portrait and landscape without another broadcast.
    @Suppress("DEPRECATION")
    val sizes = if (Build.VERSION.SDK_INT >= 31) {
        options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
    } else {
        null
    }
    val views = if (Build.VERSION.SDK_INT >= 31 && !sizes.isNullOrEmpty()) {
        RemoteViews(sizes.take(16).associateWith { layout(it.width.toInt(), it.height.toInt()) })
    } else {
        layout(width, height)
    }
    manager.updateAppWidget(id, views)
}

internal fun Context.widgetContent(
    state: WidgetState,
    width: Int,
    height: Int,
    feedback: WidgetRefreshFeedback = WidgetRefreshFeedback.Idle,
    now: Long = System.currentTimeMillis(),
): RemoteViews {
    val strip = height < 110
    val wide = !strip && width >= 300
    val layout = when {
        strip -> R.layout.widget_strip
        wide -> R.layout.widget_wide
        else -> R.layout.widget_compact
    }
    val age = now - state.checked
    val expired = age !in 0L until 30.minutes.inWholeMilliseconds
    val stale = state.failed || age >= 20.minutes.inWholeMilliseconds
    val minutes = state.minutes?.takeUnless { expired }
    val time = clock.format(Instant.ofEpochMilli(state.checked))
    val value = when {
        state.checked == 0L -> getString(R.string.wait_time_no_data)
        expired -> getString(R.string.widget_expired)
        state.closed -> getString(R.string.closed)
        minutes == null -> getString(R.string.wait_time_no_data)
        else -> minutes.toString()
    }
    val offline = state.failed && currentConnectivityState == ConnectionState.Unavailable
    val timestamp = when {
        offline && expired -> getString(R.string.offline_status)
        offline -> getString(R.string.widget_refresh_offline, time)
        expired -> getString(R.string.widget_retry)
        stale -> getString(R.string.widget_stale, time)
        wide -> getString(R.string.widget_checked, time)
        else -> time
    }
    val color = when {
        stale || minutes == null -> R.color.widget_secondary
        minutes < 10 -> R.color.widget_short
        minutes < 25 -> R.color.widget_medium
        else -> R.color.widget_long
    }
    val gate = state.gateName
    val terminal = when {
        wide -> getString(R.string.terminal) + state.terminal
        gate != null -> gate
        state.terminal.toIntOrNull() != null -> "T" + state.terminal
        else -> state.terminal
    }
    val location = getString(R.string.widget_location, state.airport.shortCode, terminal)
    val line = getString(if (state.preCheck) R.string.precheck else R.string.widget_general)
    return RemoteViews(packageName, layout).apply {
        val checking = feedback == WidgetRefreshFeedback.Checking
        val updated = feedback == WidgetRefreshFeedback.Updated && !state.failed
        setViewVisibility(R.id.widget_refresh_progress, if (checking) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.widget_refresh_icon, if (checking) View.INVISIBLE else View.VISIBLE)
        setImageViewResource(R.id.widget_refresh_icon, if (updated) R.drawable.widget_refresh_check else R.drawable.widget_refresh)
        setInt(
            R.id.widget_refresh,
            "setBackgroundResource",
            if (checking || updated || state.failed) R.drawable.widget_refresh_highlight else 0,
        )
        val refreshLabel = when {
            checking -> R.string.widget_refreshing
            updated -> R.string.widget_refresh_done
            state.failed -> R.string.widget_refresh_retry
            else -> R.string.widget_refresh
        }
        setContentDescription(R.id.widget_refresh, getString(refreshLabel))
        setTextViewText(R.id.widget_location, location)
        setTextViewText(R.id.widget_line, line)
        setTextViewText(R.id.widget_time, timestamp)
        setTextViewText(R.id.widget_wait, value)
        setViewVisibility(R.id.widget_unit, if (minutes == null) View.GONE else View.VISIBLE)
        if (Build.VERSION.SDK_INT >= 31) {
            setColor(R.id.widget_wait, "setTextColor", color)
        } else {
            setTextColor(R.id.widget_wait, getColor(color))
        }
        val narrow = strip && width < 300
        val short = !strip && !wide && height < 165
        val scale = resources.displayMetrics.density
        val paint = Paint().apply { typeface = Typeface.create(resources.getFont(R.font.google_sans_flex_variable), 700, false) }

        // Reserve room for adjacent fields before sizing variable-length readings and gate ranges.
        fun fit(id: Int, text: String, preferred: Int, available: Float, maxHeight: Float): Float {
            var px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, preferred.toFloat(), resources.displayMetrics)
            paint.textSize = px
            px *= minOf(1f, available.coerceAtLeast(1f) * scale / paint.measureText(text), maxHeight * scale / px)
            setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_PX, px)
            return px / scale
        }

        // Keep these splits in sync with the weighted columns in widget_strip and widget_wide.
        val timeWidth = when {
            narrow -> 0f
            strip -> (width * 0.23f).coerceAtMost(94f)
            wide -> (width - 40) * 0.57f - 6
            else -> width - 28f
        }
        val titleWidth = if (strip) (width - 70 - timeWidth) * 0.56f - 4 else timeWidth
        val numberWidth = when {
            wide -> (width - 40) * 0.43f
            strip -> (width - 70 - timeWidth) * 0.44f - 6
            else -> width - 60f
        }
        val unit = getString(R.string.min)
        val unitSize = fit(
            R.id.widget_unit,
            unit,
            if (wide) 19 else 17,
            numberWidth * 0.4f,
            if (wide) 21f else 17f,
        )
        paint.textSize = unitSize * scale
        val unitWidth = if (minutes == null) 0f else paint.measureText(unit) / scale + 5
        val digits = when {
            minutes == null -> if (wide) 28 else 21
            wide -> 86
            strip -> 52
            else -> 64
        }
        val maxDigits = when {
            wide -> height * 0.58f
            strip -> height * 0.65f
            else -> (height - 28) * 0.40f
        }
        fit(R.id.widget_wait, value, digits, numberWidth - unitWidth, maxDigits)
        val titleSize = when {
            wide -> 23
            strip -> 21
            else -> 26
        }
        val textLimit = when {
            strip -> height * 0.36f
            wide -> height * (if (gate == null) 0.18f else 0.15f)
            else -> (height - 28) * 0.17f
        }
        fit(R.id.widget_location, location, titleSize, titleWidth, textLimit)
        fit(R.id.widget_line, line, if (strip) 17 else 19, titleWidth, textLimit)
        if (!narrow) fit(R.id.widget_time, timestamp, if (short) 12 else 16, timeWidth, textLimit)
        if (strip) {
            setViewVisibility(R.id.widget_time, if (narrow) View.GONE else View.VISIBLE)
            if (narrow) {
                val detail = "$line · $timestamp"
                setTextViewText(R.id.widget_line, detail)
                fit(R.id.widget_line, detail, 17, titleWidth, textLimit)
            }
        }
        if (wide) {
            setViewVisibility(R.id.widget_gate, if (gate == null) View.GONE else View.VISIBLE)
            val gateText = gate?.let { getString(R.string.gate_range, it) }.orEmpty()
            setTextViewText(R.id.widget_gate, gateText)
            if (gate != null) fit(R.id.widget_gate, gateText, 17, titleWidth, textLimit)
            setViewVisibility(
                R.id.widget_landmark,
                if (gate == null && width >= 350 && minutes != null &&
                    minutes < 10
                ) {
                    View.VISIBLE
                } else {
                    View.GONE
                },
            )
        }
    }
}
