# 북톡 구현 계획 — sihyeon PC (나눠 하기 기간)

> **종료(2026-12-01): 두 PC 브랜치를 `main`에 합쳤습니다(PR #1·#2).** 이제 이 문서는 기록용이고, 진행은 [plan.md](plan.md)와 작업 브랜치 + PR(`../../COMMIT_CONVENTION.md` 8·10장)로 합니다. 아래 5장 "합친 뒤 할 일"만 남아 있습니다.

> **⑦부터 두 PC가 따로 진행하고, 끝난 뒤 한 번에 합칩니다**(2026-12-01 사용자 결정). 이 문서는 **sihyeon PC(`DESKTOP-5LOEJIJ`)가 맡은 일**만 관리합니다. 상대 PC의 일은 [plan-hyunbin.md](plan-hyunbin.md), 전체 순서·완료 기준·버리는 기준은 [plan.md](plan.md) 3·4장, 기능 설명은 각 기준 문서의 장 번호로만 연결합니다.
> 세션을 시작하면 `hostname`이 `DESKTOP-5LOEJIJ`인지 확인하고 이 문서 0장부터 봅니다. 항목을 끝내면 `[x]`로 바꾸고 0장을 갱신합니다.
> 분담은 **백엔드 도메인(패키지) 단위**로 나눴습니다(제안). 각 PC가 대부분 새 파일을 만들게 해서 합칠 때 충돌을 줄이기 위해서입니다.

## 0. 지금 상태

| 항목 | 상태 |
|---|---|
| 작업 브랜치 | `sihyeon` (2026-12-01 `main` 최신에서 시작). 합치는 날까지 `main`에 push하지 않음(4장) |
| 지금 하던 일 | 없음 (시작 준비 완료: 원격에 `sihyeon`이 없어 12/1 `main` 최신 `135402d`에서 새로 만들어 push. S0·S1·S2·S3 완료, 1장 필수 항목 끝. 시간이 남으면 항목 재독 가이드 W-16·마이페이지 W-17·관리자 공지 관리까지 모두 완료) |
| 다음 할 일 | 1장 항목을 모두 끝냄. hyunbin이 1장을 끝내면 5장 합치는 순서대로(이 PC는 새 V 파일 없음) |
| 합치는 날 | 두 PC가 모두 1장을 끝낸 때, 늦어도 **12/6** (plan.md 4장 기능 동결) |

## 1. 맡은 일 (위에서부터)

맡은 영역: **대화방(`chat`)과 새로 만드는 독서 노트(`note`)·신고(`report`)·공지(`notice`)·관리자(`admin`)**. 대화방을 이 PC에서 만들었고, 나머지는 새 패키지라 상대와 겹치지 않습니다.

- [x] **S0** ④ 마지막 확인: 일반 창 + 시크릿 창에 서로 다른 계정으로 로그인해 두 브라우저 실시간 채팅 (plan.md 4장 12/3 기준)
  - 2026-12-01 완료: 브라우저(회원 A)와 별도 STOMP 클라이언트(회원 B, `@stomp/stompjs`로 `ws://localhost:8080/ws` 연결)로 같은 방에서 확인. A가 보낸 메시지가 B에 약 50ms 만에, B가 보낸 메시지가 새로고침 없이 A 화면에 바로 표시됨. 브라우저 콘솔 오류 없음. 확인용 방 255번과 회원 `s0-a-96641852`·`s0-b-96641852@booktalk.dev`가 이 PC DB에 남아 있음
- [x] **S1** [BE·FE] 독서 노트(책 패널, 독서 노트 탭), 대화방 빠른 메모 W-15 (plan.md ⑦ 넷째 항목, api-spec 6장, prd 4.6)
  - 노트 화면은 새 부품(예: `components/note/`)으로 만들고, `components/shelf/BookPanel.jsx`에는 **부품을 넣는 몇 줄만** 고칩니다(서재 쪽 파일은 hyunbin 영역).
  - 내 서재의 "책장 / 독서 노트" 탭이 `ShelfPages`를 고쳐야 하면, 탭 내용은 새 부품으로 만들고 `ShelfPages`에는 넣는 줄만 씁니다.
  - 2026-12-01 완료: BE `note` 패키지(api-spec 6장 확정, 테스트 10개 추가, 전체 193개 중 192개 통과), FE `components/note/`(책 패널 노트, `?view=notes` 탭, 대화방 빠른 메모). 상대 영역에는 `BookPanel.jsx` 2줄, `ShelfPages.jsx` import 1줄 + `<ShelfTabs>` 감싸기 2줄, 합칠 때 충돌하면 이 줄만 다시 넣음. 빌드·린트 통과, 브라우저에서 빠른 메모 → 탭 → 책 패널 쓰기·고치기·지우기 확인
- [x] **S2** [BE·FE] 신고 팝업 W-07, 공지 조회 (plan.md ⑦ 다섯째 항목, api-spec 8장, prd 4.8)
  - 신고 버튼은 새 부품(예: `components/report/ReportButton.jsx`)으로 만들고, 대화방 화면에 붙입니다. 글 상세·댓글(`PostDetailPage` 머리, `CommentSection`)에는 **버튼을 넣는 줄만** 씁니다(hyunbin은 글 상세의 오른쪽 영역만 고침).
  - 홈 오른쪽 공지사항 위젯은 `HomePage`에 붙입니다. 커뮤니티 "공지" 탭 연결은 합친 뒤에 합니다(5장).
  - 2026-12-01 완료: BE `report`·`notice` 패키지(api-spec 8장 확정, DB 스키마 그대로, 공용 파일 `ErrorCode`·`SecurityConfig` 안 고침, 테스트 10개 추가, 전체 203개 중 202개 통과·1개는 원래 건너뛰는 실제 카카오 테스트). FE `components/report/`(신고 버튼·팝업), `components/notice/NoticeWidget.jsx`(홈 공지 위젯·본문 팝업), `api/reports.js`·`notices.js`, `styles/report.css`. 상대 영역 변경: `PostDetailPage.jsx`는 import 2줄(`Flag` 빼기, `ReportButton` 넣기) + 임시 `report()` 함수 삭제 + 신고 버튼 자리를 `<ReportButton>` 한 줄로, `CommentSection.jsx`는 import 1줄 + `REPORT_LOGIN` 상수·`CommentItem`의 `useAuth` 줄·임시 `report()` 삭제 + 신고 버튼 자리를 `<ReportButton>` 한 줄로(남겨 두면 린트 오류). 합칠 때 충돌하면 이 부분만 다시 넣음. 빌드·린트 통과, 브라우저에서 방·글·댓글 신고, 기타 내용 누락 안내, 중복 신고 안내, 비회원 로그인 안내, 홈 공지 위젯(HOME·BOTH만)·본문 팝업 확인
  - 확인용 데이터가 이 PC DB에 남아 있음: 회원 `s2-a-097869@booktalk.dev`(1027)·`s2-b-097869@booktalk.dev`(1028), 방 396·글 99·댓글 47, 신고 3건(신고자 1028), 공지 3건(`[S2 확인]`, admin_id 1027. 관리자 공지 관리를 만들기 전 공지 위젯 확인용)
- [x] **S3** [BE·FE] 관리자 1차: 신고 처리, 글·댓글 삭제, 대화방 폐쇄, 회원 조회 W-18 (plan.md ⑦ 여섯째 항목, api-spec 9장, prd 4.8)
  - 글·댓글 관리 목록·삭제는 `admin` 패키지 안에 조회·삭제 코드를 따로 두고, `post` 패키지의 서비스·리포지토리는 고치지 않습니다(hyunbin이 인기글·추천글로 고치는 중). 엔티티에 이미 있는 삭제 메서드는 써도 됩니다.
  - 2026-12-01 완료: BE `admin` 패키지(컨트롤러 1·조회 서비스·행위 서비스, 저장소 4개는 `Repository<엔티티, Long>`로 admin 안에 따로 둠, api-spec 9장 확정, DB 스키마 그대로, 공용 파일 `ErrorCode`·`SecurityConfig` 안 고침). 내 영역에 덧붙인 것: `ReportRepository`(관리자 목록·대상별 건수·대기 신고 일괄 처리), `Report.reject`, `ChatRoom.closeByAdmin`, `ChatRoomService.closeByAdmin`. `post` 패키지 파일은 안 고침. 테스트 8개 추가 + `SecurityConfigTest`의 관리자 경로 기대값을 404→200으로(경로가 생겨서), 전체 211개 중 210개 통과·1개는 원래 건너뛰는 실제 카카오 테스트. FE `pages/AdminPage.jsx`(탭 5개, `?tab=`), `components/admin/`(신고·회원·글댓글·대화방 탭, 페이지 번호·검색·필터 부품), `api/admin.js`, `styles/admin.css`. `SimplePages.jsx`의 `AdminPage`는 새 파일을 다시 내보내는 한 줄로 바꿔 `router.jsx`는 그대로. 공지 탭은 자리만(후순위). 빌드·린트 통과, 브라우저에서 관리자 계정으로 신고 처리(댓글 삭제·방 폐쇄)·반려, 회원 검색, 글 직접 삭제(삭제됨 표시), 대화방 폐쇄·상태 필터 확인
  - 확인 결과가 이 PC DB에 남아 있음: 관리자 `s3-admin-104842@booktalk.dev`(1515, 비밀번호는 세션 임시 폴더에만 있어 다시 쓰려면 `db/03_make_admin.sql`로 새 계정을 관리자로), S2 신고 3건 처리됨(방 396 폐쇄·댓글 47 삭제는 처리 완료, 글 99 신고는 반려 뒤 글을 직접 삭제), 방 "실시간 채팅 확인"(roomj92902 방장) 폐쇄

시간이 남으면 (plan.md ⑧, 4장 기준을 지킬 때만, 위에서부터 하나씩):

- [x] 재독 가이드 W-16 (AI 서비스 결정 필요, api-spec 6장)
  - 2026-12-01 완료: AI는 **Google Gemini API 무료 등급**(사용자 결정, 모델 `gemini-3.5-flash-lite`, 공식 문서·실제 호출로 확인). BE `note` 패키지에 `RereadGuideClient`(인터페이스)·`GeminiRereadGuideClient`(JSON 스키마로 답 모양 지정, 키는 헤더, 다시 시도 없음)·`RereadGuideService`(AI 호출 중 트랜잭션 없음, 저장은 `RereadGuideWriter`의 새 트랜잭션·같은 줄 덮어쓰기)·회원별 하루 10번·전체 하루 300번 제한(제안)·`GET·POST /api/works/{workId}/reread-guide`. `application.yml` 끝에 `booktalk.gemini`·`reread-guide.limit`(키가 비어도 서버는 뜸), `.env.example`에 `GEMINI_API_KEY`. DB 스키마(V1 `reread_guide`)·`ErrorCode`·`SecurityConfig` 그대로(429는 `TOO_MANY_REQUESTS`, 실패는 `AI_API_ERROR`에 상황별 문구). api-spec 6장 확정. 테스트 16개 추가(컨트롤러 9개는 AI 대역, 클라이언트 7개는 테스트 안 작은 HTTP 서버) + 실제 Gemini 호출 테스트 1개(`BOOKTALK_LIVE_GEMINI=true`일 때만, 1회 실행해 통과), 전체 247개 중 245개 통과·2개는 원래 건너뛰는 실제 카카오·Gemini 테스트. FE `api/rereadGuides.js`(만들기 시간 제한 60초), `components/note/RereadGuide.jsx`, `styles/note.css` 끝. 상대 영역은 `BookPanel.jsx`에 import 1줄 + `<RereadGuide>` 1줄. 빌드·린트 통과, 브라우저에서 실제 키로 생성 전 → 생성 중 → 결과(관점·읽는 방법·질문), 다시 만들기 확인 팝업 → 덮어쓰기, 다른 책 갔다 와서 저장된 가이드 조회, 백엔드를 멈춘 상태에서 다시 만들기 → 실패 안내 + 기존 가이드 유지 확인. 횟수 초과·키 없음 화면은 테스트로만 확인(브라우저 미확인)
  - 확인용 데이터가 이 PC DB에 남아 있음: 회원 `w16-153955@booktalk.dev`(2383, 서재에 어린 왕자·데미안, 어린 왕자 노트 1개·재독 가이드 1개. 비밀번호는 세션 임시 폴더에만 있음)
- [x] 마이페이지 W-17 (정보 수정, 활동 내역, prd 4.1)
  - 2026-12-01 완료: BE `member` 패키지에 마이페이지 내 정보(`GET /api/members/me/profile`, 이메일·가입일)·닉네임 변경(`PATCH /api/members/me`)·비밀번호 변경(`PATCH /api/members/me/password`)·내가 쓴 글·내 댓글(`GET /api/members/me/posts`·`/comments`, 페이지 번호 15·30·50). 활동 내역 조회는 `member/repository/MyActivityRepository`(JPQL 문자열 + DTO 생성자 조회라 `post` 클래스를 import하지 않음, `post` 패키지 파일은 안 고침). `auth`의 `@PasswordConfirmed`에 오류 칸 이름(`field`) 속성 추가. DB 스키마·`ErrorCode`·`SecurityConfig` 그대로. api-spec 2장 확정. 테스트 13개 추가(`MyPageControllerTest`) + `SecurityConfigTest`의 "아직 없는 회원 경로" 예시를 `/me/posts` → `/me/unknown`으로(경로가 생겨서), 전체 224개 중 223개 통과·1개는 원래 건너뛰는 실제 카카오 테스트. FE `pages/MyPage.jsx`, `components/mypage/`(닉네임·비밀번호 폼, 활동 내역, 도움말), `api/members.js`, `styles/mypage.css`, `AuthProvider`에 `updateMember`(닉네임을 바꾸면 헤더·로그인 영역 바로 반영). `SimplePages.jsx`의 `MyPage`는 새 파일을 다시 내보내는 한 줄이라 `router.jsx`는 그대로. 빌드·린트 통과, 브라우저에서 닉네임 변경(중복·형식 오류·성공 후 헤더 반영), 비밀번호 변경(빈칸·현재 비밀번호 틀림·확인 불일치·성공 후 새 비밀번호로만 로그인), 활동 내역(17개 글 2페이지·`?page=2`, 내 댓글 탭 `?tab=comments`, 글 링크·뒤로 가기, 참여한 대화방 → `/?scope=MINE`), 빈 상태 확인
  - 확인용 데이터가 이 PC DB에 남아 있음: 회원 `w17-a-649138@booktalk.dev`(닉네임을 `새닉649138`로 바꿈, 비밀번호도 바꿈)·`w17-b-649138@booktalk.dev`, 글 291~307(`W17 확인 글 1~17`), 그 글에 단 댓글 2개. 비밀번호는 세션 안에서만 썼으므로 다시 쓰려면 새로 가입
- [x] 관리자 공지 관리 (api-spec 9장)
  - 2026-12-01 완료: BE `admin` 패키지에 `AdminNoticeService`(작성·수정·삭제, 관리자 행위 로그)·`AdminNoticeRequest`(제목 100자·본문 10,000자·노출 위치 필수, 앞뒤 공백 제거), `AdminController` 맨 끝에 `POST /api/admin/notices`(201)·`PATCH /{noticeId}`(200)·`DELETE /{noticeId}`(204). `notice` 패키지는 `Notice.update`만 덧붙임. 목록·상세는 8장 공개 API를 그대로 씀. 삭제는 실제 삭제(`deleted_at` 없음). DB 스키마·`ErrorCode`·`SecurityConfig` 그대로. api-spec 9장 확정. 테스트 6개 추가(`AdminNoticeControllerTest`), 전체 230개 중 229개 통과·1개는 원래 건너뛰는 실제 카카오 테스트. FE `components/admin/AdminNoticesTab.jsx`(목록·삭제 확인)·`AdminNoticeForm.jsx`(작성·수정 팝업, 칸 오류), `adminFormat.js`에 노출 위치 목록, `api/admin.js` 끝에 공지 함수 3개, `styles/admin.css` 끝에 폼 스타일, `AdminPage.jsx`의 공지 탭 자리를 새 탭으로. 커뮤니티 "공지" 탭(hyunbin `CommunityPage`)은 손대지 않음(5장). 빌드·린트 통과, 브라우저에서 관리자 계정으로 빈칸 오류, 홈 공지 작성 → 홈 위젯·본문 팝업(줄바꿈) 표시, 커뮤니티 전용 공지는 홈 위젯에 안 나옴, 제목·노출 위치 수정 → 위젯 반영, 삭제 확인 → 위젯에서 사라짐 확인
  - 확인용 데이터가 이 PC DB에 남아 있음: 관리자 `ntc-admin-152324@booktalk.dev`(2081, 비밀번호는 세션 임시 폴더에만 있어 다시 쓰려면 `db/03_make_admin.sql`로 새 계정을 관리자로), 공지 92 `[공지관리 확인] 커뮤니티 전용`(COMMUNITY, 합친 뒤 커뮤니티 공지 탭 확인용). 공지 91은 확인 중 삭제함

## 2. 고쳐도 되는 곳과 피할 곳

| 구분 | 경로 |
|---|---|
| 내 영역 (자유롭게) | BE `chat`·`member`·`auth` 패키지와 새 `note`·`report`·`notice`·`admin` 패키지, 그 테스트. FE `pages/HomePage`·`ChatRoomPage`, `chat/`, 새 노트·신고·공지·관리자 화면과 부품, `api/rooms.js`와 새 `api/*.js`, `pages/SimplePages`의 관리자·마이페이지 자리 |
| 상대 영역 (고치지 않음, 넣는 줄만 허용) | BE `book`·`library`·`post` 패키지. FE `BooksPage`·`BookDetailPage`·`ShelfPages`·`CommunityPage`·`PostDetailPage`·`PostWritePage`, `components/shelf/`·`components/community/`, `api/books.js`·`shelves.js`·`posts.js`, `styles/shelf.css`·`community.css` |
| 둘 다 고칠 수 있는 공용 파일 | 3장 규칙대로 **덧붙이기만** |

상대 영역을 꼭 고쳐야 하면 고치지 말고 5장 "합친 뒤 할 일"에 적어 둡니다.

## 3. 공용 파일 규칙

두 PC가 함께 고칠 수밖에 없는 파일입니다. 합칠 때 충돌은 나지만 "양쪽 다 남기기"로 바로 풀리도록 씁니다.

| 파일 | 규칙 |
|---|---|
| `dev/docs/api-spec.md`, `db-design.md`, `architecture.md`, `dev-setup.md`, `wireframe.md`, `개발_적용_가이드.md` | 내 장(4·6·8·9장)만 고칩니다. 변경 이력은 맨 위에 한 줄 추가만. 다른 장의 문장을 다듬거나 순서를 바꾸지 않습니다 |
| `dev/docs/plan.md` | **고치지 않습니다.** 진행은 이 문서에만 적고, plan.md 체크는 합친 뒤에 한 번에 합니다 |
| `ErrorCode`, `SecurityConfig`, `router.jsx`, `routes.js`, `layout.css` | 목록·파일 **맨 끝에 덧붙이기만**. 기존 줄을 옮기거나 정리하지 않습니다 |
| `school/개발기록/README.md` | 목록 맨 끝에 한 줄 추가만 |
| DB 스키마 | **가능하면 바꾸지 않습니다**(⑦은 V1 테이블로 충분하도록 설계됨). 꼭 필요하면 이 PC는 `V10`~`V19`만 씁니다(hyunbin은 `V3`~`V9`). 합친 뒤 두 PC 모두 로컬 DB를 초기화해야 하므로 미리 알립니다(5장) |

## 4. git 규칙 (나눠 하기 기간)

`COMMIT_CONVENTION.md` 11장을 따릅니다. 요약:

- **시작 준비** (한 번): `git fetch origin` → `git switch main` → `git pull` → `git switch sihyeon`(로컬에 없으면 `git switch -c sihyeon origin/sihyeon`) → `git merge origin/main` → `git push origin sihyeon`. 원격 `sihyeon`은 12/1 오전 규칙 실험 때 만든 것이라 최신 `main`을 받아 시작합니다.
- 작업은 `sihyeon` 브랜치에서만 합니다. 항목 하나를 끝내면 커밋하고 **`origin/sihyeon`에 push**합니다. `main`에는 push하지 않습니다.
- 이 기간에 `main`을 받아 오지 않습니다. 상대 진행은 `git log origin/hyunbin`으로 봅니다.

## 5. 합치는 날

**합치는 순서** (두 PC 중 나중에 끝난 쪽이 합침):

1. 두 PC 모두 마지막 커밋을 자기 브랜치에 push하고, 각 계획 문서 0장을 "완료"로 바꿉니다.
2. `git fetch origin` → `git switch main` → `git merge --ff-only origin/main`
3. `git merge --no-ff origin/sihyeon` → `git merge --no-ff origin/hyunbin`. 충돌은 3장 규칙대로 양쪽을 다 남깁니다. 코드에서 같은 줄을 고친 충돌은 멈추고 두 사람이 함께 정합니다.
4. 두 PC 중 하나라도 새 V 파일을 만들었으면 로컬 DB를 `dev/db/01_drop_all_tables.sql`로 비웁니다(데이터가 지워지므로 사용자에게 먼저 알림).
5. `./gradlew test`, `npm run build`·`npm run lint`, 브라우저에서 두 사람 기능을 한 번씩 확인 → `git push origin main`
6. 다른 PC는 `git switch main` → `git pull`.

**합친 뒤 할 일** (두 PC의 결과가 모두 있어야 하는 일):

- [x] 홈 오른쪽에 "구경해 볼 서재" 위젯 넣기 (hyunbin의 부품 + 이 PC의 `HomePage`) (2026-12-03 합친 뒤 연결, PR #14)
- [x] 커뮤니티 "공지" 탭을 공지 API에 연결 (이 PC의 공지 API + hyunbin의 `CommunityPage`) (2026-12-03 합친 뒤 연결, PR #14)
- [x] 글 상세에서 관리자가 글·댓글을 지울 때 관리자 API 부르기 (이 PC의 관리자 API + hyunbin의 `PostDetailPage`) (2026-12-03 합친 뒤 연결, PR #14)
- [ ] architecture.md 4장 "URL 앞부분과 패키지" 표의 `/api/members/me/posts`, `/me/comments` 담당을 `post` → `member`로 고치기(마이페이지에서 `member` 패키지에 둠, 이유는 api-spec 2장. 공용 문서라 나눠 하기 기간에는 고치지 않음)
- [ ] plan.md ⑦·⑧ 체크와 0장을 5단계로 갱신, 이 문서와 plan-hyunbin.md를 "종료"로 표시
- [ ] 생성형 AI "미확정" 정리(재독 가이드 W-16에서 Google Gemini API 무료 등급으로 정함): plan.md의 AI 미확정 해소, prd.md 10장 열린 질문·architecture.md 8장·db-design.md 8장·api-spec.md 11장의 AI·재독 가이드 형식 줄 지우기, api-spec.md 1.4 `429 TOO_MANY_REQUESTS` 설명에 재독 가이드 생성 횟수 초과 더하기(공용 장이라 나눠 하기 기간에는 고치지 않음)

## 변경 이력

- 2026-12-03: 5장 합친 뒤 할 일 중 홈 서재 위젯·커뮤니티 공지 탭·글 상세 관리자 삭제 연결 완료 표시(hyunbin PC, PR #14).
- 2026-12-01: 시간이 남으면 항목 중 재독 가이드 W-16 BE·FE 완료(AI는 Google Gemini API 무료 등급). 1장 항목 모두 끝, 다음은 hyunbin이 끝나면 5장 합치기. 5장 합친 뒤 할 일에 AI 미확정 정리 추가.
- 2026-12-01: 시간이 남으면 항목 중 관리자 공지 관리 BE·FE 완료. 남은 항목은 재독 가이드 W-16(AI 서비스 결정 대기), 다음은 hyunbin이 끝나면 5장 합치기.
- 2026-12-01: 시간이 남으면 항목 중 마이페이지 W-17 BE·FE 완료. 다음은 관리자 공지 관리. 5장 합친 뒤 할 일에 architecture.md 담당 패키지 표 고치기 추가.
- 2026-12-01: S3 관리자 1차 BE·FE 완료. 1장 필수 항목 끝, 다음은 시간이 남으면 항목(마이페이지 W-17).
- 2026-12-01: S2 신고·공지 BE·FE 완료. 다음은 S3.
- 2026-12-01: S1 독서 노트 BE·FE 완료. 다음은 S2.
- 2026-12-01: 시작 준비 완료, S0 실시간 채팅 확인 완료(브라우저 + STOMP 클라이언트 두 회원). 다음은 S1.
- 2026-12-01: 최초 작성(hyunbin PC에서 작성). ⑦을 도메인 단위로 나눠 이 PC는 대화방 마지막 확인과 독서 노트·신고·공지·관리자(S0~S3), 해당 ⑧ 항목, 공용 파일 규칙, 나눠 하기 기간 git 규칙, 합치는 순서 정리(분담은 제안).
