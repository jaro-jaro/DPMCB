package cz.jaro.dpmcb.data.jikord

import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.RegistrationPlate
import kotlinx.serialization.Serializable

@Serializable
data class OnlineSequenceDelays(
    val delays: Map<BusName, List<OnlineConnStopDelay>>,
    val vehicle: RegistrationPlate,
)