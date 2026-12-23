package cz.jaro.dpmcb.data.jikord

import cz.jaro.dpmcb.data.types.RegistrationPlate
import kotlinx.serialization.Serializable

@Serializable
data class OnlineConnDelays(
    val delays: List<OnlineConnStopDelay>,
    val vehicle: RegistrationPlate,
)