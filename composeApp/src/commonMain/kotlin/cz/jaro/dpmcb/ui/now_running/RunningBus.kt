package cz.jaro.dpmcb.ui.now_running

import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.RegistrationNumber
import cz.jaro.dpmcb.data.types.RegistrationPlate
import cz.jaro.dpmcb.data.types.SequenceCode
import kotlinx.datetime.LocalDateTime
import kotlin.time.Duration

data class RunningBus(
    val busName: BusName,
    val nextStopName: String,
    val nextStopTime: LocalDateTime,
    val delay: Duration?,
    val vehiclePlate: RegistrationPlate?,
    val vehicleNumber: RegistrationNumber?,
    val sequence: SequenceCode?,
)