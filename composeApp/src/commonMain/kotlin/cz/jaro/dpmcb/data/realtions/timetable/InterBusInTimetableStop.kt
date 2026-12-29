package cz.jaro.dpmcb.data.realtions.timetable

import cz.jaro.dpmcb.data.types.Platform
import kotlinx.datetime.LocalTime

data class InterBusInTimetableStop(
    val stopName: String,
    val time: LocalTime?,
    val platform: Platform?,
)