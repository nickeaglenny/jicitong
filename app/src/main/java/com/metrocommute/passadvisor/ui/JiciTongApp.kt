package com.metrocommute.passadvisor.ui

import android.app.Activity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.metrocommute.passadvisor.ui.screens.AboutScreen
import com.metrocommute.passadvisor.ui.screens.DocumentScreen
import com.metrocommute.passadvisor.ui.screens.PlannerScreen
import com.metrocommute.passadvisor.ui.screens.SettingsScreen
import com.metrocommute.passadvisor.R

private const val ROUTE_PLANNER = "planner"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_PRIVACY = "privacy"
private const val ROUTE_AGREEMENT = "agreement"
private const val ROUTE_ABOUT = "about"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JiciTongApp() {
    val viewModel: PlannerViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route ?: ROUTE_PLANNER
    val context = LocalContext.current

    val title = when (route) {
        ROUTE_SETTINGS -> "设置"
        ROUTE_PRIVACY -> "隐私政策"
        ROUTE_AGREEMENT -> "用户协议"
        ROUTE_ABOUT -> "关于计次通"
        else -> "计次通"
    }
    val isSubPage = route in setOf(ROUTE_PRIVACY, ROUTE_AGREEMENT, ROUTE_ABOUT)
    val showBottomBar = route == ROUTE_PLANNER || route == ROUTE_SETTINGS

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (isSubPage) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    }
                },
                actions = {
                    if (route == ROUTE_PLANNER) {
                        IconButton(onClick = { navController.navigate(ROUTE_ABOUT) }) {
                            Icon(Icons.Default.Info, contentDescription = "关于")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(
                        selected = route == ROUTE_PLANNER,
                        onClick = {
                            navController.navigate(ROUTE_PLANNER) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                        label = { Text("测算") },
                    )
                    NavigationBarItem(
                        selected = route == ROUTE_SETTINGS,
                        onClick = {
                            navController.navigate(ROUTE_SETTINGS) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text("设置") },
                    )
                }
            }
        },
    ) { innerPadding ->
        if (state.loading) {
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            NavHost(
                navController = navController,
                startDestination = ROUTE_PLANNER,
                modifier = Modifier.padding(innerPadding),
            ) {
                composable(ROUTE_PLANNER) {
                    PlannerScreen(
                        state = state,
                        viewModel = viewModel,
                        onOpenPrivacy = { navController.navigate(ROUTE_PRIVACY) },
                        onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                    )
                }
                composable(ROUTE_SETTINGS) {
                    SettingsScreen(
                        state = state,
                        viewModel = viewModel,
                        onOpenPrivacy = { navController.navigate(ROUTE_PRIVACY) },
                        onOpenAgreement = { navController.navigate(ROUTE_AGREEMENT) },
                        onOpenAbout = { navController.navigate(ROUTE_ABOUT) },
                    )
                }
                composable(ROUTE_PRIVACY) {
                    DocumentScreen(rawRes = R.raw.privacy_policy)
                }
                composable(ROUTE_AGREEMENT) {
                    DocumentScreen(rawRes = R.raw.user_agreement)
                }
                composable(ROUTE_ABOUT) {
                    AboutScreen(onOpenPrivacy = { navController.navigate(ROUTE_PRIVACY) })
                }
            }
        }
    }

    if (state.consentRequired && !state.loading) {
        PrivacyConsentDialog(
            onAgree = viewModel::grantConsent,
            onDecline = { (context as? Activity)?.finishAffinity() },
        )
    }
}