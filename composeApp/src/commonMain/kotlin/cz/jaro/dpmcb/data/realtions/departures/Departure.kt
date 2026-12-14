package cz.jaro.dpmcb.data.realtions.departures

import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.LongLine
import cz.jaro.dpmcb.data.types.Platform
import cz.jaro.dpmcb.data.types.SequenceCode
import cz.jaro.dpmcb.data.types.Direction
import cz.jaro.dpmcb.data.types.VehicleType
import cz.jaro.dpmcb.data.realtions.StopType
import kotlinx.datetime.LocalTime

data class Departure(
    val name: String,
    val time: LocalTime,
    val stopIndexOnLine: Int,
    val busName: BusName,
    val line: LongLine,
    val direction: Direction,
    val vehicleType: VehicleType,
    val busStops: List<StopOfDeparture>,
    val stopType: StopType,
    val sequence: SequenceCode,
    val platform: Platform?,
)
