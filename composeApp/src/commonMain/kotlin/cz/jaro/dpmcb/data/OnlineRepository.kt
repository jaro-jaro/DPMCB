package cz.jaro.dpmcb.data

import cz.jaro.dpmcb.data.helperclasses.IO
import cz.jaro.dpmcb.data.helperclasses.asRepeatingFlow
import cz.jaro.dpmcb.data.helperclasses.fromJson
import cz.jaro.dpmcb.data.jikord.OnlineConn
import cz.jaro.dpmcb.data.jikord.OnlineConnDelays
import cz.jaro.dpmcb.data.jikord.OnlineConnStopDelay
import cz.jaro.dpmcb.data.types.BusName
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.seconds

class OnlineRepository(
    private val onlineModeManager: OnlineModeManager,
    private val repo: SpojeRepository,
) : UserOnlineManager by repo, Logger by repo, GlobalSettingsDataSource by repo {
    private val scope = MainScope()

    private val client = HttpClient()

    private val url = "https://api.dpmcb.rblaha.cz"

    private suspend fun getAllConns() =
        if (onlineModeManager.isOnlineModeEnabled.value) withContext(Dispatchers.IO) {
            if (!isOnline()) return@withContext null
            val response = try {
                client.get("$url/live")
            } catch (e: Exception) {
                e.printStackTrace()
                recordException(e)
                return@withContext null
            }

            if (response.status != HttpStatusCode.OK) return@withContext null

            val text = response.bodyAsText()
            try {
                text.fromJson<Map<BusName, OnlineConn>>(json)
            } catch (e: SerializationException) {
                e.printStackTrace()
                recordException(e)
                null
            }
        }
            ?: emptyMap()
        else emptyMap()

    private val timetableFlowMap: MutableMap<Pair<LocalDate, BusName>, SharedFlow<OnlineConnDelays?>> = mutableMapOf()

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private suspend fun getDelays(date: LocalDate, busName: BusName) =
        if (onlineModeManager.isOnlineModeEnabled.value) withContext(Dispatchers.IO) {

            if (!isOnline()) return@withContext null
            val response = try {
                client.get("$url/delays/$date/bus/$busName")
            } catch (e: Exception) {
                e.printStackTrace()
                recordException(e)
                return@withContext null
            }

            if (response.status != HttpStatusCode.OK) return@withContext null

            val text = response.bodyAsText()
            try {
                OnlineConnDelays(text.fromJson<List<OnlineConnStopDelay>>(json)).also(::println)
            } catch (e: SerializationException) {
                e.printStackTrace()
                recordException(e)
                null
            }
        }
        else null

    private val connsFlow: SharedFlow<Map<BusName, OnlineConn>> = ::getAllConns
        .asRepeatingFlow(5.seconds)
        .flowOn(Dispatchers.IO)
        .shareIn(
            scope = scope,
            started = SharingStarted.Lazily,
            replay = 1
        )

    fun nowRunningBuses() =
        connsFlow

    private fun delays(date: LocalDate, busName: BusName) = timetableFlowMap.getOrPut(date to busName) {
        suspend { getDelays(date, busName) }
            .asRepeatingFlow(5.seconds)
            .flowOn(Dispatchers.IO)
            .shareIn(
                scope = scope,
                started = SharingStarted.WhileSubscribed(),
                replay = 1
            )
    }

    fun bus(date: LocalDate, name: BusName) =
        combine(onlineBus(name), delays(date, name)) { onlineConn, delays ->
            onlineConn to delays
        }

    fun onlineBus(name: BusName) = nowRunningBuses().map { it[name] }
}