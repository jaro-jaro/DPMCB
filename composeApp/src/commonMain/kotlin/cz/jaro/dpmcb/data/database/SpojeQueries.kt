package cz.jaro.dpmcb.data.database

import app.cash.sqldelight.Query
import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import cz.jaro.dpmcb.data.generated.CodesOfBus
import cz.jaro.dpmcb.data.generated.Conn
import cz.jaro.dpmcb.data.generated.ConnStop
import cz.jaro.dpmcb.data.generated.Line
import cz.jaro.dpmcb.data.generated.SeqGroup
import cz.jaro.dpmcb.data.generated.SeqOfConn
import cz.jaro.dpmcb.data.generated.SpojeQueries
import cz.jaro.dpmcb.data.generated.Stop
import cz.jaro.dpmcb.data.generated.TimeCode
import cz.jaro.dpmcb.data.realtions.connection.GraphBus
import cz.jaro.dpmcb.data.realtions.connection.StopNameTime
import cz.jaro.dpmcb.data.realtions.departures.StopOfDeparture
import cz.jaro.dpmcb.data.realtions.now_running.BusOfNowRunning
import cz.jaro.dpmcb.data.realtions.now_running.BusStartEnd
import cz.jaro.dpmcb.data.realtions.now_running.StopOfNowRunning
import cz.jaro.dpmcb.data.types.BusName
import cz.jaro.dpmcb.data.types.Direction
import cz.jaro.dpmcb.data.types.LongLine
import cz.jaro.dpmcb.data.types.Platform
import cz.jaro.dpmcb.data.types.SequenceCode
import cz.jaro.dpmcb.data.types.SequenceGroup
import cz.jaro.dpmcb.data.types.ShortLine
import cz.jaro.dpmcb.data.types.Table

private suspend fun <T : Any, K, V> Query<T>.awaitGrouped(
    keySelector: (T) -> K, valueTransform: (T) -> V,
) = awaitAsList().groupBy(keySelector, valueTransform)

private suspend fun <T : Any, K1, K2, V> Query<T>.awaitDoubleGrouped(
    key1Selector: (T) -> K1, key2Selector: (T) -> K2, valueTransform: (T) -> V,
) = awaitAsList()
    .groupBy(key1Selector).mapValues { it.value.groupBy(key2Selector, valueTransform) }

private suspend fun <T : Any, K, V> Query<T>.awaitAssociated(
    keySelector: (T) -> K, valueTransform: (T) -> V,
) = awaitAsList().associate { keySelector(it) to valueTransform(it) }

