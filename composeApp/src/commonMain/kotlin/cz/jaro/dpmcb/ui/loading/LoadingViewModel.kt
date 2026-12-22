@file:Suppress("DSL_MARKER_APPLIED_TO_WRONG_TARGET")

package cz.jaro.dpmcb.ui.loading

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.jaro.dpmcb.BuildKonfig
import cz.jaro.dpmcb.data.DataDownloadManager
import cz.jaro.dpmcb.data.DataFile
import cz.jaro.dpmcb.data.DownloadedData
import cz.jaro.dpmcb.data.Logger
import cz.jaro.dpmcb.data.PlatformsFile
import cz.jaro.dpmcb.data.SequencesFile
import cz.jaro.dpmcb.data.SpojeRepository
import cz.jaro.dpmcb.data.Versions
import cz.jaro.dpmcb.data.any
import cz.jaro.dpmcb.data.generated.Conn
import cz.jaro.dpmcb.data.generated.ConnStop
import cz.jaro.dpmcb.data.generated.Line
import cz.jaro.dpmcb.data.generated.SeqGroup
import cz.jaro.dpmcb.data.generated.SeqOfConn
import cz.jaro.dpmcb.data.generated.Stop
import cz.jaro.dpmcb.data.generated.TimeCode
import cz.jaro.dpmcb.data.helperclasses.IO
import cz.jaro.dpmcb.data.helperclasses.SuperNavigateFunction
import cz.jaro.dpmcb.data.helperclasses.SystemClock
import cz.jaro.dpmcb.data.helperclasses.backgroundInfo
import cz.jaro.dpmcb.data.helperclasses.noCode
import cz.jaro.dpmcb.data.helperclasses.popUpTo
import cz.jaro.dpmcb.data.helperclasses.toDateWeirdly
import cz.jaro.dpmcb.data.helperclasses.toTimeWeirdly
import cz.jaro.dpmcb.data.helperclasses.todayHere
import cz.jaro.dpmcb.data.tuples.Quadruple
import cz.jaro.dpmcb.data.tuples.Quintuple
import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.LongLine
import cz.jaro.dpmcb.data.types.SequenceCode
import cz.jaro.dpmcb.data.types.SequenceGroup
import cz.jaro.dpmcb.data.types.Table
import cz.jaro.dpmcb.data.types.TimeCodeType
import cz.jaro.dpmcb.data.types.TimeCodeType.Companion.runs
import cz.jaro.dpmcb.data.types.bus
import cz.jaro.dpmcb.data.types.div
import cz.jaro.dpmcb.data.types.invalid
import cz.jaro.dpmcb.data.types.line
import cz.jaro.dpmcb.data.types.number
import cz.jaro.dpmcb.data.types.toDirection
import cz.jaro.dpmcb.data.types.toLongLine
import cz.jaro.dpmcb.data.types.toShortLine
import cz.jaro.dpmcb.data.versions
import cz.jaro.dpmcb.data.work
import cz.jaro.dpmcb.data.zipAny
import cz.jaro.dpmcb.ui.main.SuperRoute
import cz.jaro.dpmcb.ui.map.DiagramManager
import cz.jaro.dpmcb.ui.map.supportsLineDiagram
import io.github.z4kn4fein.semver.Version
import io.github.z4kn4fein.semver.toVersion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds

@DslMarker
private annotation class TimetableProcessing

