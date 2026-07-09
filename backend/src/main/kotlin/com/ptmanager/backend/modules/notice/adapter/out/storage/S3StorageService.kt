package com.ptmanager.backend.modules.notice.adapter.out.storage

import com.ptmanager.backend.modules.notice.application.UploadFile
import com.ptmanager.backend.modules.notice.application.port.out.StorageService
import java.net.URI
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Service
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.PutObjectRequest

/**
 * 실제 S3 업로드 스토리지. `s3.enabled=true` 일 때만 활성화된다.
 * 자격증명은 AWS 기본 제공자 체인(환경변수·인스턴스 프로파일 등)으로 해결한다.
 */
@Service
@ConditionalOnProperty(prefix = "s3", name = ["enabled"], havingValue = "true")
class S3StorageService(
    @Value("\${s3.bucket}") private val bucket: String,
    @Value("\${s3.region}") private val region: String,
    @Value("\${s3.public-base-url:}") private val publicBaseUrl: String,
) : StorageService {

    override val attachmentBaseUrl = publicBaseUrl.ifBlank { "https://$bucket.s3.$region.amazonaws.com" }
        .trimEnd('/') + "/notices/"

    init {
        val uri = URI(attachmentBaseUrl)
        require(uri.scheme == "https" && uri.host != null && uri.userInfo == null && uri.query == null && uri.fragment == null) {
            "S3_PUBLIC_BASE_URL은 HTTPS 저장소 주소여야 합니다."
        }
    }

    private val s3Client: S3Client = S3Client.builder().region(Region.of(region)).build()

    override fun store(file: UploadFile): String {
        val name = newObjectName(file)
        val request = PutObjectRequest.builder()
            .bucket(bucket)
            .key("notices/$name")
            .contentType("application/octet-stream")
            .contentDisposition("attachment")
            .build()
        s3Client.putObject(request, RequestBody.fromInputStream(file.inputStream, file.size))

        return attachmentBaseUrl + name
    }
}
