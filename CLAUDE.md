# CLAUDE.md (루트 라우터)

백엔드 실무 프로젝트 「북톡(BookTalk)」(Spring 백엔드 + React 프론트, 졸업작품 연계)의 루트 폴더입니다.
이 파일은 **어느 폴더로 들어갈지만** 정합니다. 세부 규칙은 들어간 폴더의 `CLAUDE.md`를 따릅니다.

## 작업 라우팅

| 이럴 때 | 들어갈 폴더 | 따를 규칙 |
|---|---|---|
| Spring·React 코드 작성, 실행, 빌드, 버그 수정, 개발 설계(3계층, 필터·인터셉터, JWT 등 적용) | [dev/](dev/) | [dev/CLAUDE.md](dev/CLAUDE.md) |
| 기획서·결과보고서(Word), 제출 요건·마감, 노션 정리, 회의록, 녹취록·강의자료 확인 | [school/](school/) | [school/CLAUDE.md](school/CLAUDE.md) |
| git 커밋 메시지 작성, 브랜치 만들기, Pull Request, CI 실패 확인 | 루트 | [COMMIT_CONVENTION.md](COMMIT_CONVENTION.md) |

## 폴더 구조

```
backendPrd/
├─ CLAUDE.md          이 파일 (라우터)
├─ README.md          GitHub 첫 화면용 프로젝트 소개 (기능, 기술 스택, 실행 방법, 문서 링크)
├─ COMMIT_CONVENTION.md  커밋·브랜치·PR·CI 규칙 (.gitmessage는 커밋 템플릿)
├─ .github/           PR 설명 틀(pull_request_template.md), CI(workflows/ci.yml)
├─ dev/               개발 전용: backend/(Spring Boot), frontend/(React + Vite), db/(DB 준비 SQL), deploy/(Docker 배포 구성), docs/(prd·설계 문서·plan), .env.local
└─ school/            학교 전용: 요건/, 개발기록/, 노션/, 녹음본/, 발표/, 제출물/<N>주차/, 샘플양식/
```

## 공통 규칙

- 사용자에게 보이는 출력은 한국어로 작성합니다.
- **`school/`에서는 `개발기록/`만 git에 올립니다**(2026-12-03, `.gitignore`). 녹취록·강의자료·교수님 배포 샘플·제출물·발표·노션 기록·요건 정리는 이 PC에만 있고 커밋·PR·push 대상이 아닙니다. 새 파일을 `school/` 안에 만들어도 `개발기록/` 밖이면 자동으로 무시됩니다. 다른 PC(현빈)에서는 이 파일들이 없을 수 있으므로 `school/CLAUDE.md` 같은 경로를 읽는 작업은 없으면 사용자에게 알립니다.
- **한 작업은 한 폴더에서 합니다.** 개발 작업 중에 노션·Word를 건드리지 않고, 학교 작업 중에 코드를 고치지 않습니다.
- **연결은 dev → school 한 방향**입니다. school 작업에 개발 상황이 필요하면 `dev/`의 코드와 git log를 **읽기만** 합니다. 개발 중 설계·고민·기술 선택은 **`school/개발기록/`에 직접 기록**하고(이 폴더만 dev 세션이 쓰는 예외), school이 그것을 읽어 노션·보고서로 가공합니다.
- 제품 정의(기능, 권한, 화면, 데이터 모델)의 기준 문서는 `dev/docs/prd.md`입니다. school 쪽 문서는 이를 경로로 참조하고 복사하지 않습니다.
- **커밋은 [COMMIT_CONVENTION.md](COMMIT_CONVENTION.md)를 따릅니다.** 형식은 `<타입>(<범위>): <한국어 제목>`이고, `dev/`와 `school/` 변경은 커밋을 나눕니다.
- **`main`에는 PR로만 올립니다(GitHub Flow).** 작업을 시작하면 `git switch main` → `git pull --ff-only`로 최신을 받고 작업 브랜치(`<이름>/<타입>-<범위>-<설명>`, 예: `sihyeon/feat-be-stats`)를 땁니다. `<이름>`은 `hostname`이 `DESKTOP-5LOEJIJ`면 `sihyeon`, `DESKTOP-N7S53BG`면 `hyunbin`입니다. `main`에 직접 커밋·push하지 않습니다([COMMIT_CONVENTION.md](COMMIT_CONVENTION.md) 8·10장).
- **사용자가 "이어서", "다음 작업"처럼만 말해도** [COMMIT_CONVENTION.md](COMMIT_CONVENTION.md) 10장 순서로 진행합니다: 열린 PR 확인 → `dev/docs/plan.md` 0장 "다음 할 일"에서 상대 PR과 겹치지 않는 작업 고르기 → 최신 `main`에서 브랜치 → 초안 PR로 작업을 잡았다고 알림 → 작업 → 리뷰 요청.
- **작업 단위가 끝나면 묻지 않고 커밋 → 브랜치 push → PR 열기까지 합니다. merge는 사람이 합니다.** 작업 단위는 `dev/docs/plan.md`의 묶음 항목 하나(예: ⑧ 통계), 또는 school 작업 하나(문서 하나 작성·노션 반영 하나)입니다. 절차는 [COMMIT_CONVENTION.md](COMMIT_CONVENTION.md) 10·11장(충돌·빌드 실패 시 멈추고 보고). 내가 만들지 않은 미커밋 변경과 편집 중인 Word 파일은 사용자가 말하지 않으면 함께 커밋하지 않습니다.
- 두 폴더에 걸친 새 문서를 만들면 해당 폴더 `CLAUDE.md`의 라우팅 표에 한 줄을 추가합니다.
- **CLAUDE.md 안내는 실제 구조와 항상 맞춥니다.** 폴더·문서를 만들거나 지우거나 옮기면, 그 작업 범위와 상관없이 같은 작업에서 루트·`dev/`·`school/`의 `CLAUDE.md`(폴더 구조, 라우팅 표)를 함께 고칩니다. 작업이 끝날 때 Stop 훅(`.claude/hooks/check-claude-md.mjs`)이 하위 폴더 누락, "아직 없음"으로 적힌 기존 폴더, 라우팅에 없는 `dev/docs` 문서, 끊어진 링크를 검사해 어긋나면 고치게 합니다. 직접 확인: `node .claude/hooks/check-claude-md.mjs --report`
