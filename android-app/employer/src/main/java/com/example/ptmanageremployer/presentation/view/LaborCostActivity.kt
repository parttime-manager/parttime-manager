package com.example.ptmanageremployer.presentation.view

import com.example.ptmanageremployer.domain.repository.AppDeps
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.example.ptmanageremployer.domain.model.PayrollSummary
import kotlinx.coroutines.CancellationException
import java.time.YearMonth

class LaborCostActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val yearMonth = intent.getStringExtra(Extras.YEAR_MONTH) ?: YearMonth.now().toString()

        setPtmContent {
            var payroll by remember { mutableStateOf<PayrollSummary?>(null) }
            var loaded by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                val workplaceId = AppDeps.session.workplaceId
                if (workplaceId <= 0) {
                    loaded = true
                    return@LaunchedEffect
                }
                try {
                    payroll = AppDeps.payroll.getPayroll(workplaceId, yearMonth)
                    loaded = true
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    toast(e.toUserMessage())
                    loaded = true
                }
            }

            PtmScreenScaffold(
                title = "월 인건비 상세",
                onBack = { finish() },
            ) { innerPadding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        horizontal = PtmDimens.ScreenPadding,
                        vertical = 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        PtmHeroCard {
                            Text("$yearMonth 예상 인건비 · 초안 포함", fontSize = 13.sp, color = PtmColors.OnBrandSecondary)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = payroll?.let { won(it.totalAmount) } ?: "—",
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = PtmColors.White,
                            )
                        }
                    }

                    val items = payroll?.items.orEmpty()
                    if (loaded && items.isEmpty()) {
                        item { PtmEmptyState("인건비 내역이 없습니다.") }
                    } else {
                        items(items, key = { it.employeeId ?: it.hashCode().toLong() }) { item ->
                            PtmPayrollRowCard(item = item)
                        }
                    }
                }
            }
        }
    }
}