class SpojeQueries(
    private val sq: SpojeQueries,
) {
    suspend fun coreBus(connName: BusName, groups: List<SequenceGroup>, tab: Table) =
        sq.coreBus(connName, tab, groups).awaitAsList()

    suspend fun codes(connName: BusName, tab: Table) =
        sq.codesOfBus(connName, tab).awaitAsList()

    suspend fun multiCodes(connNames: List<BusName>, tabs: List<Table>) =
        sq.multiCodes(connNames, tabs)
            .awaitGrouped({ it.connName }, { CodesOfBus(it.fixedCodes, it.type, it.validFrom, it.validTo) })

    suspend fun coreBusOfSequence(seq: SequenceCode, group: SequenceGroup) =
        sq.coreBusOfSequence(group, seq).awaitAsList()

    suspend fun findLongLine(line: ShortLine) =
        sq.findLongLine(line).awaitAsOne()

    suspend fun stopNames(tabs: List<Table>) =
        sq.stopNames(tabs).awaitAsList()

    suspend fun lineNumbers(tabs: List<Table>) =
        sq.lineNumbers(tabs).awaitAsList()

    suspend fun nextStops(line: LongLine, thisStop: String, tab: Table) =
        sq.nextStops(thisStop, line, tab).awaitAsList()

    suspend fun connStopsOnLineOnPlatformInDirection(stop: String, platform: Platform, direction: Direction, tab: Table) =
        sq.coreBusInTimetable(tab, stop, platform, direction).awaitAsList()

    suspend fun platformsAndDirections(stop: String, tab: Table) =
        sq.platformAndDirection(tab, stop).awaitAsList()

    suspend fun platformsOfStop(stop: String, tabs: List<Table>) =
        sq.platformOfStop(tabs, stop).awaitAsList()

    suspend fun stopNamesOnConns(tabs: List<Table>) =
        sq.stopNamesOnConns(tabs).awaitGrouped({ it.connName }, { it.stopName })

    suspend fun stopNamesOfLine(tab: Table) =
        sq.stopNamesOfLine(tab).awaitAsList()

    suspend fun stopsOnConns(tabs: List<Table>) =
        sq.stopsOnConns(tabs).awaitGrouped(
            { GraphBus(it.connName, it.vehicleType) },
            { StopNameTime(it.name, it.departure, it.arrival, it.time!!, it.fixedCodes, it.platform) }
        )

    suspend fun connsOfSeq(seq: SequenceCode, group: SequenceGroup, tabs: List<Table>) =
        sq.connsOfSeq(seq, group, tabs).awaitAsList()

    suspend fun seqOfConns(conns: Set<BusName>, groups: List<SequenceGroup>, tabs: List<Table>) =
        sq.seqOfConns(conns, groups, tabs).awaitAssociated({ it.connName }, { it.sequence })

    suspend fun firstConnOfSeq(seq: SequenceCode, group: SequenceGroup, tabs: List<Table>) =
        sq.firstConnOfSeq(seq, group, tabs).awaitAsOne()

    suspend fun lastConnOfSeq(seq: SequenceCode, group: SequenceGroup, tabs: List<Table>) =
        sq.lastConnOfSeq(seq, group, tabs).awaitAsOne()

    suspend fun departures(stop: String, tabs: List<Table>, groups: List<SequenceGroup>) =
        sq.coreDeparture(stop, tabs, groups).awaitAsList()

    suspend fun findSequences(
        sequence1: String, sequence2: String, sequence3: String, sequence4: String, sequence5: String, sequence6: String,
    ) =
        sq.findSequences(sequence1, sequence2, sequence3, sequence4, sequence5, sequence6).awaitAsList()

    suspend fun busesStartAndEnd(conns: List<BusName>, tabs: List<Table>) =
        sq.busesStartAndEnd(tabs, conns).awaitAssociated({ it.connName }, { BusStartEnd(it.start, it.end) })

    suspend fun nowRunningBuses(connNames: Set<BusName>, groups: List<SequenceGroup>, tabs: List<Table>) =
        sq.nowRunningBuses(connNames, groups, tabs).awaitGrouped(
            { BusOfNowRunning(it.connName, it.line, it.direction, it.sequence, it.tab) },
            { StopOfNowRunning(it.name, it.time!!) },
        )

    suspend fun codesOfSequences(tabs: List<Table>, groups: List<SequenceGroup>) =
        sq.codesOfSequences(tabs, groups)
            .awaitDoubleGrouped({ it.sequence }, { it.connName }, { CodesOfBus(it.fixedCodes, it.type, it.validFrom, it.validTo) })

    suspend fun oneDirectionLines() =
        sq.oneDirectionLines().awaitAsList()

    suspend fun connStops(connNames: List<BusName>, tabs: List<Table>) =
        sq.connStops(connNames, tabs).awaitGrouped({ it.connName }, { StopOfDeparture(it.name, it.time!!, it.stopIndexOnLine) })

    suspend fun hasRestriction(tab: Table) =
        sq.hasRestriction(tab).awaitAsOne()

    suspend fun validity(tab: Table) =
        sq.validity(tab).awaitAsOne()

    suspend fun lineInfo(tab: Table) =
        sq.lineInfo(tab).awaitAsOne()

    suspend fun doesConnExist(connName: BusName) =
        sq.doesConnExist(connName).awaitAsOneOrNull()

    suspend fun seqGroupsPerSequence() =
        sq.seqGroupsPerSequence()
            .awaitGrouped({ it.sequence }, { SeqGroup(it.seqGroup, it.validFrom, it.validTo) })

    suspend fun allLineNumbers() =
        sq.allLineNumbers().awaitAsList()

    suspend fun allSequences() =
        sq.allSequences().awaitAsList()

    suspend fun connStops() =
        sq.allConnStops().awaitAsList()

    suspend fun stops() =
        sq.allStops().awaitAsList()

    suspend fun timeCodes() =
        sq.allTimeCodes().awaitAsList()

    suspend fun lines() =
        sq.allLines().awaitAsList()

    suspend fun conns() =
        sq.allConns().awaitAsList()

    suspend fun seqOfConns() =
        sq.allSeqOfConns().awaitAsList()

    suspend fun seqGroups() =
        sq.allSeqGroups().awaitAsList()

    @Suppress("RETURN_VALUE_NOT_USED_COERCION")
    suspend fun insertConnStops(connStops: List<ConnStop>) =
        sq.transaction(false) {
            connStops.forEach { sq.insertConnStop(it) }
        }

    @Suppress("RETURN_VALUE_NOT_USED_COERCION")
    suspend fun insertStops(stops: List<Stop>) =
        sq.transaction(false) {
            stops.forEach { sq.insertStop(it) }
        }

    @Suppress("RETURN_VALUE_NOT_USED_COERCION")
    suspend fun insertTimeCodes(timeCodes: List<TimeCode>) =
        sq.transaction(false) {
            timeCodes.forEach { sq.insertTimeCode(it) }
        }

    @Suppress("RETURN_VALUE_NOT_USED_COERCION")
    suspend fun insertLines(lines: List<Line>) =
        sq.transaction(false) {
            lines.forEach { sq.insertLine(it) }
        }

    @Suppress("RETURN_VALUE_NOT_USED_COERCION")
    suspend fun insertConns(conns: List<Conn>) =
        sq.transaction(false) {
            conns.forEach { sq.insertConn(it) }
        }

    @Suppress("RETURN_VALUE_NOT_USED_COERCION")
    suspend fun insertSeqOfConns(seqsOfBuses: List<SeqOfConn>) =
        sq.transaction(false) {
            seqsOfBuses.forEach { sq.insertSeqOfConn(it) }
        }

    @Suppress("RETURN_VALUE_NOT_USED_COERCION")
    suspend fun insertSeqGroups(seqGroups: List<SeqGroup>) =
        sq.transaction(false) {
            seqGroups.forEach { sq.insertSeqGroup(it) }
        }
}