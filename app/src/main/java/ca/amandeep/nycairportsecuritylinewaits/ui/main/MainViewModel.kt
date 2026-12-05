package ca.amandeep.nycairportsecuritylinewaits.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ca.amandeep.nycairportsecuritylinewaits.data.AirportApiService
import ca.amandeep.nycairportsecuritylinewaits.data.AirportCode
import ca.amandeep.nycairportsecuritylinewaits.data.AirportRemoteDataSource
import ca.amandeep.nycairportsecuritylinewaits.data.AirportRepository
import ca.amandeep.nycairportsecuritylinewaits.util.ConnectionState
import ca.amandeep.nycairportsecuritylinewaits.util.observeConnectivity
import com.github.ajalt.timberkt.d
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val retryDelays = listOf(2.seconds, 5.seconds, 15.seconds, 60.seconds)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val connectivity = application.observeConnectivity().distinctUntilChanged()
    private val airportRepository = AirportRepository(
        airportRemoteDataSource = AirportRemoteDataSource(
            airportApi = AirportApiService.INSTANCE,
            ioDispatcher = Dispatchers.IO,
        ),
        networkUpdateInterval = 5.minutes,
        networkCacheTTL = 5.minutes,
    )

    init {
        viewModelScope.launch {
            connectivity.first { it == ConnectionState.Available }
            selectableAirports.forEach { airportCode ->
                launch {
                    try {
                        airportRepository.prefetch(airportCode)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        d { "Startup prefetch failed for $airportCode: $error" }
                    }
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun getWaitTimes(airportCode: AirportCode): Flow<MainUiState> =
        connectivity.flatMapLatest { state ->
            when (state) {
                ConnectionState.Available -> {
                    observeOnlineWaitTimes(airportCode)
                }

                ConnectionState.Unavailable -> {
                    val cached = airportRepository.recentWaitTimes(airportCode)
                    if (cached == null) emptyFlow() else flowOf(cached.toUiState(airportCode))
                }
            }
        }

    private fun observeOnlineWaitTimes(airportCode: AirportCode): Flow<MainUiState> = flow {
        var retryIndex = 0
        emitAll(
            airportRepository.getWaitTimes(airportCode).map { result ->
                // A replay after an error still carries the error flag.
                if (!result.metadata.hasError) retryIndex = 0
                result.toUiState(airportCode)
            }.retryWhen { cause, _ ->
                val retryDelay = retryDelays[retryIndex]
                retryIndex = (retryIndex + 1).coerceAtMost(retryDelays.lastIndex)
                emit(MainUiState.Error)
                d { "Retrying $airportCode in $retryDelay after error: $cause" }
                withTimeoutOrNull(retryDelay) { airportRepository.awaitRefresh(airportCode) }
                true
            },
        )
    }

    private fun AirportRepository.Result.toUiState(airportCode: AirportCode): MainUiState {
        val queuesByTerminal = queues
            .groupBy { it.terminal(airportCode) }
            .mapValues { (_, terminalQueues) ->
                terminalQueues
                    .groupBy { it.gate }
                    .mapValues { Queues(it.value.sortedBy { it.queueType }) }
                    .toList()
                    .sortedBy { it.first }
                    .toImmutableList()
            }.toList()
            .sortedWith(compareBy({ it.first.identifier.toIntOrNull() ?: Int.MAX_VALUE }, { it.first.identifier }))
            .toImmutableList()

        d { "Got ${queuesByTerminal.size} UI terminals" }

        return if (queuesByTerminal.isEmpty()) {
            MainUiState.Error
        } else {
            MainUiState.Valid(
                lastUpdated = metadata.lastUpdated,
                airport = Airport(queuesByTerminal),
                hasError = metadata.hasError,
            )
        }
    }

    suspend fun refreshAirportFromNetwork(airportCode: AirportCode) =
        airportRepository.refresh(airportCode)
}
