package cz.jaro.dpmcb.data

import cz.jaro.dpmcb.data.helperclasses.IO
import cz.jaro.dpmcb.data.helperclasses.asRepeatingFlow
import cz.jaro.dpmcb.data.helperclasses.fromJson
import cz.jaro.dpmcb.data.jikord.LiveData
import cz.jaro.dpmcb.data.jikord.OnlineConnDelays
import cz.jaro.dpmcb.data.jikord.OnlineSequenceDelays
import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.SequenceCode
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
                text.fromJson<LiveData>(json)
            } catch (e: SerializationException) {
                e.printStackTrace()
                recordException(e)
                null
            }
        }
            ?: LiveData()
        else LiveData()

    private val busDelaysFlowMap: MutableMap<Pair<LocalDate, BusName>, SharedFlow<OnlineConnDelays?>> = mutableMapOf()
    private val sequenceDelaysFlowMap: MutableMap<Pair<LocalDate, SequenceCode>, SharedFlow<OnlineSequenceDelays?>> = mutableMapOf()

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private suspend fun getBusDelays(date: LocalDate, busName: BusName) =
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
                text.fromJson<OnlineConnDelays>(json)
            } catch (e: SerializationException) {
                e.printStackTrace()
                recordException(e)
                null
            }
        }
        else null

    private suspend fun getSequenceDelays(date: LocalDate, seq: SequenceCode) =
        if (onlineModeManager.isOnlineModeEnabled.value) withContext(Dispatchers.IO) {

            if (!isOnline()) return@withContext null
            val response = try {
                client.get("$url/delays/$date/sequence/$seq")
            } catch (e: Exception) {
                e.printStackTrace()
                recordException(e)
                return@withContext null
            }

            if (response.status != HttpStatusCode.OK) return@withContext null

            val text = response.bodyAsText()
            try {
                text.fromJson<OnlineSequenceDelays>(json)
            } catch (e: SerializationException) {
                e.printStackTrace()
                recordException(e)
                null
            }
        }
        else null

    private val connsFlow: SharedFlow<LiveData> = ::getAllConns
        .asRepeatingFlow(5.seconds)
        .flowOn(Dispatchers.IO)
        .shareIn(
            scope = scope,
            started = SharingStarted.Lazily,
            replay = 1
        )

    fun nowRunningBuses() =
        connsFlow

    fun busDelays(date: LocalDate, busName: BusName) =
        busDelaysFlowMap.getOrPut(date to busName) {
            suspend { getBusDelays(date, busName) }
                .asRepeatingFlow(5.seconds)
                .flowOn(Dispatchers.IO)
                .shareIn(
                    scope = scope,
                    started = SharingStarted.WhileSubscribed(),
                    replay = 1
                )
        }

    fun sequenceDelays(date: LocalDate, seq: SequenceCode) =
        sequenceDelaysFlowMap.getOrPut(date to seq) {
            suspend { getSequenceDelays(date, seq) }
                .asRepeatingFlow(5.seconds)
                .flowOn(Dispatchers.IO)
                .shareIn(
                    scope = scope,
                    started = SharingStarted.WhileSubscribed(),
                    replay = 1
                )
        }

    fun bus(date: LocalDate, name: BusName) =
        combine(onlineBus(name), busDelays(date, name)) { onlineConn, delays ->
            onlineConn to delays
        }

    fun onlineBus(name: BusName) = nowRunningBuses().map { it.running[name] }
    fun offlineSequence(seq: SequenceCode) = nowRunningBuses().map { it.notRunning[seq] }
}