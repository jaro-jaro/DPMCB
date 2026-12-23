package cz.jaro.dpmcb.data.jikord

import cz.jaro.dpmcb.data.types.RegistrationPlate
import cz.jaro.dpmcb.data.types.SequenceCode
import kotlinx.datetime.LocalTime
import kotlinx.serialization.Serializable

sealed interface ConnFromMap {
    val vehicle: RegistrationPlate?
}

@Serializable
data class OnlineConn(
    val delay: Int?,
    override val vehicle: RegistrationPlate?,
    val nextStopTime: LocalTime?,
    val sequence: SequenceCode,
) : ConnFromMap

@Serializable
data class OfflineConn(
    override val vehicle: RegistrationPlate,
) : ConnFromMap