# 검증 기준 — PTManager

완료 기준: [요구사항](../features/requirements.md) · 구조·남은 작업: [기술 구조](../architecture/overview.md) · 실행: [서버·앱 README](../../README.md#프로젝트-구성)

## 검증 전략

| 대상 | 검증 |
| --- | --- |
| Kotlin 공통 모듈 | `mise run shared`(`./shared/gradlew -p shared test`)로 시간 경계·출퇴근 우선순위·`BigInteger` 급여 절사·오버플로·충돌·주차 버킷(`WorkCoreTest`)을 검증한다. 백엔드와 두 Android 앱의 JVM 테스트가 동일 Kotlin 모듈을 직접 호출한다. |
| 백엔드 | [백엔드 테스트](../../backend/README.md#테스트): H2 테스트(`BaselineApiTests`, `ProdSecretGuardTest`, `ObservabilityAndRuntimeConfigTest`의 Virtual Threads·OTel 옵트인·W3C `traceparent` 검증, `OpenApiContractExportTest`의 스냅샷 일치 검사) 및 Docker 가용 환경·CI에서 `PostgresFlywayIntegrationTest`(Testcontainers PostgreSQL 18.7 + Flyway V1~V9)와 독립 Flyway 마이그레이션 잡 |
| API 계약 | `mise run api-contract`(`.github/scripts/check_api_contract.py`)로 Android `ApiService.kt`·`Network.kt`의 모든 Retrofit 경로·HTTP 메서드가 [openapi.json](../api/openapi.json)과 일치하는지 검증한다. |
| 두 앱 | [Android 빌드](../../android-app/README.md#시작하기)·[테스트](../../android-app/README.md#테스트): 두 앱 Compose 컴파일·Debug APK·단위 테스트(`CleanArchitectureTest`, `FormatTest`, `NotificationsViewModelTest`, `AppRoleTest`, `BaseUrlPolicyTest`, `HomeShiftActionTest`)·`androidTest` 컴파일·Lint. 기기 연결 후 `android-app/`에서 `./gradlew connectedDebugAndroidTest`로 Compose UI(`CommonScreensTest`, `SharedLayoutsTest`) 및 `WorkCoreDeviceTest`를 확인한다. |
| 보안·공급망 | [Security CI](../../.github/workflows/security.yml)로 CodeQL(`java-kotlin`), Gitleaks v8.30.1, Trivy v0.36.0 스캔을 수행한다. |
| 통합·운영 | [로컬 서버](../../backend/README.md#시작하기) 시드로 [기능 검증](../features/requirements.md#기능-검증), 실계정으로 [운영 검증](../features/requirements.md#운영-검증) 재현 |

초안 노출 범위는 [근무 공개 범위](../features/requirements.md#근무-공개-범위)를 따르며, H2 통과를 PostgreSQL 제약·실제 FCM/S3 검증으로 간주하지 않는다. Docker가 꺼져 있는 로컬 환경에서 건너뛴 `PostgresFlywayIntegrationTest`와 실기기 미실행 항목은 결과 보고 시 명시한다.

## 아키텍처 경계 및 API 계약 검증

- 백엔드 [CleanArchitectureTest](../../backend/src/test/kotlin/com/ptmanager/backend/CleanArchitectureTest.kt)(모듈 등록과 순환 의존성, 공개 API 접근, `application`→`adapter`·아웃바운드 어댑터 간 교차 참조·컨트롤러의 `@Transactional`·저장소 직접 참조 금지)와 Android [CleanArchitectureTest](../../android-app/common/test/CleanArchitectureTest.kt)(`domain`의 프레임워크·`data`·`presentation` 의존 금지, `presentation`의 `data`·Retrofit·OkHttp·Firebase·Gson 직접 참조 금지, `data`의 `presentation` 참조 금지)를 실행한다.
- API 변경 시 `backend/`에서 `./gradlew exportOpenApi`로 [openapi.json](../api/openapi.json)을 갱신하고 [REST API 계약](../api/README.md)과 `mise run api-contract`로 검증한다.

## 운영 계획과 복구

- `BaselineApiTests.monthlyPlansIsolateRevenueAndAllowOnlyOwnAvailability`에서 월 범위, 소속, 직원 매출 접근 차단, 철회 및 버전 충돌을 확인한다.
- `PostgresFlywayIntegrationTest.attendanceBurstAndRestore`는 동일 버전 동시 저장, 8명 출근, 중복 출근, 급여 합계를 확인한다. 임시 컨테이너 안에서 pg_dump로 백업하고 별도 DB로 복원해 출근 건수와 매출을 대조한다. XML의 소요 시간은 로컬 MockMvc 단발 관측치다.
- 사장 앱 `PlanningTest`에서 CSV 원자성, 야간·부분 시간 겹침, 추천 순서, 비용 올림, XLSX 구성 및 수식으로 해석될 수 있는 직원명을 검사한다.
- [현장 실증](../industry/field-validation.md) 전에는 [운영 인수인계](../operations/deploy.md#운영-인수인계) 점검을 마친다.

### 2026-12-31 로컬 검증 기록

| 항목 | 환경과 관측 결과 |
|---|---|
| 자동 테스트 | 공통 5건, 서버 64건, 직원 앱 20건, 사장 앱 22건 통과. 서버에 PostgreSQL 18.7 통합 테스트 3건 포함 |
| 동시 요청 | Testcontainers와 MockMvc에서 가상 직원 8명의 출근 요청 전체 24ms, 같은 매장 월 집계 107ms. 마지막 실행 1회 기준으로 네트워크와 단말 시간 제외 |
| 복구 | 별도 DB에서 출근 기록 8건과 가상 매출 210,000원 확인. 모의 배포 실패 시 이전 JAR 복귀 확인 |
| XLSX | 사장 앱의 생성 코드를 JVM에서 실행하고 openpyxl로 4개 시트, 한글·수식 형태 이름의 문자열 유지, 비율과 오차 대조 |
| 미검증 | 실기기 카메라·접근성·파일 선택기, 실제 FCM·S3, 운영 배포와 복구, 참여 매장 사용성 |
