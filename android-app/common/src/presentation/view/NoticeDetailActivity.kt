package com.example.ptmanagercommon.presentation.view

import com.example.ptmanagercommon.data.Network
import android.app.DownloadManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Environment
import androidx.core.net.toUri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ptmanagercommon.BuildConfig
import com.example.ptmanagercommon.data.Extras
import com.example.ptmanagercommon.data.noticeDetailMeta
import com.example.ptmanagercommon.data.toUserMessage
import com.example.ptmanagercommon.domain.model.NoticeAttachmentDto
import com.example.ptmanagercommon.domain.model.NoticeDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

private val previewClient by lazy { OkHttpClient.Builder().followRedirects(false).build() }

internal fun previewSampleSize(longest: Int): Int {
    var sample = 1
    while (longest / sample > 1024) sample *= 2
    return sample
}

private val imageExtensions = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp")

class NoticeDetailActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val employer = BuildConfig.APP_ROLE == "EMPLOYER"
        val noticeId = intent.getLongExtra(Extras.NOTICE_ID, -1L)
        if (noticeId <= 0 && employer) {
            toast("공지를 찾을 수 없습니다.")
            finish()
            return
        }

        setPtmContent {
            var notice by remember { mutableStateOf<NoticeDto?>(null) }
            var loading by remember { mutableStateOf(noticeId > 0) }

            LaunchedEffect(noticeId) {
                if (noticeId <= 0) return@LaunchedEffect
                try {
                    notice = Network.api.getNotice(noticeId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    toast(e.toUserMessage())
                    if (employer) finish()
                } finally {
                    loading = false
                }
            }

            PtmScreenScaffold(
                title = "공지사항",
                onBack = { finish() },
            ) { innerPadding ->
                when {
                    loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = PtmColors.Brand)
                        }
                    }
                    notice == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .padding(PtmDimens.ScreenPadding),
                        ) {
                            PtmEmptyState("공지 내용을 불러올 수 없습니다.")
                        }
                    }
                    else -> {
                        val current = notice!!
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = PtmDimens.ScreenPadding, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            PtmCard {
                                Text(
                                    text = if (employer) current.title ?: "(제목 없음)" else current.title.orEmpty(),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PtmColors.TextPrimary,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = noticeDetailMeta(current, employer),
                                    fontSize = 13.sp,
                                    color = PtmColors.TextTertiary,
                                )
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 16.dp),
                                    color = PtmColors.Divider,
                                )
                                Text(
                                    text = current.body.orEmpty(),
                                    fontSize = 15.sp,
                                    lineHeight = 23.sp,
                                    color = PtmColors.TextSecondary,
                                )
                                val attachments = current.attachments.orEmpty()
                                if (attachments.isNotEmpty()) {
                                    Spacer(Modifier.height(16.dp))
                                    HorizontalDivider(color = PtmColors.Divider)
                                    Spacer(Modifier.height(12.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        attachments.forEach { attachment ->
                                            AttachmentRow(
                                                attachment = attachment,
                                                onDownload = { url, name -> downloadFile(url, name) },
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

    private fun downloadFile(fileUrl: String, fileName: String) {
        val uri = runCatching { fileUrl.toUri() }.getOrNull()
        if (uri == null || uri.scheme != "https") {
            toast("다운로드할 수 없는 파일입니다.")
            return
        }
        try {
            val request = DownloadManager.Request(uri).apply {
                setTitle(fileName)
                setDescription("첨부파일 다운로드 중…")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            }
            (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
            toast("다운로드를 시작합니다.")
        } catch (_: Exception) {
            toast("다운로드에 실패했습니다.")
        }
    }
}

@Composable
private fun AttachmentRow(
    attachment: NoticeAttachmentDto,
    onDownload: (String, String) -> Unit,
) {
    val fileUrl = attachment.fileUrl?.takeIf { it.startsWith("https://") } ?: return
    val fileName = remember(fileUrl) {
        fileUrl.toUri().lastPathSegment?.substringAfterLast('-')
            ?.takeIf { it.isNotBlank() && it != "." && it != ".." && '/' !in it && '\\' !in it } ?: "첨부파일"
    }
    val isImage = remember(fileName) {
        fileName.substringAfterLast('.', "").lowercase() in imageExtensions
    }
    var bitmap by remember(fileUrl) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(fileUrl, isImage) {
        if (!isImage) return@LaunchedEffect
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder().url(fileUrl).build()
                previewClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val input = response.body?.byteStream()?.buffered() ?: return@use null
                    input.mark(256 * 1024)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeStream(input, null, bounds)
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@use null
                    input.reset()
                    val options = BitmapFactory.Options().apply {
                        inSampleSize = previewSampleSize(maxOf(bounds.outWidth, bounds.outHeight))
                    }
                    BitmapFactory.decodeStream(input, null, options)
                }
            }.getOrNull()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        bitmap?.let { img ->
            Image(
                bitmap = img.asImageBitmap(),
                contentDescription = fileName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(16.dp)),
            )
        }
        Text(
            text = "📎 $fileName",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = PtmColors.Brand,
            modifier = Modifier
                .clickable { onDownload(fileUrl, fileName) }
                .padding(vertical = 4.dp),
        )
    }
}
