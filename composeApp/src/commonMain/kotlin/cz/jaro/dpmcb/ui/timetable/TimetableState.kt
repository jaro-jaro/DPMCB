package cz.jaro.dpmcb.ui.timetable

import cz.jaro.dpmcb.data.realtions.timetable.BusInTimetable
import cz.jaro.dpmcb.data.types.LongLine
import cz.jaro.dpmcb.data.types.Platform
import kotlinx.datetime.LocalDate

sealed interface TimetableState {
    val lineNumber: LongLine
    val stop: String
    val platform: Platform
    val date: LocalDate
    data class Loading(
        override val date: LocalDate,
        override val lineNumber: LongLine,
        override val stop: String,
        override val platform: Platform,
    ) : TimetableState
    data class Success(
        val data: List<BusInTimetable>,
        val letters: List<Pair<Char, String>>,
        val mainDestinations: List<String>,
        override val date: LocalDate,
        override val lineNumber: LongLine,
        override val stop: String,
        override val platform: Platform,
    ) : TimetableState
}