package ca.amandeep.nycairportsecuritylinewaits.data

import ca.amandeep.nycairportsecuritylinewaits.data.model.Queue
import com.github.ajalt.timberkt.Timber.d
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

internal val sharedAirportRepository by lazy {
    AirportRepository(
        airportRemoteDataSource = AirportRemoteDataSource(AirportApiService.INSTANCE, Dispatchers.IO),
        networkUpdateInterval = 5.minutes,
        networkCacheTTL = 5.minutes,
    )
}

class AirportRepository(
    private val airportRemoteDataSource: AirportRemoteDataSource,
    private val networkUpdateInterval: Duration,
    private val networkCacheTTL: Duration,
) {
    private val refreshAirportFlow = MutableSharedFlow<AirportCode>()
    private val airportsCache = ConcurrentHashMap<AirportCode, Result>()
    private val fetchLocks = AirportCode.entries.associateWith { Mutex() }

    fun getWaitTimes(airportCode: AirportCode): Flow<Result> =
        merge(
            flow {
                while (true) {
                    delay(timeUntilNextUpdate(airportCode))
                    emit(fetch(airportCode, force = false))
                }
            },
            refreshRequests(airportCode).map { fetch(airportCode, force = true) },
        ).onStart {
            recentWaitTimes(airportCode)?.let { emit(it) }
        }.distinctUntilChanged()

    suspend fun prefetch(airportCode: AirportCode): Result = fetch(airportCode, force = false)

    internal suspend fun fetch(airportCode: AirportCode, force: Boolean): Result =
        fetchLocks.getValue(airportCode).withLock {
            // Recheck after acquiring the lock. Startup prefetch may have just filled the cache.
            val cached = airportsCache[airportCode]
            if (!force && cached != null && timeUntilNextUpdate(cached) > 0L) return@withLock cached

            try {
                d { "Fetching wait times for $airportCode" }
                val queues = airportRemoteDataSource.getWaitTimes(airportCode.shortCode)
                if (queues.isEmpty()) throw IOException("No wait times returned for ${airportCode.shortCode}")
                Result(Result.Metadata(System.currentTimeMillis()), queues).also {
                    airportsCache[airportCode] = it
                    d { "Cached wait times for $airportCode" }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (cached != null) {
                    airportsCache[airportCode] = cached.copy(metadata = cached.metadata.copy(hasError = true))
                }
                throw error
            }
        }

    internal fun recentWaitTimes(airportCode: AirportCode): Result? =
        airportsCache[airportCode]?.takeIf {
            System.currentTimeMillis() - it.metadata.lastUpdated < networkCacheTTL.inWholeMilliseconds
        }

    private fun timeUntilNextUpdate(airportCode: AirportCode): Long =
        airportsCache[airportCode]?.let(::timeUntilNextUpdate) ?: 0L

    private fun timeUntilNextUpdate(cached: Result): Long {
        if (cached.metadata.hasError) return 0L
        val interval = minOf(networkUpdateInterval, networkCacheTTL).inWholeMilliseconds
        return (cached.metadata.lastUpdated + interval - System.currentTimeMillis()).coerceIn(0L, interval)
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
