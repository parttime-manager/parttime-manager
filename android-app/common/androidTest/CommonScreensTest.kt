package com.example.ptmanagercommon

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ptmanagercommon.presentation.view.HandoverWriteActivity
import com.example.ptmanagercommon.presentation.view.LoginActivity
import com.example.ptmanagercommon.presentation.view.NoticeDetailActivity
import com.example.ptmanagercommon.presentation.view.ProfileEditActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class CommonScreensTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Test
    fun loginKeepsEachAppsStoreActionAndSignupToggle() {
        ActivityScenario.launch(LoginActivity::class.java).use {
            val expectedStoreText = if (BuildConfig.APP_ROLE == "EMPLOYEE") {
                "초대 코드로 매장 참여하기"
            } else {
                "새 매장 만들기"
            }
            composeRule.onNodeWithTag("btn_store").assertTextEquals(expectedStoreText)
            composeRule.onNodeWithTag("input_name").assertDoesNotExist()
            composeRule.onNodeWithTag("btn_signup").performClick()
            composeRule.onNodeWithTag("input_name").assertIsDisplayed()
            composeRule.onNodeWithTag("btn_signup").performClick()
            composeRule.onNodeWithTag("input_name").assertDoesNotExist()
        }
    }

    @Test
    fun commonScreenBackButtonClosesTheActivity() {
        ActivityScenario.launch(ProfileEditActivity::class.java).use { scenario ->
            val destroyed = CountDownLatch(1)
            scenario.onActivity { activity ->
                activity.lifecycle.addObserver(
                    LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_DESTROY) destroyed.countDown()
                    },
                )
            }
            composeRule.onNodeWithTag("btn_back").performClick()
            assertTrue("Back must close the screen", destroyed.await(5, TimeUnit.SECONDS))
            assertEquals(Lifecycle.State.DESTROYED, scenario.state)
        }
    }

    @Test
    fun invalidNoticeKeepsEachAppsOriginalNavigation() {
        ActivityScenario.launch(NoticeDetailActivity::class.java).use { scenario ->
            if (BuildConfig.APP_ROLE == "EMPLOYER") {
                assertEquals(Lifecycle.State.DESTROYED, scenario.state)
            } else {
                scenario.onActivity { assertFalse(it.isFinishing) }
            }
        }
    }

    @Test
    fun categoryChipsStayExclusiveInHandoverWrite() {
        ActivityScenario.launch(HandoverWriteActivity::class.java).use {
            composeRule.onNodeWithTag("chip_stock").assertIsSelected()
            composeRule.onNodeWithTag("chip_device").assertIsNotSelected()
            composeRule.onNodeWithTag("chip_device").performClick()
            composeRule.onNodeWithTag("chip_device").assertIsSelected()
            composeRule.onNodeWithTag("chip_stock").assertIsNotSelected()
            composeRule.onNodeWithTag("chip_stock").performClick()
            composeRule.onNodeWithTag("chip_stock").assertIsSelected()
            composeRule.onNodeWithTag("chip_device").assertIsNotSelected()
        }
    }
}
