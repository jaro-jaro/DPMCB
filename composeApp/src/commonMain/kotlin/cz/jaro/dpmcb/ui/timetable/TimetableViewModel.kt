package cz.jaro.dpmcb.ui.timetable

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.jaro.dpmcb.data.Logger
import cz.jaro.dpmcb.data.SpojeRepository
import cz.jaro.dpmcb.data.helperclasses.countMembers
import cz.jaro.dpmcb.data.helperclasses.removeNSM
import cz.jaro.dpmcb.data.helperclasses.transpose
import cz.jaro.dpmcb.data.realtions.timetable.BusInTimetable
import cz.jaro.dpmcb.data.realtions.timetable.InterBusInTimetable
import cz.jaro.dpmcb.data.types.Platform
import cz.jaro.dpmcb.data.types.StopName
import cz.jaro.dpmcb.data.work
import cz.jaro.dpmcb.ui.main.Navigator
import cz.jaro.dpmcb.ui.main.Route
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class TimetableViewModel(
    private val repo: SpojeRepository,
    private val params: Route.Timetable,
) : ViewModel(), Logger by repo {
    private typealias RouteStops = List<Pair<StopName, Platform?>>
    private typealias BusRoute = Pair<StopName, RouteStops>

    lateinit var navigator: Navigator

    private val list = suspend {
        repo.timetable(params.lineNumber, params.stop, params.platform, params.direction, params.date).sortedBy { it.departure }
    }.asFlow()

    private data class RouteDiff(
        val description: String,
        val keywords: List<String>,
    )

    private fun findDiffs(original: BusRoute, changed: BusRoute, isSingleMain: Boolean): RouteDiff {
        val additions = changed.second.filter { it !in original.second }
        val removals = original.second.filter { it !in changed.second }
        val additionsStopNames = additions.map { it.first }.toSet()
        val removalsStopNames = removals.map { it.first }.toSet()
        val trueAdditions = additionsStopNames.filter { it !in removalsStopNames }
        val trueRemovals = removalsStopNames.filter { it !in additionsStopNames }
        val changesStopNames = additions.filter { it.first in removalsStopNames }.map { it.first }.distinct()
        val changes = changesStopNames.mapNotNull { name ->
            val changedFrom = removals.filter { it.first == name }.mapNotNull { it.second }
            val changedTo = additions.filter { it.first == name }.mapNotNull { it.second }
            if (changedFrom.isEmpty() || changedTo.isEmpty()) null
            else Triple(name, changedFrom, changedTo)
        }
        val keywords = trueAdditions + trueRemovals + changes.map { it.first }
        val destinationText = "jede do zastávky ${changed.first}"
        val additionsText = "jede přes " + trueAdditions.joinToString()
        val removalsText = "nejede přes " + trueRemovals.joinToString()
        val changesText = changes.joinToString {
            "v zastávce ${it.first} staví na ${it.third.joinToString(" a ")} namísto ${it.second.joinToString(" a ")}"
        }
        val text = buildList {
            if (!isSingleMain) add(destinationText)
            if (trueAdditions.isNotEmpty()) add(additionsText)
            if (trueRemovals.isNotEmpty()) add(removalsText)
            if (changes.isNotEmpty()) add(changesText)
        }.joinToString().replaceFirstChar { it.titlecase() }
        return RouteDiff(text, keywords)
    }

    private fun List<Pair<BusRoute, RouteDiff>>.chooseLetters(): List<Triple<BusRoute, String, Char>> {
        val availableLetters = List(26) { ('A'.code + it).toChar() }.toMutableSet()
        return map { [route, diff] ->
            val possibleLetters = diff.keywords.flatMap { keyword ->
                keyword.split("[., ]".toRegex()).map { it.toList() }
            }.work().transpose().flatten().filterNotNull().work()
            val letter = possibleLetters
                .map { it.uppercaseChar() }
                .map { it.removeNSM() }
                .filter { it.isLetter() }
                .find { it in availableLetters }
                ?: availableLetters.first()
            availableLetters.remove(letter)
            Triple(route, diff.description, letter)
        }
    }

    val state = list.map { buses ->
        val mainDestinations = repo.platformsAndDirections(params.lineNumber, params.stop, params.date).await()
            .getValue(params.platform to params.direction)

        val routesOfBuses: Map<InterBusInTimetable, BusRoute> = buses.associateWith { bus ->
            val thisInex = bus.stops
                .indexOfFirst { it.time == bus.departure && it.stopName == params.stop && it.platform == params.platform }
            bus.destination to bus.stops.drop(thisInex)
                .takeWhile { it.stopName != bus.destination }
                .map { it.stopName to it.platform }
        }
        val routes: List<BusRoute> = routesOfBuses.values
            .countMembers().entries.sortedByDescending { it.value }.map { it.key }
        println(routes)

        val baseRoutes: List<BusRoute> = routes.distinctBy { it.first }
        val baseRoutesSet = baseRoutes.toSet()
        val baseRouteDiffs =
            baseRoutes
                .drop(if (mainDestinations.count() == 1) 1 else 0)
                .associateWith { RouteDiff("Jede do zastávky ${it.first}", listOf(it.first)) }
        val otherRoutes = routes - baseRoutesSet
        val otherRoutesDiffs =
            otherRoutes.associateWith { route ->
                val isSingleMain = route.first == mainDestinations.singleOrNull()
                findDiffs(
                    original = if (isSingleMain) routes.first() else baseRoutes.find { it.first == route.first }!!,
                    changed = route,
                    isSingleMain = isSingleMain,
                )
            }
        val allDiffs = baseRouteDiffs + otherRoutesDiffs

        println(allDiffs)

        val withLetters = routes
            .drop(if (mainDestinations.count() == 1) 1 else 0).map { it to allDiffs[it]!! }.chooseLetters()

        println(withLetters)

        val letterPerRoute = withLetters.associate { it.first to it.third }
        val descriptionPerLetter = withLetters.map { it.third to it.second }

        TimetableState.Success(
            data = routesOfBuses.map { [bus, route] ->
                BusInTimetable(
                    departure = bus.departure,
                    busName = bus.busName,
                    destination = bus.destination,
                    letter = letterPerRoute[route],
                )
            },
            date = params.date,
            lineNumber = params.lineNumber,
            stop = params.stop,
            platform = params.platform,
            letters = descriptionPerLetter,
            mainDestinations = mainDestinations,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TimetableState.Loading(
            date = params.date,
            lineNumber = params.lineNumber,
            stop = params.stop,
            platform = params.platform,
        )
    )

    fun onEvent(e: TimetableEvent) = when (e) {
        is TimetableEvent.ChangeDate -> navigator.navigate(
            Route.Timetable(
                lineNumber = params.lineNumber,
                stop = params.stop,
                platform = params.platform,
                date = e.date,
                direction = params.direction,
            )
        )

        is TimetableEvent.GoToBus -> navigator.navigate(
            Route.Bus(
                date = params.date,
                busName = e.bus,
            )
        )
    }
}
