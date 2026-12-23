package cz.jaro.dpmcb.ui.now_running

import androidx.lifecycle.ViewModel
import cz.jaro.dpmcb.data.AppState
import cz.jaro.dpmcb.data.OnlineModeManager
import cz.jaro.dpmcb.data.OnlineRepository
import cz.jaro.dpmcb.data.SpojeRepository
import cz.jaro.dpmcb.data.helperclasses.SystemClock
import cz.jaro.dpmcb.data.helperclasses.groupByPair
import cz.jaro.dpmcb.data.helperclasses.middleDestination
import cz.jaro.dpmcb.data.helperclasses.stateInViewModel
import cz.jaro.dpmcb.data.helperclasses.timeHere
import cz.jaro.dpmcb.data.helperclasses.todayHere
import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.Direction
import cz.jaro.dpmcb.data.types.LongLine
import cz.jaro.dpmcb.data.types.RegistrationNumber
import cz.jaro.dpmcb.data.types.RegistrationPlate
import cz.jaro.dpmcb.data.types.SequenceCode
import cz.jaro.dpmcb.data.vehicleNumber
import cz.jaro.dpmcb.ui.common.generateRouteWithArgs
import cz.jaro.dpmcb.ui.main.Navigator
import cz.jaro.dpmcb.ui.main.Route
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.atDate
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class NowRunningViewModel(
    private val repo: SpojeRepository,
    onlineRepo: OnlineRepository,
    onlineModeManager: OnlineModeManager,
    params: Parameters,
) : ViewModel() {

    data class Parameters(
        val filters: List<LongLine>,
        val type: NowRunningType,
    )

    lateinit var navigator: Navigator

    private val type = MutableStateFlow(params.type)
    private val filters = MutableStateFlow(params.filters)

    private val allowedType = type.combine(onlineModeManager.hasAccessToMap) { type, isOnline ->
        if (type in NowRunningType.entries(isOnline)) type else NowRunningType.Line
    }

    private fun changeCurrentRoute() {
        try {
            AppState.route = Route.NowRunning(
                filters = filters.value,
                type = type.value,
            ).generateRouteWithArgs(navigator.getNavDestination() ?: return)
        } catch (_: IllegalStateException) {
            return
        }
    }

    fun onEvent(e: NowRunningEvent) = when (e) {
        is NowRunningEvent.ChangeFilter -> {
            if (e.lineNumber in filters.value) filters.value -= (e.lineNumber) else filters.value += (e.lineNumber)
            changeCurrentRoute()
        }

        is NowRunningEvent.ChangeType -> {
            type.value = e.type
            changeCurrentRoute()
        }

        is NowRunningEvent.NavToBus -> {
            navigator.navigate(Route.Bus(date = SystemClock.todayHere(), busName = e.busName))
        }

        is NowRunningEvent.NavToSeq -> {
            navigator.navigate(Route.Sequence(date = SystemClock.todayHere(), sequence = e.seq))
        }
    }

    private val onlineList = onlineRepo.nowRunningBuses().map { liveData ->
        val buses = repo.nowRunningBusDetails(liveData.running.keys, SystemClock.todayHere())
        liveData.running
            .mapNotNull { [name, onlineConn] ->
                val bus = buses[name] ?: return@mapNotNull null
                val nextStop = bus.stops.lastOrNull { it.time == onlineConn.nextStopTime }
                val indexOnLine = bus.stops.indexOf(nextStop)
                val vehiclePlate = onlineConn.vehicle
                RunningConnPlus(
                    busName = bus.busName,
                    nextStopName = nextStop?.name ?: return@mapNotNull null,
                    nextStopTime = nextStop.time.atDate(SystemClock.todayHere()),
                    delay = onlineConn.delay?.seconds,
                    indexOnLine = indexOnLine,
                    direction = bus.direction,
                    lineNumber = bus.lineNumber,
                    destination = repo.middleDestination(bus.lineNumber, bus.stops.map { it.name }, indexOnLine) ?: bus.stops.last().name,
                    vehiclePlate = vehiclePlate ?: return@mapNotNull null,
                    vehicleNumber = vehiclePlate.let(repo::vehicleNumber),
                    sequence = bus.sequence,
                )
            }
    }

    private val filteredOnlineList = onlineList.combine(filters) { list, filters ->
        list.filter {
            filters.isEmpty() || it.lineNumber in filters
        }
    }.stateInViewModel(SharingStarted.WhileSubscribed(stopTimeout = 5.seconds), null)

    private val offlineList = repo.nowRunning.combine(onlineRepo.nowRunningBuses()) { busNames, liveData ->
        repo.nowRunningBusDetails(busNames, SystemClock.todayHere()).values
            .map { bus ->
                val [indexOnLine, nextStop] = bus.stops.withIndex().find { SystemClock.timeHere() < it.value.time } ?: bus.stops.withIndex()
                    .last()
                val offlineConn = liveData.notRunning[bus.sequence]
                val vehiclePlate = offlineConn?.vehicle
                RunningConnPlus(
                    busName = bus.busName,
                    nextStopName = nextStop.name,
                    nextStopTime = nextStop.time.atDate(SystemClock.todayHere()),
                    delay = (-1).minutes,
                    indexOnLine = indexOnLine,
                    direction = bus.direction,
                    lineNumber = bus.lineNumber,
                    destination = repo.middleDestination(bus.lineNumber, bus.stops.map { it.name }, indexOnLine) ?: bus.stops.last().name,
                    vehiclePlate = vehiclePlate,
                    vehicleNumber = vehiclePlate?.let(repo::vehicleNumber),
                    sequence = bus.sequence,
                )
            }
    }

    private val filteredOfflineList = offlineList.combine(filters) { list, filters ->
        list.filter {
            filters.isEmpty() || it.lineNumber in filters
        }
    }.stateInViewModel(SharingStarted.WhileSubscribed(stopTimeout = 5.seconds), null)

    private val result = combine(filteredOfflineList, filteredOnlineList, allowedType) { offline, online, type ->
        when (type) {
            NowRunningType.RegN -> NowRunningResults.RegN(online?.let(::resultListRegN), offline = offline?.let(::resultListRegN))
            NowRunningType.Line -> NowRunningResults.Lines(online?.let(::resultListLine), offline = offline?.let(::resultListLine))
            NowRunningType.Delay -> NowRunningResults.Delay(online?.let(::resultListDelay), offline = offline?.let(::resultListDelay))
        }
    }

    private val lineNumbers = repo::lineNumbersToday.asFlow()

    val state = combine(
        lineNumbers, filters, allowedType, result, onlineModeManager.hasAccessToMap,
    ) { lineNumbers, filters, type, result, isOnline ->
        when {
            lineNumbers.isEmpty() -> NowRunningState.NoLines
            else -> NowRunningState.OK(lineNumbers, filters, type, result, isOnline)
        }
    }.stateInViewModel(SharingStarted.WhileSubscribed(5_000), NowRunningState.LoadingLines(params.type))
}

