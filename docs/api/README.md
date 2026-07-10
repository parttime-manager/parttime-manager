# REST API 계약 — PTManager

- **진입점·원본**: 기본 경로는 `/api`이며 Scalar(`/docs`)와 OpenAPI(`/v3/api-docs`)는 [백엔드 README](../../backend/README.md#사용-방법)에 따라 접속한다. 결정적 OpenAPI JSON 스냅샷은 [openapi.json](openapi.json)에 보관하며, 상세 경로·스키마 원본은 [업무 모듈](../../backend/src/main/kotlin/com/ptmanager/backend/modules)별 컨트롤러(`adapter/inbound/web`)와 DTO(`application`, `api`), [보안 설정](../../backend/src/main/kotlin/com/ptmanager/backend/modules/identity/adapter/out/security)과 [예외 처리기](../../backend/src/main/kotlin/com/ptmanager/backend/common/ApiExceptionHandler.kt)다.
- **계약 스냅샷과 자동 검증**: 백엔드 API를 변경하면 `backend/`에서 `./gradlew exportOpenApi`로 [openapi.json](openapi.json)을 갱신한다. `OpenApiContractExportTest`가 스냅샷 드리프트를 막고, [계약 검사 스크립트](../../.github/scripts/check_api_contract.py)(`mise run api-contract`)가 Android `ApiService.kt`·`Network.kt`의 모든 Retrofit 경로·HTTP 메서드가 OpenAPI 명세에 존재하는지 확인한다.
- **인증·경로 제약**: 인증 경로는 `POST /api/auth/{signup,login,refresh}`(가입 201·로그아웃 204)다. 보호 요청은 무세션 `Authorization: Bearer <accessToken>`을 쓰며 서버가 역할·매장을 검사한다. QR 발급은 `POST /api/workplaces/{workplaceId}/qr-token`만 허용한다(GET·HEAD는 405, 규칙은 [QR 출퇴근](../features/requirements.md#qr-출퇴근)).
- 공지의 `attachmentUrls`에는 `POST /api/notices/attachments`가 반환한 URL을 사용한다. 현재 저장소의 첨부 경로 밖에 있는 URL은 등록 시 400으로 거부하고 기존 공지 조회에서는 제외한다.
- `/api/shifts/{id}/corrections`는 이력 조회(GET)와 직원 신청(POST, startTime·endTime·reason)을 지원한다. 사장은 하위 경로 `/{correctionId}/decision?approve=true|false`에 POST로 결정한다.
- **응답·추적·시간 표현**: 성공 응답은 DTO·목록·페이지·빈 본문이고, 오류는 `ApiError(code, message, timestamp, fields)` 또는 인증 필터의 빈 본문이다. 요청 추적 시 W3C `traceparent` 헤더를 전파하며 JWT 등 인증 값은 응답·스팬에 노출하지 않는다. 타임스탬프는 DB `TIMESTAMPTZ`에 저장하고 API는 UTC로 전달한다.
- **클라이언트 토큰 갱신**: Android는 동시 401 갱신을 직렬화해 토큰을 재사용하며 600ms 간격 최대 3회 시도한다. 본문 있는 400·401은 세션을 종료하고, 네트워크·5xx·빈 400/401은 유지하며, 재시도 후 401이면 중단한다.

[기술 구조](../architecture/overview.md) · [검증 기준](../development/verification.md)

## 월 운영 계획

`GET /api/payroll/plan?workplaceId=…&yearMonth=YYYY-MM`은 본인의 revision과 entries를 반환한다. 사장에게만 현재 소속 직원의 availability(직원 ID별 날짜 → 시작시-종료시)를 포함한다. 같은 경로 PUT은 revision과 entries 전체를 받아 본인 자료만 교체한다. 변경 충돌은 409, 소속 불일치는 403이다. 직원 키는 ISO 날짜, 사장 키는 budget, sales, YYYY-MM-DD.sales 또는 YYYY-MM-DD.H.actual/forecast이다. 금액은 원 단위 숫자 문자열이다.
