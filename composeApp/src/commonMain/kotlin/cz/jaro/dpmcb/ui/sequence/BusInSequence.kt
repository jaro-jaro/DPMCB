package cz.jaro.dpmcb.ui.sequence

import cz.jaro.dpmcb.data.jikord.OnlineConnStopDelay
import cz.jaro.dpmcb.data.realtions.BusStop
import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.ShortLine

data class BusInSequence(
    val busName: BusName,
    val stops: List<BusStop>,
    val stopDelays: List<OnlineConnStopDelay>?,
    val lineNumber: ShortLine,
    val lowFloor: Boolean,
    val isRunning: Boolean,
    val shouldBeRunning: Boolean,
    val timeCodes: List<String>,
    val fixedCodes: List<String>,
    val lineCode: String,
    val lineInfo: String,
    val operatorInfo: String,
)