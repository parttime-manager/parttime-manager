package com.example.ptmanageremployee.presentation.view

import com.example.ptmanageremployee.data.Network
import android.content.Intent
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ptmanageremployee.R
import com.example.ptmanageremployee.data.TokenStore
import kotlinx.coroutines.launch

object EmployeeTabRoute {
    const val HOME = "home"
    const val SCHEDULE = "schedule"
    const val COMMUNICATION = "communication"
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
            var hasUnreadNotice by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                val workplaceId = TokenStore.workplaceId
                if (workplaceId > 0) {
                    hasUnreadNotice = runCatching {
                        Network.api.getNoticeUnread(workplaceId).hasUnread
                    }.getOrDefault(false)
                }
            }

            fun navigateTab(route: String) {
                if (route == EmployeeTabRoute.COMMUNICATION) {
                    hasUnreadNotice = false
                }
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            val tabs = listOf(
                PtmNavTab(EmployeeTabRoute.HOME, stringResource(R.string.nav_home), Icons.Rounded.Home),
                PtmNavTab(EmployeeTabRoute.SCHEDULE, stringResource(R.string.nav_schedule), Icons.Rounded.CalendarMonth),
                PtmNavTab(
                    EmployeeTabRoute.COMMUNICATION,
                    stringResource(R.string.nav_communication),
                    Icons.Rounded.ChatBubbleOutline,
                    badge = hasUnreadNotice && currentRoute != EmployeeTabRoute.COMMUNICATION,
                ),
                PtmNavTab(EmployeeTabRoute.STATS, stringResource(R.string.nav_stats), Icons.Rounded.Payments),
                PtmNavTab(EmployeeTabRoute.MY, stringResource(R.string.nav_my), Icons.Rounded.Person),
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PtmColors.SurfaceGray),
            ) {
                NavHost(
                    navController = navController,
                    startDestination = EmployeeTabRoute.HOME,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    composable(EmployeeTabRoute.HOME) {
                        EmployeeHomeScreen(
                            onGoSchedule = { navigateTab(EmployeeTabRoute.SCHEDULE) },
                        )
                    }
                    composable(EmployeeTabRoute.SCHEDULE) {
                        EmployeeScheduleScreen()
                    }
                    composable(EmployeeTabRoute.COMMUNICATION) {
                        EmployeeCommunicationScreen()
                    }
                    composable(EmployeeTabRoute.STATS) {
                        EmployeeStatsScreen()
                    }
                    composable(EmployeeTabRoute.MY) {
                        EmployeeMyScreen()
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

    override fun onStart() {
        super.onStart()
        syncMembership()
    }

    /**
     * 매장에서 내보내진 경우(사장이 멤버 삭제 → 소속 해제)를 감지해 매장 참여 화면으로 돌려보낸다.
     */
    private fun syncMembership() {
        lifecycleScope.launch {
            val user = runCatching { Network.api.me() }.getOrNull() ?: return@launch
            TokenStore.updateUser(user)
            if (user.workplaceId == null) {
                toast("매장에서 내보내졌어요. 다시 매장에 참여해 주세요.", long = true)
                startActivity(
                    Intent(this@MainActivity, JoinStoreActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                )
                finish()
            }
        }
    }
}
