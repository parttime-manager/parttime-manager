package com.example.ptmanageremployer

import android.graphics.Bitmap
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ptmanageremployer.presentation.view.PtmTheme
import com.example.ptmanageremployer.presentation.view.QrDisplayScreen
import com.example.ptmanageremployer.presentation.view.StaffingSummary
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EmployerOperationsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun qrFailureHidesCodeAndOffersRetry() {
        val ready = mutableStateOf(true)
        val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        var retries = 0
        composeRule.setContent {
            PtmTheme {
                QrDisplayScreen(
                    bitmap = bitmap.takeIf { ready.value },
                    seconds = 45,
                    error = "네트워크 오류".takeUnless { ready.value },
                    locked = false,
                    onBack = {},
                    onRetry = { retries++ },
                    onLockChange = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("매장 출퇴근 QR 코드").assertIsDisplayed()
        composeRule.runOnIdle { ready.value = false }
        composeRule.onNodeWithContentDescription("매장 출퇴근 QR 코드").assertDoesNotExist()
        composeRule.onNodeWithText("고정 모드 시작").assertIsNotEnabled()
        composeRule.onNodeWithText("지금 다시 시도").performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun qrLockCanBeStartedAndExitedWithConfirmation() {
        val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        val locked = mutableStateOf(false)
        composeRule.setContent {
            PtmTheme {
                QrDisplayScreen(bitmap, 45, null, locked.value, {}, {}) { locked.value = it }
            }
        }

        composeRule.onNodeWithText("고정 모드 시작").performScrollTo().performClick()
        composeRule.onNodeWithText("시작").performClick()
        composeRule.onNodeWithContentDescription("뒤로가기").assertDoesNotExist()
        composeRule.onNodeWithText("고정 모드 종료").performScrollTo().performClick()
        composeRule.onNodeWithText("취소").performClick()
        composeRule.onNodeWithText("고정 모드 종료").performClick()
        composeRule.onNodeWithText("종료").performClick()
        composeRule.onNodeWithContentDescription("뒤로가기").assertIsDisplayed()
    }

    @Test
    fun staffingSummaryShowsShortageAndDistinguishesMissingInputs() {
        val target = mutableStateOf<Long?>(4)
        composeRule.setContent {
            PtmTheme { StaffingSummary(2, target.value, "직접 입력한 예상 매출 120,000원 적용") }
        }

        composeRule.onNodeWithText("현재 편성").assertIsDisplayed()
        composeRule.onNodeWithText("권장 인원").assertIsDisplayed()
        composeRule.onNodeWithText("2명 부족").assertIsDisplayed()
        composeRule.onNodeWithText("4명").assertIsDisplayed()
        composeRule.runOnIdle { target.value = null }
        composeRule.onNodeWithText("추천 기준 미설정").assertIsDisplayed()
        composeRule.onNodeWithText("2명 부족").assertDoesNotExist()
    }
}
