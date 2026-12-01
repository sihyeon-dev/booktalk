# 커밋 규칙

북톡 저장소([sihyeon-dev/booktalk](https://github.com/sihyeon-dev/booktalk))의 커밋·브랜치 규칙입니다. 사람과 Claude 모두 이 규칙을 따릅니다.

## 왜 이렇게 정했나

- **업계 표준(Conventional Commits) 형식을 따릅니다.** `feat:`, `fix:`처럼 앞머리만 보고 무슨 변경인지 알 수 있고, 교수님이나 다른 개발자가 GitHub에서 읽기에도 익숙한 형식입니다.
- **범위(scope)를 폴더 구조에 맞췄습니다.** 루트 `CLAUDE.md`의 "한 작업은 한 폴더" 규칙과 같은 단위라서, 범위로 `git log`를 거르면 백엔드·프론트·학교 작업이 바로 나뉩니다.
- **제목은 한국어로 씁니다.** 팀원 모두 한국어로 소통하고, 커밋 기록을 노션 일지·결과보고서(추진단계)로 옮길 때 그대로 쓸 수 있습니다.

## 1. 메시지 형식

```
<타입>(<범위>): <제목>

<본문: 왜 바꿨는지 (선택)>

<꼬리말 (선택)>
```

예시:

```
feat(be): 회원가입 API 추가

이메일 중복이면 409를 돌려주도록 했다.
비밀번호는 BCrypt로 암호화해 저장한다.

Refs: #12
```

## 2. 타입

| 타입 | 언제 | 예 |
|---|---|---|
| `feat` | 새 기능 | `feat(be): 대화방 생성 API 추가` |
| `fix` | 버그 수정 | `fix(fe): 로그아웃 후 헤더 메뉴가 남는 문제 수정` |
| `refactor` | 동작은 같고 구조만 바꿈 | `refactor(be): 도서 검색 로직을 Service로 분리` |
| `test` | 테스트 추가·수정 | `test(be): 회원가입 중복 이메일 테스트 추가` |
| `docs` | 문서만 바꿈 | `docs(design): ERD에 신고 테이블 추가` |
| `style` | 포맷·들여쓰기 등 동작과 무관한 코드 정리 | `style(fe): Prettier 적용` |
| `build` | 빌드 설정·의존성 | `build(be): spring-boot-starter-security 추가` |
| `chore` | 그 밖의 잡무(설정 파일, .gitignore 등) | `chore: .gitignore에 IDE 폴더 추가` |

## 3. 범위(scope)

바꾼 폴더를 기준으로 고릅니다. 저장소 전체 설정이면 범위를 생략합니다.

| 범위 | 폴더 |
|---|---|
| `be` | `dev/backend/` (Spring Boot) |
| `fe` | `dev/frontend/` (React) |
| `db` | `dev/db/` (DB 초기화·마이그레이션 SQL) |
| `design` | `dev/docs/` (prd, 와이어프레임, DB 설계, 개발 적용 가이드) |
| `devlog` | `school/개발기록/` |
| `school` | 그 밖의 `school/` (요건, 노션 기록, 녹취록, 제출물) |
| (생략) | 루트 파일(`CLAUDE.md`, `.gitignore`, 이 문서 등) |

## 4. 제목 쓰는 법

- 50자 안쪽, 한 줄로 씁니다.
- 끝은 **"~ 추가 / 수정 / 삭제 / 분리 / 변경"** 같은 명사형으로 맺고 마침표를 찍지 않습니다.
- "무엇을 했는지"가 드러나게 씁니다. `수정`, `작업중`, `asdf`처럼 내용 없는 제목은 쓰지 않습니다.
- 본문에는 **왜** 바꿨는지를 씁니다. 무엇을 바꿨는지는 diff에 있으니 짧게 둡니다.

## 5. 커밋 단위

- **한 커밋 = 한 가지 변경.** 기능 추가와 관계없는 리팩터링·포맷 정리는 커밋을 나눕니다.
- **한 커밋은 한 범위.** `dev/`와 `school/`을 한 커밋에 섞지 않습니다. 예: 기능을 만들고 개발기록을 남겼다면 `feat(be): ...`와 `docs(devlog): ...` 두 커밋으로 나눕니다.
- 커밋한 시점에 빌드가 깨져 있지 않게 합니다(백엔드·프론트 코드가 생긴 뒤부터).
- 기획서·보고서 Word 파일은 제출하거나 버전을 확정할 때 커밋합니다. 편집할 때마다 올리지 않습니다(바이너리라 용량만 커지고 diff가 보이지 않음).

## 6. 절대 커밋하지 않는 것

- `.env.local` 등 비밀 값(API 키, DB 비밀번호). `.gitignore`가 막고 있지만, 커밋 전에 `git status`로 한 번 더 확인합니다.
- 비밀 값이 실수로 들어갔다면 커밋을 지우는 것만으로는 부족합니다. **키를 먼저 재발급**하고 기록을 정리합니다.
- 빌드 결과물(`build/`, `target/`, `dist/`)과 `node_modules/`.

## 7. 꼬리말

| 꼬리말 | 언제 |
|---|---|
| `Refs: #번호` | 관련 GitHub 이슈가 있을 때 |
| `Closes: #번호` | 이 커밋으로 이슈가 끝날 때 (병합되면 이슈가 자동으로 닫힘) |
| `Co-Authored-By: 이름 <메일>` | 함께 작업한 사람(또는 Claude)을 남길 때 |

## 8. 브랜치 (GitHub Flow: 작업 브랜치 + PR)

- **`main`에는 PR로만 들어갑니다.** `main`에 직접 커밋·push하지 않습니다. `main`은 항상 실행되는 상태로 둡니다.
- **작업 하나 = 브랜치 하나 = PR 하나.** 작업은 `dev/docs/plan.md`의 묶음 항목 하나(예: ⑧ 통계), 또는 school 작업 하나(문서 하나 작성·노션 반영 하나)입니다. 묶음이 크면 [BE]·[FE]로 나눠 PR을 따로 열어도 됩니다.
- 브랜치는 항상 **최신 `main`에서** 땁니다. 이름은 **`<이름>/<타입>-<범위>-<짧은-설명>`** 이고 영어 소문자·하이픈만 씁니다. 앞의 이름으로 누구 작업인지 바로 보이게 합니다(사용자 결정). 사람별 고정 브랜치(예전 `sihyeon`·`hyunbin`)는 쓰지 않습니다. merge 뒤 `main`에 다시 맞추는 일이 생기고 PR이 커지기 때문입니다.
- `<이름>`은 PC로 정합니다. Claude는 `hostname`으로 고릅니다.

  | PC (`hostname`) | `<이름>` |
  |---|---|
  | `DESKTOP-5LOEJIJ` | `sihyeon` |
  | `DESKTOP-N7S53BG` | `hyunbin` |

  | 예 | 언제 |
  |---|---|
  | `sihyeon/feat-be-stats` | 새 기능(백엔드) |
  | `hyunbin/fix-fe-header-logout` | 버그 수정(프론트) |
  | `sihyeon/docs-design-api-spec-stats` | 설계 문서만 |
  | `hyunbin/docs-school-week13-plan` | 학교 문서 |
  | `sihyeon/chore-ci` | 저장소 설정(범위 생략) |

- 아직 merge되지 않은 PR의 결과가 다음 작업에 필요하면, 그 PR을 먼저 merge해 달라고 요청한 뒤 새 브랜치를 땁니다. 브랜치 위에 브랜치를 쌓지 않습니다(합칠 때 꼬임).
- 두 PC가 같은 시기에 같은 파일을 고치지 않도록 `plan.md`에서 서로 다른 묶음을 맡습니다. 공용 파일(설계 문서, `ErrorCode`, `SecurityConfig`, `router.jsx` 등)은 목록 끝에 **덧붙이기만** 해서 충돌을 줄입니다.
- **merge는 사람이 합니다.** GitHub PR 화면에서 CI가 초록색인지, 바뀐 파일이 맞는지 보고 **Squash and merge** → **Delete branch**를 누릅니다. PR 하나가 `main`에 커밋 하나로 남습니다. Claude는 사람이 시키지 않으면 merge하지 않습니다.
- `main` 보호 규칙(직접 push 금지, CI 통과 필수)은 비공개 저장소 무료 요금제에서 쓸 수 없어 설정하지 않았습니다. 이 문서 규칙과 CI(12장)로 지킵니다.

## 9. 커밋 템플릿 사용

루트의 [.gitmessage](.gitmessage)가 커밋 메시지 틀입니다. 이 저장소에는 아래 설정이 되어 있어서, 메시지 없이 `git commit`을 하면 편집기에 틀이 뜹니다. 새로 clone했다면 한 번 실행합니다.

```powershell
git config commit.template .gitmessage
```

## 10. Claude의 작업 흐름 (시작 → PR까지 자동)

사람이 "이어서", "다음 작업 해 줘"처럼만 말해도 Claude는 작업마다 아래 순서를 따릅니다. 커밋·push·PR 열기까지는 묻지 않고 하고, merge는 사람이 합니다(8장).

**작업을 시작할 때**

1. `git status`와 현재 브랜치를 확인합니다.
   - 미커밋 변경이 있으면 멈추고 사용자에게 알립니다(남의 작업일 수 있음).
   - 지금 브랜치가 아직 merge되지 않은 작업 브랜치이고 그 작업을 이어 하는 중이면, 그 브랜치에서 계속합니다.
   - `gh pr list`로 열린 PR(초안 포함)을 봅니다. 내 PR이 열려 있으면 그 작업을 이어 합니다.
2. 할 일을 고릅니다. 사람이 작업을 말하지 않았으면 `dev/docs/plan.md` 0장 "다음 할 일"에서 위에서부터 고르되, **상대가 연 PR(초안 포함)과 같은 묶음·파일은 건너뜁니다.** 고를 것이 애매하면 사람에게 묻습니다.
3. 최신 `main`을 받아 브랜치를 땁니다.

   ```powershell
   git switch main
   git pull --ff-only
   git switch -c sihyeon/feat-be-stats
   ```

4. 전에 쓰던 작업 브랜치의 PR이 merge되었으면(`gh pr view <브랜치> --json state`가 `MERGED`) 로컬 브랜치를 지웁니다(`git branch -D <브랜치>`). Squash merge라 `git branch -d`로는 지워지지 않습니다. merge되지 않은 브랜치는 지우지 않습니다.
5. **작업을 잡았다고 바로 알립니다.** 첫 커밋(예: `plan.md` 0장 "지금 하던 일"에 이 작업 적기)을 만들고 push한 뒤 **초안 PR**(`gh pr create --draft --base main`)을 엽니다. 상대 PC의 Claude가 2번에서 이 초안을 보고 같은 작업을 피합니다. 한도가 차서 다른 계정이 이어 받을 때도 이 PR이 출발점입니다.

**작업 중**

6. 의미 있는 단위마다 커밋하고 브랜치를 push해 둡니다(같은 초안 PR에 쌓임).

**작업이 끝났을 때**

7. `git status`로 비밀 값(6장)·빌드 결과물이 없는지 확인합니다.
8. 이번 작업에서 바꾼 파일만 경로를 지정해 `git add`합니다(`git add -A`·`git add .` 금지). 내가 만들지 않은 미커밋 변경과 편집 중인 Word 파일은 사용자가 말하지 않으면 넣지 않습니다.
9. 1~5장 규칙대로 범위별로 나눠 커밋합니다. 코드가 바뀌었으면 커밋 전에 빌드·테스트가 통과해야 합니다(`./gradlew test`, `npm run build`·`npm run lint`). `plan.md` 2장 체크와 0장 갱신도 같은 브랜치에서 합니다.
10. 그사이 `main`이 바뀌었으면 받아 옵니다: `git fetch origin` → `git rebase origin/main`. 충돌이 나면 `git rebase --abort`로 되돌리고 멈춰서 사용자에게 알립니다(마음대로 한쪽을 버리지 않음). 이미 push한 브랜치를 rebase했으면 `git push --force-with-lease`로만 올립니다(`--force` 금지).
11. push한 뒤 PR 제목·설명을 11장대로 채우고(`gh pr edit`) **초안을 리뷰 요청으로 바꿉니다**(`gh pr ready`).
12. 답변 끝에 PR 링크와 CI 상태를 알리고, merge는 사람이 한다고 안내합니다.

**merge된 뒤**

13. 다음 작업을 시작할 때 1~4번이 최신 `main`을 받아 오고 끝난 브랜치를 정리하므로 따로 할 일은 없습니다. 다른 PC도 작업을 시작할 때 같은 순서로 받아 옵니다.

`gh`(GitHub CLI)가 PC에 있어야 합니다. 없으면 `winget install --id GitHub.cli`로 설치하고 새 터미널에서 `gh auth login`을 한 번 실행합니다(로그인은 사람이 합니다). 설치 직후 이미 열려 있던 터미널·앱에서는 `gh`가 안 잡힐 수 있으니 `"C:\Program Files\GitHub CLI\gh.exe"` 전체 경로로 부르거나 앱을 다시 엽니다.

## 11. PR 쓰는 법

- **제목은 커밋 제목 형식**(`<타입>(<범위>): <한국어 제목>`)으로 씁니다. Squash merge하면 PR 제목이 `main`의 커밋 제목이 됩니다. 여러 범위에 걸치면 가장 큰 쪽을 범위로 씁니다(예: BE·FE·문서를 함께 바꾼 기능은 `feat(be): ...`).
- **설명은 [.github/pull_request_template.md](.github/pull_request_template.md) 틀**을 채웁니다: 무엇을 바꿨는지, 왜, 확인한 것, 관련 `plan.md` 항목, 리뷰어가 볼 곳.
- PR은 작게 엽니다. 묶음 하나가 너무 크면 [BE]와 [FE]로 나눕니다.
- 리뷰 요청에 답하며 고칠 때는 같은 브랜치에 커밋을 더해 push합니다. PR을 새로 열지 않습니다.
- 실수로 연 PR은 **Close pull request**로 닫습니다(삭제는 안 됨, 나중에 Reopen 가능).

## 12. CI (GitHub Actions)

[.github/workflows/ci.yml](.github/workflows/ci.yml)이 `main`으로 향하는 PR과 `main` push마다 돌아갑니다. `dev/` 아래가 바뀐 경우에만 돕니다.

| 작업 | 하는 일 |
|---|---|
| `backend` | MySQL 8.0 컨테이너를 띄우고 `./gradlew test` (Java 25). 외부 API 키는 가짜 값이라 실제 호출 테스트(`BOOKTALK_LIVE_*`)는 건너뜀 |
| `frontend` | `npm ci` → `npm run lint` → `npm run build` (Node 24) |

CI가 빨간색이면 merge하지 않고 같은 브랜치에서 고쳐 다시 push합니다. 실패 로그는 PR의 **Checks** 탭 또는 `gh pr checks`로 봅니다.

## 변경 이력

- 2026-12-01: 10장 보완. "이어서"만으로 돌아가도록 할 일 고르는 단계(plan.md 0장, 상대 PR과 겹치지 않기) 추가, 시작하자마자 초안 PR로 작업을 잡고 끝나면 `gh pr ready`, `gh` 설치 직후 전체 경로 안내

- 2026-12-01: 나눠 하기 기간 종료(두 브랜치를 `main`에 합침). 8장을 GitHub Flow(작업별 브랜치 `<이름>/<타입>-<범위>-<설명>` + PR, 사람이 Squash merge)로, 10장을 시작(최신 `main`에서 브랜치)부터 PR 열기까지의 Claude 작업 흐름으로 다시 씀. 11장 PR 쓰는 법, 12장 CI 추가(사용자 결정). 예전에 PR 방식을 되돌린 이유(`gh` 없음, 사람 확인 없음)는 `gh` 설치와 사람 merge로 해결

- 2026-12-01: 11장 추가. ⑦부터 합치는 날까지 PC별 작업 브랜치(`sihyeon`, `hyunbin`)와 PC별 계획 문서로 따로 진행하고, `main`에는 합치는 날 한 번에 올림(사용자 결정)
- 2026-12-01: 8장을 실제 방식에 맞춤. 기능 브랜치+PR 규칙을 지우고 `main` 직접 커밋·push를 기본으로 적음(그동안 실제로 이렇게 해 왔음)

- 2026-12-01: PC별 작업 브랜치(`sihyeon`, `hyunbin`)+자동 PR 병합 방식을 시도했다가 되돌림(사용자 결정). `gh`가 없어 PR 기록이 남지 않고 사람 확인도 없어, `main`에 바로 pull --rebase + push하는 기존 방식이 더 단순함
- 2026-12-01: 10장 추가. 작업 단위가 끝나면 묻지 않고 커밋·push(사용자 요청). 루트 CLAUDE.md의 "커밋·푸시는 요청할 때만" 규칙을 대체

- 2026-11-26: 커밋 규칙 최초 작성 (Conventional Commits, 폴더 기준 범위, 한국어 제목, 브랜치 규칙)
