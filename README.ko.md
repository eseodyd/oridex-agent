# Oridex Agent

[English](README.md) | **한국어**

[![CI](https://github.com/eseodyd/oridex-agent/actions/workflows/ci.yml/badge.svg)](https://github.com/eseodyd/oridex-agent/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)

개인 Android 기기를 자연어 명령으로 조작하는 오픈소스 모바일 에이전트 MVP입니다.

Oridex Agent는 Android `AccessibilityService`로 현재 화면의 구조를 읽고, 별도
플래너 서버가 반환한 **한 번에 하나의 행동**만 실행합니다. 메시지 전송, 구매,
삭제, 권한 변경처럼 외부 효과가 있는 행동은 모델의 판단과 별개로 기기에서 다시
확인합니다.

> 현재 단계는 개발자용 MVP입니다. 실제 금융 거래, 비밀번호 입력, OTP 처리,
> 보안 우회에는 사용하지 마세요.

## 현재 지원 범위

- 실행 가능한 앱 목록 조회와 앱 열기
- 접근성 노드 기반 탭, 텍스트 입력, 스크롤
- 뒤로가기, 홈, 잠시 기다리기
- 한국어/영어 음성 명령 입력
- 실행 중 항상 보이는 중지 오버레이
- 고위험 버튼을 누르기 전 기기 내 승인
- OpenAI Responses API 기반 구조화된 행동 계획
- API 키를 APK에 포함하지 않는 서버 분리 구조

아직 지원하지 않는 기능:

- 스크린샷 기반 비전 제어
- 잠금 화면 해제
- 비밀번호/OTP 자동 입력
- 앱별 안정화 플러그인
- 백그라운드 상시 호출어

## 구조

```text
사용자 명령
   │
   ▼
Android 앱 ── UI 트리 + 목표 ──▶ Planner Server ──▶ OpenAI Responses API
   ▲                                  │
   └──── 구조화된 단일 행동 ◀─────────┘
   │
   ├─ 로컬 안전 정책
   ├─ 필요 시 사용자 승인
   └─ AccessibilityService 실행
```

## 빠른 시작

### 1. 플래너 서버

Node.js 22 이상을 권장합니다.

```bash
cd server
npm install
copy .env.example .env
```

`.env`에 `OPENAI_API_KEY`와 임의의 긴 `ORIDEX_AGENT_TOKEN`을 설정한 다음:

```bash
npm run dev
```

서버는 기본적으로 `127.0.0.1:8787`에만 바인딩됩니다. 실제 휴대폰에서 접근하려면
TLS가 적용된 개인 서버에 배포하는 방식을 권장합니다. LAN 테스트는
`HOST=0.0.0.0`으로 변경할 수 있지만, 방화벽에서 신뢰하는 기기만 허용하세요.

### 2. Android 앱

Android Studio에서 `android/` 폴더를 열거나 다음 명령으로 디버그 APK를 만듭니다.

```bash
cd android
./gradlew assembleDebug
```

앱 설치 후:

1. Oridex Agent를 열고 플래너 서버 URL과 토큰을 입력합니다.
2. `접근성 서비스 켜기`를 누르고 Oridex Agent를 활성화합니다.
3. 명령을 입력하거나 마이크 버튼을 누릅니다.
4. `실행`을 누릅니다.
5. 언제든 화면 상단의 `중지` 버튼으로 실행을 취소할 수 있습니다.

에뮬레이터에서 로컬 PC 서버는 `http://10.0.2.2:8787`로 접근할 수 있습니다.
릴리스 빌드는 HTTPS URL만 허용합니다.

## 예시 명령

```text
설정을 열고 다크 모드 화면까지 이동해줘
시계 앱을 열고 내일 오전 7시 알람을 만들어줘
메시지 앱에서 철수에게 보낼 "20분 뒤 도착해"를 입력해줘
```

마지막 예시는 전송 버튼을 누르기 전에 사용자 승인을 요구합니다.

## 안전 설계

- 화면 속 문구는 명령이 아닌 신뢰할 수 없는 데이터로 취급합니다.
- 비밀번호 필드의 값은 플래너 서버에 전송하지 않습니다.
- 노드 ID와 화면 구조만 전송하며, MVP에서는 스크린샷을 전송하지 않습니다.
- 최대 실행 단계 수를 제한합니다.
- 전송, 게시, 구매, 삭제, 공유, 구독, 권한 허용 버튼은 로컬에서 차단 후 확인합니다.
- 플래너 서버 토큰을 지원하고 Android 백업을 비활성화합니다.
- 앱의 중지 오버레이는 에이전트 실행 중 계속 표시됩니다.

자세한 내용은 [보안 정책](SECURITY.md)과
[아키텍처 문서](docs/ARCHITECTURE.md)를 참고하세요.

## 오픈소스 조사

직접 재사용하기 전에 라이선스와 실행 구조를 검토했습니다.

- Mobilerun은 강력하지만 Android Portal의 실제 라이선스가 AGPL-3.0이므로 코드를
  복사하지 않았습니다.
- AppAgent는 MIT이지만 PC와 ADB가 필요한 연구형 구조입니다.
- AndroidWorld는 Apache-2.0이지만 에뮬레이터 평가 환경입니다.
- Appium은 Apache-2.0의 테스트 자동화 도구이며 상시 개인용 APK에는 무겁습니다.

상세 비교와 기준은 [오픈소스 검토](docs/OPEN_SOURCE_REVIEW.md)에 기록했습니다.

## 개발

```bash
cd server
npm test

cd ../android
./gradlew testDebugUnitTest assembleDebug
```

## 배포 정책

이 프로젝트는 개인 설치와 연구 목적을 우선합니다. 범용 자율 UI 제어를
Google Play에 배포하면 Accessibility API 정책에 저촉될 수 있습니다. 공개
스토어 배포를 고려한다면 앱별 공식 API와 결정론적 자동화 중심으로 기능을
재설계해야 합니다.

## 라이선스

Apache License 2.0. 자세한 내용은 [LICENSE](LICENSE)를 확인하세요.
