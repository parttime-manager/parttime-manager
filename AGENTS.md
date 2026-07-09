# PTManager 작업 지침

## 프로젝트 범위

매장 근무 편성과 출퇴근 관리를 다루는 모노레포다. [프로젝트 구성](README.md#프로젝트-구성)에 따라 공통 계산 모듈은 `shared/`, 서버는 `backend/`, Jetpack Compose 앱은 `android-app/`, 명세와 OpenAPI 스냅샷은 `docs/`에서 관리한다.

## 작업별 참고 문서

<!-- doc-standard:start — check_docs.py --sync로 동기화한다. 이 구간은 직접 고치지 않는다. -->
작업 전 [요구사항](docs/features/requirements.md)과 [기술 구조](docs/architecture/overview.md)를 순서대로 읽는다. 두 문서가 충돌하면 요구사항을 우선한다.

[문서 목차](docs/README.md)에서 작업에 필요한 자료를 찾고, 문서를 수정할 때는 [작성·관리 기준](docs/development/documentation.md)을 따른다.
<!-- doc-standard:end -->

화면은 [디자인](docs/features/design.md), 서버와 앱 연동은 [API 계약](docs/api/README.md), DB는 [데이터 모델](docs/architecture/data-model.md), 주요 아키텍처 선택 배경은 [설계 결정](docs/decisions/README.md)을 확인한다.

## 변경 규칙

- 동작을 바꿀 때는 관련 명세를 먼저 갱신하고 테스트를 함께 수정한다.
- API 변경 시 `backend/`에서 `./gradlew exportOpenApi`로 `docs/api/openapi.json`을 갱신하고 `mise run api-contract`로 직원·사장 앱의 `ApiService`와 모델을 대조한다.

## 실행과 검증

루트에서 `mise tasks`로 [작업 목록](mise.toml)을 확인하고 `mise run check`로 기본 검사를 실행한다.

서버와 앱의 실행 순서는 [시작하기](README.md#시작하기)를 따른다.

코드와 문서를 대조하고 변경한 코어·서버·앱의 [테스트](README.md#테스트)는 해당 디렉터리에서 실행한다.

문서 변경 후 루트에서 `mise run docs`로 링크·제목·등록 여부를 확인한다.

## 완료 기준

[검증 기준](docs/development/verification.md)에 따라 실기기, 로컬 Docker 미기동 항목과 배포 환경에서 확인하지 않은 항목을 구분한다. 실행한 검사와 결과, 확인하지 못한 항목을 보고한다.
