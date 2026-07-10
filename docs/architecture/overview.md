# 기술 구조 — PTManager

[요구사항](../features/requirements.md)을 구현하는 아키텍처·소스 구조와 남은 작업을 다룬다(동작: [업무 규칙](../features/requirements.md#업무-규칙), 저장: [데이터 모델](data-model.md), 결정 기록: [설계 결정](../decisions/README.md), 검증: [검증 기준](../development/verification.md), 실행: [프로젝트 구성](../../README.md#프로젝트-구성)).

## 아키텍처와 경계

```mermaid
flowchart LR
    E[직원 앱] --> API[Spring Boot API]
    M[사장 앱] --> API
    API --> DB[(PostgreSQL 또는 로컬 H2)]
    API -.-> F[FCM 알림]
    API -.-> S[S3 첨부파일]
```

API·DB·앱 ID·저장소 키를 유지하며 백엔드(`com.ptmanager.backend`)는 모듈러 모놀리스, Android는 MVVM·클린 아키텍처로 패키지를 분리한다.

### 근무 계산 코어

[공통 모듈](../../shared/src/main/kotlin/com/ptmanager/core/WorkCore.kt)는 순수 Kotlin/JVM 공유 라이브러리(`com.ptmanager:ptm-core`, Java 11 바이트코드 타깃)로 편성 시간·실근무 시간 선택, 날짜 경계 충돌, `BigInteger` 기반 오버플로 안전 급여 절사와 주차 버킷 계산을 수행한다. 두 Android 앱과 백엔드는 Gradle Composite Build(`includeBuild("../shared")`)로 동일 모듈을 직접 참조하며 네이티브 라이브러리나 플랫폼별 바이너리를 두지 않는다. 권한·결근 제외·직원별 집계·거래 처리는 서버에서 담당하고 앱의 예상 급여와 편성 사전 검사는 화면에 불러온 일정을 사용한다.

### 백엔드 경계

[백엔드](../../backend/src/main/kotlin/com/ptmanager/backend/modules)는 하나의 Spring Boot JAR와 DB를 사용한다. 각 모듈이 자신의 엔티티와 저장소를 관리하고 다른 모듈에는 `api` 패키지의 인터페이스와 불변 데이터만 공개한다. 표의 마지막 열은 직접 참조할 수 있는 모듈이다.

| 모듈 | 책임 | 참조 허용 모듈 |
| --- | --- | --- |
| `notification` | 인박스, 수신 설정, 기기 토큰, 커밋 후 푸시 | 없음 |
| `identity` | 로그인, 사용자 프로필, 소속·시급·공지 읽음 시각 저장, 매장 접근 검사 | `notification` |
| `workplace` | 매장, 초대와 가입 승인, 멤버 관리, QR 발급·검증 | `identity`, `notification` |
| `shift` | 근무 편성·발행, 근무자 변경, 출퇴근과 결근 처리 | `identity`, `workplace`, `notification` |
| `swap` | 대타 요청·지원, 충돌 검사, 승인·거절, 이력 정리 | `identity`, `shift`, `notification` |
| `payroll` | 개인 급여, 매장 인건비, 주차별 집계 | `identity`, `workplace`, `shift` |
| `notice` | 공지, 첨부, 미확인 판정 | `identity`, `notification` |
| `handover` | 인수인계 작성·조회·삭제 | `identity` |

각 모듈 내부에서는 `adapter/inbound/web`이 `application`을 호출하고, `application`은 `domain`과 `application/port/out`의 포트 인터페이스(저장소 `*Port`, 보안 `TokenProvider`·`CurrentUserProvider`, `StorageService`, `PushSender`)에만 의존한다. 영속성·보안·외부 연동 구현체는 `adapter/out`에 두고 Spring DI로 주입한다. 근태는 근무와 같은 행에 저장하므로 `shift`가 함께 관리한다. 급여 집계는 다른 모듈의 조회 결과만 사용한다.

대타를 승인할 때 `swap`은 조건부 상태 갱신 후 `Shifts.reassign`으로 근무자를 변경한다. 근무를 삭제할 때 `shift`가 먼저 `ShiftDeleting` 이벤트를 발행한다. `swap`은 같은 트랜잭션에서 대기 요청이 있으면 삭제를 중단하고, 없으면 종료된 요청과 지원을 정리한다. 알림은 업무 변경과 함께 저장하고 푸시는 커밋 후에 보낸다.

공통 예외와 페이지 처리·저장소 기반 코드는 `common`, 관측성과 OpenAPI 설정은 `configuration`에 둔다. 운영에서 제외한 [시드 생성기](../../backend/src/main/kotlin/com/ptmanager/backend/configuration/DataSeeder.kt)만 여러 모듈의 엔티티와 저장소를 직접 사용한다. [경계 검사](../development/verification.md#아키텍처-경계-및-api-계약-검증)는 Kotlin 소스의 패키지와 참조 방향을 확인한다.

### Android 경계

| 패키지 | 책임 |
| --- | --- |
| `domain/{model,repository}` | 순수 도메인 모델·근무/편성 계산(`WorkCalculations`, 사장 `Planning`)과 저장소·세션·푸시·오류 매핑·내보내기 포트(`AppDeps`, 사장 `EmployerDeps`) |
| `data` | Retrofit·OkHttp(`Network.api`), `data/repository` 원격 구현체(`RemotePtManagerRepository`, `DataDependencies`), 세션(`TokenStore`)·푸시(`Push`)·XLSX(`XlsxWorkbookExporter`) 구현 |
| `presentation/{view,viewmodel}` | Jetpack Compose 화면·Material 3 테마·Navigation Compose 탐색·UI 포맷(`UiFormat`), `AppDeps`·`EmployerDeps`를 통해 포트에만 의존하는 화면과 `NotificationsViewModel`·`CorrectionViewModel` |

`App`(사장 앱은 `EmployerApp`)이 조립 루트에서 구현체를 `AppDeps`·`EmployerDeps`에 연결하며, `presentation`은 `data`·Retrofit·OkHttp·Firebase를 직접 참조하지 않는다. `employee`·`employer`는 독립 앱 모듈이고 `common`은 소스 템플릿이다(`common/android.gradle`이 `build/generated/ptmCommon/{main,test,androidTest}`로 복사하며 `com.example.ptmanagercommon`을 앱 namespace로 치환).

## 소스 구조

- **공통 모듈**([shared](../../shared/build.gradle.kts), Kotlin 2.2 / JVM 11 타깃): `WorkCore` 구현과 JUnit 5 단위 테스트(`WorkCoreTest`)를 제공한다.
- **백엔드**([backend](../../backend/README.md), Spring Boot 4.2.1 / Kotlin 2.2.21 / JDK 21 Virtual Threads): 운영은 PostgreSQL 18.7·Flyway(`ddl-auto=none`), 로컬·테스트는 H2(`create-drop`)와 Testcontainers PostgreSQL 18.7(`PostgresFlywayIntegrationTest`, Docker 가용 시)을 쓴다. 공지 미확인은 `last_read_notice_at`, QR은 무상태 서명 검증, 인건비는 조회 시 실시간 계산([기준](../features/requirements.md#근무와-인건비))으로 처리하며 FCM·S3·OTLP 추적은 환경 플래그로 전환한다.
- **Android**([android-app](../../android-app/README.md), minSdk 29 / targetSdk 36, AGP 9.2.1): Kotlin·Jetpack Compose(Material 3, Navigation Compose)·Retrofit·OkHttp·Coroutines 기반이며 `google-services.json`이 있을 때만 Firebase 플러그인을 적용한다([공통 코드](../../android-app/common/README.md), [Android README](../../android-app/README.md#시작하기)).

## REST API 계약과 관측성

- 요청·응답 규칙, 결정적 OpenAPI 스냅샷([openapi.json](../api/openapi.json)), Android `ApiService` 자동 계약 검증은 [REST API 계약](../api/README.md)에서 확인한다.
- 백엔드는 Spring Boot 4 OpenTelemetry 스타터로 W3C `traceparent` 헤더를 전파하되 JWT·인증 헤더를 노출하지 않는다. OTLP 스팬 내보내기는 `OTEL_EXPORTER_OTLP_ENDPOINT`가 지정된 경우에만 활성화되어 로컬·테스트에서 외부 네트워크 호출을 만들지 않는다.
- [Dependabot](../../.github/dependabot.yml)은 보안 업데이트 PR만 생성한다. 공급망과 시크릿은 [Security CI](../../.github/workflows/security.yml)(CodeQL `java-kotlin`, Gitleaks v8.30.1, Trivy v0.36.0)로 상시 점검한다.

## 남은 작업과 리스크

수동 승인 워크플로를 사용하며 운영 재개 시 [배포 가이드](../operations/deploy.md)에 따라 아래 항목을 준비·확인한다(공개 범위는 [요구사항](../features/requirements.md#근무-공개-범위) 참고).

| 우선순위 | 구현된 흐름 | 준비·확인할 항목 |
| --- | --- | --- |
| P1 서버 배포 | 수동 빌드·테스트 → 순수 JVM JAR 전송·재기동 → DB 헬스체크 | RDS(PostgreSQL 18.7)·HTTPS·EC2 환경 파일·SSH·백업·선택적 OTLP 엔드포인트 확정 |
| P2 외부 연동 | FCM·S3 스텁 및 활성화 플래그 전환 | Firebase 계정·앱 파일, S3 버킷·IAM·첨부 조회 경로 |
| P3 앱 릴리스 | 서명 설정·HTTPS 강제·수동 릴리스 빌드(코드 축소 비활성) | 키스토어 서명(미설정 시 무서명 빌드), HTTPS API, 실기기 Compose·QR 검증 |
