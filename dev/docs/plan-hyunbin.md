# 북톡 구현 계획 — hyunbin PC (나눠 하기 기간)

> **종료(2026-12-01): 두 PC 브랜치를 `main`에 합쳤습니다(PR #1·#2).** 이제 이 문서는 기록용이고, 진행은 [plan.md](plan.md)와 작업 브랜치 + PR(`../../COMMIT_CONVENTION.md` 8·10장)로 합니다. 아래 5장 "합친 뒤 할 일"만 남아 있습니다.

> **⑦부터 두 PC가 따로 진행하고, 끝난 뒤 한 번에 합칩니다**(2026-12-01 사용자 결정). 이 문서는 **hyunbin PC(`DESKTOP-N7S53BG`)가 맡은 일**만 관리합니다. 상대 PC의 일은 [plan-sihyeon.md](plan-sihyeon.md), 전체 순서·완료 기준·버리는 기준은 [plan.md](plan.md) 3·4장, 기능 설명은 각 기준 문서의 장 번호로만 연결합니다.
> 세션을 시작하면 `hostname`이 `DESKTOP-N7S53BG`인지 확인하고 이 문서 0장부터 봅니다. 항목을 끝내면 `[x]`로 바꾸고 0장을 갱신합니다.
> 분담은 **백엔드 도메인(패키지) 단위**로 나눴습니다(제안). 각 PC가 대부분 새 파일을 만들게 해서 합칠 때 충돌을 줄이기 위해서입니다.

## 0. 지금 상태

| 항목 | 상태 |
|---|---|
| 작업 브랜치 | `hyunbin` (2026-12-01 `main` `745d4fb` 이후에서 시작). 합치는 날까지 `main`에 push하지 않음(4장) |
| 지금 하던 일 | 없음 (⑧ 통계 완료: 내 서재·공개 서재 독서 통계 API(한국 시간 월 구분, 재독은 이력마다 셈), 서재 화면 월별 막대 그래프·연도 고르기. 작업 세션 브랜치를 `hyunbin`에 합침. 스키마 변경 없음. 합친 뒤 BE 테스트 240개 통과(건너뜀 1), FE 빌드·린트 통과. **1장 전부 완료**) |
| 다음 할 일 | 맡은 일 끝. sihyeon PC가 끝나면 5장 순서대로 합치기 |
| 합치는 날 | 두 PC가 모두 1장을 끝낸 때, 늦어도 **12/6** (plan.md 4장 기능 동결) |

## 1. 맡은 일 (위에서부터)

맡은 영역: **책(`book`)·서재(`library`)·커뮤니티(`post`)** 확장. 셋 다 이 PC에서 처음 만든 화면이 많은 영역입니다.

- [x] **H1** [BE·FE] 서재 탐색 W-13, 다른 사람 서재 W-14, 공개 설정 (plan.md ⑦ 첫 항목, api-spec 5.2, prd 4.5)
  - 홈 오른쪽 "구경해 볼 서재" 위젯은 **부품(`components/shelf/` 아래)만 만들고** `HomePage`에는 넣지 않습니다. 홈은 sihyeon이 공지 위젯을 붙이는 파일이라, 넣는 일은 합친 뒤에 합니다(5장).
  - W-14 책 패널은 기존 `BookPanel`을 고치지 말고 읽기 전용 부품을 따로 만듭니다. `BookPanel`에는 sihyeon이 독서 노트를 붙입니다.
- [x] **H2** [BE·FE] 책 메뉴 첫 화면 W-20: 대화가 많은 책, 많이 읽은 책 (plan.md ⑦ 둘째 항목, api-spec 3장, prd 4.2)
  - 대화 수·완독 수는 `book` 패키지의 읽기 전용 조회로 만들고, `chat`·`library` 서비스는 고치지 않습니다.
- [x] **H3** [BE·FE] 커뮤니티 이번 주 인기글, 책 상세의 추천글 (plan.md ⑦ 셋째 항목, api-spec 3·7장)
- [x] **H4** [FE] 커뮤니티 글 상세의 "이 책의 대화방" 목록을 ④ `GET /api/works/{workId}/rooms`에 연결 (⑥을 ④보다 먼저 만들어 비어 있음, plan.md 0장)
  - `PostDetailPage`는 오른쪽 영역(대화방 목록) 부분만 고칩니다. 글 머리·댓글의 신고 버튼은 sihyeon이 붙입니다.

시간이 남으면 (plan.md ⑧, 4장 기준을 지킬 때만, 위에서부터 하나씩):

- [x] 서재 좋아요·방명록 (api-spec 5.2)
- [x] 서재 꾸미기: 성장 단계 표현 → 아이템 해금·배치 (api-spec 5.1, prd 4.4)
- [x] 표지 업로드 (prd 4.4)
- [x] 통계

## 2. 고쳐도 되는 곳과 피할 곳

| 구분 | 경로 |
|---|---|
| 내 영역 (자유롭게) | BE `book`·`library`·`post` 패키지와 그 테스트. FE `pages/BooksPage`·`BookDetailPage`·`ShelfPages`·`CommunityPage`·`PostDetailPage`(오른쪽 영역)·`PostWritePage`, `components/shelf/`·`components/community/`(`CommentSection` 제외), `api/books.js`·`shelves.js`·`posts.js`, `styles/shelf.css`·`community.css` |
| 상대 영역 (고치지 않음) | BE `chat`·`member`·`auth` 패키지와 새로 생길 `note`·`report`·`notice`·`admin` 패키지. FE `pages/HomePage`·`ChatRoomPage`, `chat/`, `components/shelf/BookPanel.jsx`, `components/community/CommentSection.jsx`, 새로 생길 노트·신고·공지·관리자 화면 |
| 둘 다 고칠 수 있는 공용 파일 | 3장 규칙대로 **덧붙이기만** |

상대 영역을 꼭 고쳐야 하면 고치지 말고 5장 "합친 뒤 할 일"에 적어 둡니다.

## 3. 공용 파일 규칙

두 PC가 함께 고칠 수밖에 없는 파일입니다. 합칠 때 충돌은 나지만 "양쪽 다 남기기"로 바로 풀리도록 씁니다.

| 파일 | 규칙 |
|---|---|
| `dev/docs/api-spec.md`, `db-design.md`, `architecture.md`, `dev-setup.md`, `wireframe.md`, `개발_적용_가이드.md` | 내 장(3·5·7장)만 고칩니다. 변경 이력은 맨 위에 한 줄 추가만. 다른 장의 문장을 다듬거나 순서를 바꾸지 않습니다 |
| `dev/docs/plan.md` | **고치지 않습니다.** 진행은 이 문서에만 적고, plan.md 체크는 합친 뒤에 한 번에 합니다 |
| `ErrorCode`, `SecurityConfig`, `router.jsx`, `routes.js`, `layout.css` | 목록·파일 **맨 끝에 덧붙이기만**. 기존 줄을 옮기거나 정리하지 않습니다 |
| `school/개발기록/README.md` | 목록 맨 끝에 한 줄 추가만 |
| DB 스키마 | **가능하면 바꾸지 않습니다**(⑦은 V1 테이블로 충분하도록 설계됨). 꼭 필요하면 이 PC는 `V3`~`V9`만 씁니다(sihyeon은 `V10`~). 합친 뒤 두 PC 모두 로컬 DB를 초기화해야 하므로 미리 알립니다(5장) |

## 4. git 규칙 (나눠 하기 기간)

`COMMIT_CONVENTION.md` 11장을 따릅니다. 요약:

- 작업은 `hyunbin` 브랜치에서만 합니다. 항목 하나를 끝내면 커밋하고 **`origin/hyunbin`에 push**합니다(백업이자 상대가 진행을 볼 수 있게). `main`에는 push하지 않습니다.
- 이 기간에 `main`을 받아 오지 않습니다(상대도 `main`에 올리지 않으므로 바뀔 일이 없음). 상대 진행은 `git log origin/sihyeon`으로 봅니다.

## 5. 합치는 날

**합치는 순서** (두 PC 중 나중에 끝난 쪽이 합침):

1. 두 PC 모두 마지막 커밋을 자기 브랜치에 push하고, 각 계획 문서 0장을 "완료"로 바꿉니다.
2. `git fetch origin` → `git switch main` → `git merge --ff-only origin/main`
3. `git merge --no-ff origin/sihyeon` → `git merge --no-ff origin/hyunbin`. 충돌은 3장 규칙대로 양쪽을 다 남깁니다. 코드에서 같은 줄을 고친 충돌은 멈추고 두 사람이 함께 정합니다.
4. 두 PC 중 하나라도 새 V 파일을 만들었으면 로컬 DB를 `dev/db/01_drop_all_tables.sql`로 비웁니다(데이터가 지워지므로 사용자에게 먼저 알림).
5. `./gradlew test`, `npm run build`·`npm run lint`, 브라우저에서 두 사람 기능을 한 번씩 확인 → `git push origin main`
6. 다른 PC는 `git switch main` → `git pull`.

**합친 뒤 할 일** (두 PC의 결과가 모두 있어야 하는 일):

- [x] 홈 오른쪽에 "구경해 볼 서재" 위젯 넣기 (H1 부품 + sihyeon의 `HomePage`) (2026-12-03 합친 뒤 연결, PR #14)
- [x] 커뮤니티 "공지" 탭을 공지 API에 연결 (sihyeon의 공지 API + 이 PC의 `CommunityPage`) (2026-12-03 합친 뒤 연결, PR #14)
- [x] 글 상세에서 관리자가 글·댓글을 지울 때 관리자 API 부르기 (sihyeon의 관리자 API + 이 PC의 `PostDetailPage`) (2026-12-03 합친 뒤 연결, PR #14)
- [x] plan.md ⑦·⑧ 체크와 0장을 5단계로 갱신, 이 문서와 plan-sihyeon.md를 "종료"로 표시 (2026-12-03 합친 뒤 연결, PR #14)

## 변경 이력

- 2026-12-03: 5장 합친 뒤 할 일 중 홈 서재 위젯·커뮤니티 공지 탭·글 상세 관리자 삭제 연결과 plan.md 정리 완료 표시(hyunbin PC, PR #14).
- 2026-12-02: ⑧ 통계 완료, 작업 브랜치를 `hyunbin`에 합침. 1장 전부 완료.
- 2026-12-01(6): ⑧ 표지 업로드 완료, 작업 브랜치를 `hyunbin`에 합침.
- 2026-12-01(5): ⑧ 서재 꾸미기(성장 단계 표현 → 아이템 해금·배치) 완료, 작업 브랜치를 `hyunbin`에 합침.
- 2026-12-01(4): ⑧ 서재 좋아요·방명록 완료, 작업 브랜치를 `hyunbin`에 합침.
- 2026-12-01(3): H2(책 메뉴 첫 화면 W-20)·H3(이번 주 인기글·책 상세 추천글)·H4(글 상세 이 책의 대화방) 완료, 세 작업 브랜치를 `hyunbin`에 합침.
- 2026-12-01(2): H1 완료(서재 탐색 W-13, 다른 사람 서재 W-14, 공개 설정, 홈 위젯 부품).
- 2026-12-01: 최초 작성. ⑦을 도메인 단위로 나눠 이 PC는 책·서재·커뮤니티 확장(H1~H4)과 해당 ⑧ 항목, 공용 파일 규칙, 나눠 하기 기간 git 규칙, 합치는 순서 정리(분담은 제안).
