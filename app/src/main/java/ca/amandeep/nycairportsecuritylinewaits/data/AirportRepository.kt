package ca.amandeep.nycairportsecuritylinewaits.data

import ca.amandeep.nycairportsecuritylinewaits.data.model.Queue
import ca.amandeep.nycairportsecuritylinewaits.util.tickFlow
import com.github.ajalt.timberkt.Timber.d
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import java.io.IOException
import kotlin.time.Duration

class AirportRepository(
    private val airportRemoteDataSource: AirportRemoteDataSource,
    private val networkUpdateInterval: Duration,
    private val networkCacheTTL: Duration,
) {
    private var refreshAirportFlow = MutableSharedFlow<AirportCode>()
    private val airportsCache = mutableMapOf<AirportCode, Result>()

    fun getWaitTimes(airportCode: AirportCode, waitUntilDue: Boolean = false): Flow<Result> =
        merge(
            tickFlow(networkUpdateInterval)
                .onStart { if (waitUntilDue) delay(timeUntilNextUpdate(airportCode)) }
                .onEach { d { "tick for $airportCode" } },
            refreshRequests(airportCode).onEach { d { "refresh $it" } }.map {},
        ).map {
            airportRemoteDataSource
                .getWaitTimes(airportCode.shortCode)
                .also { queues ->
                    if (queues.isEmpty()) {
                        throw IOException("No wait times returned for ${airportCode.shortCode}")
                    }
                }.let {
                    Result(Result.Metadata(System.currentTimeMillis()), it).also {
                        d { "new wallTime: ${it.metadata.lastUpdated}" }
                    }
                }.also {
                    airportsCache[airportCode] = it
                }
        }.catch { cause ->
            // Retries replay this cache; keep the error visible until a request succeeds.
            airportsCache[airportCode]?.let { cached ->
                airportsCache[airportCode] = cached.copy(
                    metadata = cached.metadata.copy(hasError = true),
                )
            }
            throw cause
        }.onStart {
            recentWaitTimes(airportCode)?.let { emit(it) }
        }

    internal fun recentWaitTimes(airportCode: AirportCode): Result? =
        airportsCache[airportCode]?.takeIf {
            System.currentTimeMillis() - it.metadata.lastUpdated < networkCacheTTL.inWholeMilliseconds
        }

    private fun timeUntilNextUpdate(airportCode: AirportCode): Long {
        val lastUpdated = airportsCache[airportCode]?.metadata?.lastUpdated ?: return 0L
        val interval = networkUpdateInterval.inWholeMilliseconds
        return (lastUpdated + interval - System.currentTimeMillis()).coerceIn(0L, interval)
    }

    private fun refreshRequests(airportCode: AirportCode) = refreshAirportFlow.filter { it == airportCode }

    suspend fun refresh(airportCode: AirportCode) = refreshAirportFlow.emit(airportCode)

    internal suspend fun awaitRefresh(airportCode: AirportCode) {
        refreshRequests(airportCode).first()
    }

    data class Result(val metadata: Metadata, val queues: List<Queue>) {
        data class Metadata(val lastUpdated: Long, val hasError: Boolean = false)
    }
}
