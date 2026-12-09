package ca.amandeep.nycairportsecuritylinewaits.data

import ca.amandeep.nycairportsecuritylinewaits.data.model.Queue
import ca.amandeep.nycairportsecuritylinewaits.data.model.QueueType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException
import java.util.Date
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

class AirportRepositoryTest {
    private val initialQueue = Queue(
        timeInMinutes = 12,
        gate = "All gates",
        terminal = "1",
        queueType = QueueType.Reg,
        queueOpen = true,
        updateTime = Date(0),
        isWaitTimeAvailable = true,
        status = "Open",
    )
    private var response: suspend () -> List<Queue> = { listOf(initialQueue) }

    private fun repository(updateInterval: Duration = 5.minutes) = AirportRepository(
        airportRemoteDataSource = AirportRemoteDataSource(
            airportApi = object : AirportApiService {
                override suspend fun getWaitTimes(airport: String) = response()
            },
            ioDispatcher = Dispatchers.Unconfined,
        ),
        networkUpdateInterval = updateInterval,
        networkCacheTTL = 5.minutes,
    )

    @Test
    fun failedRefreshKeepsCachedReadingsMarkedStaleAcrossRetries() = runBlocking {
        val repository = repository(30.milliseconds)
        val original = repository.getWaitTimes(AirportCode.JFK).first()
        response = { throw IOException("Server unavailable") }
        repeat(3) {
            val emissions = mutableListOf<AirportRepository.Result>()
            val failure = runCatching {
                repository.getWaitTimes(AirportCode.JFK).take(2).toList(emissions)
            }.exceptionOrNull()
            assertTrue(failure is IOException)
            if (it > 0) assertTrue(emissions.single().metadata.hasError)
            val cached = repository.getWaitTimes(AirportCode.JFK).first()
            assertTrue(cached.metadata.hasError)
            assertEquals(original.queues, cached.queues)
            assertEquals(original.metadata.lastUpdated, cached.metadata.lastUpdated)
        }
    }

    @Test
    fun emptyResponseDoesNotReplaceLastUsableReadings() = runBlocking {
        val repository = repository(30.milliseconds)
        val original = repository.getWaitTimes(AirportCode.JFK).first()
        response = { emptyList() }
        val failure = runCatching {
            repository.getWaitTimes(AirportCode.JFK).take(2).toList()
        }.exceptionOrNull()
        assertTrue(failure is IOException)
        val cached = repository.getWaitTimes(AirportCode.JFK).first()
        assertEquals(original.queues, cached.queues)
        assertEquals(original.metadata.lastUpdated, cached.metadata.lastUpdated)
        assertTrue(cached.metadata.hasError)
    }

    @Test
    fun successfulRefreshClearsErrorAndReplacesReadings() = runBlocking {
        val repository = repository(30.milliseconds)
        repository.getWaitTimes(AirportCode.JFK).first()
        response = { throw IOException("Server unavailable") }
        runCatching { repository.getWaitTimes(AirportCode.JFK).take(2).toList() }
        val updatedQueue = initialQueue.copy(timeInMinutes = 4)
        response = { listOf(updatedQueue) }
        val emissions = repository.getWaitTimes(AirportCode.JFK).take(2).toList()
        assertTrue(emissions.first().metadata.hasError)
        assertFalse(emissions.last().metadata.hasError)
        assertEquals(listOf(updatedQueue), emissions.last().queues)
    }

    @Test
    fun openingAnAirportWithFreshPrefetchedDataDoesNotRequestItAgain() = runBlocking {
        val repository = repository()
        var requests = 0
        response = {
            requests++
            listOf(initialQueue)
        }

        repository.prefetch(AirportCode.JFK)
        val received = mutableListOf<AirportRepository.Result>()
        val secondResult = withTimeoutOrNull(100.milliseconds) {
            repository.getWaitTimes(AirportCode.JFK).take(2).toList(received)
        }

        assertNull(secondResult)
        assertEquals(listOf(initialQueue), received.single().queues)
        assertEquals(1, requests)
    }

    @Test
    fun openingAnAirportWhilePrefetchIsRunningSharesItsResult() = runBlocking {
        val repository = repository()
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        var requests = 0
        response = {
            requests++
            started.complete(Unit)
            finish.await()
            listOf(initialQueue)
        }

        withTimeout(5_000) {
            val prefetch = async { repository.prefetch(AirportCode.JFK) }
            started.await()
            val screenResult = async(start = CoroutineStart.UNDISPATCHED) {
                repository.getWaitTimes(AirportCode.JFK).first()
            }
            yield()
            finish.complete(Unit)

            assertEquals(listOf(initialQueue), screenResult.await().queues)
            prefetch.await()
            assertEquals(1, requests)
        }
    }
}
