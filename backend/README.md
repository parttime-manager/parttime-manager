# PTManager Backend

## 소개

직원·사장 Android 앱이 근무 스케줄·대타·근태·매장 데이터를 공유하는 REST API 서버입니다.

[시작하기](#시작하기) · [사용 방법](#사용-방법) · [테스트](#테스트) · [관련 문서](#관련-문서)

## 기술 스택

Kotlin 2.2 · Spring Boot 4(Java 21 Virtual Threads) · Spring Data JPA · Spring Security · H2 / PostgreSQL 18.7 · Flyway · OpenTelemetry(옵트인 OTLP) · Springdoc OpenAPI 3 · JWT · FCM · S3 · `com.ptmanager:ptm-core` ([build.gradle.kts](build.gradle.kts))

### 아키텍처

8개 업무 모듈을 하나의 Spring Boot JAR로 배포합니다. 각 모듈은 헥사고날 구조를 따르며 다른 모듈의 공개 API만 호출합니다. [모듈별 책임과 의존 관계](../docs/architecture/overview.md#백엔드-경계)를 참고하세요.

## 시작하기

JDK 21(`JAVA_HOME`)만 준비하면 됩니다. 공통 계산 모듈 `shared/`는 Gradle Composite Build(`includeBuild("../shared")`)로 자동 빌드되며 Android SDK나 네이티브 툴체인은 필요 없습니다.

`backend/`에서 `mise install`을 실행합니다. [작업 목록](mise.toml)은 `mise tasks`로 확인하고 기본 검사는 `mise run check`로 실행합니다.

기본 로컬 설정은 H2 인메모리 DB와 Java 21 Virtual Threads를 사용하며 운영 설정은 [배포 가이드](../docs/operations/deploy.md)를 따릅니다. OpenTelemetry OTLP 내보내기는 `OTEL_EXPORTER_OTLP_ENDPOINT` 환경변수가 설정된 경우에만 활성화됩니다.

```bash
./gradlew bootRun
```

## 사용 방법

| 대상 | 주소 | 비고 |
| --- | --- | --- |
| API / 에뮬레이터 | `http://localhost:8080` / `http://10.0.2.2:8080` | 기본 경로는 `/api`입니다. |
| Scalar / OpenAPI | [Scalar](http://localhost:8080/docs) / [OpenAPI](http://localhost:8080/v3/api-docs) | [OpenAPI 스냅샷](../docs/api/openapi.json) |
| H2 콘솔 | `http://localhost:8080/h2-console` | `jdbc:h2:mem:ptmanager`, 사용자 `sa`, 비밀번호 빈 값 |

서버 상태는 [헬스체크](http://localhost:8080/actuator/health)에서 확인합니다. Scalar에서 [데모 계정](#데모-계정)으로 `POST /api/auth/login`을 실행한 뒤 응답의 `accessToken` 값을 `bearerAuth`에 입력합니다. `GET /api/auth/me`를 호출하면 로그인한 사용자의 정보를 확인할 수 있습니다.

### 데모 계정

로컬 기동 시 사용자 테이블이 비어 있으면 [DataSeeder](src/main/kotlin/com/ptmanager/backend/configuration/DataSeeder.kt)가 샘플 데이터를 생성합니다(비밀번호 공통 `password`, 초대코드 `CAFE01`).

| 계정 | 역할 | 매장 |
| --- | --- | --- |
| `employer@ptmanager.test` | 사장 | PT Manager Cafe |
| `employee@ptmanager.test`, `employee2@...`, `employee3@...` | 직원 | PT Manager Cafe |
| `applicant@ptmanager.test` | 직원 | 미소속·가입 신청 대기 |

## 테스트

```bash
./gradlew test
./gradlew exportOpenApi   # API 변경 시 docs/api/openapi.json 스냅샷 갱신
```

Docker가 실행 중인 환경(CI 포함)에서는 `PostgresFlywayIntegrationTest`가 Testcontainers PostgreSQL 18.7 컨테이너에 Flyway V1~V5 마이그레이션과 JPA 스키마 검증을 자동 실행합니다. CI 설정은 [CI 워크플로](../.github/workflows/backend.yml)를 따릅니다.

## 관련 문서

- [프로젝트 문서](../README.md#관련-문서) · [업무 규칙](../docs/features/requirements.md#업무-규칙) · [데이터 모델](../docs/architecture/data-model.md) · [API 계약](../docs/api/README.md) · [Android](../android-app/README.md)
