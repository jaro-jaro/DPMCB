package cz.jaro.dpmcb.data.realtions.connection

import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.VehicleType

// TODO: Move!
data class GraphBus(
    val connName: BusName,
    val vehicleType: VehicleType?,
)