private fun resultListDelay(list: List<RunningConnPlus>) = list
    .sortedWith(
        compareByDescending<RunningConnPlus> { it.delay }
            .thenBy { it.lineNumber }
            .thenBy { it.direction }
            .thenBy { it.destination }
            .thenBy { it.indexOnLine }
            .thenByDescending { it.nextStopTime }
    )
    .map(RunningConnPlus::toRunningDelayedBus)

private fun resultListLine(list: List<RunningConnPlus>) = list
    .sortedWith(
        compareBy<RunningConnPlus> { it.lineNumber }
            .thenBy { it.direction }
            .thenBy { it.destination }
            .thenBy { it.indexOnLine }
            .thenByDescending { it.nextStopTime }
    )
    .groupByPair({ it.lineNumber to it.destination }, RunningConnPlus::toRunningBus)
    .map(::RunningLineInDirection)

private fun resultListRegN(list: List<RunningConnPlus>) = list
    .sortedWith(
        compareBy<RunningConnPlus> { it.vehicleNumber }
            .thenBy { it.vehiclePlate },
    )
    .map(RunningConnPlus::toRunningVehicle)

private fun RunningLineInDirection(it: Triple<LongLine, String, List<RunningBus>>) = RunningLineInDirection(
    lineNumber = it.first,
    destination = it.second,
    buses = it.third,
)

data class RunningConnPlus(
    val busName: BusName,
    val nextStopName: String,
    val nextStopTime: LocalDateTime,
    val delay: Duration?,
    val indexOnLine: Int,
    val direction: Direction,
    val lineNumber: LongLine,
    val destination: String,
    val vehiclePlate: RegistrationPlate?,
    val vehicleNumber: RegistrationNumber?,
    val sequence: SequenceCode?,
) {
    fun toRunningDelayedBus() = RunningDelayedBus(
        busName = busName,
        delay = delay,
        lineNumber = lineNumber,
        destination = destination,
        sequence = sequence,
    )

    fun toRunningVehicle() = RunningVehicle(
        busName = busName,
        lineNumber = lineNumber,
        destination = destination,
        vehiclePlate = vehiclePlate,
        vehicleNumber = vehicleNumber,
        sequence = sequence,
    )

    fun toRunningBus() = RunningBus(
        busName = busName,
        nextStopName = nextStopName,
        nextStopTime = nextStopTime,
        delay = delay,
        vehiclePlate = vehiclePlate,
        vehicleNumber = vehicleNumber,
        sequence = sequence,
    )
}