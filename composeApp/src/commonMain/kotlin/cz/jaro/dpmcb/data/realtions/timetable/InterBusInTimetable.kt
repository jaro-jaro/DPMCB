package cz.jaro.dpmcb.data.realtions.timetable

import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.StopName
import kotlinx.datetime.LocalTime

data class InterBusInTimetable(
    val departure: LocalTime,
    val busName: BusName,
    val destination: StopName,
    val stops: List<InterBusInTimetableStop>,
)