# 맞춤법 검사기 Android App

![CI](https://github.com/your-repo/SpellCheckApp/actions/workflows/ci.yml/badge.svg)
![CD](https://github.com/your-repo/SpellCheckApp/actions/workflows/cd.yml/badge.svg)

Apple/macOS 스타일의 미니멀한 한국어 맞춤법 검사 앱입니다.

---

## 주요 기능

- **백그라운드 서비스**: 앱 실행 시 Foreground Service로 항상 동작
- **실시간 검사**: 입력 후 500ms 디바운스로 자동 맞춤법 검사
- **색상 하이라이팅**
  - 🔴 빨강 — 철자 오류
  - 🟡 노랑 — 띄어쓰기
  - 🔵 파랑 — 문법 오류
- **교정 제안**: 오류 단어 탭 → BottomSheet에서 교정어 적용
- **전체 교정**: 버튼 한 번으로 모든 오류 일괄 교정

---

## 기술 스택

| 구분 | 사용 기술 |
|------|-----------|
| Language | Kotlin |
| Min SDK | 26 (Android 8.0) |
| Architecture | Service + ViewModel |
| Network | OkHttp4 |
| Spell API | 네이버 맞춤법 검사기 |
| UI | ViewBinding, Material3, ConstraintLayout |
| CI/CD | GitHub Actions |

---

## GitHub Actions 워크플로우

```
push/PR → ci.yml       → 린트 + 유닛 테스트 + Debug APK 빌드
PR open  → pr_check.yml → 테스트 커버리지 + PR 코멘트 자동 등록
tag push → cd.yml       → Release APK 서명 + GitHub Release 생성
```

### Secrets 설정 (Settings → Secrets → Actions)

| Secret 이름 | 설명 |
|-------------|------|
| `KEYSTORE_BASE64` | `base64 release.keystore` 결과값 |
| `KEY_ALIAS` | 키스토어 alias |
| `KEY_PASSWORD` | 키 비밀번호 |
| `STORE_PASSWORD` | 키스토어 비밀번호 |

### 릴리즈 방법

```bash
git tag v1.0.0
git push origin v1.0.0
# → cd.yml 자동 실행 → GitHub Release에 APK 첨부
```

---

## 프로젝트 구조

```
app/src/main/java/com/spellcheck/app/
├── ui/
│   └── MainActivity.kt          # 메인 화면, 서비스 바인딩
├── service/
│   └── SpellCheckService.kt     # Foreground Service, 디바운스 검사
├── api/
│   └── NaverSpellCheckClient.kt # 네이버 맞춤법 API 클라이언트
├── model/
│   └── Models.kt                # SpellError, CheckResult, ErrorType
└── util/
    └── HighlightUtil.kt         # SpannableString 하이라이팅

.github/workflows/
├── ci.yml        # push/PR: 테스트 + Debug 빌드
├── cd.yml        # tag: Release 서명 + 배포
└── pr_check.yml  # PR: 커버리지 + 코멘트
```

---

## 로컬 실행

```bash
git clone https://github.com/your-repo/SpellCheckApp.git
cd SpellCheckApp
./gradlew assembleDebug
# app/build/outputs/apk/debug/app-debug.apk 설치
```
