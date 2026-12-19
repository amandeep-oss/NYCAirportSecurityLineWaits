@file:OptIn(
    ExperimentalAnimationApi::class,
)

package ca.amandeep.nycairportsecuritylinewaits.ui

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ca.amandeep.nycairportsecuritylinewaits.R
import ca.amandeep.nycairportsecuritylinewaits.data.model.Queue
import ca.amandeep.nycairportsecuritylinewaits.data.model.QueueType
import ca.amandeep.nycairportsecuritylinewaits.data.model.Terminal
import ca.amandeep.nycairportsecuritylinewaits.ui.main.Airport
import ca.amandeep.nycairportsecuritylinewaits.ui.main.MainUiState
import ca.amandeep.nycairportsecuritylinewaits.ui.main.Queues
import ca.amandeep.nycairportsecuritylinewaits.ui.theme.NYCAirportSecurityLineWaitsTheme
import ca.amandeep.nycairportsecuritylinewaits.ui.theme.isAppInDarkTheme
import ca.amandeep.nycairportsecuritylinewaits.ui.theme.surfaceColorAtElevation
import ca.amandeep.nycairportsecuritylinewaits.util.ConnectionState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import java.util.Date

private val OFFWHITE_BORDER = Color(0xFFF6F6F6)

private val TERMINAL_RED = Color(200, 60, 43)
private val TERMINAL_BLUE = Color(18, 50, 154)
private val TERMINAL_GREEN = Color(79, 174, 79)
private val TERMINAL_YELLOW = Color(248, 207, 70)

@Composable
fun AirportScreen(
    uiState: MainUiState.Valid,
    connectivityState: ConnectionState,
    modifier: Modifier = Modifier,
    initialTerminal: String? = null,
) {
    val isStale = uiState.hasError || connectivityState == ConnectionState.Unavailable
    Column(modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = isStale,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            ErrorBar(
                connectivityState = connectivityState,
                lastUpdated = uiState.lastUpdated,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
            )
        }
        val initialIndex = uiState.airport.terminals.indexOfFirst { it.first.identifier == initialTerminal }
        LazyColumn(
            state = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex.coerceAtLeast(0)),
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = if (isStale) 12.dp else 16.dp,
                end = 16.dp,
                bottom = 16.dp,
            ),
        ) {
            items(uiState.airport.terminals) { (terminal, gates) ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(6.dp),
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                ) {
                    LoadedAirportCard(gates, terminal, isStale)
                }
            }
        }
    }
}

private const val SHOW_TERMINAL_ICONS = false
private val newarkGateRange = Regex("""B?(\d+)\s*[-–]\s*B?(\d+)""", RegexOption.IGNORE_CASE)

