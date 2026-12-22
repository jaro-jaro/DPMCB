package cz.jaro.dpmcb.data.jikord

import kotlinx.serialization.Serializable

@Serializable
data class OnlineConnDelays(
    val delays: List<OnlineConnStopDelay>,
)