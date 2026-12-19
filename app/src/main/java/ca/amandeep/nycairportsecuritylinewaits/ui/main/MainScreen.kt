@file:OptIn(
    ExperimentalAnimationApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterialApi::class,
)

package ca.amandeep.nycairportsecuritylinewaits.ui.main

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import ca.amandeep.nycairportsecuritylinewaits.R
import ca.amandeep.nycairportsecuritylinewaits.data.AirportCode
import ca.amandeep.nycairportsecuritylinewaits.ui.AirportScreen
import ca.amandeep.nycairportsecuritylinewaits.ui.ErrorScreen
import ca.amandeep.nycairportsecuritylinewaits.ui.theme.NYCAirportSecurityLineWaitsTheme
import ca.amandeep.nycairportsecuritylinewaits.ui.theme.isAppInDarkTheme
import ca.amandeep.nycairportsecuritylinewaits.ui.theme.surfaceColorAtElevation
import ca.amandeep.nycairportsecuritylinewaits.util.ConnectionState
import ca.amandeep.nycairportsecuritylinewaits.util.currentConnectivityState
import ca.amandeep.nycairportsecuritylinewaits.util.observeConnectivity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlin.system.measureTimeMillis
import kotlin.time.Duration.Companion.milliseconds

private const val SELECTION_ROUTE = "selection"
private const val ABOUT_ROUTE = "about"
private const val PAGE_TRANSITION_MILLIS = 400

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    shortcutAirport: AirportCode? = null,
    shortcutTerminal: String? = null,
    mainViewModel: MainViewModel = viewModel(),
) {
    val context = LocalContext.current
    val connectivityState by remember(context) { context.observeConnectivity() }
        .collectAsStateWithLifecycle(initialValue = context.currentConnectivityState)
    val navController = rememberNavController()
    var pendingTerminal by remember { mutableStateOf(shortcutTerminal) }
    LaunchedEffect(shortcutAirport) {
        shortcutAirport?.let { navController.navigate(it.shortCode) }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route ?: SELECTION_ROUTE
    val titleAirportCode = remember(route) {
        AirportCode.entries.firstOrNull { it.shortCode == route }
    }
    val isAbout = route == ABOUT_ROUTE
    val colorScheme = MaterialTheme.colorScheme
    val airportBackground = if (isAppInDarkTheme()) colorScheme.surface else colorScheme.surfaceVariant
    val backgroundColor by animateColorAsState(
        targetValue = if (titleAirportCode == null) colorScheme.surface else airportBackground,
        animationSpec = tween(durationMillis = PAGE_TRANSITION_MILLIS),
        label = "page background",
    )
    Scaffold(
        modifier = modifier,
        topBar = {
            TitleAndBackBar(
                titleAirportCode = titleAirportCode,
                navController = navController,
                isAbout = isAbout,
                onOpenAbout = if (route == SELECTION_ROUTE) {
                    { navController.navigate(ABOUT_ROUTE) }
                } else {
                    null
                },
            )
        },
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .background(backgroundColor),
        ) {
            // The picker and airport details share one stationary decoration behind the sliding pages.
            if (!isAbout && connectivityState == ConnectionState.Available) {
                AirportDecoration()
            }
            NavHost(navController = navController, startDestination = SELECTION_ROUTE) {
                slideAnimatedComposable(SELECTION_ROUTE) {
                    Box(Modifier.padding(innerPadding)) {
                        Selection(navigateTo = navController::navigate)
                    }
                }
                slideAnimatedComposable(ABOUT_ROUTE) {
                    AboutScreen(modifier = Modifier.padding(innerPadding))
                }
                // Create a details screen for each airport
                AirportCode.entries.forEach { airportCode ->
                    slideAnimatedComposable(airportCode.shortCode) {
                        val initialTerminal = remember {
                            pendingTerminal.takeIf { airportCode == shortcutAirport }
                        }
                        val uiStateFlow = remember(mainViewModel, airportCode) {
                            mainViewModel.getWaitTimes(airportCode)
                        }
                        LaunchedEffect(Unit) {
                            pendingTerminal = null
                        }

                        var refreshing by remember { mutableStateOf(false) }
                        LaunchedEffect(refreshing) {
                            if (refreshing) {
                                val elapsedMillis = measureTimeMillis {
                                    mainViewModel.refreshAirportFromNetwork(airportCode)
                                }
                                delay((500 - elapsedMillis).milliseconds)
                                refreshing = false
                            }
                        }
                        val forceRefresh = { refreshing = true }

                        // If there's an error, show the last valid state, but with an error flag
                        val uiState = setAndComputeLastGoodState(
                            uiStateFlow = uiStateFlow,
                            forceUpdate = forceRefresh,
                        )

                        val ptrState = rememberPullRefreshState(
                            refreshing = refreshing,
                            onRefresh = forceRefresh,
                        )

                        val errorBackground = if (uiState is MainUiState.Error || (uiState is MainUiState.Valid && uiState.hasError)) {
                            Modifier.background(airportBackground)
                        } else {
                            Modifier
                        }
                        Box(
                            Modifier
                                .padding(innerPadding)
                                .then(errorBackground)
                                .pullRefresh(ptrState),
                        ) {
                            MainScreenContent(
                                initialTerminal = initialTerminal,
                                uiState = uiState,
                                connectivityState = connectivityState,
                                forceUpdate = forceRefresh,
                            )
                            PullRefreshIndicator(
                                refreshing = refreshing,
                                state = ptrState,
                                modifier = Modifier.align(Alignment.TopCenter),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun setAndComputeLastGoodState(
    uiStateFlow: Flow<MainUiState>,
    forceUpdate: () -> Unit,
): MainUiState {
    val uiState by uiStateFlow.collectAsStateWithLifecycle(initialValue = MainUiState.Loading)

    val (lastGoodState, setLastGoodState) = remember {
        mutableStateOf<MainUiState>(MainUiState.Loading)
    }

    setLastGoodState(
        if (uiState is MainUiState.Error && lastGoodState is MainUiState.Valid) {
            lastGoodState.copy(hasError = true)
        } else {
            uiState
        },
    )

    return lastGoodState
}

@Composable
private fun MainScreenContent(
    initialTerminal: String?,
    uiState: MainUiState,
    connectivityState: ConnectionState,
    modifier: Modifier = Modifier,
    forceUpdate: () -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        if (uiState == MainUiState.Error ||
            (connectivityState == ConnectionState.Unavailable && uiState == MainUiState.Loading)
        ) {
            ErrorScreen(
                modifier = Modifier,
                connectivityState = connectivityState,
                forceUpdate = forceUpdate,
            )
        } else {
            Crossfade(
                targetState = uiState == MainUiState.Loading,
                label = "main crossfade",
            ) { isLoading ->
                when (isLoading) {
                    true -> {
                        LoadingScreen()
                    }

                    false -> {
                        AirportScreen(
                            initialTerminal = initialTerminal,
                            modifier = Modifier,
                            uiState = uiState as MainUiState.Valid,
                            connectivityState = connectivityState,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BoxScope.AirportDecoration() {
    Icon(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
            .padding(bottom = 12.dp)
            .size(130.dp)
            .alpha(0.15f),
        painter = painterResource(R.drawable.statue_of_liberty),
        contentDescription = null,
    )
}

@Composable
private fun LoadingScreen(
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(10.dp))
        Text(text = stringResource(R.string.loading), color = MaterialTheme.colorScheme.secondary)
    }
}

private data class TopBarContent(val airport: AirportCode?, val isAbout: Boolean, val hasOverflow: Boolean)

@Composable
fun TitleAndBackBar(
    titleAirportCode: AirportCode?,
    navController: NavHostController,
    modifier: Modifier = Modifier,
    isAbout: Boolean = false,
    onOpenAbout: (() -> Unit)? = null,
) {
    val target = TopBarContent(titleAirportCode, isAbout, hasOverflow = onOpenAbout != null)
    var displayed by remember { mutableStateOf(target) }
    val opacity = remember { Animatable(1f) }

    // Swap the toolbar content at zero opacity so only one title is ever drawn.
    LaunchedEffect(target) {
        if (displayed != target) {
            opacity.animateTo(0f, tween(durationMillis = 90, easing = FastOutLinearInEasing))
            displayed = target
        }
        opacity.animateTo(1f, tween(durationMillis = 160, easing = LinearOutSlowInEasing))
    }

    val contentOpacity = Modifier.graphicsLayer { alpha = opacity.value }
    val airport = displayed.airport
    TopAppBar(
        modifier = modifier,
        title = {
            when {
                displayed.isAbout -> {
                    Text(stringResource(R.string.about), modifier = contentOpacity)
                }

                airport == null -> {
                    Text(stringResource(R.string.app_name), modifier = contentOpacity)
                }

                else -> {
                    Column(
                        modifier = contentOpacity,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(airport.shortCode)
                        Text(airport.fullName, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        navigationIcon = {
            if (airport != null || displayed.isAbout) {
                IconButton(
                    modifier = contentOpacity,
                    onClick = {
                        if (displayed == target) navController.popBackStack()
                    },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                    )
                }
            }
        },
        actions = {
            if (displayed.hasOverflow) {
                Box(modifier = contentOpacity) {
                    var expanded by remember { mutableStateOf(false) }
                    IconButton(onClick = {
                        if (displayed == target) expanded = true
                    }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.more_options),
                        )
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.about)) },
                            onClick = {
                                expanded = false
                                onOpenAbout?.invoke()
                            },
                        )
                    }
                }
            }
        },
    )
}

fun NavGraphBuilder.slideAnimatedComposable(
    route: String,
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) {
    val animationSpec = tween<IntOffset>(PAGE_TRANSITION_MILLIS)
    composable(
        route,
        enterTransition = {
            slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = animationSpec,
            )
        },
        exitTransition = {
            slideOutHorizontally(
                targetOffsetX = { -it },
                animationSpec = animationSpec,
            )
        },
        popEnterTransition = {
            slideInHorizontally(
                initialOffsetX = { -it },
                animationSpec = animationSpec,
            )
        },
        popExitTransition = {
            slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = animationSpec,
            )
        },
        content = content,
    )
}

private const val REMOVE_SWF = true
internal val selectableAirports = AirportCode.entries.filterNot { REMOVE_SWF && it == AirportCode.SWF }

@Composable
fun Selection(
    navigateTo: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.Top),
        ) {
            Text(
                text = stringResource(R.string.airport_selection_title),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                ),
                color = colorScheme.onSurfaceVariant,
            )
            selectableAirports.forEach { airport ->
                AirportSelectionCard(
                    airport = airport,
                    onClick = { navigateTo(airport.shortCode) },
                )
            }
        }
    }
}

@Composable
private fun AirportSelectionCard(
    airport: AirportCode,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = colorScheme.surfaceColorAtElevation(6.dp),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        BoxWithConstraints(Modifier.padding(horizontal = 22.dp, vertical = 18.dp)) {
            val compact = maxWidth < 250.dp
            val nameStyle = if (compact) {
                MaterialTheme.typography.headlineMedium
            } else {
                MaterialTheme.typography.displayMedium
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = airport.shortName,
                    style = nameStyle.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = if (compact) 0.5.sp else 1.sp,
                    ),
                    color = colorScheme.onSurface,
                )
                Text(
                    text = airport.fullName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun SelectionPreview() {
    NYCAirportSecurityLineWaitsTheme {
        Surface {
            Selection(navigateTo = {})
        }
    }
}
