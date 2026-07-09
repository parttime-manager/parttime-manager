package com.example.ptmanageremployer.presentation.view

import com.example.ptmanageremployer.data.Network
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ptmanageremployer.data.TokenStore
import com.example.ptmanageremployer.data.toUserMessage
import com.example.ptmanageremployer.domain.model.UpdateWageRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 직원 시급 설정 화면. 통계 탭의 직원별 인건비 행에서 진입한다. */
class WageEditActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val employeeId = intent.getLongExtra(EXTRA_EMPLOYEE_ID, -1L)
        val workplaceId = TokenStore.workplaceId
        if (employeeId <= 0 || workplaceId <= 0) {
            finish()
            return
        }
        val name = intent.getStringExtra(EXTRA_EMPLOYEE_NAME) ?: "직원"
        val initialWage = intent.getIntExtra(EXTRA_HOURLY_WAGE, 0)
        val minutes = intent.getIntExtra(EXTRA_WORKED_MINUTES, 0)

        setPtmContent {
            val scope = rememberCoroutineScope()
            var wageText by remember { mutableStateOf(initialWage.toString()) }
            var saving by remember { mutableStateOf(false) }

            PtmScreenScaffold(
                title = "시급 설정",
                onBack = { finish() },
                bottomBar = {
                    PtmFloatingActionBar {
                        PtmPrimaryButton(
                            text = "시급 저장",
                            loading = saving,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val value = wageText.trim().toIntOrNull()
                                if (value == null || value < 0) {
                                    toast("올바른 금액을 입력해 주세요.")
                                    return@PtmPrimaryButton
                                }
                                saving = true
                                scope.launch {
                                    try {
                                        Network.api.updateMemberWage(workplaceId, employeeId, UpdateWageRequest(value))
                                        toast("시급을 저장했어요")
                                        setResult(RESULT_OK)
                                        finish()
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (e: Exception) {
                                        toast(e.toUserMessage())
                                        saving = false
                                    }
                                }
                            },
                        )
                    }
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = PtmDimens.ScreenPadding, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    PtmCard {
                        Text(name, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = PtmColors.TextPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text("해당 월 ${minutes / 60}시간 근무", fontSize = 14.sp, color = PtmColors.TextTertiary)
                        Spacer(Modifier.height(16.dp))
                        PtmTextField(
                            value = wageText,
                            onValueChange = { wageText = it.filter { ch -> ch.isDigit() } },
                            label = "시급 (원)",
                            placeholder = "예: 12000",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_EMPLOYEE_ID = "employeeId"
        const val EXTRA_EMPLOYEE_NAME = "employeeName"
        const val EXTRA_HOURLY_WAGE = "hourlyWage"
        const val EXTRA_WORKED_MINUTES = "workedMinutes"
    }
}
