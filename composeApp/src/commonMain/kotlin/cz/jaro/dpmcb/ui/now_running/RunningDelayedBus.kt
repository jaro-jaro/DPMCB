package cz.jaro.dpmcb.ui.now_running

import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.LongLine
import cz.jaro.dpmcb.data.types.SequenceCode
import kotlin.time.Duration

data class RunningDelayedBus(
    val busName: BusName,
    val sequence: SequenceCode?,
    val delay: Duration?,
    val lineNumber: LongLine,
    val destination: String,
)