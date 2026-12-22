package cz.jaro.dpmcb.data.jikord

import cz.jaro.dpmcb.data.helperclasses.inSeconds
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

@Serializable
data class OnlineConnStopDelay(
    @Serializable(with = SecondsSerializer::class)
    val arrival: Duration,
    @Serializable(with = SecondsSerializer::class)
    val departure: Duration?,
)

class SecondsSerializer : KSerializer<Duration> {
    override val descriptor = PrimitiveSerialDescriptor("DurationSeconds", PrimitiveKind.INT)
    override fun serialize(encoder: Encoder, value: Duration) = encoder.encodeInt(value.inSeconds.toInt())
    override fun deserialize(decoder: Decoder) = decoder.decodeInt().seconds
}
