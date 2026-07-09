package com.example.ptmanageremployee.presentation.view

import com.example.ptmanageremployee.data.Network
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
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
import com.example.ptmanageremployee.data.TokenStore
import com.example.ptmanageremployee.data.toUserMessage
import com.example.ptmanageremployee.domain.model.UserDto
import kotlinx.coroutines.CancellationException

class MembersActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setPtmContent {
            var members by remember { mutableStateOf<List<UserDto>>(emptyList()) }
            var headerLabel by remember { mutableStateOf("멤버") }

            LaunchedEffect(Unit) {
                val workplaceId = TokenStore.workplaceId
                if (workplaceId <= 0) {
                    headerLabel = "소속된 매장이 없습니다."
                    return@LaunchedEffect
                }
                try {
                    val loaded = Network.api.getMembers(workplaceId)
                    members = loaded
                    headerLabel = "멤버 ${loaded.size}명"
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    toast(e.toUserMessage())
                }
            }

            PtmScreenScaffold(
                title = "매장 멤버",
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
                        Text(
                            text = headerLabel,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = PtmColors.TextSecondary,
                        )
                    }
                    items(members, key = { it.id }) { member ->
                        PtmMemberCard(
                            member = member,
                            isMe = member.id == TokenStore.userId,
                        )
                    }
                }
            }
        }
    }
}
