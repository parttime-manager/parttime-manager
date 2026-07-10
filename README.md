# PTManager

**소규모 사업장의 인력 운영 효율화를 위한 데이터 기반 근무 관리 및 의사결정 지원 시스템 개발**

PTManager — Data-Driven Workforce Management and Decision Support System for Small Businesses

직원이 제출한 근무 가능 시간과 시간대별 매출을 활용해 사장이 부족한 인력을 확인하고 편성 비용을 비교합니다. [산학협력 실증 계획과 예제](docs/industry/field-validation.md)

## 소개

PTManager는 사장과 직원이 근무 일정, 출퇴근 기록과 대타 요청을 함께 관리하는 서비스입니다.

[시작하기](#시작하기) · [사용 방법](#사용-방법) · [테스트](#테스트) · [관련 문서](#관련-문서)

### 핵심 기능

- 사장이 근무표를 발행하면 직원은 일정을 확인하고 공지와 인수인계를 공유합니다.
- 직원은 대타를 요청하거나 지원하고, 사장이 승인하면 근무자가 바뀝니다.
- 직원은 매장 QR로 출퇴근을 기록하고 예상 급여를 확인합니다. 사장은 인건비를 집계합니다.

[상세 요구사항](docs/features/requirements.md)

### 주요 화면

[직원 출근](assets/captures/employee-home.png) · [대타 요청](assets/captures/employee-swap-request.png)

[사장 홈](assets/captures/employer-home.png) · [출퇴근 QR](assets/captures/employer-attendance-qr.png) · [QR 고정 모드](assets/captures/employer-attendance-qr-fixed.png) · [매출 기반 인원 추천](assets/captures/employer-staffing.png)

## 기술 스택

Android 앱은 Kotlin, Jetpack Compose(Material 3, Navigation Compose)와 Retrofit을 사용합니다. 서버는 Kotlin 2.2, Spring Boot 4(Java 21 Virtual Threads), JPA, Flyway, OpenTelemetry(옵트인 OTLP)와 PostgreSQL을 사용합니다. 로컬 기본 DB는 H2이며, 근무 시간·충돌·급여 계산 규칙은 순수 Kotlin/JVM 공유 모듈(`shared/`)에서 서버와 두 앱이 함께 사용합니다.

### 아키텍처

직원과 사장 Android 앱은 Compose 화면과 Kotlin 계산 모듈을 공유하고 같은 Spring Boot API를 사용합니다. [기술 구조](docs/architecture/overview.md) · [데이터 모델](docs/architecture/data-model.md) · [설계 결정](docs/decisions/README.md)

## 시작하기

### 사전 요구사항

JDK 21과 Android SDK 36.1(Build Tools 36.0.0)이 필요합니다. Gradle이 SDK를 찾도록 `ANDROID_HOME` 또는 `android-app/local.properties`의 `sdk.dir`을 설정합니다. 순수 Kotlin/JVM 구조이므로 네이티브 컴파일러나 추가 C/C++ 툴체인은 필요하지 않습니다.

루트에서 `mise install`로 JDK와 uv를 설치합니다. 처음 실행할 때 신뢰 확인을 요청하면 [루트](mise.toml), [백엔드](backend/mise.toml), [Android](android-app/mise.toml) 설정을 검토한 뒤 해당 디렉터리에서 `mise trust`를 실행합니다.

### 설치 및 실행

공유 모듈(`shared/`), 서버(`backend/`), 앱(`android-app/`)은 Gradle 프로젝트이며 서버와 앱은 Gradle Composite Build(`includeBuild("../shared")`)로 `shared/`를 직접 참조합니다. Android Studio에서는 `android-app/`을 열고 서버 명령은 `backend/`에서 실행합니다.

1. [백엔드 실행 안내](backend/README.md#시작하기)에 따라 로컬 서버를 시작합니다.
2. [Android 설정과 빌드](android-app/README.md#시작하기)에 따라 서버 주소를 설정하고 두 앱을 실행합니다.

## 사용 방법

[데모 계정](backend/README.md#데모-계정)으로 로그인합니다. 사장 앱에서 근무를 편성하고 직원 앱에서 일정을 확인한 뒤 QR 출퇴근과 대타 요청을 시험합니다. [근무 공개 범위](docs/features/requirements.md#근무-공개-범위)

## 테스트

저장소 루트에서 `mise run check`를 실행하면 문서, 공유 모듈, 백엔드, API 계약, Android 순서로 검사합니다. 각 검사만 실행하려면 `mise run docs`, `mise run shared`, `mise run backend`, `mise run api-contract`, `mise run android`를 사용합니다. `mise run build`는 서버 JAR와 디버그 APK를 만듭니다.

[백엔드 테스트](backend/README.md#테스트)와 [Android 테스트](android-app/README.md#테스트)를 개별 실행할 때는 각 디렉터리의 안내를 따릅니다. 실기기와 배포 환경의 검증 범위는 [검증 기준](docs/development/verification.md)에서 확인합니다.

## 관련 문서

<!-- doc-standard:start — check_docs.py --sync로 동기화한다. 이 구간은 직접 고치지 않는다. -->
[프로젝트 문서 목차](docs/README.md)에서 설계, 개발과 검증, 기능, API, 설계 결정, 운영 자료를 찾을 수 있다.
<!-- doc-standard:end -->

[작업 지침](AGENTS.md) · [요구사항](docs/features/requirements.md) · [API 계약](docs/api/README.md) · [설계 결정](docs/decisions/README.md) · [배포](docs/operations/deploy.md) · [화면과 팀 구성](https://github.com/parttime-manager/.github/blob/main/profile/README.md)

### 프로젝트 구성

| 경로 | 내용 |
| --- | --- |
| [shared/](shared/) | 근무 시간·충돌·급여·주차 버킷을 계산하는 순수 Kotlin/JVM 공유 라이브러리 |
| [backend/](backend/README.md) | Spring Boot 4 서버, Flyway 마이그레이션, OpenTelemetry, API·Testcontainers 테스트 |
| [android-app/](android-app/README.md) | Jetpack Compose 기반 직원 `employee`, 사장 `employer`, 공통 코드 `common` |
| [docs/](docs/README.md) | 요구사항, 설계, API 계약(`openapi.json`), 설계 결정(ADR), 검증과 배포 절차 |
| [.github/workflows/](.github/workflows/) | Android, 백엔드, 문서, 보안(CodeQL·Gitleaks·Trivy) GitHub Actions |
