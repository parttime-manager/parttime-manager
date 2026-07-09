package com.example.ptmanageremployee.presentation.view

import com.example.ptmanageremployee.data.Network
import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.ViewModelProvider
import com.example.ptmanageremployee.presentation.viewmodel.CorrectionViewModel
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ptmanageremployee.data.Extras
import com.example.ptmanageremployee.data.shiftTimeRange
import com.example.ptmanageremployee.data.toUserMessage
import com.example.ptmanageremployee.domain.model.ShiftDto
import kotlinx.coroutines.CancellationException

class ShiftDetailActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val corrections = ViewModelProvider(this)[CorrectionViewModel::class.java]
        val shiftId = intent.getLongExtra(Extras.SHIFT_ID, -1L)

        setPtmContent {
            var shift by remember { mutableStateOf<ShiftDto?>(null) }

            LaunchedEffect(shiftId) {
                if (shiftId <= 0) return@LaunchedEffect
                try {
                    shift = Network.api.getShift(shiftId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    toast(e.toUserMessage())
                }
            }

            PtmScreenScaffold(
                title = "근무 상세",
                onBack = { finish() },
                bottomBar = {
                    PtmFloatingActionBar {
                        PtmPrimaryButton(
                            text = "대타요청하기",
                            enabled = shift != null && shift?.checkedInAt == null && corrections.history.isNullOrEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                startActivity(
                                    Intent(this@ShiftDetailActivity, SubRequestActivity::class.java)
                                        .putExtra(Extras.SHIFT_ID, shiftId),
                                )
                            },
                        )
                    }
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = PtmDimens.ScreenPadding, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    val s = shift
                    PtmCard {
                        Text(
                            text = s?.workDate ?: "-",
                            fontSize = 14.sp,
                            color = PtmColors.TextTertiary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = s?.let { shiftTimeRange(it.startTime, it.endTime) } ?: "-",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = PtmColors.TextPrimary,
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 16.dp),
                            color = PtmColors.Divider,
                        )
                        PtmInfoRow("매장", s?.workplaceName ?: "-")
                        PtmInfoRow(
                            "함께 근무하는 동료",
                            s?.coworkers?.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: "혼자 근무",
                        )
                        PtmInfoRow("예상 급여", s?.estimatedPay?.let { "%,d원".format(it) } ?: "-")
                    }
                    if (s != null) CorrectionCard(s, corrections, employer = false)
                }
            }
        }
    }
}
