# Android 디자인 기준 — PTManager

[문서 목차](../README.md)

Opaque Liquid / Soft Relief 스타일의 Jetpack Compose(Material 3) 디자인 기준이다.

- 표면·깊이: 불투명 배경 `#F2F4F6`(`PtmColors.SurfaceGray`), 카드 `#FFFFFF`(`PtmColors.White`, 블러·투과·전체 alpha 축소 없음). 미세 테두리(`#EBEEF2` / `#E1E6EC`, 1dp)와 낮은 elevation(카드 1dp, 플로팅 탐색 4dp, 고정 작업 바 8dp)으로 층위를 구분한다.
- 형태·간격: 카드 28dp, 입력·주요 버튼 18dp, 중간 컴포넌트 20dp, 탐색·필터 칩 필(pill) 형태(`CircleShape`). 4dp 기준, 화면 여백 20dp, 섹션 간격 24dp, 터치 최소 48dp(주요 버튼 52dp).
- 텍스트·브랜드: 시스템 sans-serif(제목 22sp, 본문 `#191F28`, 보조 `#333D4B`, 설명 `#596579`). 두 앱 공통 Action Blue `#0066CC`(배경 `#F5F9FF`, 강조 카드 `#EDF4FD`, 선택 칩 `#EAF2FE`, 테두리 `#CFE2F8`, 브랜드 위 보조 `#E8F1FF`) 및 성공(`#147A38`)/경고(`#B45309`)/오류(`#D42A2A`) 의미색을 유지한다.
- 토큰·공통 컴포넌트: 공통 `common/src/presentation/view/PtmTheme.kt`(색상·타이포그래피·도형·`PtmTheme`)와 `PtmComponents.kt`(`PtmScreenScaffold`, `PtmFloatingBottomNav`, `PtmFloatingActionBar`, `PtmCard`, `PtmWeeklyBarChart`, 다이얼로그 등)를 단일 원본으로 관리한다.

## 공통 UX/UI와 탐색

- 5탭(홈·스케줄·소통·급여·내 정보, 상단 여백 28dp)은 Navigation Compose(`NavHost`)로 공유한다: 스케줄(주 이동·오늘 버튼; 직원 조회 / 사장 편성), 급여(월 선택 → 요약 카드 → 4주 차트), 소통(공지 → 인수인계 → 대타요청), 근무 상세(뒤로·제목 → 날짜·시간 → 상세 → 주요 작업), 목록(공통 카드·빈 상태; 멤버 관리는 사장 전용).
- 하단 탐색·고정 작업(`PtmFloatingBottomNav`, `PtmFloatingActionBar`): 좌우 16dp, 하단 12dp + `navigationBarsPadding()`, 필 형태. 탐색은 흰색→`#F9FAFC` 수직 그라데이션·elevation 4dp이며 스크롤 콘텐츠 하단 여백(`BottomNavClearance`)을 확보한다. 고정 작업 바(대타 승인·지원, 프로필·시급 저장, 공지·인수인계 등록, QR 출퇴근)는 패딩 12dp·elevation 8dp이며 작업 숨김 시 바도 숨긴다.
- 우선순위·복구: 요약 카드와 작업 진입을 분리하고, 빈 목록·실패·로딩마다 다음 행동을 제공한다. 동사형 버튼 라벨을 일관되게 쓰고 오류 시 입력값을 보존하며 로딩 상태(`loading`)로 중복 저장을 막는다.

## 검증

[Android 빌드](../../android-app/README.md#시작하기)와 [테스트](../../android-app/README.md#테스트)로 컴파일·Debug APK·단위 테스트·Compose UI 테스트 컴파일·Lint를 확인하고, 간격·대비·안전 영역·QR 카메라 동작은 에뮬레이터·실기기에서 확인한다.
