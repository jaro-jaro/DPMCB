package cz.jaro.dpmcb.data.realtions.connection

import cz.jaro.dpmcb.data.types.Platform
import kotlinx.datetime.LocalTime
import kotlinx.serialization.Serializable

// TODO: Move!
@Serializable
data class StopNameTime(
    val name: String,
    val departure: LocalTime?,
    val arrival: LocalTime?,
    val time: LocalTime,
    val fixedCodes: String,
    val platform: Platform?,
)
