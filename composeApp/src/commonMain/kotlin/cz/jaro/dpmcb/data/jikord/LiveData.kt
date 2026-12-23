package cz.jaro.dpmcb.data.jikord

import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.SequenceCode
import kotlinx.serialization.Serializable

@Serializable
data class LiveData(
    val running: Map<BusName, OnlineConn> = emptyMap(),
    val notRunning: Map<SequenceCode, OfflineConn> = emptyMap(),
)
