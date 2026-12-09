package ca.amandeep.nycairportsecuritylinewaits.widget

import android.content.Context
import androidx.core.content.edit
import ca.amandeep.nycairportsecuritylinewaits.data.AirportCode
import ca.amandeep.nycairportsecuritylinewaits.data.AirportRepository
import ca.amandeep.nycairportsecuritylinewaits.data.model.QueueType
import ca.amandeep.nycairportsecuritylinewaits.data.model.Terminal
import ca.amandeep.nycairportsecuritylinewaits.ui.gateLabel
import ca.amandeep.nycairportsecuritylinewaits.ui.main.selectableAirports

internal data class WidgetState(
    val airport: AirportCode,
    val terminal: String,
    val gate: String,
    val preCheck: Boolean,
    val checked: Long = 0,
    val minutes: Int? = null,
    val closed: Boolean = false,
    val failed: Boolean = false,
) {
    val gateName = gate
        .takeUnless { it.startsWith("all", ignoreCase = true) }
        ?.let { gateLabel(Terminal(airport, terminal), it) }

    fun updated(result: AirportRepository.Result): WidgetState {
        val line = if (preCheck) QueueType.TSAPre else QueueType.Reg
        val queue = result.queues
            .firstOrNull {
                it.terminal(airport).identifier == terminal && it.gate == gate && it.queueType == line
            }?.takeUnless { it.status.equals("No Data Available", ignoreCase = true) }
        return copy(
            checked = result.metadata.lastUpdated,
            minutes = queue?.takeIf { it.queueOpen }?.timeInMinutes,
            closed = queue?.queueOpen == false,
            failed = false,
        )
    }
}

private fun Context.preferences(id: Int) = getSharedPreferences("airport_widget_$id", Context.MODE_PRIVATE)

internal fun Context.widgetState(id: Int): WidgetState? {
    val prefs = preferences(id)
    val airport = selectableAirports.firstOrNull { it.shortCode == prefs.getString("airport", null) } ?: return null
    return WidgetState(
        airport,
        prefs.getString("terminal", null) ?: return null,
        prefs.getString("gate", null) ?: return null,
        prefs.getBoolean("preCheck", false),
        prefs.getLong("checked", 0),
        prefs.getInt("minutes", -1).takeIf { it >= 0 },
        prefs.getBoolean("closed", false),
        prefs.getBoolean("failed", false),
    )
}

internal fun Context.saveWidget(id: Int, state: WidgetState?) {
    preferences(id).edit {
        clear()
        if (state != null) {
            putString("airport", state.airport.shortCode)
            putString("terminal", state.terminal)
            putString("gate", state.gate)
            putBoolean("preCheck", state.preCheck)
            putLong("checked", state.checked)
            putInt("minutes", state.minutes ?: -1)
            putBoolean("closed", state.closed)
            putBoolean("failed", state.failed)
        }
    }
}
