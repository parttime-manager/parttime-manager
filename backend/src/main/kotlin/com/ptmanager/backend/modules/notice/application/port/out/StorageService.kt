package com.ptmanager.backend.modules.notice.application.port.out

import com.ptmanager.backend.modules.notice.application.UploadFile
import java.util.UUID

/** 파일 저장 추상화. 호출자가 스트림을 닫는다. */
interface StorageService {
    val attachmentBaseUrl: String

    fun store(file: UploadFile): String

    fun accepts(url: String): Boolean =
        url.length <= 512 && url.startsWith(attachmentBaseUrl) &&
            objectName.matches(url.removePrefix(attachmentBaseUrl))

    fun newObjectName(file: UploadFile): String {
        val name = file.originalFilename.orEmpty().substringAfterLast('/').substringAfterLast('\\')
            .replace(unsafe, "_").takeLast(120).ifBlank { "file" }
        return "${UUID.randomUUID()}-$name"
    }

    companion object {
        private val unsafe = Regex("""[^\p{L}\p{N}._-]""")
        private val objectName = Regex("""[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}-[\p{L}\p{N} ._-]+""")
    }
}
