package ca.amandeep.nycairportsecuritylinewaits.widget

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.content.getSystemService
import ca.amandeep.nycairportsecuritylinewaits.data.AirportCode
import ca.amandeep.nycairportsecuritylinewaits.data.AirportRepository
import ca.amandeep.nycairportsecuritylinewaits.data.sharedAirportRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import kotlin.time.Duration.Companion.minutes

private const val JOB_ID = 7351

private fun Context.widgetIds() = AppWidgetManager.getInstance(this)
    .getAppWidgetIds(ComponentName(this, AirportWidget::class.java))

internal fun Context.scheduleWidgets() {
    val scheduler = getSystemService<JobScheduler>() ?: return
    if (scheduler.getPendingJob(JOB_ID) != null) return
    val job = JobInfo.Builder(JOB_ID, ComponentName(this, WidgetRefreshJob::class.java))
        .setPeriodic(15.minutes.inWholeMilliseconds)
        .setPersisted(true)
        .build()
    if (scheduler.schedule(job) != JobScheduler.RESULT_SUCCESS) Timber.w("Unable to schedule widget updates")
}

internal fun Context.publishWidgets(airport: AirportCode, result: AirportRepository.Result?) {
    for (id in widgetIds()) {
        val old = widgetState(id) ?: continue
        if (old.airport != airport) continue
        if (result != null && result.metadata.lastUpdated < old.checked) continue
        val state = result?.let(old::updated) ?: old.copy(failed = true)
        if (state != old) saveWidget(id, state)
        try {
            renderWidget(id, state)
        } catch (error: RuntimeException) {
            // Launcher failures must not trigger the app's network retry loop.
            Timber.w(error, "Could not update widget %d", id)
        }
    }
}

private suspend fun Context.refreshWidgets(airport: AirportCode, force: Boolean) {
    val result = try {
        withTimeoutOrNull(8_000) { sharedAirportRepository.fetch(airport, force) }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Timber.d(error, "Widget refresh failed for %s", airport)
        null
    }
    publishWidgets(airport, result)
}

class AirportWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != REFRESH) {
            super.onReceive(context, intent)
            return
        }
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val state = context.widgetState(id) ?: return
        context.renderWidget(id, state, refreshing = true)
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main.immediate).launch {
            try {
                context.applicationContext.refreshWidgets(state.airport, force = true)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        context.scheduleWidgets()
        ids.forEach { id -> context.widgetState(id)?.let { context.renderWidget(id, it) } }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        context.widgetState(id)?.let { context.renderWidget(id, it) }
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        ids.forEach { context.saveWidget(it, null) }
    }

    override fun onDisabled(context: Context) {
        context.getSystemService<JobScheduler>()?.cancel(JOB_ID)
    }

    companion object {
        const val REFRESH = "ca.amandeep.nycairportsecuritylinewaits.REFRESH_WIDGET"
    }
}

class WidgetRefreshJob : JobService() {
    private var refresh: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        refresh = CoroutineScope(Dispatchers.Main).launch {
            try {
                val airports = widgetIds().toList().mapNotNull { widgetState(it)?.airport }.distinct()
                for (airport in airports) refreshWidgets(airport, force = false)
            } finally {
                if (isActive) jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        refresh?.cancel()
        return false
    }
}
