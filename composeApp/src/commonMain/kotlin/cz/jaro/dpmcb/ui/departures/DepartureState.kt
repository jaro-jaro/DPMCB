package cz.jaro.dpmcb.ui.departures

import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.LongLine
import cz.jaro.dpmcb.data.types.Platform
import cz.jaro.dpmcb.data.types.Direction
import cz.jaro.dpmcb.data.helperclasses.Traction
import cz.jaro.dpmcb.data.realtions.StopType
import kotlinx.datetime.LocalDateTime
import kotlin.time.Duration

data class DepartureState(
    val destination: String,
    val currentNextStop: Pair<String, LocalDateTime>?,
    val platform: Platform?,
    val direction: Direction,
    val isLastStop: Boolean,
    val stopType: StopType,
    val lineNumber: LongLine,
    val time: LocalDateTime,
    val busName: BusName,
    val lineTraction: Traction,
    val vehicleTraction: Traction?,
    val delay: Duration?,
    val runsVia: List<String>,
)