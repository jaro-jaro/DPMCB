package cz.jaro.dpmcb.data.realtions.now_running

import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.LongLine
import cz.jaro.dpmcb.data.types.SequenceCode
import cz.jaro.dpmcb.data.types.Table
import cz.jaro.dpmcb.data.types.Direction
import kotlinx.serialization.Serializable

@Serializable
data class BusOfNowRunning(
    val connName: BusName,
    val line: LongLine,
    val direction: Direction,
    val sequence: SequenceCode?,
    val tab: Table,
)
