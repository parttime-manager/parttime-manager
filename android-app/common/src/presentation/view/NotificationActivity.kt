package com.example.ptmanagercommon.presentation.view

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ptmanagercommon.data.Network
import com.example.ptmanagercommon.data.dateTimeLabel
import com.example.ptmanagercommon.data.toUserMessage
import com.example.ptmanagercommon.presentation.viewmodel.NotificationsViewModel

class NotificationActivity : ComponentActivity() {
    private val model by lazy {
        ViewModelProvider(this, viewModelFactory { initializer { NotificationsViewModel(Network.api) } })[NotificationsViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setPtmContent {
            val state by model.state.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) { model.load() }
            LaunchedEffect(state.error) {
                state.error?.let {
                    toast(it.toUserMessage())
                    model.errorShown()
                }
            }

            PtmScreenScaffold(
                title = "알림",
                onBack = { finish() },
            ) { innerPadding ->
                when {
                    state.loading && state.items.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = PtmColors.Brand)
                        }
                    }
                    state.loaded && state.items.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .padding(PtmDimens.ScreenPadding),
                        ) {
                            PtmEmptyState("받은 알림이 없습니다.")
                        }
                    }
                    else -> {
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
                            items(state.items, key = { it.id }) { noti ->
                                PtmCard(contentPadding = PaddingValues(18.dp)) {
                                    Text(
                                        text = notificationTitle(noti.type),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PtmColors.TextPrimary,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = noti.message.orEmpty(),
                                        fontSize = 14.sp,
                                        color = PtmColors.TextSecondary,
                                    )
                                    val time = dateTimeLabel(noti.createdAt?.takeUnless { it.isBlank() })
                                    if (time.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = time,
                                            fontSize = 12.sp,
                                            color = PtmColors.TextTertiary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
