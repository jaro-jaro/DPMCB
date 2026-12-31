package cz.jaro.dpmcb.ui.bus

import cz.jaro.dpmcb.data.helperclasses.Traction
import cz.jaro.dpmcb.data.jikord.OnlineConnStopDelay
import cz.jaro.dpmcb.data.realtions.BusStop
import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.RegistrationNumber
import cz.jaro.dpmcb.data.types.RegistrationPlate
import cz.jaro.dpmcb.data.types.SequenceCode
import cz.jaro.dpmcb.data.types.ShortLine
import kotlinx.datetime.LocalDate
import kotlin.time.Duration

sealed interface BusState {

    sealed interface Exists : BusState {
        val busName: BusName
        val timeCodes: List<String>
        val fixedCodes: List<String>
        val lineCode: String
        val lineInfo: String
        val operatorInfo: String
        val deeplink: String
        val deeplink2: String
        val date: LocalDate
    }

    data class OK(
        override val busName: BusName,
        val part: IntRange?,
        val stops: List<BusStop>,
        val lineNumber: ShortLine,
        val lineTraction: Traction,
        val lowFloor: Boolean,
        override val timeCodes: List<String>,
        override val fixedCodes: List<String>,
        override val lineCode: String,
        override val lineInfo: String,
        override val operatorInfo: String,
        val sequence: SequenceCode?,
        val sequenceName: String?,
        val nextBus: BusName?,
        val previousBus: BusName?,
        override val deeplink: String,
        override val deeplink2: String,
        val restriction: Boolean,
        val traveledSegments: Int,
        val lineHeight: Float,
        val shouldBeOnline: Boolean,
        override val date: LocalDate,
        val online: OnlineState? = null,
    ) : Exists

    data class OnlineState(
        val stopDelays: List<OnlineConnStopDelay>,
        val vehiclePlate: RegistrationPlate? = null,
        val vehicleNumber: RegistrationNumber? = null,
        val vehicleName: String?,
        val vehicleTraction: Traction?,
        val running: RunningState? = null,
    )

    data class RunningState(
        val delay: Duration?,
        val nextStopIndex: Int?,
    )

    data object Loading : BusState

    data class DoesNotExist(
        val busName: BusName,
    ) : BusState

    data class DoesNotRun(
        override val busName: BusName,
        override val date: LocalDate,
        override val timeCodes: List<String>,
        override val fixedCodes: List<String>,
        override val lineCode: String,
        override val lineInfo: String,
        override val operatorInfo: String,
        override val deeplink: String,
        override val deeplink2: String,
        val runsNextTimeAfterToday: LocalDate?,
        val runsNextTimeAfterDate: LocalDate?,
    ) : Exists
}