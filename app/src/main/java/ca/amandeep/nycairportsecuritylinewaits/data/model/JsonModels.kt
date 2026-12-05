package ca.amandeep.nycairportsecuritylinewaits.data.model

import ca.amandeep.nycairportsecuritylinewaits.data.AirportCode
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import java.util.Date

@JsonClass(generateAdapter = true)
data class Queue(
    @field:Json(name = "timeInMinutes") val timeInMinutes: Int,
    @field:Json(name = "gate") val gate: String,
    @field:Json(name = "terminal") val terminal: String,
    @field:Json(name = "queueType") val queueType: QueueType,
    @field:Json(name = "queueOpen") val queueOpen: Boolean,
    @field:Json(name = "updateTime") val updateTime: Date,
    @field:Json(name = "isWaitTimeAvailable") val isWaitTimeAvailable: Boolean,
    @field:Json(name = "status") val status: String,
) {
    fun terminal(airportCode: AirportCode): Terminal {
        val identifier = terminal.trim().uppercase()
        return if (airportCode == AirportCode.SWF && (identifier == "1" || identifier == "MAIN")) {
            Terminal.SWF_MAIN
        } else {
            Terminal(airportCode, identifier)
        }
    }
}

enum class QueueType {
    Reg, TSAPre
}

data class Terminal(val airportCode: AirportCode, val identifier: String) {
    companion object {
        val EWR_A = Terminal(AirportCode.EWR, "A")
        val EWR_B = Terminal(AirportCode.EWR, "B")
        val EWR_C = Terminal(AirportCode.EWR, "C")
        val JFK_1 = Terminal(AirportCode.JFK, "1")
        val JFK_2 = Terminal(AirportCode.JFK, "2")
        val JFK_4 = Terminal(AirportCode.JFK, "4")
        val JFK_5 = Terminal(AirportCode.JFK, "5")
        val JFK_7 = Terminal(AirportCode.JFK, "7")
        val JFK_8 = Terminal(AirportCode.JFK, "8")
        val LGA_A = Terminal(AirportCode.LGA, "A")
        val LGA_B = Terminal(AirportCode.LGA, "B")
        val LGA_C = Terminal(AirportCode.LGA, "C")
        val LGA_D = Terminal(AirportCode.LGA, "D")
        val SWF_MAIN = Terminal(AirportCode.SWF, "Main")
    }
}
