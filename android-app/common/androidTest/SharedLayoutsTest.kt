package com.example.ptmanagercommon

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ptmanagercommon.domain.model.WeeklyCost
import com.example.ptmanagercommon.presentation.view.PtmEmptyState
import com.example.ptmanagercommon.presentation.view.PtmFloatingBottomNav
import com.example.ptmanagercommon.presentation.view.PtmNavTab
import com.example.ptmanagercommon.presentation.view.PtmTheme
import com.example.ptmanagercommon.presentation.view.PtmWeeklyBarChart
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Verifies shared Material 3 Compose components render cleanly in both app namespaces. */
@RunWith(AndroidJUnit4::class)
class SharedLayoutsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun sharedComposeComponentsRenderWeeklyChartAndEmptyState() {
        composeRule.setContent {
            PtmTheme {
                PtmWeeklyBarChart(
                    weeks = listOf(
                        WeeklyCost(1, 150_000),
                        WeeklyCost(2, 200_000),
                        WeeklyCost(3, 180_000),
                        WeeklyCost(4, 220_000),
                    ),
                    activeWeek = 2,
                )
            }
        }
        composeRule.onNodeWithText("주차별 추이").assertIsDisplayed()
        composeRule.onNodeWithText("1주차").assertIsDisplayed()
        composeRule.onNodeWithText("4주차").assertIsDisplayed()
    }

    @Test
    fun navigationExposesTheSelectedTab() {
        composeRule.setContent {
            PtmTheme {
                PtmFloatingBottomNav(
                    tabs = listOf(
                        PtmNavTab("home", "홈", Icons.Rounded.Home),
                        PtmNavTab("profile", "내 정보", Icons.Rounded.Person),
                    ),
                    currentRoute = "profile",
                    onSelect = {},
                )
            }
        }
        composeRule.onNodeWithText("홈").assertIsNotSelected()
        composeRule.onNodeWithText("내 정보").assertIsSelected()
    }

    @Test
    fun emptyStateComponentDisplaysMessage() {
        composeRule.setContent {
            PtmTheme {
                PtmEmptyState("등록된 공지가 없습니다.")
            }
        }
        composeRule.onNodeWithText("등록된 공지가 없습니다.").assertIsDisplayed()
    }
}
