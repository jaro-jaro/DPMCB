package cz.jaro.dpmcb.data

import com.russhwolf.settings.ExperimentalSettingsApi
import com.russhwolf.settings.ObservableSettings
import com.russhwolf.settings.coroutines.getBooleanOrNullStateFlow
import com.russhwolf.settings.coroutines.getStringOrNullStateFlow
import com.russhwolf.settings.set
import cz.jaro.dpmcb.data.helperclasses.IO
import cz.jaro.dpmcb.data.helperclasses.MutateLambda
import cz.jaro.dpmcb.data.helperclasses.Traction
import cz.jaro.dpmcb.data.helperclasses.fromJson
import cz.jaro.dpmcb.data.helperclasses.mapState
import cz.jaro.dpmcb.data.helperclasses.toJson
import cz.jaro.dpmcb.data.helperclasses.unaryPlus
import cz.jaro.dpmcb.data.types.LongLine
import cz.jaro.dpmcb.data.types.SequenceCode
import cz.jaro.dpmcb.data.types.SequenceModifiers
import cz.jaro.dpmcb.data.types.VehicleType
import cz.jaro.dpmcb.data.types.generic
import cz.jaro.dpmcb.data.types.hasPart
import cz.jaro.dpmcb.data.types.hasType
import cz.jaro.dpmcb.data.types.line
import cz.jaro.dpmcb.data.types.modifiers
import cz.jaro.dpmcb.data.types.part
import cz.jaro.dpmcb.data.types.sequenceNumber
import cz.jaro.dpmcb.data.types.typeChar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json

interface LocalSettingsDataSource {
    val settings: StateFlow<Settings>
    fun changeSettings(update: MutateLambda<Settings>)

    val loadedData: StateFlow<DownloadedData>
    fun changeLoadedData(update: MutateLambda<DownloadedData>)

    val hasCard: StateFlow<Boolean>
    fun changeCard(value: Boolean)
}

val LocalSettingsDataSource.versions get() = loadedData.value.versions
val LocalSettingsDataSource.dividedSequencesWithMultipleBuses get() = loadedData.value.dividedSequencesWithMultipleBuses
val LocalSettingsDataSource.linesTraction get() = loadedData.value.linesTraction
val LocalSettingsDataSource.sequenceConnections get() = loadedData.value.sequenceConnections
val LocalSettingsDataSource.sequenceTypes get() = loadedData.value.sequenceTypes

context(m: LocalSettingsDataSource) fun SequenceModifiers.type() = typeChar()?.let { m.sequenceTypes[it] }

fun LocalSettingsDataSource.lineTraction(line: LongLine, type: VehicleType) =
    linesTraction.entries.find { [_, lines] -> line in lines }?.key
        ?: when (type) {
            TROLEJBUS -> Traction.Trolleybus
            AUTOBUS -> Traction.Diesel
            else -> Traction.Other
        }

fun LocalSettingsDataSource.getSequenceComparator(): Comparator<SequenceCode> {
    return compareBy<SequenceCode> {
        0
    }.thenBy {
        it.modifiers().typeChar()?.let { type ->
            sequenceTypes[type]?.order
        } ?: 0
    }.thenBy {
        it.line().toIntOrNull() ?: 20
    }.thenBy {
        it.sequenceNumber()
    }.thenBy {
        it.modifiers().part()
    }
}

context(m: LocalSettingsDataSource) fun SequenceCode.seqName() = let {
    val m = modifiers()
    val [typeNominative, typeGenitive] = m.type()?.let { type ->
        type.nominative to type.genitive
    } ?: ("" to "")
    buildString {
        if (m.hasPart()) +"${m.part()}. část "
        if (m.hasPart() && m.hasType()) +"$typeGenitive "
        if (!m.hasPart() && m.hasType()) +"$typeNominative "
        +generic().value
    }
}

context(m: LocalSettingsDataSource) fun SequenceCode.seqConnection() = "Potenciální návaznost na " + let {
    val m = modifiers()
    val [validityAccusative, typeGenitive] = m.type()?.let { type ->
        type.accusative to type.genitive
    } ?: ("" to "")
    buildString {
        if (m.hasPart()) +"${m.part()}. část "
        if (m.hasPart() && m.hasType()) +"$typeGenitive "
        if (!m.hasPart() && m.hasType()) +"$validityAccusative "
        +generic().value
    }
}

@OptIn(ExperimentalSettingsApi::class)
class MultiplatformSettingsDataSource(
    private val data: ObservableSettings,
) : LocalSettingsDataSource {
    private val scope = CoroutineScope(Dispatchers.IO)

    object Keys {
        const val DATA = "data"
        const val SETTINGS = "nastaveni"
        const val CARD = "prukazka"
    }

    object DefaultValues {
        val DATA = DownloadedData()
        val SETTINGS = Settings()
        const val CARD = false
    }

    private val json = Json {
        ignoreUnknownKeys = true
    }

    override val settings = data
        .getStringOrNullStateFlow(scope, Keys.SETTINGS)
        .mapState(scope) {
            it?.fromJson<Settings>(json) ?: DefaultValues.SETTINGS
        }

    override fun changeSettings(update: (Settings) -> Settings) {
        data[Keys.SETTINGS] = update(settings.value).toJson(json)
    }

    override val loadedData = data
        .getStringOrNullStateFlow(scope, Keys.DATA)
        .mapState(scope) {
            it?.fromJson<DownloadedData>(json) ?: DefaultValues.DATA
        }

    override fun changeLoadedData(update: MutateLambda<DownloadedData>) {
        data[Keys.DATA] = update(loadedData.value).toJson(json)
    }

    override val hasCard = data
        .getBooleanOrNullStateFlow(scope, Keys.CARD)
        .mapState(scope) {
            it ?: DefaultValues.CARD
        }

    override fun changeCard(value: Boolean) {
        data[Keys.CARD] = value
    }
}
