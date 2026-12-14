package cz.jaro.dpmcb.data.realtions

import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.LongLine
import cz.jaro.dpmcb.data.types.Platform
import cz.jaro.dpmcb.data.types.Direction
import kotlinx.datetime.LocalDateTime

data class BusStop(
    val time: LocalDateTime,
    val arrival: LocalDateTime?,
    val name: String,
    val line: LongLine,
    val connName: BusName,
    val direction: Direction,
    val type: StopType,
    val platform: Platform?,
)