package com.ptmanager.backend.modules.notice.application.port.out

import com.ptmanager.backend.modules.notice.application.UploadFile

/** 파일 저장 추상화. 호출자가 스트림을 닫는다. */
interface StorageService {
    fun store(file: UploadFile): String
}
