package cz.jaro.dpmcb.ui.departures

import cz.jaro.dpmcb.data.types.LongLine
import cz.jaro.dpmcb.data.types.Platform
import cz.jaro.dpmcb.data.types.StopName
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

data class DeparturesInfo(
    val stop: String,
    val setTime: LocalTime?,
    val date: LocalDate,
    val scrollIndex: Int = 0,
    val lineFilter: LongLine? = null,
    val stopFilter: StopName? = null,
    val platformFilter: Platform? = null,
    val compactMode: Boolean = false,
    val justDepartures: Boolean = false,
    val usedTime: LocalTime?,
)