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

## 8. 브랜치 (PC별 작업 브랜치 + PR)

두 사람이 각자 PC에서 작업하므로 **PC마다 작업 브랜치를 하나씩 정해 두고**, 작업은 그 브랜치에서만 한 뒤 Pull Request로 `main`에 합칩니다. 두 사람이 같은 브랜치에 동시에 push해서 생기는 충돌을 막고, 무엇이 언제 `main`에 들어갔는지 PR 단위로 남기기 위해서입니다.

| PC (`hostname`) | 사용자 | 작업 브랜치 |
|---|---|---|
| `DESKTOP-5LOEJIJ` | sihyeon | `sihyeon` |
| (현빈 PC, 첫 작업 때 등록) | hyunbin | `hyunbin` |

- **`main`에 직접 커밋·push하지 않습니다.** `main`은 PR 병합으로만 바뀌고, 항상 실행되는 상태로 둡니다. 문서만 고치는 작은 변경도 작업 브랜치에서 합니다.
- **PC 판별**: 작업 시작 때 `hostname`으로 위 표에서 브랜치를 찾습니다. 표에 없는 PC면 현빈 PC로 보고 `hyunbin` 브랜치를 쓰되, 사용자에게 한 번 확인한 뒤 표의 hostname 칸을 채워 커밋합니다.
- **작업 브랜치는 계속 씁니다.** PR이 병합돼도 브랜치를 지우지 않고, 다음 작업 때 `main`을 받아 이어서 씁니다.
- **PR 병합은 "Create a merge commit"으로 합니다.** Squash·Rebase 병합을 쓰면 작업 브랜치와 `main`의 기록이 갈라져 다음 PR에서 충돌이 납니다.
- **PR은 Claude가 자동으로 병합합니다**(사용자 결정). 사람이 확인하지 않는 대신, 병합 전에 빌드·테스트 통과와 `origin/main` merge 충돌 없음을 Claude가 확인합니다(10장). 상대 작업 내용은 병합된 PR 목록이나 `git log --merges`로 확인합니다.

### 작업 시작할 때 (Claude가 자동으로)

1. `hostname`으로 작업 브랜치를 정하고, 미커밋 변경이 있으면 브랜치를 바꾸기 전에 사용자에게 알립니다.
2. `git fetch origin` 후 작업 브랜치로 바꿉니다(`git switch <브랜치>`). 로컬에 없으면 원격에 있을 때 `git switch <브랜치>`(추적 생성), 원격에도 없으면 `git switch -c <브랜치> origin/main` 후 `git push -u origin <브랜치>`.
3. `git merge origin/main`으로 최신 `main`(상대가 병합한 작업)을 받아 옵니다. 충돌이 나면 `git merge --abort`로 되돌리고 멈춰서 알립니다.

## 9. 커밋 템플릿 사용

루트의 [.gitmessage](.gitmessage)가 커밋 메시지 틀입니다. 이 저장소에는 아래 설정이 되어 있어서, 메시지 없이 `git commit`을 하면 편집기에 틀이 뜹니다. 새로 clone했다면 한 번 실행합니다.

```powershell
git config commit.template .gitmessage
```

## 10. 작업 단위가 끝나면 자동 커밋·push·PR

사람이 따로 말하지 않아도, 작업 단위 하나(`dev/docs/plan.md`의 묶음 항목 하나, 또는 school 작업 하나)가 끝나면 Claude가 아래 순서로 작업 브랜치(8장)에 커밋·push하고 PR을 엽니다. 끝난 작업을 바로 PR로 올려야 상대가 병합된 `main`에서 이어 갈 수 있습니다.

0. 지금 브랜치가 이 PC의 작업 브랜치(8장 표)인지 확인합니다. `main`이면 커밋하기 전에 작업 브랜치로 옮깁니다(미커밋 변경은 `git switch`로 그대로 따라감).

1. `git status`로 비밀 값(6장)·빌드 결과물이 없는지 확인합니다.
2. 이번 작업에서 바꾼 파일만 경로를 지정해 `git add`합니다(`git add -A`·`git add .` 금지). 내가 만들지 않은 미커밋 변경과 편집 중인 Word 파일은 사용자가 말하지 않으면 넣지 않습니다.
3. 1~5장 규칙대로 범위별로 나눠 커밋합니다. 코드가 바뀌었으면 커밋 전에 빌드·테스트가 통과해야 합니다(`./gradlew test`, `npm run build`·`npm run lint`).
4. `git fetch origin` 후 `git merge origin/main`으로 상대가 병합한 변경을 받아 옵니다(이미 push한 브랜치라 rebase하지 않음). 충돌이 나면 `git merge --abort`로 되돌리고 멈춰서 사용자에게 알립니다(마음대로 한쪽을 버리지 않음). 받아 온 변경이 있고 코드가 바뀌었으면 빌드·테스트를 다시 돌립니다.
5. `git push origin <작업 브랜치>`로 push합니다. 강제 push(`--force`)는 하지 않습니다.
6. PR을 열고 바로 병합합니다(`<작업 브랜치>` → `main`, merge commit 방식).
   - **`gh`가 있으면(기본)**: 이 브랜치의 열린 PR이 없으면 `gh pr create --base main --head <작업 브랜치>`로 엽니다. 제목은 이번 작업 단위(예: `④ 대화방 BE`), 본문은 커밋 목록과 확인한 빌드·테스트 결과입니다. 이어서 `gh pr merge <번호> --merge`로 병합합니다(`--squash`·`--rebase`·`--delete-branch` 금지).
   - **`gh`가 없으면(임시)**: PR 페이지 없이 같은 결과를 만듭니다. `git switch main` → `git merge --ff-only origin/main` → `git merge --no-ff <작업 브랜치> -m "Merge branch '<작업 브랜치>': <작업 단위>"` → `git push origin main` → `git switch <작업 브랜치>` → `git merge --ff-only main` → `git push origin <작업 브랜치>`. 답변에 `gh` 설치를 권합니다.
   - 병합이 거절되거나(충돌, 원격 main이 그새 바뀜) 실패하면 강제로 밀지 않고 4번부터 다시 하거나, 안 되면 멈추고 알립니다.
7. 답변 끝에 커밋 해시, PR 링크(또는 merge 커밋 해시), 병합 결과를 한 줄로 알립니다.

## 변경 이력

- 2026-12-01: PR을 사람이 확인하지 않고 Claude가 자동 병합하도록 바꿈(사용자 결정). `gh`가 없으면 로컬 `--no-ff` merge로 대신함

- 2026-12-01: 8장을 PC별 작업 브랜치(`sihyeon`, `hyunbin`) + PR 방식으로 바꿈. 10장에 작업 시작·PR 단계 추가, `git pull --rebase`를 `git merge origin/main`으로 바꿈(push한 브랜치를 rebase하면 강제 push가 필요해서)

- 2026-12-01: 10장 추가. 작업 단위가 끝나면 묻지 않고 커밋·push(사용자 요청). 루트 CLAUDE.md의 "커밋·푸시는 요청할 때만" 규칙을 대체

- 2026-11-26: 커밋 규칙 최초 작성 (Conventional Commits, 폴더 기준 범위, 한국어 제목, 브랜치 규칙)
