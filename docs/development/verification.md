# 검증 기준 — PTManager

완료 기준: [요구사항](../features/requirements.md) · 구조·남은 작업: [기술 구조](../architecture/overview.md) · 실행: [서버·앱 README](../../README.md#프로젝트-구성)

## 검증 전략

| 대상 | 검증 |
| --- | --- |
| Kotlin 공통 모듈 | `mise run shared`(`./shared/gradlew -p shared test`)로 시간 경계·출퇴근 우선순위·`BigInteger` 급여 절사·오버플로·충돌·주차 버킷(`WorkCoreTest`)을 검증한다. 백엔드와 두 Android 앱의 JVM 테스트가 동일 Kotlin 모듈을 직접 호출한다. |
| 백엔드 | [백엔드 테스트](../../backend/README.md#테스트): H2 테스트(`BaselineApiTests`, `ProdSecretGuardTest`, `ObservabilityAndRuntimeConfigTest`의 Virtual Threads·OTel 옵트인·W3C `traceparent` 검증, `OpenApiContractExportTest`의 스냅샷 일치 검사) 및 Docker 가용 환경·CI에서 `PostgresFlywayIntegrationTest`(Testcontainers PostgreSQL 18.7 + Flyway V1~V5)와 독립 Flyway 마이그레이션 잡 |
| API 계약 | `mise run api-contract`(`.github/scripts/check_api_contract.py`)로 Android `ApiService.kt`·`Network.kt`의 모든 Retrofit 경로·HTTP 메서드가 [openapi.json](../api/openapi.json)과 일치하는지 검증한다. |
| 두 앱 | [Android 빌드](../../android-app/README.md#시작하기)·[테스트](../../android-app/README.md#테스트): 두 앱 Compose 컴파일·Debug APK·단위 테스트(`FormatTest`, `NotificationsViewModelTest`, `AppRoleTest`, `BaseUrlPolicyTest`, `HomeShiftActionTest`)·`androidTest` 컴파일·Lint. 기기 연결 후 `android-app/`에서 `./gradlew connectedDebugAndroidTest`로 Compose UI(`CommonScreensTest`, `SharedLayoutsTest`) 및 `WorkCoreDeviceTest`를 확인한다. |
| 보안·공급망 | [Security CI](../../.github/workflows/security.yml)로 CodeQL(`java-kotlin`), Gitleaks v8.30.1, Trivy v0.36.0 스캔을 수행한다. |
| 통합·운영 | [로컬 서버](../../backend/README.md#시작하기) 시드로 [기능 검증](../features/requirements.md#기능-검증), 실계정으로 [운영 검증](../features/requirements.md#운영-검증) 재현 |

초안 노출 범위는 [현재 구현과의 차이](../features/requirements.md#현재-구현과의-차이)를 따르며, H2 통과를 PostgreSQL 제약·실제 FCM/S3 검증으로 간주하지 않는다. Docker가 꺼져 있는 로컬 환경에서 건너뛴 `PostgresFlywayIntegrationTest`와 실기기 미실행 항목은 결과 보고 시 명시한다.

## 아키텍처 경계 및 API 계약 검증

- 백엔드 [CleanArchitectureTest](../../backend/src/test/kotlin/com/ptmanager/backend/CleanArchitectureTest.kt)(모듈 등록과 순환 의존성, 공개 API 접근, 컨트롤러의 `@Transactional`·저장소 직접 참조 금지)를 실행한다.
- API 변경 시 `backend/`에서 `./gradlew exportOpenApi`로 [openapi.json](../api/openapi.json)을 갱신하고 [REST API 계약](../api/README.md)과 `mise run api-contract`로 검증한다.
