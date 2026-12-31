package cz.jaro.dpmcb.ui.sequence

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContent
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cz.jaro.dpmcb.data.AppState
import cz.jaro.dpmcb.data.helperclasses.SystemClock
import cz.jaro.dpmcb.data.helperclasses.asString
import cz.jaro.dpmcb.data.helperclasses.toCzechLocative
import cz.jaro.dpmcb.data.helperclasses.todayHere
import cz.jaro.dpmcb.data.types.SequenceCode
import cz.jaro.dpmcb.data.types.bus
import cz.jaro.dpmcb.data.viewModel
import cz.jaro.dpmcb.ui.common.DateSelector
import cz.jaro.dpmcb.ui.common.DelayBubble
import cz.jaro.dpmcb.ui.common.Name
import cz.jaro.dpmcb.ui.common.Timetable
import cz.jaro.dpmcb.ui.common.Vehicle
import cz.jaro.dpmcb.ui.common.VehicleIcon
import cz.jaro.dpmcb.ui.main.DrawerAction
import cz.jaro.dpmcb.ui.main.Navigator
import cz.jaro.dpmcb.ui.main.Route

@Suppress("unused")
@Composable
fun Sequence(
    args: Route.Sequence,
    navigator: Navigator,
    superNavController: NavHostController,
    viewModel: SequenceViewModel = viewModel(
        SequenceViewModel.Parameters(
            sequence = SequenceCode("${args.sequenceNumber}/${args.lineAndModifiers}"),
            date = args.date,
        )
    ),
) {
    AppState.title = "Detail kurzu"
    AppState.selected = DrawerAction.FindBus

    LaunchedEffect(Unit) {
        viewModel.navigator = navigator
    }

    val state by viewModel.state.collectAsStateWithLifecycle()

    SequenceScreen(
        state = state,
        onEvent = viewModel::onEvent,
    )
}

@Composable
fun SequenceScreen(
    state: SequenceState,
    onEvent: (SequenceEvent) -> Unit,
    lazyListState: LazyListState = rememberLazyListState(),
) = Scaffold(
    floatingActionButton = {
        if (state is SequenceState.OK) FABs(state, lazyListState)
    }
) {
    when (state) {
        is SequenceState.Loading -> Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator()
        }

        is SequenceState.DoesNotExist -> Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                Spacer(Modifier.weight(1F))
                DateSelector(
                    date = state.date,
                    onDateChange = {
                        onEvent(SequenceEvent.ChangeDate(it))
                    }
                )
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Text("Tento kurz (${state.sequenceName}) bohužel ${state.date.asString()} neexistuje :(\nBuď jste zadali špatně jeho název, nebo tento kurz existuje v jiném jízdním řádu, který dnes neplatí.")
            }
        }

        is SequenceState.OK -> Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1F), verticalAlignment = Alignment.CenterVertically) {
                    val i = state.sequenceName.indexOfLast { it == ' ' }.takeUnless { it == -1 } ?: 0
                    Name(
                        state.sequenceName.substring(i),
                        Modifier.weight(1F, fill = false).padding(end = 8.dp),
                        prefix = state.sequenceName.substring(0, i)
                    )
                    if (state.lineTraction != null) VehicleIcon(state.lineTraction, vehicleTraction = state.vehicleTraction)
                }

                DateSelector(
                    date = state.date,
                    onDateChange = {
                        onEvent(SequenceEvent.ChangeDate(it))
                    }
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1F)
                    .padding(horizontal = 8.dp),
                state = lazyListState,
                contentPadding = WindowInsets.safeContent.only(WindowInsetsSides.Bottom).asPaddingValues(),
            ) {
                item {
                    if (state.online != null || state.vehicleNumber != null || state.date <= SystemClock.todayHere() && state.runsToday) Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state.online != null) DelayBubble(state.online.delay)
                        Vehicle(state.vehiclePlate, state.vehicleNumber, state.vehicleName)
                    }
                }

                item {
                    if (!state.runsToday) Text(
                        text = "Tento kurz ${state.date.toCzechLocative()} nejede!",
                        Modifier.padding(bottom = 16.dp),
                    )
                }

                item {
                    state.fixedCodes.forEach {
                        Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    state.timeCodes.forEach {
                        Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (state.lineCode.isNotEmpty())
                        Text(state.lineCode, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (state.lineInfo.isNotEmpty() || state.operatorInfo.isNotEmpty())
                        Spacer(Modifier.height(8.dp))
                    if (state.lineInfo.isNotEmpty())
                        Text(state.lineInfo, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    if (state.operatorInfo.isNotEmpty())
                        Text(state.operatorInfo, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }

                state.before.forEach {
                    item {
                        Connection(onEvent, it)
                    }
                }

                state.buses.forEach { bus ->
                    stickyHeader {
                        Surface {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Name("${bus.lineNumber}", suffix = "/${bus.busName.bus()}")

                                Spacer(Modifier.weight(1F))

                                BusButton(onEvent, bus)
                            }
                        }
                        Surface {
                            if (bus.isRunning && (state.online != null || state.vehicleNumber != null)) Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (state.online != null) DelayBubble(state.online.delay)
                                Vehicle(state.vehiclePlate, state.vehicleNumber, state.vehicleName)
                            }
                        }
                    }
                    item {
                        OutlinedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                        ) {
                            val showLine = bus.isRunning || (state.buses.none { it.isRunning } && bus.shouldBeRunning)
                            Timetable(
                                stops = bus.stops,
                                onEvent = onEvent.fromTimetable,
                                onlineConnStopDelays = bus.stopDelays,
                                nextStopIndex = if (showLine) state.traveledSegments + 1 else null,
                                showLine = showLine,
                                traveledSegments = if (showLine) state.traveledSegments else 0,
                                position = if (showLine) state.height else 0F,
                                isOnline = state.online != null,
                            )
                        }
                    }
                    item {
                        if (bus.fixedCodes.any() || bus.timeCodes.any() || bus.lineCode.isNotBlank()) Column(
                            Modifier
                                .fillMaxWidth(1F)
                                .padding(top = 8.dp, start = 8.dp, end = 8.dp)
                        ) {
                            bus.fixedCodes.forEach {
                                Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            bus.timeCodes.forEach {
                                Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (bus.lineCode.isNotEmpty())
                                Text(bus.lineCode, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (bus.lineInfo.isNotEmpty() || bus.operatorInfo.isNotEmpty())
                                Spacer(Modifier.height(8.dp))
                            if (bus.lineInfo.isNotEmpty())
                                Text(bus.lineInfo, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            if (bus.operatorInfo.isNotEmpty())
                                Text(bus.operatorInfo, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                stickyHeader { }

                state.after.forEach {
                    item {
                        Connection(onEvent, it)
                    }
                }
            }
        }
    }
}