package cz.jaro.dpmcb.ui.now_running

import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.LongLine
import cz.jaro.dpmcb.data.types.RegistrationNumber
import cz.jaro.dpmcb.data.types.RegistrationPlate
import cz.jaro.dpmcb.data.types.SequenceCode

data class RunningVehicle(
    val busName: BusName,
    val vehiclePlate: RegistrationPlate?,
    val vehicleNumber: RegistrationNumber?,
    val sequence: SequenceCode?,
    val lineNumber: LongLine,
    val destination: String,
)