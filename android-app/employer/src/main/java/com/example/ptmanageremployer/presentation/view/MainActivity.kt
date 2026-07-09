package com.example.ptmanageremployer.presentation.view

import com.example.ptmanageremployer.data.Network
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ptmanageremployer.R
import com.example.ptmanageremployer.data.TokenStore

object EmployerTabRoute {
    const val HOME = "home"
    const val SCHEDULE = "schedule"
    const val APPROVAL = "approval"
    const val STATS = "stats"
    const val MY = "my"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registerNotifications()

        setPtmContent {
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route

            LaunchedEffect(Unit) {
                runCatching { Network.api.me() }.getOrNull()?.let { TokenStore.updateUser(it) }
            }

            fun navigateTab(route: String) {
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            val tabs = listOf(
                PtmNavTab(EmployerTabRoute.HOME, stringResource(R.string.nav_home), Icons.Rounded.Home),
                PtmNavTab(EmployerTabRoute.SCHEDULE, stringResource(R.string.nav_schedule), Icons.Rounded.CalendarMonth),
                PtmNavTab(EmployerTabRoute.APPROVAL, stringResource(R.string.nav_approval), Icons.Rounded.ChatBubbleOutline),
                PtmNavTab(EmployerTabRoute.STATS, stringResource(R.string.nav_stats), Icons.Rounded.Payments),
                PtmNavTab(EmployerTabRoute.MY, stringResource(R.string.nav_my), Icons.Rounded.Person),
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PtmColors.SurfaceGray),
            ) {
                NavHost(
                    navController = navController,
                    startDestination = EmployerTabRoute.HOME,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    composable(EmployerTabRoute.HOME) {
                        EmployerHomeScreen(
                            onGoSchedule = { navigateTab(EmployerTabRoute.SCHEDULE) },
                            onGoStats = { navigateTab(EmployerTabRoute.STATS) },
                        )
                    }
                    composable(EmployerTabRoute.SCHEDULE) {
                        EmployerScheduleScreen()
                    }
                    composable(EmployerTabRoute.APPROVAL) {
                        EmployerCommunicationScreen()
                    }
                    composable(EmployerTabRoute.STATS) {
                        EmployerStatsScreen()
                    }
                    composable(EmployerTabRoute.MY) {
                        EmployerMyScreen()
                    }
                }

                PtmFloatingBottomNav(
                    tabs = tabs,
                    currentRoute = currentRoute,
                    onSelect = { navigateTab(it.route) },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}
