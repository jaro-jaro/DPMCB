package cz.jaro.dpmcb.data.realtions

import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.LongLine
import cz.jaro.dpmcb.data.types.SequenceCode
import cz.jaro.dpmcb.data.types.VehicleType

data class BusInfo(
    val lowFloor: Boolean,
    val line: LongLine,
    val vehicleType: VehicleType,
    val connName: BusName,
    val sequence: SequenceCode?,
)