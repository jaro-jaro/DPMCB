package cz.jaro.dpmcb.data.realtions.sequence

import cz.jaro.dpmcb.data.generated.Validity
import cz.jaro.dpmcb.data.helperclasses.Traction
import cz.jaro.dpmcb.data.realtions.RunsFromTo
import cz.jaro.dpmcb.data.types.SequenceCode

data class Sequence(
    val name: SequenceCode,
    val before: List<SequenceCode>,
    val buses: List<BusOfSequence>,
    val after: List<SequenceCode>,
    val commonTimeCodes: List<RunsFromTo>,
    val commonFixedCodes: String,
    val commonValidity: Validity?,
    val commonLineTraction: Traction?,
    val commonLineInfo: String?,
    val commonOperatorInfo: String?,
)
