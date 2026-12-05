package ca.amandeep.nycairportsecuritylinewaits.ui.main

import ca.amandeep.nycairportsecuritylinewaits.data.AirportCode
import ca.amandeep.nycairportsecuritylinewaits.data.model.Queue
import ca.amandeep.nycairportsecuritylinewaits.data.model.QueueType
import ca.amandeep.nycairportsecuritylinewaits.data.model.Terminal
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.Date

class TerminalFeedTest {
    private val preCheck = Queue(
        timeInMinutes = 3,
        gate = "All Gates",
        terminal = "6",
        queueType = QueueType.TSAPre,
        queueOpen = true,
        updateTime = Date(0),
        isWaitTimeAvailable = true,
        status = "Open",
    )

    @Test
    fun newTerminalIdentifiersArePreservedAndKnownTerminalsStillMatch() {
        assertEquals(Terminal(AirportCode.JFK, "6"), preCheck.terminal(AirportCode.JFK))
        assertEquals(Terminal(AirportCode.EWR, "D"), preCheck.copy(terminal = " d ").terminal(AirportCode.EWR))
        assertEquals(Terminal.JFK_4, preCheck.copy(terminal = "4").terminal(AirportCode.JFK))
        assertEquals(Terminal.SWF_MAIN, preCheck.copy(terminal = "1").terminal(AirportCode.SWF))
    }

    @Test
    fun terminalWithOnlyPreCheckKeepsItsReading() {
        val queues = Queues(listOf(preCheck))

        assertNull(queues.general)
        assertEquals(preCheck, queues.preCheck)
    }
}
