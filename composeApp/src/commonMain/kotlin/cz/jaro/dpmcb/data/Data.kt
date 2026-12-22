package cz.jaro.dpmcb.data

import cz.jaro.dpmcb.data.helperclasses.SequenceType
import cz.jaro.dpmcb.data.helperclasses.Traction
import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.Direction
import cz.jaro.dpmcb.data.types.LineStopNumber
import cz.jaro.dpmcb.data.types.LongLine
import cz.jaro.dpmcb.data.types.Platform
import cz.jaro.dpmcb.data.types.SequenceCode
import cz.jaro.dpmcb.data.types.SequenceGroup
import cz.jaro.dpmcb.data.types.Table
import cz.jaro.dpmcb.ui.loading.TableType
import kotlinx.datetime.LocalDate
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.serializer

class SequenceConnectionSerializer : KSerializer<Pair<SequenceCode, SequenceCode>> {
    private val serializer = ListSerializer(serializer<SequenceCode>())
    override val descriptor = serializer.descriptor
    override fun serialize(encoder: Encoder, value: Pair<SequenceCode, SequenceCode>) =
        encoder.encodeSerializableValue(serializer, value.toList())

    override fun deserialize(decoder: Decoder) =
        decoder.decodeSerializableValue(serializer).let { it[0] to it[1] }
}

typealias DividedSequencesWithMultipleBuses = List<SequenceCode>
typealias LineTraction = Map<Traction, List<LongLine>>
typealias SequenceConnections = List<@Serializable(with = SequenceConnectionSerializer::class) Pair<SequenceCode, SequenceCode>>
typealias SequenceTypes = Map<Char, SequenceType>

@Serializable
data class SequencesFile(
    @SerialName($$"$schema")
    val schema: String = "",
    val dividedSequencesWithMultipleBuses: DividedSequencesWithMultipleBuses = emptyList(),
    val lineTraction: LineTraction = emptyMap(),
    val sequenceConnections: SequenceConnections = emptyList(),
    val sequenceTypes: SequenceTypes = emptyMap(),
    val groups: Map<SequenceGroup, Group>,
)

@Serializable
data class Group(
    val validity: GroupValidity,
    val dividedSequencesWithMultipleBuses: DividedSequencesWithMultipleBuses = emptyList(),
    val lineTraction: LineTraction = emptyMap(),
    val sequenceConnections: SequenceConnections = emptyList(),
    val sequenceTypes: SequenceTypes = emptyMap(),
    val label: String = "",
    val sequences: Map<SequenceCode, List<BusName>>,
)

@Serializable
data class GroupValidity(
    val validFrom: LocalDate,
    val validTo: LocalDate,
)

@Serializable
data class Versions(
    val dataVersion: Int,
    val schemaVersion: Int,
    val sequencesVersion: Int,
    val platformsVersion: Int,
)

inline fun Versions.any(predicate: (Int) -> Boolean) = listOf(
    dataVersion,
    schemaVersion,
    sequencesVersion,
    platformsVersion,
).any(predicate)

inline fun Versions.zipAny(other: Versions, predicate: (Int, Int) -> Boolean) = listOf(
    dataVersion to other.dataVersion,
    schemaVersion to other.schemaVersion,
    sequencesVersion to other.sequencesVersion,
    platformsVersion to other.platformsVersion,
).any { [v1, v2] -> predicate(v1, v2) }

typealias DataFile = Map<Table, Map<TableType, List<List<String>>>>
typealias PlatformsFile = Map<LongLine, Map<Direction, Map<LineStopNumber, Platform>>>

@Serializable
data class VersionedData(
    val version: Int,
    val data: DataFile,
)

@Serializable
data class VersionedSequences(
    val version: Int,
    val sequences: SequencesFile,
)

@Serializable
data class VersionedPlatforms(
    val version: Int,
    val platforms: PlatformsFile,
)

@Serializable
data class DownloadedData(
    val versions: Versions = Versions(-1, -1, -1, -1),
    val rawPlatforms: PlatformsFile = emptyMap(),
    val dividedSequencesWithMultipleBuses: DividedSequencesWithMultipleBuses = emptyList(),
    val linesTraction: LineTraction = emptyMap(),
    val sequenceConnections: SequenceConnections = emptyList(),
    val sequenceTypes: SequenceTypes = emptyMap(),
)