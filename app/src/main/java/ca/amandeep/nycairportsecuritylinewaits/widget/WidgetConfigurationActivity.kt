package ca.amandeep.nycairportsecuritylinewaits.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import ca.amandeep.nycairportsecuritylinewaits.R
import ca.amandeep.nycairportsecuritylinewaits.data.AirportCode
import ca.amandeep.nycairportsecuritylinewaits.data.AirportRepository
import ca.amandeep.nycairportsecuritylinewaits.data.model.Terminal
import ca.amandeep.nycairportsecuritylinewaits.data.sharedAirportRepository
import ca.amandeep.nycairportsecuritylinewaits.ui.gateLabel
import ca.amandeep.nycairportsecuritylinewaits.ui.main.selectableAirports
import ca.amandeep.nycairportsecuritylinewaits.ui.terminalSubtitleRes
import ca.amandeep.nycairportsecuritylinewaits.ui.theme.NYCAirportSecurityLineWaitsTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

class WidgetConfigurationActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (AppWidgetManager.getInstance(this).getAppWidgetInfo(id)?.provider != ComponentName(this, AirportWidget::class.java)) {
            finish()
            return
        }
        val previous = widgetState(id)
        val options = AppWidgetManager.getInstance(this).getAppWidgetOptions(id)
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 172)
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 172)
        setContent {
            NYCAirportSecurityLineWaitsTheme {
                Configuration(previous, width, height, onCancel = ::finish) { state ->
                    saveWidget(id, state)
                    renderWidget(id, state)
                    scheduleWidgets()
                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                    finish()
                }
            }
        }
    }
}

internal class ConfigurationViewModel : ViewModel() {
    sealed interface Load {
        data object Loading : Load

        data object Error : Load

        data class Ready(val airport: AirportCode, val result: AirportRepository.Result) : Load
    }

    val data = MutableStateFlow<Load>(Load.Loading)
    private var job: Job? = null

    fun load(airport: AirportCode) {
        job?.cancel()
        data.value = Load.Loading
        job = viewModelScope.launch {
            data.value = try {
                Load.Ready(airport, sharedAirportRepository.prefetch(airport))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.d(error, "Could not load widget options")
                Load.Error
            }
        }
    }
}

@Composable
private fun Configuration(
    previous: WidgetState?,
    width: Int,
    height: Int,
    onCancel: () -> Unit,
    model: ConfigurationViewModel = viewModel(),
    onSave: (WidgetState) -> Unit,
) {
    var airport by rememberSaveable { mutableStateOf(previous?.airport ?: AirportCode.JFK) }
    var terminalId by rememberSaveable { mutableStateOf(previous?.terminal) }
    var selectedGate by rememberSaveable { mutableStateOf(previous?.gate) }
    var preCheck by rememberSaveable { mutableStateOf(previous?.preCheck ?: false) }
    LaunchedEffect(airport) { model.load(airport) }
    val load by model.data.collectAsStateWithLifecycle()
    val result = (load as? ConfigurationViewModel.Load.Ready)?.takeIf { it.airport == airport }?.result
    val terminals = result?.queues.orEmpty().groupBy { it.terminal(airport) }
    val options = terminals.keys.sortedWith(compareBy({ it.identifier.toIntOrNull() ?: Int.MAX_VALUE }, { it.identifier }))
    val terminal = options.firstOrNull { it.identifier == terminalId } ?: options.firstOrNull()
    val gates = terminals[terminal]
        .orEmpty()
        .map { it.gate }
        .distinct()
        .sorted()
    val gate = selectedGate?.takeIf { it in gates } ?: gates.firstOrNull()
    val state = if (terminal != null && gate != null && result != null) {
        WidgetState(airport, terminal.identifier, gate, preCheck).updated(result)
    } else {
        null
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            Row(Modifier.padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCancel) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
                }
                Text(stringResource(R.string.widget_configure), style = MaterialTheme.typography.titleLarge)
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (state != null) {
                    val previewWidth = width.coerceIn(150, 370)
                    val previewHeight = if (height < 110) 92 else height.coerceIn(172, 200)
                    key(state) {
                        AndroidView(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(vertical = 8.dp)
                                .size(previewWidth.dp, previewHeight.dp),
                            factory = { context ->
                                val parent = FrameLayout(context)
                                context.widgetContent(state, previewWidth, previewHeight).apply(context, parent)
                            },
                        )
                    }
                }
                Section(R.string.widget_airport)
                Choices(selectableAirports.map { it.shortCode }, airport.shortCode) { index ->
                    val next = selectableAirports[index]
                    if (airport != next) {
                        airport = next
                        terminalId = null
                        selectedGate = null
                    }
                }
                when (load) {
                    ConfigurationViewModel.Load.Loading -> {
                        CircularProgressIndicator()
                    }

                    ConfigurationViewModel.Load.Error -> {
                        Text(stringResource(R.string.load_error_title))
                        Button(onClick = { model.load(airport) }) { Text(stringResource(R.string.try_again)) }
                    }

                    is ConfigurationViewModel.Load.Ready -> {
                        Section(R.string.widget_terminal)
                        for (option in options) {
                            TerminalChoice(option, option == terminal) {
                                if (terminal != option) {
                                    terminalId = option.identifier
                                    selectedGate = null
                                }
                            }
                        }
                        if (terminal != null && gates.size > 1) {
                            Section(R.string.gates)
                            val labels = gates.map { gateLabel(terminal, it) }
                            Choices(labels, gate?.let { gateLabel(terminal, it) }) { selectedGate = gates[it] }
                        }
                        Section(R.string.widget_line)
                        val lines = listOf(stringResource(R.string.widget_general), stringResource(R.string.precheck))
                        Choices(lines, lines[if (preCheck) 1 else 0]) { preCheck = it == 1 }
                    }
                }
            }
            Button(
                onClick = { state?.let(onSave) },
                enabled = state != null,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth().height(52.dp),
            ) {
                Text(stringResource(if (previous == null) R.string.widget_add else R.string.widget_save))
            }
        }
    }
}

@Composable
private fun Section(title: Int) {
    Text(
        stringResource(title),
        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun Choices(labels: List<String>, selection: String?, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { index, label ->
            val selected = label == selection
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                color = if (selected) colors.primary else colors.surfaceContainerHigh,
                contentColor = if (selected) colors.onPrimary else colors.onSurface,
            ) {
                Row(
                    Modifier
                        .selectable(selected, role = Role.RadioButton) { onSelect(index) }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun TerminalChoice(option: Terminal, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(stringResource(R.string.terminal) + option.identifier, style = MaterialTheme.typography.titleMedium)
        terminalSubtitleRes(option)?.let {
            Text(stringResource(it), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