class LoadingViewModel(
    private val repo: SpojeRepository,
    private val diagramManager: DiagramManager,
    private val params: Parameters,
) : ViewModel(), Logger by repo {

    data class Parameters(
        val allowUpdate: Boolean,
        val forceUpdate: Boolean,
        val link: String?,
        val reset: suspend () -> Unit,
    )

    private val navigate = MutableStateFlow<SuperNavigateFunction?>(null)
    private val goTo = MutableStateFlow(null as SuperRoute?)

    fun setNavigate(navigate: SuperNavigateFunction) {
        this.navigate.value = navigate
        tryNavigate()
    }

    companion object {
        const val META_DATA_VERSION = 5
    }

    val state: StateFlow<LoadingState>
        field = MutableStateFlow<LoadingState>(LoadingState.Loading())

    val settings = repo.settings

    private val manager = DataDownloadManager()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val _ = params.allowUpdate
                val _ = params.forceUpdate
                val _ = repo.versions
            } catch (e: Exception) {
                recordException(e)
                e.printStackTrace()
                state.value = LoadingState.Error
                return@launch
            }

            if (params.forceUpdate || params.allowUpdate || repo.needsToDownloadData && repo.versions.any { it == -1 }) {
                downloadNewData(this, params.forceUpdate)
                return@launch
            }

            try {
                doesEverythingWork()
            } catch (e: Exception) {
                recordException(e)
                e.printStackTrace()
                state.value = LoadingState.Error
                return@launch
            }

            if (!repo.needsToDownloadData || !repo.isOnline() || !repo.settings.value.checkForUpdates) {
                goTo.value = SuperRoute.Main(params.link)
                withContext(Dispatchers.Main) {
                    tryNavigate()
                }
                return@launch
            }

            state.value = LoadingState.Loading("Kontrola dostupnosti aktualizací")

            goTo.value = SuperRoute.Main(params.link, isDataUpdateNeeded(), appVersionToUpdate())
            withContext(Dispatchers.Main) {
                tryNavigate()
            }
        }
    }

    private fun tryNavigate() {
        if (navigate.value != null && goTo.value != null) {
            navigate.value!!(goTo.value!!, popUpTo<SuperRoute.Loading>())
            goTo.value = null
        }
    }

    private suspend fun doesEverythingWork(): Nothing? {
        if (repo.lineNumbers(SystemClock.todayHere()).isEmpty()) {
            error("No lines loaded")
        }
        if (!diagramManager.checkDiagram()) {
            error("Diagram not loaded")
        }
        return null
    }

    @IgnorableReturnValue
    fun onEvent(e: LoadingEvent) = viewModelScope.launch {
        when (e) {
            LoadingEvent.DownloadDataIfError -> withContext(Dispatchers.Main) {
                goTo.value = SuperRoute.Loading(link = params.link, forceUpdate = true)
                tryNavigate()
            }
        }
    }

    private suspend fun isDataUpdateNeeded(): Boolean {
        val localVersions = repo.versions

        val onlineVersions = withTimeoutOrNull(3.seconds) {
            manager.getVersions()
        } ?: Versions(-2, -2, -2, -2)

        return localVersions.zipAny(onlineVersions) { v1, v2 -> v1 < v2 }
    }

    private suspend fun appVersionToUpdate(): Version? {
        if (isDebug()) return null

        val newestVersion = latestAppVersion().work()
        val localVersion = BuildKonfig.versionName.toVersion(false)

        if (newestVersion != null && localVersion < newestVersion) return newestVersion

        if (!localVersion.isPreRelease) return null

        val preReleaseVersion = latestAppPreReleaseVersion(localVersion).work() ?: return null

        if (localVersion < preReleaseVersion) return preReleaseVersion
        return null
    }

    private val downloadProgress = { progress: Float? ->
        state.update {
            require(it is LoadingState.Loading)
            it.copy(progress = progress)
        }
    }

    private suspend fun downloadNewData(
        scope: CoroutineScope,
        force: Boolean,
    ) {

        if (!repo.isOnline()) {
            state.value = LoadingState.Offline
            return
        }

        var step = 0

        state.value = LoadingState.Loading(
            infoText = "Aktualizování jízdních řádů.\nTato akce může trvat několik minut.\n$backgroundInfo\nAnalyzování nové verze (${step++}/?)"
        )

        val currentVersions = repo.versions
        val newVersions = manager.getVersions()
        val willUpdateData = force || currentVersions.dataVersion < newVersions.dataVersion
        val willUpdateSchema = force || supportsLineDiagram() && currentVersions.schemaVersion < newVersions.schemaVersion
        val willUpdateSequences = force || currentVersions.sequencesVersion < newVersions.sequencesVersion
        val willUpdatePlatforms = force || currentVersions.platformsVersion < newVersions.platformsVersion
        println("currentVersions" to currentVersions)
        println("newVersions" to newVersions)
        println("willUpdateData" to willUpdateData)
        println("willUpdateSchema" to willUpdateSchema)
        println("willUpdateSequences" to willUpdateSequences)
        println("willUpdatePlatforms" to willUpdatePlatforms)

        val steps = 2 + listOf(
            willUpdateData,
            willUpdateSchema,
            willUpdateSequences,
            willUpdatePlatforms,
        ).count()

        val connStops: MutableList<ConnStop> = repo.connStops().toMutableList()
        val stops: MutableList<Stop> = repo.stops().toMutableList()
        val timeCodes: MutableList<TimeCode> = repo.timeCodes().toMutableList()
        val lines: MutableList<Line> = repo.lines().toMutableList()
        val conns: MutableList<Conn> = repo.conns().toMutableList()
        val seqOfConns: MutableList<SeqOfConn> = repo.seqOfConns().toMutableList()
        val seqGroups: MutableList<SeqGroup> = repo.seqGroups().toMutableList()
        var loadedData = DownloadedData(versions = currentVersions).work()

        state.value = LoadingState.Loading(
            infoText = "Aktualizování jízdních řádů.\nTato akce může trvat několik minut.\n$backgroundInfo\nOdstraňování starých dat (${step++}/$steps)"
        )

        repo.dropAllTables()
        repo.createTables()

        if (willUpdateSequences) {
            seqOfConns.clear()
            seqGroups.clear()

            state.value = LoadingState.Loading(
                infoText = "Aktualizování jízdních řádů.\nTato akce může trvat několik minut.\n$backgroundInfo\nStahování kurzů (${step++}/$steps)",
                progress = null,
            )

            val (version, sequences) = manager.getSequences(downloadProgress)

            sequences.extractSequences()
                .let { [groups, sequences] ->
                    seqGroups += groups
                    seqOfConns += sequences
                }

            seqGroups += SeqGroup(
                seqGroup = SequenceGroup.invalid,
                validFrom = noCode,
                validTo = noCode,
            )

            loadedData = loadedData.copy(
                dividedSequencesWithMultipleBuses = sequences.dividedSequencesWithMultipleBuses,
                linesTraction = sequences.lineTraction,
                sequenceConnections = sequences.sequenceConnections,
                sequenceTypes = sequences.sequenceTypes,
                versions = loadedData.versions.copy(
                    sequencesVersion = version,
                ),
            )
        }

        repo.refreshSettings()

        if (willUpdatePlatforms) {
            state.value = LoadingState.Loading(
                infoText = "Aktualizování jízdních řádů.\nTato akce může trvat několik minut.\n$backgroundInfo\nStahování stanovišť (${step++}/$steps)",
                progress = null,
            )

            val (version, platforms) = manager.getPlatforms(downloadProgress)

            loadedData = loadedData.copy(
                rawPlatforms = platforms,
                versions = loadedData.versions.copy(
                    platformsVersion = version,
                ),
            )
        }

        if (willUpdateData) {
            connStops.clear()
            stops.clear()
            timeCodes.clear()
            lines.clear()
            conns.clear()

            state.value = LoadingState.Loading(
                infoText = "Aktualizování jízdních řádů.\nTato akce může trvat několik minut.\n$backgroundInfo\nStahování dat (${step++}/$steps)",
                progress = null,
            )

            val (version, data) = manager.getData(downloadProgress)

            state.value = LoadingState.Loading(
                infoText = "Aktualizování jízdních řádů.\nTato akce může trvat několik minut.\n$backgroundInfo\nZpracovávání dat (${step++}/$steps)",
                progress = null,
            )

            data.extractData(
                connsWithSequence = seqOfConns.map { it.line / it.connNumber }.distinct(),
                platforms = loadedData.rawPlatforms,
                scope = scope,
                addConnToSequence = {
                    seqOfConns += SeqOfConn(
                        line = it.line,
                        connNumber = it.connNumber,
                        sequence = SequenceCode.invalid,
                        orderInSequence = 0,
                        seqGroup = SequenceGroup.invalid,
                    )
                },
            ).forEach { [connStopsOfTable, timeCodesOfTable, stopsOfTable, linesOfTable, connsOfTable] ->
                connStops += connStopsOfTable
                timeCodes += timeCodesOfTable
                stops += stopsOfTable
                lines += linesOfTable
                conns += connsOfTable
            }

            loadedData = loadedData.copy(
                versions = loadedData.versions.copy(
                    dataVersion = version,
                ),
            )
        }


        if (willUpdateSchema) {
            state.value = LoadingState.Loading(
                infoText = "Aktualizování jízdních řádů.\nTato akce může trvat několik minut.\n$backgroundInfo\nStahování schématu MHD (${step++}/$steps)",
                progress = null,
            )

            diagramManager.downloadDiagram { progress ->
                state.update {
                    require(it is LoadingState.Loading)
                    it.copy(progress = progress)
                }
            }

            loadedData = loadedData.copy(
                versions = loadedData.versions.copy(
                    schemaVersion = newVersions.schemaVersion,
                ),
            )
        }

        state.value = LoadingState.Loading(
            infoText = "Aktualizování jízdních řádů.\nTato akce může trvat několik minut.\n$backgroundInfo\nUkládání ($step/$steps)",
        )

        println(conns)
        println(lines)
        println(stops)
        println(connStops)
        println(timeCodes)
        println(seqOfConns)
        println(seqGroups)

        repo.write(
            connStops = connStops.distinctBy { Triple(it.tab, it.connNumber, it.stopIndexOnLine) },
            stops = stops.distinctBy { it.tab to it.stopNumber },
            timeCodes = timeCodes.distinctBy { Quadruple(it.tab, it.code, it.connNumber, it.termIndex) },
            lines = lines.distinctBy { it.tab },
            conns = conns.distinctBy { it.tab to it.connNumber },
            seqOfConns = seqOfConns.distinctBy { Quadruple(it.line, it.connNumber, it.sequence, it.seqGroup) },
            seqGroups = seqGroups.distinctBy { it.seqGroup },
            data = loadedData,
        ) { progress, label, groupProgress ->
            state.value = LoadingState.Loading(
                infoText = "Aktualizování jízdních řádů.\nTato akce může trvat několik minut.\n$backgroundInfo\nUkládání ($label – ${groupProgress.times(100).roundToInt()} %)",
                progress = progress,
            )
        }
        state.update {
            (it as LoadingState.Loading).copy(progress = null)
        }

        withContext(Dispatchers.Main) {
            params.reset()
        }

        repo.connStops().work()
        repo.stops().work()
        repo.timeCodes().work()
        repo.lines().work()
        repo.conns().work()
        repo.seqOfConns().work()
        repo.seqGroups().work()
        repo.lineNumbers(SystemClock.todayHere()).work()

        return
    }
}