@Composable
private fun LoadedAirportCard(
    gates: ImmutableList<Pair<String, Queues>>,
    terminal: Terminal,
    isStale: Boolean,
) {
    val isDarkTheme = isAppInDarkTheme()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
    )
    val titleStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
    val singleGateGroup =
        gates.firstOrNull()?.first?.startsWith("all", ignoreCase = true) == true
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (terminal != Terminal.SWF_MAIN && SHOW_TERMINAL_ICONS) {
                Text(
                    terminal.identifier,
                    modifier = Modifier
                        .let { m ->
                            val whiteBorder = if (isDarkTheme) {
                                LocalContentColor.current
                            } else {
                                OFFWHITE_BORDER
                            }
                            when (terminal) {
                                Terminal.EWR_A -> {
                                    m.roundedTerminalHeader(TERMINAL_RED, whiteBorder)
                                }

                                Terminal.EWR_B -> {
                                    m.roundedTerminalHeader(
                                        TERMINAL_BLUE,
                                        whiteBorder,
                                        shiftedDown = true,
                                    )
                                }

                                Terminal.EWR_C -> {
                                    m.roundedTerminalHeader(
                                        TERMINAL_GREEN,
                                        whiteBorder,
                                    )
                                }

                                Terminal.JFK_1, Terminal.LGA_B -> {
                                    m.squareTerminalHeader(
                                        TERMINAL_GREEN,
                                        whiteBorder,
                                    )
                                }

                                Terminal.JFK_4 -> {
                                    m.squareTerminalHeader(TERMINAL_BLUE, whiteBorder)
                                }

                                Terminal.JFK_5 -> {
                                    m.squareTerminalHeader(
                                        TERMINAL_YELLOW,
                                        Color.Black,
                                    )
                                }

                                Terminal.JFK_8, Terminal.LGA_C -> {
                                    m.squareTerminalHeader(
                                        TERMINAL_RED,
                                        whiteBorder,
                                    )
                                }

                                Terminal.LGA_A -> {
                                    m.squareTerminalHeader(TERMINAL_BLUE, whiteBorder)
                                }

                                else -> {
                                    m.squareTerminalHeader(
                                        MaterialTheme.colorScheme.primary,
                                        whiteBorder,
                                    )
                                }
                            }
                        }.badgeLayout(
                            offsetX = if (terminal == Terminal.EWR_B) 3.dp.value.toInt() else 0,
                        ),
                    fontSize = when (terminal) {
                        Terminal.EWR_A, Terminal.EWR_B, Terminal.EWR_C -> 20.sp
                        else -> 25.sp
                    },
                    color = when (terminal) {
                        Terminal.JFK_5 -> Color.Black
                        else -> if (isDarkTheme) LocalContentColor.current else Color.White
                    },
                    fontWeight = if (terminal == Terminal.EWR_B) FontWeight.SemiBold else FontWeight.Black,
                )
            }
            Text(
                text = when (terminal) {
                    Terminal.SWF_MAIN -> stringResource(R.string.main_terminal)
                    else -> (stringResource(R.string.terminal) + terminal.identifier).trimEnd()
                },
                modifier = Modifier.alignByBaseline(),
                style = titleStyle,
            )
            terminalSubtitleRes(terminal)?.let { subtitleRes ->
                Text(
                    text = stringResource(subtitleRes),
                    modifier = Modifier.alignByBaseline(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (singleGateGroup) {
            val queues = gates.first().second
            QueueReadings(queues, labelStyle, isStale, showPrecheck = queues.preCheck?.queueOpen == true)
        } else if (gates.isNotEmpty()) {
            GateWaitTimes(gates, terminal, labelStyle, isStale)
        }
    }
}

@Composable
private fun GateWaitTimes(
    gates: ImmutableList<Pair<String, Queues>>,
    terminal: Terminal,
    labelStyle: TextStyle,
    isStale: Boolean,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val useTable = maxWidth / LocalDensity.current.fontScale >= 250.dp
        Column(verticalArrangement = Arrangement.spacedBy(if (useTable) 8.dp else 12.dp)) {
            if (useTable) {
                GateTableRow(
                    gate = { Text(stringResource(R.string.gates).uppercase(), style = labelStyle) },
                    general = { QueueLabel(labelStyle) },
                    precheck = { QueueLabel(labelStyle, precheck = true) },
                )
            }
            gates.forEachIndexed { index, (gate, queues) ->
                val allGates = gate.equals("All gates", ignoreCase = true)
                val gateName = if (allGates) {
                    stringResource(R.string.all)
                } else {
                    gateLabel(terminal, gate)
                }
                if (useTable) {
                    GateTableRow(
                        gate = { Text(gateName, style = MaterialTheme.typography.bodySmall) },
                        general = { QueueReading(queues.general, isStale) },
                        precheck = { QueueReading(queues.preCheck, isStale, precheck = true) },
                    )
                } else {
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (allGates) {
                                stringResource(R.string.all_gates)
                            } else {
                                stringResource(R.string.gate_range, gateName)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        QueueReadings(queues, labelStyle, isStale, showPrecheck = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun GateTableRow(
    gate: @Composable () -> Unit,
    general: @Composable () -> Unit,
    precheck: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) { gate() }
        Box(Modifier.weight(1.25f)) { general() }
        Box(Modifier.weight(1.1f)) { precheck() }
    }
}

@Composable
private fun QueueReadings(
    queues: Queues,
    labelStyle: TextStyle,
    isStale: Boolean,
    showPrecheck: Boolean,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val useColumns = showPrecheck && maxWidth / LocalDensity.current.fontScale >= 160.dp
        Column(verticalArrangement = Arrangement.spacedBy(if (useColumns) 4.dp else 8.dp)) {
            if (useColumns) {
                val columns = Arrangement.spacedBy(16.dp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = columns) {
                    QueueLabel(labelStyle, modifier = Modifier.weight(1f))
                    QueueLabel(labelStyle, modifier = Modifier.weight(1f), precheck = true)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = columns) {
                    QueueReading(queues.general, isStale, modifier = Modifier.weight(1f))
                    QueueReading(queues.preCheck, isStale, modifier = Modifier.weight(1f), precheck = true)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    QueueLabel(labelStyle)
                    QueueReading(queues.general, isStale)
                }
                if (showPrecheck) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        QueueLabel(labelStyle, precheck = true)
                        QueueReading(queues.preCheck, isStale, precheck = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueLabel(
    labelStyle: TextStyle,
    modifier: Modifier = Modifier,
    precheck: Boolean = false,
) {
    if (precheck) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = stringResource(R.string.pre_short), style = labelStyle)
            PrecheckBadge(color = labelStyle.color, contentDescription = stringResource(R.string.precheck))
        }
    } else {
        Text(
            text = stringResource(R.string.general_line).uppercase(),
            modifier = modifier,
            style = labelStyle,
        )
    }
}

@Composable
private fun PrecheckBadge(
    color: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val fillColor = color.copy(alpha = 0.18f)
    Box(
        modifier = modifier
            .size(14.dp)
            .background(fillColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = contentDescription,
            modifier = Modifier.size(9.dp),
            tint = color,
        )
    }
}

private fun Modifier.roundedTerminalHeader(
    backgroundColor: Color,
    foregroundColor: Color,
    shiftedDown: Boolean = false,
) =
    drawBehind {
        drawStrokedRoundedTriangle(backgroundColor, foregroundColor, shiftedDown)
    }

private fun DrawScope.drawStrokedRoundedTriangle(
    backgroundColor: Color,
    foregroundColor: Color,
    shiftedDown: Boolean,
) {
    drawRoundedTriangle(
        backgroundColor = backgroundColor,
        shiftedDown = shiftedDown,
    )
    drawRoundedTriangle(
        factor = 0.97f,
        backgroundColor = foregroundColor,
        shiftedDown = shiftedDown,
    )
    drawRoundedTriangle(
        factor = 0.86f,
        backgroundColor = backgroundColor,
        shiftedDown = shiftedDown,
    )
}

private fun DrawScope.drawRoundedTriangle(
    factor: Float = 1f,
    backgroundColor: Color,
    shiftedDown: Boolean,
) {
    val factorX = 2.2f * factor
    val factorY = 2.0f * factor
    val offsetFactorY = (if (shiftedDown) 0.39f else 0.32f) * factor
    val rect = Rect(
        offset = Offset(
            x = -size.width * (factorX - 1f) / 2f,
            y = -size.height * (factorY - 1f) / 2f - size.height * offsetFactorY,
        ),
        size = Size(size.width * factorX, size.height * factorY),
    )
    val trianglePath = Path().apply {
        moveTo(rect.topCenter)
        lineTo(rect.bottomRight)
        lineTo(rect.bottomLeft)
        // note that two more point repeats needed to round all corners
        lineTo(rect.topCenter)
        lineTo(rect.bottomRight)
    }

    drawIntoCanvas { canvas ->
        canvas.drawOutline(
            outline = Outline.Generic(trianglePath),
            paint = Paint().apply {
                color = backgroundColor
                pathEffect =
                    PathEffect.cornerPathEffect(rect.maxDimension / 1.5f)
            },
        )
    }
}

private fun Path.moveTo(offset: Offset) = moveTo(offset.x, offset.y)

private fun Path.lineTo(offset: Offset) = lineTo(offset.x, offset.y)

private fun Modifier.squareTerminalHeader(backgroundColor: Color, foregroundColor: Color) =
    this
        .background(
            shape = RectangleShape,
            color = backgroundColor,
        ).border(
            0.5.dp,
            shape = RectangleShape,
            color = foregroundColor,
        )

private fun Modifier.badgeLayout(offsetX: Int = 0, offsetY: Int = 0) =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)

        val width = maxOf(placeable.width, placeable.height) - 18.sp.value.toInt()
        layout(width, width) {
            placeable.place(
                x = (width - placeable.width) / 2 + offsetX,
                y = (-18.sp.value.toInt() / 1.5f).toInt() + offsetY,
            )
        }
    }

@Composable
private fun QueueReading(
    queue: Queue?,
    isStale: Boolean,
    modifier: Modifier = Modifier,
    precheck: Boolean = false,
) {
    val unavailable = queue == null || queue.status.equals("No Data Available", ignoreCase = true)
    if (!unavailable && queue?.queueOpen == true) {
        Time(targetTime = queue.timeInMinutes, isStale = isStale, modifier = modifier)
        return
    }
    val status = stringResource(
        when {
            unavailable && precheck -> R.string.wait_time_no_data
            unavailable -> R.string.wait_time_unavailable
            else -> R.string.closed
        },
    )
    val description = if (precheck) stringResource(R.string.precheck_status, status) else status
    Text(
        text = status,
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        style = MaterialTheme.typography.bodySmall.copy(
            fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.SemiBold,
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Time(
    targetTime: Int,
    modifier: Modifier = Modifier,
    isStale: Boolean = false,
) {
    Crossfade(
        targetState = targetTime,
        modifier,
        label = "time crossfade",
    ) { time ->
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val color = if (isStale) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                waitTimeColor(time)
            }
            Text(
                time.toString(),
                modifier = Modifier.alignByBaseline(),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = color,
                ),
                maxLines = 1,
            )
            Text(
                when (time) {
                    1 -> stringResource(R.string.min)
                    else -> stringResource(R.string.mins)
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alignByBaseline(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                ),
            )
        }
    }
}

@Composable
private fun waitTimeColor(
    time: Int,
): Color {
    val isDarkTheme = isAppInDarkTheme()
    val scheme = MaterialTheme.colorScheme
    val accent = when {
        time < 10 -> if (isDarkTheme) Color(0xFF81C784) else Color(0xFF1B6928)
        time < 25 -> if (isDarkTheme) Color(0xFFFFF176) else Color(0xFF805900)
        else -> if (isDarkTheme) Color(0xFFE57373) else Color(0xFFB3261E)
    }

    val foreground = accent.luminance()
    val background = scheme.surfaceColorAtElevation(6.dp).luminance()
    val contrast = (maxOf(foreground, background) + 0.05f) / (minOf(foreground, background) + 0.05f)
    return if (contrast >= 4.5f) accent else scheme.onSurface
}

internal fun gateLabel(terminal: Terminal, gate: String): String {
    if (terminal == Terminal.EWR_B) {
        newarkGateRange.matchEntire(gate.trim())?.let { range ->
            val (first, last) = range.destructured
            return "B$first–B$last"
        }
    }
    return gate.replace(" - ", "-").replace("-", " - ")
}

internal fun terminalSubtitleRes(
    terminal: Terminal,
): Int? = when (terminal) {
    Terminal.LGA_A -> R.string.terminal_subtitle_lga_a
    Terminal.LGA_C -> R.string.terminal_subtitle_lga_c
    Terminal.EWR_C -> R.string.terminal_subtitle_ewr_c
    Terminal.JFK_1 -> R.string.terminal_subtitle_jfk_1
    Terminal.JFK_4 -> R.string.terminal_subtitle_jfk_4
    Terminal.JFK_5 -> R.string.terminal_subtitle_jfk_5
    Terminal.JFK_6 -> R.string.terminal_subtitle_jfk_6
    Terminal.JFK_8 -> R.string.terminal_subtitle_jfk_8
    else -> null
}

@Preview
@Preview(uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun AirportPreview() {
    NYCAirportSecurityLineWaitsTheme {
        Surface {
            AirportScreen(
                MainUiState.Valid(
                    lastUpdated = System.currentTimeMillis(),
                    airport = Airport(
                        persistentListOf(
                            Terminal.JFK_1 to persistentListOf(
                                "10-18" to Queues(
                                    general = Queue(
                                        timeInMinutes = 50,
                                        gate = "10-18",
                                        terminal = "1",
                                        queueType = QueueType.Reg,
                                        queueOpen = false,
                                        updateTime = Date(),
                                        isWaitTimeAvailable = false,
                                        status = "Open",
                                    ),
                                    preCheck = Queue(
                                        timeInMinutes = 2,
                                        gate = "10-18",
                                        terminal = "1",
                                        queueType = QueueType.TSAPre,
                                        queueOpen = false,
                                        updateTime = Date(),
                                        isWaitTimeAvailable = false,
                                        status = "Open",
                                    ),
                                ),
                                "20-28" to Queues(
                                    general = Queue(
                                        timeInMinutes = 50,
                                        gate = "10-18",
                                        terminal = "1",
                                        queueType = QueueType.Reg,
                                        queueOpen = true,
                                        updateTime = Date(),
                                        isWaitTimeAvailable = true,
                                        status = "Open",
                                    ),
                                    preCheck = Queue(
                                        timeInMinutes = 20,
                                        gate = "10-18",
                                        terminal = "1",
                                        queueType = QueueType.TSAPre,
                                        queueOpen = true,
                                        updateTime = Date(),
                                        isWaitTimeAvailable = true,
                                        status = "Open",
                                    ),
                                ),
                                "30-39" to Queues(
                                    general = Queue(
                                        timeInMinutes = 50,
                                        gate = "10-18",
                                        terminal = "1",
                                        queueType = QueueType.Reg,
                                        queueOpen = true,
                                        updateTime = Date(),
                                        isWaitTimeAvailable = true,
                                        status = "Open",
                                    ),
                                    preCheck = Queue(
                                        timeInMinutes = 2,
                                        gate = "10-18",
                                        terminal = "1",
                                        queueType = QueueType.TSAPre,
                                        queueOpen = true,
                                        updateTime = Date(),
                                        isWaitTimeAvailable = true,
                                        status = "Open",
                                    ),
                                ),
                            ),
                            Terminal.EWR_A to persistentListOf(),
                            Terminal.EWR_B to persistentListOf(),
                            Terminal.EWR_C to persistentListOf(),
                            Terminal.JFK_4 to persistentListOf(
                                "All" to Queues(
                                    general = Queue(
                                        timeInMinutes = 50,
                                        gate = "All",
                                        terminal = "1",
                                        queueType = QueueType.Reg,
                                        queueOpen = true,
                                        updateTime = Date(),
                                        isWaitTimeAvailable = false,
                                        status = "Open",
                                    ),
                                    preCheck = Queue(
                                        timeInMinutes = 2,
                                        gate = "All",
                                        terminal = "1",
                                        queueType = QueueType.TSAPre,
                                        queueOpen = false,
                                        updateTime = Date(),
                                        isWaitTimeAvailable = false,
                                        status = "Open",
                                    ),
                                ),
                            ),
                            Terminal.JFK_6 to persistentListOf(
                                "All" to Queues(general = null, preCheck = null),
                            ),
                            Terminal.LGA_C to persistentListOf(),
                        ),
                    ),
                ),
                ConnectionState.Available,
            )
        }
    }
}
