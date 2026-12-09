package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.TapLightViewModel
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SmokedSurface
import com.example.ui.theme.SoftFilament
import com.example.ui.theme.TapLightTheme
import com.example.ui.theme.TungstenAmber

const val ROUTE_STUDIO = "studio"
const val ROUTE_SETTINGS = "settings"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        setContent {
            TapLightTheme {
                TapLightApp()
            }
        }
    }
}

@Composable
fun TapLightApp(
    viewModel: TapLightViewModel = viewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPermission = granted
        if (granted) {
            viewModel.setServiceEnabled(true)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        hasNotificationPermission = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) == PackageManager.PERMISSION_GRANTED
                    }
                    viewModel.onUiStarted()
                }
                Lifecycle.Event.ON_STOP -> viewModel.onUiStopped()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val navigateToRoute: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotificationPermission = true
            viewModel.setServiceEnabled(true)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = SmokedSurface,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        val isStudio =
                            currentDestination?.hierarchy?.any { it.route == ROUTE_STUDIO } == true
                        val isSettings =
                            currentDestination?.hierarchy?.any { it.route == ROUTE_SETTINGS } == true

                        NavigationBarItem(
                            selected = isStudio,
                            onClick = { navigateToRoute(ROUTE_STUDIO) },
                            icon = {
                                Icon(
                                    imageVector = if (isStudio) {
                                        Icons.Filled.FlashlightOn
                                    } else {
                                        Icons.Outlined.FlashlightOn
                                    },
                                    contentDescription = stringResource(R.string.cd_nav_studio),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_studio)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = TungstenAmber,
                                selectedTextColor = SoftFilament,
                                indicatorColor = AmberContainer,
                                unselectedIconColor = MutedSteel,
                                unselectedTextColor = MutedSteel,
                            ),
                            modifier = Modifier.testTag("nav_studio_tab"),
                        )

                        NavigationBarItem(
                            selected = isSettings,
                            onClick = { navigateToRoute(ROUTE_SETTINGS) },
                            icon = {
                                Icon(
                                    imageVector = if (isSettings) {
                                        Icons.Filled.Tune
                                    } else {
                                        Icons.Outlined.Tune
                                    },
                                    contentDescription = stringResource(R.string.cd_nav_settings),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_settings)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = TungstenAmber,
                                selectedTextColor = SoftFilament,
                                indicatorColor = AmberContainer,
                                unselectedIconColor = MutedSteel,
                                unselectedTextColor = MutedSteel,
                            ),
                            modifier = Modifier.testTag("nav_settings_tab"),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail) {
                    val isStudio =
                        currentDestination?.hierarchy?.any { it.route == ROUTE_STUDIO } == true
                    val isSettings =
                        currentDestination?.hierarchy?.any { it.route == ROUTE_SETTINGS } == true

                    NavigationRail(
                        containerColor = SmokedSurface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        NavigationRailItem(
                            selected = isStudio,
                            onClick = { navigateToRoute(ROUTE_STUDIO) },
                            icon = {
                                Icon(
                                    imageVector = if (isStudio) {
                                        Icons.Filled.FlashlightOn
                                    } else {
                                        Icons.Outlined.FlashlightOn
                                    },
                                    contentDescription = stringResource(R.string.cd_nav_studio),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_studio)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = TungstenAmber,
                                selectedTextColor = SoftFilament,
                                indicatorColor = AmberContainer,
                                unselectedIconColor = MutedSteel,
                                unselectedTextColor = MutedSteel,
                            ),
                            modifier = Modifier.testTag("nav_studio_rail"),
                        )
                        NavigationRailItem(
                            selected = isSettings,
                            onClick = { navigateToRoute(ROUTE_SETTINGS) },
                            icon = {
                                Icon(
                                    imageVector = if (isSettings) {
                                        Icons.Filled.Tune
                                    } else {
                                        Icons.Outlined.Tune
                                    },
                                    contentDescription = stringResource(R.string.cd_nav_settings),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_settings)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = TungstenAmber,
                                selectedTextColor = SoftFilament,
                                indicatorColor = AmberContainer,
                                unselectedIconColor = MutedSteel,
                                unselectedTextColor = MutedSteel,
                            ),
                            modifier = Modifier.testTag("nav_settings_rail"),
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_STUDIO,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(ROUTE_STUDIO) {
                        StudioScreen(
                            uiState = uiState,
                            hasNotificationPermission = hasNotificationPermission,
                            onRequestNotificationPermission = requestNotificationPermission,
                            onToggleTorch = { viewModel.toggleTorch() },
                            onToggleService = { viewModel.setServiceEnabled(it) },
                            onOpenSettings = { navigateToRoute(ROUTE_SETTINGS) },
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            uiState = uiState,
                            onSensitivityChange = { viewModel.setSensitivity(it) },
                            onHapticToggle = { viewModel.setHapticEnabled(it) },
                            onAllowFaceDownToggle = { viewModel.setAllowFaceDown(it) },
                            onOpenBatterySettings = {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                )
                                context.startActivity(intent)
                            },
                        )
                    }
                }
            }
        }
    }
}
