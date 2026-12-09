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
import androidx.compose.animation.animateContentSize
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

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    shortcutAirport: AirportCode? = null,
    shortcutTerminal: String? = null,
    mainViewModel: MainViewModel = viewModel(),
) {
    var titleAirportCode by remember { mutableStateOf<AirportCode?>(null) }
    val context = LocalContext.current
    val connectivityState by remember(context) { context.observeConnectivity() }
        .collectAsStateWithLifecycle(initialValue = context.currentConnectivityState)
    val navController = rememberNavController()
    var pendingTerminal by remember { mutableStateOf(shortcutTerminal) }
    LaunchedEffect(shortcutAirport) {
        shortcutAirport?.let { navController.navigate(it.shortCode) }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val isAbout = route == ABOUT_ROUTE
    val colorScheme = MaterialTheme.colorScheme
    val isDarkTheme = isAppInDarkTheme()
    val backgroundColor = if (titleAirportCode == null || isAbout) {
        colorScheme.surface
    } else {
        if (isDarkTheme) colorScheme.surface else colorScheme.surfaceVariant
    }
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
            if (titleAirportCode == null && !isAbout && connectivityState == ConnectionState.Available) {
                AirportDecoration(reserveNavigationInset = true)
            }
            NavHost(navController = navController, startDestination = SELECTION_ROUTE) {
                slideAnimatedComposable(SELECTION_ROUTE) {
                    // Clear the title when we navigate to the main selection screen
                    LaunchedEffect(Unit) {
                        titleAirportCode = null
                    }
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
                        // Set the title to the airport when we navigate to the details screen
                        LaunchedEffect(Unit) {
                            titleAirportCode = airportCode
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

                        Box(
                            Modifier
                                .padding(innerPadding)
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
        if (uiState is MainUiState.Valid && !uiState.hasError &&
            connectivityState == ConnectionState.Available
        ) {
            AirportDecoration()
        }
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
                    true -> LoadingScreen()

                    false -> AirportScreen(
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

@Composable
private fun BoxScope.AirportDecoration(reserveNavigationInset: Boolean = false) {
    val navigationInset = if (reserveNavigationInset) {
        Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
    } else {
        Modifier
    }
    Icon(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .then(navigationInset)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TitleAndBackBar(
    titleAirportCode: AirportCode?,
    navController: NavHostController,
    modifier: Modifier = Modifier,
    isAbout: Boolean = false,
    onOpenAbout: (() -> Unit)? = null,
) = TopAppBar(
    modifier = modifier,
    title = {
        if (isAbout) {
            Text(stringResource(R.string.about))
        } else {
            Crossfade(
                targetState = titleAirportCode,
                label = "title crossfade",
            ) { title ->
                if (title == null) {
                    Text(stringResource(R.string.app_name))
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(title.shortCode)
                        Text(title.fullName, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    },
    navigationIcon = {
        Box(modifier = Modifier.animateContentSize()) {
            if (titleAirportCode != null || isAbout) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                    )
                }
            }
        }
    },
    actions = {
        if (onOpenAbout != null) {
            Box {
                var expanded by remember { mutableStateOf(false) }
                IconButton(onClick = { expanded = true }) {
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
                            onOpenAbout()
                        },
                    )
                }
            }
        }
    },
)

fun NavGraphBuilder.slideAnimatedComposable(
    route: String,
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) {
    val animationSpec = tween<IntOffset>(400)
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