@TimetableProcessing
private suspend fun DataFile.extractData(
    connsWithSequence: List<BusName>,
    platforms: PlatformsFile,
    scope: CoroutineScope,
    addConnToSequence: (conn: Conn) -> Unit,
): List<Quintuple<List<ConnStop>, List<TimeCode>, List<Stop>, List<Line>, List<Conn>>> {
    val data: DataFile = mapKeys { (key) ->
        Table(LongLine(key.value.substringBefore('-').toInt() + 325_000), key.number()) // TODO: Nezávislost dat na předčíslí linky
    }

    return data.map { [tab, lineData] ->
        scope.async {

            @TimetableProcessing
            fun <T> processTable(
                type: TableType,
                processRow: (List<String>) -> T,
            ) = scope.async {
                lineData
                    .getOrElse(type) {
                        error("$type not found in the table $tab, available tables are: ${lineData.keys.joinToString()}")
                    }
                    .mapNotNull(processRow)
            }

            val fixedCodesA = processTable(TableType.Pevnykod) { row ->
                row[0] to row[1]
            }

            val timeCodesA = processTable(TableType.Caskody) { row ->
                val type = TimeCodeType.entries.find { it.code.toString() == row[4] } ?: TimeCodeType.DoesNotRun
                TimeCode(
                    line = row[0].toLongLine(),
                    connNumber = row[1].toInt(),
                    code = row[3].toShort(),
                    termIndex = row[2].toShort(),
                    type = type,
                    validFrom = row[5].toDateWeirdly(),
                    validTo = row[6].ifEmpty { row[5] }.toDateWeirdly(),
                    tab = tab,
                    runs2 = type.runs,
                )
            }

            val _ = processTable(TableType.Zaslinky) {}

            val fixedCodes = fixedCodesA.await().toMap()
            val timeCodes = timeCodesA.await()

            val connStopsWithoutPlatformsA = processTable(TableType.Zasspoje) { row ->
                ConnStop(
                    line = row[0].toLongLine(),
                    connNumber = row[1].toInt(),
                    stopIndexOnLine = row[2].toInt(),
                    stopNumber = row[3].toInt(),
                    kmFromStart = row[9].ifEmpty { return@processTable null }.toInt(),
                    arrival = row[10].takeIf { it != "<" }?.takeIf { it != "|" }?.ifEmpty { null }?.toTimeWeirdly(),
                    departure = row[11].takeIf { it != "<" }?.takeIf { it != "|" }?.ifEmpty { null }?.toTimeWeirdly(),
                    tab = tab,
                    fixedCodes = row.slice(6..7).filter { it.isNotEmpty() }.joinToString(" ") {
                        fixedCodes[it] ?: it
                    },
                    platform = null,
                )
            }

            val stopsA = processTable(TableType.Zastavky) { row ->
                Stop(
                    line = row[0].toLongLine(),
                    stopNumber = row[1].toInt(),
                    stopName = row[2],
                    fixedCodes = row.slice(6..11).filter { it.isNotEmpty() }.joinToString(" ") {
                        fixedCodes[it] ?: it
                    },
                    tab = tab,
                )
            }

            val linesA = processTable(TableType.Linky) { row ->
                val number = row[0].toLongLine()
                Line(
                    number = number,
                    route = row[1],
                    vehicleType = Json.decodeFromString("\"${row[4]}\""),
                    lineType = Json.decodeFromString("\"${row[3]}\""),
                    hasRestriction = row[5] != "0",
                    validFrom = row[13].toDateWeirdly(),
                    validTo = row[14].toDateWeirdly(),
                    tab = tab,
                    shortNumber = number.toShortLine(),
                )
            }

            val connStopsWithoutPlatforms = connStopsWithoutPlatformsA.await()

            val connsA = processTable(TableType.Spoje) { row ->
                val line = row[0].toLongLine()
                val connNumber = row[1].toInt()
                Conn(
                    line = line,
                    connNumber = connNumber,
                    fixedCodes = row.slice(2..11).filter { it.isNotEmpty() }.joinToString(" ") {
                        fixedCodes[it] ?: it
                    },
                    direction = connStopsWithoutPlatforms
                        .filter { it.connNumber == connNumber }
                        .sortedBy { it.stopIndexOnLine }
                        .filter { it.time != null }
                        .let { stops ->
                            (stops.first().time!! <= stops.last().time!! && stops.first().kmFromStart <= stops.last().kmFromStart).toDirection()
                        },
                    tab = tab,
                    name = line / connNumber
                )
            }

            val _ = processTable(TableType.LinExt) {}
            val _ = processTable(TableType.Dopravci) {}
            val _ = processTable(TableType.Udaje) {}
//            processTable(TableType.VerzeJDF) {}

            val conns = connsA.await()

            val connStopsA = scope.async {
                connStopsWithoutPlatforms.groupBy { it.tab }.flatMap { [tab, stopsOfTab] ->
                    val platformsOfLine = platforms[tab.line()]
                    stopsOfTab.groupBy { it.line / it.connNumber }.flatMap { [connName, stops] ->
                        val conn = conns.find { it.tab == tab && it.name == connName }
                        val platformsOfConn = conn?.direction?.let { platformsOfLine?.get(it) }
                        stops.map { stop ->
                            stop.copy(
                                platform = platformsOfConn?.get(stop.stopIndexOnLine)?.takeUnless { it.isEmpty() }
                            )
                        }
                    }
                }
            }

            val blankTimeCodes = conns.map { conn ->
                val type =
                    if (timeCodes.any { it.type != DoesNotRun && it.connNumber == conn.connNumber }) TimeCodeType.Runs else TimeCodeType.DoesNotRun
                TimeCode(
                    line = conn.line,
                    connNumber = conn.connNumber,
                    code = -1,
                    termIndex = 0,
                    type = type,
                    validFrom = noCode,
                    validTo = noCode,
                    tab = conn.tab,
                    runs2 = type.runs,
                )
            }

            conns.forEach { conn ->
                if (conn.name !in connsWithSequence) addConnToSequence(conn)
            }

            val stops = stopsA.await()
            val lines = linesA.await()
            val connStops = connStopsA.await()

            Quintuple(connStops, timeCodes + blankTimeCodes, stops, lines, conns)
//            Quintuple(listOf<ConnStop>(), listOf<TimeCode>(), listOf<Stop>(), listOf<Line>(), listOf<Conn>())
        }
    }
        .awaitAll()
}

@TimetableProcessing
private fun SequencesFile.extractSequences(): Pair<List<SeqGroup>, List<SeqOfConn>> =
    groups.map { [seqGroup, groupData] ->
        SeqGroup(
            seqGroup = seqGroup,
            validFrom = groupData.validity.validFrom,
            validTo = groupData.validity.validTo,
        ) to groupData.sequences.flatMap { [sequenceCode, buses] ->
            buses.mapIndexed { i, bus ->
                SeqOfConn(
                    line = bus.line(),
                    connNumber = bus.bus(),
                    sequence = sequenceCode,
                    orderInSequence = i,
                    seqGroup = seqGroup,
                )
            }
        }
    }.let { list ->
        list.map { it.first } to list.flatMap { it.second }
    }

private val ConnStop.time get() = departure ?: arrival