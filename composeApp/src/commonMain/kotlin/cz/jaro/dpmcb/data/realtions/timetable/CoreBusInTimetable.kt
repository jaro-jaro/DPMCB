package cz.jaro.dpmcb.data.realtions.timetable

import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.TimeCodeType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CoreBusInTimetable(
    val time: LocalTime,
    val connName: BusName,
    val stopName: String,
    val fixedCodes: String,
    val type: TimeCodeType,
    @SerialName("validfrom")
    val from: LocalDate,
    @SerialName("validto")
    val to: LocalDate,
)