# Android 공통 코드

## 소개

직원·사장 앱이 함께 쓰는 Kotlin 소스(Jetpack Compose UI·도메인·데이터·ViewModel)·최소 시스템 리소스·버전 카탈로그·빌드 설정입니다. 두 앱과 같은 저장소, 같은 커밋에서 관리합니다.

[시작하기](#시작하기) · [사용 방법](#사용-방법) · [테스트](#테스트) · [관련 문서](#관련-문서)

## 기술 스택

두 앱은 [버전 카탈로그](libs.versions.toml)와 [Gradle 설정](android.gradle)을 공유합니다. UI는 전 화면 Jetpack Compose(Material 3, Navigation Compose)로 구성합니다.

## 시작하기

[Android 환경을 설정](../README.md#시작하기)하고 `android-app/`에서 두 앱을 빌드합니다.

## 사용 방법

| 경로 | 역할 |
| --- | --- |
| `src/domain/` | 도메인 모델 |
| `src/data/` | API(`Network.api`)·인증·푸시 구현 |
| `src/presentation/view/` | Material 3 테마(`PtmTheme`), 공통 Compose 컴포넌트(`PtmComponents`), 공통 화면 Activity |
| `src/presentation/viewmodel/` | `NotificationsViewModel` |
| `test/` | 두 앱에서 각각 실행하는 공통 회귀 테스트 |
| `androidTest/` | Compose UI 테스트(`CommonScreensTest`, `SharedLayoutsTest`) 및 코어 기기 테스트(`WorkCoreDeviceTest`) |
| `res/` | 앱 런처 아이콘, 알림 아이콘, 공통 문자열 리소스 |
| `libs.versions.toml` | 공통 의존성 버전(Compose BOM, AGP, Navigation Compose 등) |
| `android.gradle` | SDK·서명·Compose 빌드 기능·의존성·공통 소스 생성 설정 |

`common`은 독립 Gradle 라이브러리가 아닌 소스 템플릿입니다. 빌드 시 `com.example.ptmanagercommon`을 각 앱 namespace로 치환해 `<모듈>/build/generated/ptmCommon/main/`과 `test/`·`androidTest/`에 생성합니다. 생성 파일은 수정하거나 커밋하지 않습니다.

각 앱은 자체 application ID·Manifest·APK를 유지합니다. `APP_ROLE`은 앱 namespace에서 결정하며 가입 역할·알림 문구에 사용합니다. 매장 가입·생성 목적지는 앱별 `presentation/view/AppDestination.kt`에서 지정하고 권한은 서버에서 검사합니다.

## 테스트

두 모듈 모두 `android-app/`의 `common/`를 사용합니다. 공통 코드 변경 후에는 [빌드](../README.md#시작하기)와 [테스트](../README.md#테스트)를 두 앱에서 수행합니다.

## 관련 문서

환경 설정·Firebase·서명·CI는 [Android README](../README.md)를 따릅니다. 계층 책임과 ViewModel 사용 범위는 [Android 아키텍처](../README.md#아키텍처)를 참고합니다.
