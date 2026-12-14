package cz.jaro.dpmcb.data.realtions.now_running

import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.LongLine
import cz.jaro.dpmcb.data.types.SequenceCode
import cz.jaro.dpmcb.data.types.Direction

data class NowRunning(
    val busName: BusName,
    val lineNumber: LongLine,
    val direction: Direction,
    val sequence: SequenceCode?,
    val stops: List<StopOfNowRunning>,
)
