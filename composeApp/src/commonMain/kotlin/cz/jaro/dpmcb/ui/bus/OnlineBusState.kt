package cz.jaro.dpmcb.ui.bus

import cz.jaro.dpmcb.data.jikord.OnlineConnStopDelay
import cz.jaro.dpmcb.data.types.RegistrationPlate
import kotlinx.datetime.LocalTime
import kotlin.time.Duration

data class OnlineBusState(
    val delay: Duration? = null,
    val nextStopTime: LocalTime? = null,
    val stopDelays: List<OnlineConnStopDelay> = listOf(),
    val vehiclePlate: RegistrationPlate? = null,
)