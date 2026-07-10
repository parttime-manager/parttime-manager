# PTManager Android

## 소개

직원·사장 앱(별도 APK)을 함께 개발하는 Jetpack Compose 기반 Android 프로젝트입니다.

[시작하기](#시작하기) · [사용 방법](#사용-방법) · [테스트](#테스트) · [관련 문서](#관련-문서)

| 경로 / 모듈 | 역할 | Application ID |
| --- | --- | --- |
| `employee/` (`:employee`) | 직원용 앱 | `com.example.ptmanageremployee` |
| `employer/` (`:employer`) | 사장용 앱 | `com.example.ptmanageremployer` |
| `common/` | 공통 Compose 테마·컴포넌트·화면·API·인증·테스트·빌드 설정 | 각 앱 패키지로 생성 |

## 기술 스택

Kotlin · Jetpack Compose(Material 3, Navigation Compose) · Retrofit · OkHttp · Coroutines · `com.ptmanager:ptm-core` ([libs.versions.toml](common/libs.versions.toml), [android.gradle](common/android.gradle))

### 아키텍처

MVVM·클린 아키텍처를 사용하며 경계와 검증 범위는 [기술 구조](../docs/architecture/overview.md#아키텍처와-경계)를 따릅니다.

## 시작하기

[공통 빌드 환경](../README.md#사전-요구사항)의 JDK 21과 Android SDK만 준비하면 됩니다. 공통 계산 모듈 `shared/`는 Gradle Composite Build(`includeBuild("../shared")`)로 자동 컴파일되며 별도 네이티브 툴체인이 필요 없습니다.

`android-app/`에서 `mise install`을 실행합니다. [작업 목록](mise.toml)은 `mise tasks`로 확인하고 기본 검사는 `mise run check`로 실행합니다. Gradle이 SDK를 찾을 수 있도록 `ANDROID_HOME` 또는 `local.properties`의 `sdk.dir`을 설정합니다.

JDK 21, Android SDK 36.1(Build Tools 36.0.0), Android 10(API 29)+ 기기·에뮬레이터와 실행 중인 [Backend](../backend/README.md#시작하기)가 필요합니다. `android-app/local.properties` 또는 모듈별 `local.properties`에 서버 주소를 설정합니다(기본 에뮬레이터 주소, 실기기는 접근 가능한 주소와 끝 `/` 지정):

```properties
base.url=http://10.0.2.2:8080/
```

```bash
./gradlew assembleDebug
./gradlew :employee:assembleDebug :employee:installDebug
./gradlew :employer:assembleDebug :employer:installDebug
```

APK는 `<모듈>/build/outputs/apk/debug/`에 생성됩니다(Windows는 `.\gradlew`).

### Firebase와 릴리스

앱별 `employee/google-services.json`·`employer/google-services.json`이 있을 때만 Firebase 플러그인을 적용합니다. 릴리스는 HTTPS `base.url`과 서명 설정이 필요합니다(`local.properties`·Firebase·서명 키는 Git 제외):

```properties
base.url=https://api.example.com/
keystore.path=/absolute/path/release.jks
keystore.password=YOUR_PASSWORD
key.alias=YOUR_ALIAS
key.password=YOUR_PASSWORD
```

```bash
./gradlew :employee:assembleRelease :employer:assembleRelease
```

## 사용 방법

[백엔드 데모 계정](../backend/README.md#데모-계정)으로 로그인해 [기능 완료 기준](../docs/features/requirements.md#기능-검증) 순서로 근무 편성·QR 출퇴근·대타 요청/승인을 시연합니다.

## 테스트

```bash
./gradlew testDebugUnitTest lintDebug
```

[CI](../.github/workflows/android.yml)는 두 앱의 Debug 빌드·단위 테스트·Lint·시크릿 검사를 실행합니다.

## 관련 문서

- [디자인 기준](../docs/features/design.md) · [공통 코드](common/README.md) · [프로젝트 문서](../README.md#관련-문서)

## 운영 자료와 근무 추천

- 사장은 홈 또는 내 정보에서 출퇴근 QR을 엽니다. 매장에 비치한 기기에서 고정 모드를 시작하면 같은 화면에서 QR이 자동 갱신됩니다. 일반 화면으로 돌아가려면 고정 모드 종료를 누릅니다.

- 직원은 스케줄의 주간 날짜를 눌러 날짜를 이동한 후 가능 시간을 입력·변경·철회합니다. 하루에 한 구간만 제출하며 자정을 넘으면 다음 날로 나눕니다.
- 사장은 급여 탭의 월 선택에서 연도를 바꿀 수 있습니다. 매장 운영 분석에서 매출 기반 인원 추천을 열고 날짜와 시각을 선택하세요. 추천 기준 설정에서 최소 인원·예상 매출·1인당 목표 매출을 입력합니다. 매출 실적·비용 비교에서 변경 후 인원과 가정 시급을 입력하면 한 시간의 예상 비용을 비교합니다. 일별 추천은 편성 화면에 직접 반영합니다.
- CSV는 UTF-8, 첫 행은 `date,hour,sales`, 다음 행부터 날짜·정수 시각·원 단위 매출입니다. [예제](../docs/industry/sales-example.csv)는 2025년 11월을 선택해 사용합니다. 최대 64KiB이며 따옴표, 천 단위 쉼표, 중복 시간대와 미종료 시간대를 허용하지 않습니다.
- 입력은 기기에 남습니다. 같은 계정·매장으로 기기를 옮길 때 월별로 서버 저장 후 새 기기에서 불러옵니다. 이전 달 매출은 해당 월을 따로 복원해야 4주 예측에 반영됩니다. 최소 인원과 목표 매출 등 시뮬레이션 설정은 동기화되지 않습니다. 충돌 시 복원 전에 기기 값을 별도로 기록하세요.
- 내보낸 XLSX에는 개인 급여와 근태가 포함됩니다. 저장 위치와 접근자를 확인하고 외부 공유용으로는 가상 자료만 사용하세요. [현장 실증 절차](../docs/industry/field-validation.md)
