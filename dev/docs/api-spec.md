# 북톡 API 명세서

> 기능·권한의 기준은 [prd.md](prd.md)이고, 화면은 [wireframe.md](wireframe.md), 테이블은 [db-design.md](db-design.md), 예외·JWT·인터셉터 적용 방식은 [개발_적용_가이드.md](개발_적용_가이드.md)를 따릅니다. 이 문서는 그 내용을 **프론트(React)와 백엔드(Spring)가 주고받는 약속**으로 옮긴 것입니다.
> 표시: 확정되지 않은 값은 `(미확정)`, 제가 정한 설계 선택은 `(제안)`입니다. 백엔드·프론트를 만들면서 확정하고 "변경 이력"에 남깁니다.
> 우선순위 칸의 `핵심 / 중요 / 후순위`는 prd.md 8장 구현 우선순위입니다.

## 1. 공통 규칙 (제안)

### 1.1 기본

| 항목 | 규칙 |
|---|---|
| 주소 | 백엔드 `http://localhost:8080`, 모든 REST 경로는 `/api`로 시작. 프론트(Vite)는 `http://localhost:5173` |
| 형식 | 요청·응답 본문은 JSON(`Content-Type: application/json; charset=UTF-8`). 파일 업로드만 `multipart/form-data` |
| 이름 | JSON 필드는 `camelCase`. 상태·종류 값은 DB와 같은 영문 대문자(`OPEN`, `DONE` 등, db-design.md) |
| 시각 | ISO-8601, 한국 시간 기준 오프셋 없이 `2026-11-26T14:03:00`. 날짜만 필요하면 `2026-11-26` |
| 경로 | 자원은 복수 명사(`/rooms`, `/posts`). 내 것은 `/me`(`/members/me`, `/shelves/me`) |
| 상태 코드 | 조회 `200`, 생성 `201`, 본문 없는 성공(삭제·취소) `204`, 오류는 1.4 |

### 1.2 인증 (JWT)

- 로그인하면 `accessToken`을 받고, 이후 요청 헤더에 `Authorization: Bearer {accessToken}`을 붙입니다. 세션은 쓰지 않습니다(개발_적용_가이드.md 8장).
- 표의 **권한** 칸: `누구나`(토큰 없어도 됨, 있으면 회원 기준 값이 더해짐) / `회원`(USER·ADMIN) / `관리자`(ADMIN) / `본인`(회원 + 서비스에서 소유자 확인).
- `누구나` API에 토큰을 붙이면 응답에 회원 기준 값(예: `joined`, `liked`, `mine`)이 채워집니다. 토큰이 없으면 이 값은 `false`입니다. 그래서 프론트는 로그인 뒤 **같은 API를 다시 부르기만** 하면 현재 화면이 회원 기준으로 바뀝니다(prd.md 3장).
- **토큰 방식(2026-11-26, 제안)**: 액세스 토큰 하나만 쓰고 재발급(refresh) 토큰은 두지 않습니다. 유효기간 **12시간**(`expiresIn: 43200`), 서명은 HS256(키는 `.env.local`의 `JWT_SECRET`), 토큰에는 `memberId`와 `role`만 넣습니다. 프론트는 토큰을 `localStorage`에 보관합니다.
  - 이유: 정지·탈퇴가 범위 밖이라 발급한 토큰을 강제로 끊을 일이 거의 없고, 재발급 토큰을 넣으면 저장 테이블·재발급 API·프론트 재시도 처리가 함께 늘어납니다. `localStorage`에 두면 새로고침해도 로그인이 유지됩니다.
  - 단점: XSS로 토큰이 털리면 만료(최대 12시간)까지 막을 수 없습니다. 그래서 React에서 `dangerouslySetInnerHTML`을 쓰지 않습니다(게시글·채팅은 글자로만 표시).
  - 버린 안: 액세스(짧게) + 재발급 토큰(`HttpOnly` 쿠키). 가장 안전하지만 쿠키를 다른 오리진(5173 ↔ 8080)으로 보내는 설정과 재발급 흐름이 추가돼 이 규모에서 비용이 큽니다. 메모리에만 보관하는 안은 새로고침마다 로그아웃돼 버렸습니다.
- 만료되면 `401 LOGIN_REQUIRED`를 받고 프론트가 토큰을 지운 뒤 로그인 안내를 띄웁니다.
- 로그아웃은 서버 호출 없이 프론트가 토큰을 지웁니다(토큰 방식이라 서버에 지울 세션이 없음).

### 1.3 목록과 페이지

화면마다 넘기는 방식이 달라서 응답 모양도 두 가지입니다(prd.md 5장).

| 방식 | 쓰는 곳 | 요청 | 응답 |
|---|---|---|---|
| **무한 스크롤** (Spring `Slice`) | 대화방 목록, 책 검색, 서재 탐색 | `page`(0부터), `size`(기본 20) | `{ "items": [...], "page": 0, "size": 20, "hasNext": true }` |
| **페이지 번호** (Spring `Page`) | 커뮤니티 목록, 마이페이지 활동 내역, 관리자 표, 방명록 | `page`(0부터), `size`(15·30·50) | `{ "items": [...], "page": 0, "size": 15, "totalElements": 132, "totalPages": 9 }` |
| **이전 메시지 이어 불러오기** (커서) | 대화방 메시지 | `before`(이 id보다 오래된 것), `size`(기본 30) | `{ "items": [...], "hasNext": true }` (오래된 순서로 정렬해 돌려줌) |

메시지는 새 메시지가 계속 붙어 페이지 번호가 밀리므로 메시지 id를 기준(커서)으로 이어 불러옵니다.

### 1.4 오류 응답

모든 오류는 전역 예외 처리기(`@RestControllerAdvice`)가 같은 모양으로 돌려줍니다(개발_적용_가이드.md 5장).

```json
{
  "status": 409,
  "code": "DUPLICATE_EMAIL",
  "message": "이미 가입된 이메일입니다.",
  "timestamp": "2026-11-26T14:03:00"
}
```

입력값 검증 실패(`400 INVALID_INPUT`)는 어느 칸이 틀렸는지 `errors`를 더합니다.

```json
{
  "status": 400,
  "code": "INVALID_INPUT",
  "message": "입력값을 확인해 주세요.",
  "timestamp": "2026-11-26T14:03:00",
  "errors": [{ "field": "nickname", "message": "닉네임은 2~20자입니다." }]
}
```

| 상태 | 코드 | 언제 |
|---|---|---|
| 400 | `INVALID_INPUT` | 필수값 누락, 길이·형식 위반 |
| 400 | `INVALID_MAX_MEMBERS` | 최대 인원을 현재 참여자 수보다 작게 변경 |
| 400 | `ISBN13_REQUIRED` | ISBN13이 없는 책을 담기·개설·추천글에 사용 |
| 400 | `SELF_LIKE` | 본인 서재에 좋아요 |
| 400 | `ITEM_LOCKED` | 아직 얻지 못한 아이템을 놓으려 함 |
| 400 | `SLOT_NOT_ALLOWED` | 아이템 종류와 맞지 않는 자리, 지금 단계에 없는 자리, 이미 다른 아이템이 놓인 자리 |
| 401 | `LOGIN_REQUIRED` | 토큰 없음·만료·위조로 회원 API 호출 |
| 401 | `LOGIN_FAILED` | 이메일 또는 비밀번호가 틀림(어느 쪽이 틀렸는지 알려 주지 않음) |
| 403 | `FORBIDDEN` | 권한 없음(일반 회원이 관리자 API, 방장 아닌 사람이 방 설정, 남의 글 수정) |
| 403 | `PRIVATE_SHELF` | 주인·관리자가 아닌 사람이 비공개 서재 조회 |
| 403 | `NOT_PARTICIPANT` | 참여하지 않은 대화방의 메시지 조회·전송 |
| 404 | `NOT_FOUND` | 책·방·글·댓글·서재가 없음(소프트 삭제된 글 포함), 없는 경로 |
| 405 | `METHOD_NOT_ALLOWED` | 경로는 있지만 지원하지 않는 메서드(예: `DELETE /api/auth/login`) |
| 409 | `DUPLICATE_EMAIL`, `DUPLICATE_NICKNAME` | 가입·닉네임 변경 시 중복 |
| 409 | `ROOM_FULL` | 정원이 찬 방에 입장 |
| 409 | `ROOM_CLOSED` | 종료·폐쇄된 방에 입장(처음 입장)·메시지 전송·설정 변경 |
| 409 | `ALREADY_IN_LIBRARY` | 같은 판본을 이미 서재에 담음 |
| 409 | `ALREADY_LIKED` | 이미 추천·좋아요함 |
| 409 | `ALREADY_REPORTED` | 같은 대상을 이미 신고함 |
| 429 | `TOO_MANY_REQUESTS` | 책 검색 호출 제한 초과(3장, 횟수는 제안). 응답 헤더 `Retry-After: 60` |
| 502 | `BOOK_API_ERROR` | 카카오 도서 API 호출 실패 |
| 502 | `AI_API_ERROR` | 재독 가이드 AI 호출 실패 |
| 500 | `INTERNAL_ERROR` | 예상하지 못한 서버 오류(원인은 로그에만 남김) |
| 400 | `FILE_TOO_LARGE` | 표지 이미지가 2MB 초과(5.1 표지 업로드) |
| 400 | `INVALID_FILE_TYPE` | 표지 이미지가 jpg·png·webp가 아니거나 확장자·Content-Type·파일 내용이 서로 다름(5.1) |

### 1.5 책을 보낼 때는 ISBN13만 보냅니다 (제안)

대화방 개설, 서재 담기, 책추천 글 작성처럼 책을 고르는 요청은 **`isbn13`만** 보냅니다. 서버는 그 ISBN으로 우리 DB(`edition`)를 먼저 찾고, 없으면 카카오에 `target=isbn`으로 다시 조회해 작품·판본을 저장합니다(db-design.md 7장 트랜잭션).
이유: 프론트가 보낸 제목·저자를 그대로 믿으면 잘못된 책 정보가 DB에 들어갈 수 있고, 작품 구분값(`work_key`)을 서버 한 곳에서만 만들어야 같은 작품이 갈라지지 않기 때문입니다.

- 구현(2026-11-30): 서버는 `BookService.getOrCreateEdition(isbn13)` 하나로 처리합니다. 요청 DTO의 `isbn13`에는 `@ValidIsbn13`(13자리 숫자, 978·979로 시작, 검사 숫자)을 붙여 틀리면 `400 INVALID_INPUT`(`errors[].field = "isbn13"`), 값이 없으면 `400 ISBN13_REQUIRED`, 카카오에도 그 ISBN13이 없으면 `404 NOT_FOUND`, 카카오 호출 실패는 `502 BOOK_API_ERROR`입니다.

## 2. 인증·회원 (`auth`, `member`)

| 메서드 | 경로 | 권한 | 설명 | 우선순위 |
|---|---|---|---|---|
| GET | `/api/auth/check-email?email=` | 누구나 | 이메일 중복 확인 → `{ "available": true }` | 핵심 |
| GET | `/api/auth/check-nickname?nickname=` | 누구나 | 닉네임 중복 확인 | 핵심 |
| POST | `/api/auth/signup` | 누구나 | 회원가입. 서재도 함께 생성 | 핵심 |
| POST | `/api/auth/login` | 누구나 | 로그인, 토큰 발급 | 핵심 |
| GET | `/api/members/me` | 회원 | 내 정보(오른쪽 내 정보 영역) | 핵심 |
| GET | `/api/members/me/profile` | 회원 | 마이페이지 내 정보(이메일·가입일 포함) | 후순위 |
| PATCH | `/api/members/me` | 회원 | 닉네임 변경 | 후순위 |
| PATCH | `/api/members/me/password` | 회원 | 비밀번호 변경 | 후순위 |
| GET | `/api/members/me/posts?page=&size=` | 회원 | 내가 쓴 글(페이지 번호) | 후순위 |
| GET | `/api/members/me/comments?page=&size=` | 회원 | 내 댓글(페이지 번호) | 후순위 |

**중복 확인** `check-email`·`check-nickname` → `200 { "available": true }`(쓸 수 있으면 `true`). 값에는 가입과 같은 형식 규칙을 적용해, 형식이 틀리면 `available`이 아니라 `400 INVALID_INPUT`과 `errors`(`field`는 `email`·`nickname`)를 줍니다. 형식이 틀린 값에 "사용 가능"이라고 답하지 않기 위해서입니다. 한글 닉네임은 UTF-8로 인코딩해 보냅니다(브라우저 `encodeURIComponent`·axios `params`는 기본이 UTF-8). UTF-8로 풀리지 않는 값도 `400 INVALID_INPUT`입니다.

"참여한 대화방"은 별도 API 없이 `GET /api/rooms?scope=MINE`을 씁니다(prd.md 4.1).

**회원가입** `POST /api/auth/signup` → `201`

```json
// 요청
{ "email": "reader@example.com", "nickname": "책벌레", "password": "********", "passwordConfirm": "********" }
// 응답
{ "memberId": 1, "email": "reader@example.com", "nickname": "책벌레" }
```

- 가입해도 토큰을 주지 않습니다. 프론트는 홈으로 이동해 "로그인해 주세요" 안내를 띄웁니다(prd.md 5장).
- 비밀번호 확인이 다르면 `errors`에 `{ "field": "passwordConfirm", "message": "비밀번호가 일치하지 않습니다." }`가 들어갑니다. 이미 있는 이메일·닉네임이면 `409 DUPLICATE_EMAIL`·`DUPLICATE_NICKNAME`(동시에 같은 값으로 가입해 DB 유니크 키에 걸린 경우도 같음).
- **입력 규칙(2026-11-26, 제안)**: 이메일은 이메일 형식·100자 이하. 비밀번호는 8~20자, 영문과 숫자를 각각 1자 이상 포함(특수문자는 허용, 필수 아님). 닉네임은 2~12자, 한글·영문·숫자만(공백·특수문자 불가). 어기면 `400 INVALID_INPUT`과 `errors`. 닉네임 12자는 대화방 말풍선·카드에서 한 줄에 들어가는 길이로 잡았습니다(DB 칼럼은 20자로 여유). 실제 정규식(2026-11-30 구현, `SignupRules`): 닉네임 `^[가-힣A-Za-z0-9]{2,12}$`(완성형 한글만, `ㄱ`·`ㅏ` 같은 자모 단독은 불가), 비밀번호 `^(?=.*[A-Za-z])(?=.*\d)\S{8,20}$`(공백 불가). 프론트 입력 검증도 이 규칙과 맞춥니다.

**로그인** `POST /api/auth/login` → `200`

```json
// 요청
{ "email": "reader@example.com", "password": "********" }
// 응답
{ "accessToken": "eyJhbGciOi...", "tokenType": "Bearer", "expiresIn": 43200,
  "member": { "memberId": 1, "nickname": "책벌레", "role": "USER" } }
```

`role`이 `ADMIN`이면 프론트가 내 정보 영역에 "관리자 페이지" 버튼을 보여 줍니다. `expiresIn`은 초 단위(12시간, 1.2).

**내 정보** `GET /api/members/me` → `200`: `{ "memberId": 1, "nickname": "책벌레", "role": "USER" }`. 로그인 응답의 `member`와 **같은 DTO**를 씁니다(이름이 어긋나지 않게). 프론트는 새로고침 후 이 값으로 저장된 닉네임·권한을 맞추므로 이름을 바꾸지 않습니다(dev-setup.md 5.1).
- `role`은 토큰이 아니라 **DB에서 읽습니다.** 관리자로 바꾼 직후에도 내 정보에는 `ADMIN`이 보입니다. 다만 관리자 API(`/api/admin/**`) 통과는 토큰의 `role`로 판정하므로 다시 로그인해야 합니다(`db/03_make_admin.sql` 안내와 같음).
- 토큰은 맞지만 회원이 DB에 없으면(DB를 초기화한 뒤 남은 토큰 등) `404`가 아니라 **`401 LOGIN_REQUIRED`** 입니다. 프론트는 `401`에서만 토큰을 지우므로, `404`면 없는 회원으로 로그인된 상태가 남기 때문입니다.
- 이메일·가입일은 넣지 않습니다. 쓰는 화면이 마이페이지(W-17)뿐이라 마이페이지용 `GET /api/members/me/profile`을 따로 둡니다(2026-12-01 확정, 아래). 이 DTO는 로그인 응답의 `member`이기도 해서, 여기에 이메일을 넣으면 로그인할 때마다 이메일이 브라우저 저장소에 실리기 때문입니다.

**마이페이지 W-17 (2026-12-01 구현에 맞춰 확정, sihyeon PC)**

**마이페이지 내 정보** `GET /api/members/me/profile` → `200`

```json
{ "memberId": 1, "email": "reader@example.com", "nickname": "책벌레", "role": "USER", "createdAt": "2026-11-30T10:12:00" }
```

**닉네임 변경** `PATCH /api/members/me` → `200`: 요청 `{ "nickname": "새닉네임" }`, 응답은 내 정보와 같은 `{ "memberId", "nickname", "role" }`(프론트가 저장된 닉네임을 바로 맞춤).
- 규칙은 가입과 같습니다(2~12자, 한글·영문·숫자). 틀리면 `400 INVALID_INPUT`(`errors[].field = "nickname"`).
- **지금 닉네임과 같으면 `200`으로 그대로 돌려줍니다**(내 닉네임을 중복으로 보지 않음). 다른 회원이 쓰고 있으면 `409 DUPLICATE_NICKNAME`(동시에 같은 값으로 바꿔 유니크 키에 걸린 경우도 같음).
- 중복 확인 API(`check-nickname`)를 따로 부르지 않아도 됩니다. 변경 요청에서 서버가 다시 보므로, 화면은 "닉네임 변경" 버튼 하나로 처리합니다.
- 토큰에는 닉네임이 없어 다시 로그인하지 않아도 됩니다.

**비밀번호 변경** `PATCH /api/members/me/password` → `204`: `{ "currentPassword", "newPassword", "newPasswordConfirm" }`.
- 새 비밀번호 규칙은 가입과 같습니다. 틀리면 `400 INVALID_INPUT`(`errors[].field = "newPassword"`), 확인이 다르면 `errors[].field = "newPasswordConfirm"`, 빈칸은 그 칸 이름으로 `필수 입력입니다.`
- 현재 비밀번호가 틀리면 `400 INVALID_INPUT`이고 `errors` 없이 `message`가 `현재 비밀번호가 올바르지 않습니다.`입니다. 프론트는 `errors`가 없는 `INVALID_INPUT`을 현재 비밀번호 칸에 붙입니다(오류 코드를 새로 만들지 않음).
- 바꿔도 발급한 토큰은 그대로 쓸 수 있습니다(재발급·강제 로그아웃 없음, 1.2).

**내가 쓴 글** `GET /api/members/me/posts?page=&size=` → `200` 페이지 번호 방식(1.3). `size`는 `15`·`30`·`50`(기본 15, 다른 값은 `400`), `page`는 0~100000.

```json
{ "items": [{ "postId": 12, "category": "GENERAL", "title": "글 제목", "commentCount": 3, "likeCount": 1, "viewCount": 20,
              "createdAt": "2026-12-01T14:03:00" }],
  "page": 0, "size": 15, "totalElements": 1, "totalPages": 1 }
```

**내 댓글** `GET /api/members/me/comments?page=&size=` → `200` 같은 방식. 한 줄은 `{ "commentId", "postId", "postTitle", "content", "createdAt" }`(글 상세로 가도록 글 id·제목을 함께 줌).
- 둘 다 최신순(id 내림차순)이고 **삭제된 글, 삭제된 댓글, 삭제된 글에 단 댓글은 빠집니다**(눌러도 없는 글이 되는 줄을 보여 주지 않음).
- 담당 패키지: 조회는 `member` 패키지(`MyActivityRepository`)에 둡니다. 의존 방향이 `post → member`라서 `member`는 `post` 클래스를 import하지 않고 JPQL 문자열과 DTO 생성자 조회로만 읽습니다(`category`가 enum이 아니라 문자열인 이유). architecture.md 4장 대응표는 `post`로 적혀 있어 합친 뒤 고칩니다.

## 3. 책 (`book`)

| 메서드 | 경로 | 권한 | 설명 | 우선순위 |
|---|---|---|---|---|
| GET | `/api/books/search?query=&target=&sort=&page=&size=` | 누구나 | 카카오 도서 검색 중계(무한 스크롤). 호출 제한 인터셉터 적용 | 핵심 |
| GET | `/api/books/{isbn13}` | 누구나 | 책 상세. DB에 있으면 DB에서, 없으면 카카오에서 | 핵심 |
| GET | `/api/works/{workId}/rooms?page=&size=` | 누구나 | 이 작품의 대화방 카드(진행 중인 방) | 핵심 |
| GET | `/api/works/{workId}/posts?page=&size=` | 누구나 | 이 작품의 추천글 | 중요 |
| GET | `/api/works/most-talked?size=10` | 누구나 | "책" 메뉴 첫 화면: 지금 대화가 많은 책 | 중요 |
| GET | `/api/works/most-read?size=10` | 누구나 | "책" 메뉴 첫 화면: 회원들이 많이 완독한 책 | 중요 |

- 검색 요청 값은 카카오와 같습니다: `target` = `title`/`isbn`/`publisher`/`person`(생략하면 전체), `sort` = `accuracy`(기본)/`latest`, `size` 1~50(기본 20). `page`는 우리 규칙대로 0부터 받고(0~49, 카카오 최대 50페이지) 서버가 카카오의 1부터로 바꿉니다. `query`는 앞뒤 공백을 빼고 1~100자입니다. 이 범위를 벗어나면 `400 INVALID_INPUT`이고 `errors[].field`가 `query`·`target`·`sort`·`page`·`size` 중 하나입니다.
- 응답은 무한 스크롤 모양(1.3)이고 `hasNext`는 카카오 `meta.is_end`의 반대입니다. 전체 개수는 보내지 않습니다.
- 같은 검색(검색어·대상·정렬·페이지·크기가 모두 같음)은 서버 메모리에 **10분** 캐시합니다(제안, prd.md 4.2). ISBN13 조회(책 상세·판본 저장)도 10분 캐시하며 "없음" 결과도 캐시합니다. 실패는 캐시하지 않습니다.
- **호출 제한(제안, 2026-11-30)**: 비회원은 접속 IP당 **1분 30회·하루 500회**, 회원은 계정당 **1분 60회·하루 1,000회**. 넘으면 `429 TOO_MANY_REQUESTS` + `Retry-After: 60`. 검색 API에만 걸리고 상세에는 걸리지 않습니다. 캐시로 응답한 검색과 400이 나는 검색도 횟수에 들어갑니다(인터셉터가 먼저 셈). 근거는 개발_적용_가이드.md 4장.

**검색 결과의 한 항목**

```json
{
  "isbn13": "9788932917245",
  "title": "어린 왕자",
  "authors": ["앙투안 드 생텍쥐페리"],
  "translators": ["김화영"],
  "publisher": "문학동네",
  "publishedDate": "2007-10-25",
  "thumbnailUrl": "https://search1.kakaocdn.net/...",
  "description": "앞부분 요약 250자 안팎...",
  "selectable": true,
  "inMyShelf": false
}
```

- `isbn13`이 없는 책은 `null`이고 `selectable: false`입니다. 카카오가 ISBN이 아닌 13자리 코드(서점 내부 코드·상품 바코드·전자책 코드)만 준 책도 `null`입니다(db-design.md 4장 edition). 프론트는 "담을 수 없는 책"으로 표시합니다(prd.md 4.4 책 추가 팝업).
- 값이 없는 칸(`publisher`, `publishedDate`, `thumbnailUrl`, `description`)은 `null`, 저자·번역자가 없으면 `[]`입니다.
- `inMyShelf`는 토큰이 있을 때만 계산합니다(내 서재에 이미 담은 판본이면 `true`). 비회원은 항상 `false`입니다(2026-11-30 ⑤ 서재에서 연결).

**책 상세** `GET /api/books/{isbn13}`

```json
{
  "isbn13": "9788932917245", "title": "어린 왕자", "authors": ["앙투안 드 생텍쥐페리"], "translators": ["김화영"],
  "publisher": "문학동네", "publishedDate": "2007-10-25",
  "thumbnailUrl": "https://...", "description": "...", "price": 9000, "salePrice": 8100,
  "workId": 12,
  "readerCount": 5,
  "inMyShelf": false
}
```

**이 작품의 대화방** `GET /api/works/{workId}/rooms?page=&size=` → `200` 무한 스크롤(1.3), 항목은 대화방 카드(4.1) (2026-12-01 구현)
- 진행 중(`OPEN`)인 방만, 정렬은 대화방 탐색의 인기순과 같습니다(최근 24시간 일반 메시지 수, 같으면 최근 메시지 시각, 그다음 방 id). 책 상세에서 지금 대화가 활발한 방부터 보여 주기 위해서입니다(제안).
- `page` 0 이상, `size` 1~50(기본 20). 우리 DB에 없는 작품이면 `404 NOT_FOUND`입니다(프론트는 `workId`가 `null`이면 부르지 않음). 토큰이 있으면 카드의 `joined`·`owner`가 채워집니다.

**이 작품의 추천글** `GET /api/works/{workId}/posts?page=&size=` → `200` 무한 스크롤(1.3), 항목은 커뮤니티 목록 한 항목(7장)과 같음 (2026-12-01 H3 구현)
- 그 작품(어느 판본이든)에 연결된 **책추천** 글만, 삭제한 글은 빼고 **최신순**(같으면 `postId`가 큰 글 먼저)입니다. 일반 글은 작품이 없어 나오지 않습니다. 한 책의 글은 많지 않아 추천 수보다 새 글을 먼저 보여 주는 쪽을 골랐습니다(제안).
- `page` 0 이상, `size` 1~50(기본 20). 책 상세 화면은 5개씩 부르고 "추천글 더 보기"로 잇습니다. 우리 DB에 없는 작품이면 `404 NOT_FOUND`이고, 프론트는 `workId`가 `null`이면 부르지 않고 빈 상태를 보여 줍니다.
- 경로는 `/api/works`로 시작하지만 게시글 데이터이므로 `post` 패키지(`WorkPostController`)가 맡습니다(architecture.md 4.1).

**"책" 메뉴 첫 화면 목록** `GET /api/works/most-talked`, `GET /api/works/most-read` → `200` (prd.md 4.2) (2026-12-01 구현)

```json
[
  { "workId": 12, "isbn13": "9788932917245", "title": "어린 왕자", "author": "앙투안 드 생텍쥐페리",
    "thumbnailUrl": "https://...", "count": 128 }
]
```

- 페이지 없이 배열 하나(최대 `size`, 기본 10)입니다. `size`는 1~20이고 벗어나면 `400 INVALID_INPUT`(`errors[].field = "size"`)입니다. 우리 DB에 저장된 작품만 나오고 카카오는 부르지 않습니다. 비어 있으면 `[]`이고 프론트는 그 줄을 숨기며, 둘 다 비면 검색 안내·예시 검색어를 보여 줍니다.
- `count`: `most-talked`는 최근 24시간 일반(`TALK`) 메시지 수로, 그 작품의 모든 방(진행 중·종료 포함)을 합칩니다. 같으면 그 메시지들 가운데 가장 최근 시각순, 그다음 `workId` 최신순입니다. `most-read`는 한 번 이상 완독한 회원 수(서재 단위로 중복 제거, 같은 회원이 두 판본을 완독해도 1명, 책 상세 `readerCount`와 같은 값)이고 같으면 `workId` 최신순입니다. 0인 작품은 빼고 보냅니다.
- `title`·`author`는 작품의 값(처음 저장된 판본의 제목·첫 저자)이고, `isbn13`·`thumbnailUrl`은 그 작품의 **대표 판본**입니다. 대표 판본은 가장 먼저 저장된 판본(`edition.id`가 가장 작은 것)이고, 카드를 누르면 이 `isbn13`으로 책 상세를 엽니다. 표지가 없으면 `thumbnailUrl`은 `null`입니다.
- 같은 화면을 짧은 시간에 여러 번 불러도 되도록 결과를 서버 메모리에 1분 캐시합니다. 그래서 새 대화·완독이 목록에 반영되기까지 최대 1분 걸립니다.
- 두 목록은 `book` 패키지의 읽기 전용 집계 쿼리로 만듭니다. 대화방·서재 테이블을 SQL로 읽기만 하고 `chat`·`library` 코드는 부르지 않습니다(기존 의존 방향 `chat`·`library` → `book` 유지).

- 아직 우리 DB에 저장되지 않은 책은 `workId`가 `null`이고 `readerCount`는 0입니다. 이때 프론트는 대화방·추천글 목록을 부르지 않고 빈 상태("첫 대화방을 만들어 보세요")를 보여 줍니다.
- **책 상세는 저장하지 않습니다.** 저장은 책을 고른 시점(1.5)에만 합니다. 저장된 판본이면 DB 값으로 답하고 카카오를 부르지 않습니다.
- 오류: `isbn13` 형식이 틀리면(13자리 숫자, 978·979, 검사 숫자) `400 INVALID_INPUT`(`errors[].field = "isbn13"`), DB에도 카카오에도 없으면 `404 NOT_FOUND`, 카카오 호출 실패는 `502 BOOK_API_ERROR`.
- `translators`를 더했습니다(2026-11-30, 같은 작품의 번역본을 구분하는 값). 값이 없는 칸은 `null`, 판매하지 않는 책의 `salePrice`는 `null`입니다.
- `readerCount`는 그 작품(어느 판본이든)을 한 번 이상 완독한 회원 수이고 비회원에게도 같은 값입니다(db-design.md 6장). `inMyShelf`는 **이 판본**을 내 서재에 담았는지이며 비회원은 `false`입니다(2026-11-30 ⑤ 서재에서 연결).

## 4. 대화방 (`chat`)

### 4.1 REST

| 메서드 | 경로 | 권한 | 설명 | 우선순위 |
|---|---|---|---|---|
| GET | `/api/rooms?scope=&sort=&keyword=&page=&size=` | 누구나 (`MINE`은 회원) | 홈 대화방 목록(무한 스크롤) | 핵심 |
| GET | `/api/rooms/{roomId}` | 누구나 | 대화방 카드 정보 1건(겉 정보) | 핵심 |
| POST | `/api/rooms` | 회원 | 대화방 개설. 만든 사람은 바로 입장해 방장이 됨 | 핵심 |
| POST | `/api/rooms/{roomId}/join` | 회원 | 입장(참여자 등록). 이미 참여 중이면 그대로 `200` | 핵심 |
| POST | `/api/rooms/{roomId}/leave` | 회원(참여자) | 나가기. 방장이면 자동 위임, 남은 사람이 없으면 종료 | 핵심 |
| GET | `/api/rooms/{roomId}/messages?before=&size=` | 회원(참여자·관리자) | 메시지 불러오기(커서) | 핵심 |
| GET | `/api/rooms/{roomId}/participants` | 회원(참여자·관리자) | 참여자 목록(오른쪽 영역) | 중요 |
| PATCH | `/api/rooms/{roomId}` | 방장 | 방 설정 변경(제목·태그·최대 인원) | 중요 |
| POST | `/api/rooms/{roomId}/end` | 방장 | 방 종료 | 중요 |

**목록 요청 값**

| 값 | 선택지 | 기본 |
|---|---|---|
| `scope` | `EXPLORE`(대화방 탐색) / `MINE`(내 대화방) | `EXPLORE` |
| `sort` | `EXPLORE`일 때 `POPULAR`(최근 24시간 메시지 수) / `LATEST`(개설순). `MINE`일 때 `RECENT_MESSAGE` / `JOINED` | `POPULAR` / `RECENT_MESSAGE` |
| `keyword` | 방 제목·태그·작품 제목에서 찾음(지금 고른 범위 안에서, 부분 일치, 50자 이하). `%`·`_`는 글자 그대로 찾음 | 없음 |
| `page`, `size` | `page` 0 이상, `size` 1~50 | `0`, `20` |

- `EXPLORE`는 `OPEN` 방만 보여 줍니다. `MINE`은 종료·폐쇄된 방도 포함하고 프론트가 흐리게 표시합니다(prd.md 4.3).
- 비회원이 `scope=MINE`을 부르면 `401 LOGIN_REQUIRED`.
- 범위와 맞지 않는 정렬(예: `scope=EXPLORE&sort=JOINED`)은 `400 INVALID_INPUT`. 허용값 밖의 `scope`·`sort`, 범위를 벗어난 `page`·`size`·`keyword`는 `400 INVALID_INPUT` + `errors[].field`(2026-12-01 구현).
- 정렬 값이 같으면 방 id 내림차순으로 순서를 고정합니다(페이지 사이에서 방이 겹치거나 빠지지 않게). `MINE`의 `RECENT_MESSAGE`는 메시지가 없는 방을 내가 들어온 시각으로 줄 세우고, `JOINED`는 최근에 들어온 방부터입니다(2026-12-01, 제안).
- 홈 오른쪽 "내 대화방" 위젯은 `scope=MINE&size=3`(개수 미확정)으로 부릅니다.

**대화방 카드** (목록의 한 항목, `GET /api/rooms/{roomId}`도 같은 모양)

```json
{
  "roomId": 7,
  "title": "어린 왕자 다시 읽는 사람",
  "tags": ["재독", "고전"],
  "status": "OPEN",
  "book": { "workId": 12, "isbn13": "9788932917245", "title": "어린 왕자", "author": "앙투안 드 생텍쥐페리", "thumbnailUrl": "https://..." },
  "participantCount": 4,
  "maxMembers": 30,
  "messageCount": 128,
  "lastMessage": { "nickname": "책벌레", "content": "여우 장면이 제일 좋았어요", "createdAt": "2026-11-26T13:58:00" },
  "createdAt": "2026-11-25T20:00:00",
  "joined": false,
  "owner": false
}
```

- 최근 메시지는 시스템 메시지를 빼고 한 건만 보여 주며 비회원에게도 보입니다(prd.md 4.3).
- `joined`(참여 중 표시), `owner`(방장 여부)는 토큰이 있을 때만 계산합니다.

**대화방 개설** `POST /api/rooms` → `201`

```json
// 요청
{ "isbn13": "9788932917245", "title": "어린 왕자 다시 읽는 사람", "tags": ["재독", "고전"], "maxMembers": 30 }
// 응답: 대화방 카드와 같은 모양 (joined: true, owner: true)
```

- **입력 규칙(2026-12-01, 제안)**: 제목은 앞뒤 공백을 빼고 1~30자. 태그는 최대 3개, 각 1~10자, 공백·`#` 불가(맨 앞 `#` 하나는 서버가 떼어 냄), 같은 태그는 한 번만 저장. 최대 인원 2~100명, 생략하면 30. 어기면 `400 INVALID_INPUT` + `errors`(`title`, `tags`, `tags[0]`, `maxMembers`). 제목 30자는 카드 두 줄에 들어가는 길이로 잡았습니다(DB 칼럼 50자).
- 책 오류는 1.5와 같습니다: `isbn13`이 없으면 `400 ISBN13_REQUIRED`, 형식이 틀리면 `400 INVALID_INPUT`, 카카오에 없으면 `404`, 카카오 실패는 `502 BOOK_API_ERROR`.
- 개설하면 "OO 님이 대화방을 만들었습니다" 시스템 메시지가 남습니다.

**입장** `POST /api/rooms/{roomId}/join` → `200`: 대화방 카드를 돌려줍니다.
- 정원이 찼으면 `409 ROOM_FULL`. 종료·폐쇄된 방은 **참여 중인 사람(나가기를 누르지 않은 사람)만** 들어가 지난 메시지를 읽을 수 있고, 그 밖의 사람(나갔던 사람 포함)이 들어오려 하면 `409 ROOM_CLOSED`(2026-12-01 확정). 없는 방은 `404`.
- 이미 참여 중이면 아무것도 바꾸지 않고 `200`과 카드를 돌려줍니다(시스템 메시지도 남기지 않음). 나갔다가 다시 들어오면 같은 참여 기록을 다시 쓰고 "OO 님이 들어왔습니다"를 남깁니다.
- 정원 확인과 참여자 추가 사이에 다른 입장이 끼지 않도록 방 행을 잠급니다(개발_적용_가이드.md 6장).

**나가기** `POST /api/rooms/{roomId}/leave` → `204`
- 참여 중이 아니면 `403 NOT_PARTICIPANT`, 없는 방은 `404`.
- 진행 중인 방: "OO 님이 나갔습니다"를 남기고, 방장이면 남은 참여자 중 가장 먼저 들어온 사람에게 넘기며 "OO 님이 방장이 되었습니다"를 남깁니다. 남은 사람이 없으면 방이 `ENDED`가 되고 "참여자가 없어 대화방이 종료되었습니다"를 남깁니다.
- 이미 종료·폐쇄된 방에서 나가면 내 대화방에서 빠지기만 하고 알림·위임은 하지 않습니다(2026-12-01).
- 입장 후 프론트는 ① STOMP로 `/topic/rooms/{roomId}`와 `/user/queue/errors`를 구독하고 ② `GET /messages`로 최근 메시지를 불러옵니다(4.2). **구독을 먼저 합니다.** 반대로 하면 두 호출 사이에 온 메시지를 놓칩니다. 두 쪽에서 같은 메시지가 올 수 있으므로 `messageId`로 중복을 걸러 합칩니다(2026-12-01 순서 바로잡음).

**메시지 한 건**

```json
{ "messageId": 5021, "type": "TALK", "sender": { "memberId": 1, "nickname": "책벌레" }, "content": "여우 장면이 제일 좋았어요", "createdAt": "2026-11-26T13:58:00" }
```

시스템 메시지는 `"type": "SYSTEM"`, `"sender": null`입니다(예: "책벌레 님이 방장이 되었습니다").

**메시지 불러오기** `GET /api/rooms/{roomId}/messages?before=&size=` → `200` 커서 모양(1.3) (2026-12-01 구현)
- `before`를 생략하면 가장 최근부터, 주면 그 id보다 오래된 메시지를 `size`건(1~100, 기본 30) 오래된 순서로 돌려줍니다. 화면을 위로 올리면 받은 목록 첫 항목의 `messageId`를 `before`로 다시 부릅니다. 시스템 메시지도 함께 옵니다.
- **참여 중인 사람과 관리자만** 읽습니다. 종료·폐쇄된 방도 참여 중이면 읽습니다. 그 밖의 회원(나간 사람 포함)은 `403 NOT_PARTICIPANT`, 없는 방은 `404`, 비회원은 `401`. 관리자 여부는 토큰이 아니라 DB의 권한으로 봅니다(2장 내 정보와 같은 기준).

**참여자 목록** `GET /api/rooms/{roomId}/participants` → `200` (2026-12-01 구현, 응답 모양은 제안)

```json
[ { "memberId": 3, "nickname": "책벌레", "owner": true, "joinedAt": "2026-11-26T13:00:00" },
  { "memberId": 8, "nickname": "여우", "owner": false, "joinedAt": "2026-11-26T13:40:00" } ]
```

- 나가기를 누르지 않은 참여자만, 방장을 맨 앞에 두고 나머지는 들어온 순서입니다. `joinedAt`은 마지막 입장 시각입니다. 권한·오류는 메시지 불러오기와 같습니다.

**방 설정 변경** `PATCH /api/rooms/{roomId}` → `200`: `{ "title", "tags", "maxMembers" }` 중 바꿀 값만 보냅니다. 최대 인원이 현재 참여자 수보다 작으면 `400 INVALID_MAX_MEMBERS`, 방장이 아니면 `403 FORBIDDEN`.
- 응답은 바뀐 대화방 카드입니다. 보내지 않은(`null`) 값은 그대로 두고, `tags`를 보내면 통째로 바꿉니다(빈 배열이면 모두 지움). 값 규칙은 개설과 같습니다(제목 1~30자, 태그 3개·10자, 인원 2~100).
- 종료·폐쇄된 방은 `409 ROOM_CLOSED`. 바뀐 값이 있으면 "방장이 방 설정을 바꿨습니다" 시스템 메시지(`event: ROOM_UPDATED`)를 남깁니다. 아무 값도 보내지 않으면 바꾸지 않고 카드만 돌려줍니다(2026-12-01 구현).
- 입장과 같은 방 행 잠금을 걸어, 인원을 줄이는 사이에 입장이 끼어 참여자 수가 최대 인원을 넘지 않게 합니다.

**방 종료** `POST /api/rooms/{roomId}/end` → `204` (방장)
- 방이 `ENDED`가 되고 "방장이 대화방을 종료했습니다"(`event: ROOM_ENDED`)를 남깁니다. 참여자는 그대로 남아 지난 메시지를 읽을 수 있고, 새로 들어올 수는 없습니다(4.1 입장). 방장이 아니면 `403 FORBIDDEN`, 이미 종료·폐쇄된 방은 `409 ROOM_CLOSED`.

### 4.2 실시간 채팅 (WebSocket + STOMP)

| 구분 | 주소 | 설명 |
|---|---|---|
| 연결 | `ws://localhost:8080/ws` | 연결(`CONNECT`) 헤더에 `Authorization: Bearer {accessToken}`. 토큰이 없거나 틀리면 연결 거부(`ChannelInterceptor`, 개발_적용_가이드.md 8장) |
| 구독 | `/topic/rooms/{roomId}` | 그 방의 새 메시지(일반·시스템)를 받음. 참여 중(나가기를 누르지 않음)이 아니면 구독 거부 |
| 보내기 | `/app/rooms/{roomId}/messages` | 본문 `{ "content": "..." }`(`content-type: application/json`). 서버가 저장하고 커밋한 뒤 위 구독 주소로 메시지 한 건을 보냄. **보낸 사람도 같은 구독으로 받으므로** 프론트는 받은 것만 화면에 그림 |
| 오류 | `/user/queue/errors` | 보내기 실패 시 1.4 오류 모양으로 보낸 사람에게만 보냄 |

**구독 주소로 오는 한 건** (2026-12-01 구현): 4.1 메시지 모양에 `event`가 더해집니다. 일반 메시지와 개설 메시지는 `"event": null`입니다.

```json
{ "messageId": 5021, "type": "SYSTEM", "sender": null, "content": "여우 님이 들어왔습니다.", "createdAt": "2026-11-26T13:58:00.123456", "event": "JOIN" }
```

**보내기 오류** (`/user/queue/errors`): 내용이 비었거나 1,000자 초과, 본문이 JSON이 아님 → `400 INVALID_INPUT` / 참여 중이 아님 → `403 NOT_PARTICIPANT` / 종료·폐쇄된 방 → `409 ROOM_CLOSED` / 없는 방 → `404 NOT_FOUND`. 연결은 유지됩니다.

**연결·구독 거부** (ERROR 프레임, 2026-12-01 구현): 인터셉터가 거부하면 STOMP `ERROR` 프레임이 오고 연결이 닫힙니다(STOMP 규칙). `message` 헤더는 오류 코드, 본문은 1.4 오류 JSON입니다. 프론트는 코드를 보고 안내한 뒤 다시 연결합니다.

| 상황 | `message` 헤더 |
|---|---|
| `CONNECT`에 토큰이 없거나 만료·위조 | `LOGIN_REQUIRED` |
| 참여하지 않은 방을 구독 | `NOT_PARTICIPANT` |
| 허용되지 않은 주소를 구독(위 두 주소 말고 모두, 예: `/queue/...` 직접) 또는 `/app/**`이 아닌 곳으로 보내기(예: `/topic`으로 직접) | `FORBIDDEN` |

- 클라이언트가 `/topic`으로 직접 보내면 서버 확인(참여자·방 상태·저장) 없이 퍼지므로 보내기는 `/app/**`만 받습니다. 구독 허용 목록은 주소 전체로 비교합니다(다른 사람의 오류 큐 `/queue/errors-user{세션}`을 직접 구독하지 못하게).
- 하트비트는 서버·프론트 모두 10초 간격으로 켭니다(2026-12-03, `heart-beat: 10000,10000`). 조용한 연결을 Cloudflare 터널이 약 2분 뒤 끊기 때문입니다(deploy.md 4.6). 그래도 연결이 끊기면 프론트가 다시 연결하고 `GET /messages`로 빈 구간을 채웁니다.
- 한 연결이 몇 ms 안에 연달아 보낸 메시지는 처리 순서가 바뀔 수 있습니다(받는 쪽 순서 보장을 켜지 않은 이유는 개발_적용_가이드.md 8장). 화면 순서는 `messageId` 순서로 맞춥니다.

- 입장·나가기·방장 위임·방 설정 변경·종료 같은 사건은 REST로 처리하고, 서버가 결과를 시스템 메시지로 같은 구독 주소에 보냅니다. 그래서 방 안의 모든 사람 화면이 함께 바뀝니다.
- 참여자 수·방 상태가 바뀌는 사건은 메시지에 `"event": "JOIN" | "LEAVE" | "OWNER_CHANGED" | "ROOM_UPDATED" | "ROOM_ENDED" | "ROOM_CLOSED"`를 붙여, 프론트가 참여자 목록·방 정보를 다시 불러올지 판단합니다(2026-12-01 구현, `ROOM_CLOSED`는 관리자 폐쇄를 만들 때 붙음).
- 메시지 길이 상한은 DB 칼럼 기준 1,000자입니다.
- **SockJS는 쓰지 않습니다(2026-12-01).** 순수 WebSocket(`ws://localhost:8080/ws`)에 STOMP를 올리고, 프론트는 `@stomp/stompjs`의 `Client`(`brokerURL`)로 연결합니다. 이유: 대상이 최신 브라우저이고 같은 PC·같은 망에서 시연해 WebSocket을 막는 프록시가 없습니다. SockJS를 넣으면 대체 전송(긴 폴링 등)용 경로(`/ws/info`, `/ws/**/xhr` 등)가 함께 열려 보안·CORS 설정과 디버깅할 곳이 늘어납니다. 대가: WebSocket이 막힌 망이나 아주 오래된 브라우저에서는 채팅이 연결되지 않습니다. 그런 환경에 배포하게 되면 서버의 엔드포인트에 `.withSockJS()`를, 프론트에 `webSocketFactory`를 더하면 됩니다(REST·STOMP 경로는 그대로).

## 5. 서재 (`library`)

### 5.1 내 서재

| 메서드 | 경로 | 권한 | 설명 | 우선순위 |
|---|---|---|---|---|
| GET | `/api/shelves/me` | 회원 | 내 서재 정보(공개 여부, 요약 통계) | 중요 |
| PATCH | `/api/shelves/me` | 회원 | 공개 설정·꾸미기 변경 `{ "isPublic": true, "theme": "..." }` | 중요 / 꾸미기는 후순위 |
| GET | `/api/shelves/me/books` | 회원 | 책장의 책 전부(`sortOrder` 순, 페이지 없음) | 중요 |
| POST | `/api/shelves/me/books` | 회원 | 책 담기(맨 끝에 꽂힘) | 중요 |
| POST | `/api/shelves/me/books/photo` | 회원 | 사진으로 책 등록(`multipart/form-data`: `file`, `title`, `author`, `readStatus`). 아래 "사진으로 책 등록" | 후순위 |
| PATCH | `/api/shelves/me/books/{shelfBookId}` | 본인 | 읽기 상태·한줄평·표지 변경 | 중요 |
| POST | `/api/shelves/me/books/{shelfBookId}/finish` | 본인 | 완독(+1회). 회독 수·최근 완독일·완독 이력. 응답에 단계·아이템 해금 결과(`unlocked`) | 중요 |
| PUT | `/api/shelves/me/books/order` | 회원 | 책 순서 저장 `{ "shelfBookIds": [5, 2, 9, ...] }` | 중요 |
| DELETE | `/api/shelves/me/books/{shelfBookId}` | 본인 | 서재에서 빼기(완독 이력도 삭제) | 중요 |
| POST | `/api/shelves/me/books/{shelfBookId}/cover` | 본인 | 표지 이미지 업로드(`multipart/form-data`, `file`) | 후순위 |
| GET | `/api/shelves/me/items` | 회원 | 아이템 전체(잠긴 것 포함)와 내가 얻은 것·놓은 곳 | 후순위 |
| PUT | `/api/shelves/me/items/{itemId}/placement` | 회원 | 아이템 놓기·옮기기 `{ "surface": "FLOOR", "x": 1.25, "y": 0, "z": -1.5, "rotation": 45 }`, 보관함으로 `{ "surface": null }` (자유 배치, shelf-3d.md 6.2) | 후순위 |
| GET | `/api/shelves/me/stats?year=` | 회원 | 독서 통계: 그 해 월별 완독 수·요약·많이 읽은 저자 | 후순위 |

**공개 설정** `PATCH /api/shelves/me` → `200`: 내 서재 정보 (2026-12-01 구현)

```json
{ "isPublic": true }
```

- 바꿀 값만 보냅니다(없거나 `null`이면 그대로, `{}`면 아무것도 바꾸지 않고 지금 정보를 돌려줌). 바꾸면 서재 갱신 시각도 올라 서재 탐색 최근 갱신순에서 앞에 옵니다.
- 꾸미기 값 `theme`은 형식이 정해지지 않아 ⑧ 전까지 **받지 않습니다**(보내도 무시).
- 공개해도 책이 0권이면 서재 탐색에는 나오지 않습니다(5.2). 다른 사람이 주소로 들어오면 볼 수 있습니다.

**내 서재 공통 (2026-11-30 구현: 정보 조회, 책장 목록, 담기, 변경, 완독, 순서, 빼기)**

- 토큰은 맞지만 회원(서재)이 DB에 없으면 `401 LOGIN_REQUIRED`입니다(2장 내 정보와 같은 이유).
- `{shelfBookId}` API는 없는 책이면 `404 NOT_FOUND`, 다른 회원의 책이면 `403 FORBIDDEN`입니다.
- 서재를 바꾸는 요청은 모두 서재의 갱신 시각을 함께 갱신합니다(서재 탐색의 최근 갱신순).

**내 서재 정보** `GET /api/shelves/me`

```json
{
  "shelfId": 3, "nickname": "책벌레", "isPublic": false, "theme": null,
  "stats": { "bookCount": 24, "readCount": 17, "finishedThisMonth": 2, "likeCount": 6 },
  "decor": {
    "stage": "SMALL_SHELF", "maxReadCount": 12,
    "nextStage": { "stage": "LIBRARY", "readCountNeeded": 21 },
    "placedItems": [{ "itemId": 16, "code": "FLOOR_LAMP", "name": "스탠드", "slotType": "FLOOR",
                      "placement": { "surface": "FLOOR", "x": 3.25, "y": 0, "z": -1.75, "rotation": 0 } }]
  }
}
```

- `decor.stage`: 성장 단계 `DESK` / `SMALL_SHELF` / `LIBRARY`. 서버가 최고 읽은 권수(`max_read_count`)로 계산합니다(prd 4.4, 내려가지 않음). 마지막 단계면 `nextStage`는 `null`. `readCountNeeded`는 그 단계가 되는 읽은 권수(경계값, 서버 설정 `booktalk.shelf.stage-thresholds`)입니다. 남은 권수가 아닙니다.
- `decor.maxReadCount`: 단계를 정하는 최고 읽은 권수(내려가지 않음, 2026-12-01 ⑧). 다음 단계까지 남은 권수는 `nextStage.readCountNeeded - maxReadCount`로 프론트가 계산합니다(`stats.readCount`는 책을 빼면 줄어 단계 기준과 다를 수 있음).
- `decor.placedItems`: 방에 놓인 아이템(아이템 해금 순서). `slotType`은 아이템 종류, `placement`는 놓은 곳(면·좌표·회전, 아래 "자유 배치"). 보관함에 있는 아이템은 빠집니다. 2026-12-03 자유 배치로 바꾸며 `decor.slots`(단계별 자리 목록)는 없앴습니다.
- `stats`: `bookCount` 담은 책 수, `readCount` 회독 수 1 이상인 책 수, `finishedThisMonth` 이번 달(한국 시간) 완독 이력 수(같은 책을 두 번 완독하면 2), `likeCount` 받은 좋아요.
- 다른 사람 서재 정보(`GET /api/shelves/{shelfId}`)에도 같은 `decor`가 붙습니다(읽기 전용).

**책장 목록** `GET /api/shelves/me/books` → `200`: 아래 "서재 책 한 권"의 **배열**(`sortOrder` 순). 빈 책장은 `[]`입니다.

**아이템 목록** `GET /api/shelves/me/items`

```json
[
  { "itemId": 16, "code": "FLOOR_LAMP", "name": "스탠드", "slotType": "FLOOR", "minStage": "DESK",
    "unlockType": "READ_COUNT", "unlockValue": 3, "unlocked": true,
    "placement": { "surface": "FLOOR", "x": 3.25, "y": 0, "z": -1.75, "rotation": 0 } },
  { "itemId": 7, "code": "ARMCHAIR", "name": "안락의자", "slotType": "FLOOR", "minStage": "SMALL_SHELF",
    "unlockType": "READ_COUNT", "unlockValue": 16, "unlocked": false, "placement": null }
]
```

- 잠긴 아이템도 보여 줘서 "몇 권 더 읽으면 열린다"를 알 수 있게 합니다. 아이템 코드·이름·기준값은 prd.md 4.4를 따릅니다(2026-12-03부터 5개, `V5`).
- 아이템 놓기는 얻지 않았으면 `400 ITEM_LOCKED`, 면이 맞지 않거나 좌표·회전이 범위 밖이면 `400 SLOT_NOT_ALLOWED`. 응답은 바뀐 아이템 한 개.

**완독 처리** `POST /api/shelves/me/books/{shelfBookId}/finish` → `200`

```json
{
  "shelfBook": { "...": "서재 책 한 권(아래 모양)" },
  "unlocked": {
    "stage": "SMALL_SHELF",
    "items": [{ "itemId": 7, "code": "ARMCHAIR", "name": "안락의자" }]
  }
}
```

- `unlocked.stage`는 이번 완독으로 단계가 올랐을 때만 값이 있고 아니면 `null`, `items`는 새로 열린 아이템(없으면 빈 배열)입니다. 프론트는 이것으로 "서재가 작은 책장으로 커졌습니다", "새 아이템을 얻었습니다"를 띄웁니다.
- `items`는 ⑧ 아이템 해금(2026-12-01)부터 실제 값입니다: 지금 열려 있는데 아직 얻은 기록(`shelf_item`)이 없는 아이템을 해금 순서로 돌려주고 보관함에 넣습니다. 그래서 꾸미기 전부터 조건을 채운 서재는 다음 완독 때 그동안 열린 아이템을 한꺼번에 받습니다. 프론트는 이 응답으로 단계 상승·아이템 획득 알림을 띄웁니다(내 서재 화면이 받아 띄우고, 책 패널은 바꾸지 않음).
- 지금 읽기 상태와 관계없이 부를 수 있습니다. 상태를 `DONE`으로, 회독 수 +1, 최근 완독일을 오늘(한국 시간)로 바꾸고 완독 이력을 한 건 쌓습니다. 요청 본문은 없습니다.
- 읽기 상태를 `DONE`으로 바꾸는 `PATCH`와 `DONE`으로 담는 책 담기도 **완독 1회**이며 같은 해금 판정을 거치고, 응답의 서재 책에 같은 `unlocked`를 붙입니다. 완독하지 않은 응답에는 `unlocked` 칸이 없습니다.

**읽기 상태·한줄평·표지 변경** `PATCH /api/shelves/me/books/{shelfBookId}` → `200`: 서재 책 한 권

```json
{ "readStatus": "READING", "oneLineReview": "다시 읽는 중", "coverSource": "NONE" }
```

- 바꿀 값만 보냅니다(없거나 `null`이면 그대로). 모두 비어 있으면 아무것도 바꾸지 않습니다.
- `oneLineReview`는 100자 이하, 앞뒤 공백을 빼고 저장합니다. 빈 문자열이면 지웁니다.
- `readStatus`: 지금 `DONE`이 아닌 책을 `DONE`으로 바꾸면 완독 1회입니다. 이미 `DONE`이면 회독 수는 그대로입니다(다시 읽은 것은 완독 API). `DONE`에서 `READING`·`BEFORE`로 바꿔도 회독 수·최근 완독일·완독 이력은 남습니다(prd 4.4: 다시 읽는 중이어도 읽은 책). 잘못 누른 완독을 되돌리는 API는 없고, 빼고 다시 담아야 합니다.
- `coverSource`: `KAKAO` / `NONE`. 판본에 카카오 표지가 없으면 `KAKAO`를 보내도 `NONE`이 됩니다. `UPLOAD`는 `400 INVALID_INPUT`(표지 업로드 API로만).

**순서 저장** `PUT /api/shelves/me/books/order` → `204`: `{ "shelfBookIds": [5, 2, 9] }`

- 책장의 **모든 책 id를 원하는 순서로 한 번씩** 보냅니다. 서버는 `sortOrder`를 1부터 다시 매깁니다.
- 빠진 id, 겹치는 id, 내 책장에 없는 id가 있으면 `400 INVALID_INPUT`이고 아무것도 바꾸지 않습니다(다른 창에서 책을 담거나 뺀 경우). 프론트는 책장을 다시 불러옵니다.

**빼기** `DELETE /api/shelves/me/books/{shelfBookId}` → `204`. 그 책의 완독 이력도 지웁니다. 최고 읽은 권수(성장 단계)는 내려가지 않습니다.

**책 담기** `POST /api/shelves/me/books` → `201`

```json
// 요청
{ "isbn13": "9788932917245", "coverSource": "KAKAO", "readStatus": "BEFORE" }
// 응답: 서재 책 한 권 (아래 모양)
```

- `coverSource`: `KAKAO`(카카오 표지, 기본) / `NONE`(기본 표지). 판본에 카카오 표지가 없으면 `NONE`이 됩니다. `UPLOAD`는 `400 INVALID_INPUT`이며 담은 뒤 표지 업로드 API로 바꿉니다.
- `readStatus`: `BEFORE`(기본) / `READING` / `DONE`. `DONE`으로 담으면 완독 1회로 기록합니다.
- 새 책은 책장 맨 끝(`sortOrder` 최댓값 + 1)에 꽂힙니다. `spineColor`는 서버가 ISBN13으로 정합니다(design-system.md 4장). 사진 등록·표지 업로드로 표지가 올린 이미지(`UPLOAD`)가 되면 그 이미지의 대표 색이 되고, 카카오·기본 표지로 되돌리면 ISBN13 규칙 색으로 돌아갑니다(2026-12-03, shelf-3d.md 5.2).
- 오류: 같은 판본이면 `409 ALREADY_IN_LIBRARY`, ISBN13이 없으면 `400 ISBN13_REQUIRED`, 나머지 ISBN13 오류는 1.5와 같습니다.

**서재 책 한 권**

```json
{
  "shelfBookId": 5,
  "book": { "workId": 12, "isbn13": "9788932917245", "title": "어린 왕자", "author": "앙투안 드 생텍쥐페리" },
  "readStatus": "DONE", "readCount": 2, "lastFinishedDate": "2026-11-20",
  "oneLineReview": "어른이 되어 다시 읽으니 다르다",
  "spineColor": "#E8833A", "coverSource": "KAKAO", "coverUrl": "https://...",
  "sortOrder": 3
}
```

- `book.title`·`author`는 담은 **판본**의 제목과 첫 번째 저자입니다(저자가 없으면 `null`). `lastFinishedDate`·`oneLineReview`는 없으면 `null`, `coverSource`가 `NONE`이면 `coverUrl`은 `null`입니다.

**꾸미기 구현 (2026-12-01, ⑧ 성장 단계 표현·아이템 해금·배치)**

- V1 `item`·`shelf_item`과 V2 시드 아이템 15개를 씁니다. 처음에는 단계별 자리 14개(`ShelfSlot`)에 놓았고, 2026-12-03 자유 배치(V3, 아래)로 바꿨습니다.
- **해금 판정**: `unlockType = READ_COUNT`이고 최고 읽은 권수 ≥ `unlockValue`이며 지금 단계 ≥ `minStage`이면 열린 것입니다. 단계 경계값을 설정으로 바꿔도(시연) 권수만으로 앞 단계 아이템이 열리지 않게 단계도 함께 봅니다. 아이템 목록의 `unlocked`는 늘 이 계산 값이고, `shelf_item` 행은 "얻은 기록과 놓은 자리"입니다.
- **아이템 목록** `GET /api/shelves/me/items` → `200`: 위 모양의 배열, 아이템 `sort_order` 순(15개). 잠긴 아이템과 보관함 아이템의 `placement`는 `null`.
- **놓기·옮기기·빼기 (자유 배치, 2026-12-03)** `PUT /api/shelves/me/items/{itemId}/placement` `{ "surface": "FLOOR", "x": 1.25, "y": 0, "z": -1.5, "rotation": 45 }` → `200`: 아이템 한 개(목록과 같은 모양). `{ "surface": null }`이면 보관함으로. 서재 행을 먼저 잠가 차례로 처리합니다. 얻은 기록이 없던 열린 아이템도 바로 놓을 수 있습니다(그때 기록을 만듦).
  - 좌표는 미터(방 가운데 바닥이 원점, x -4~4, y 0~3.4, z -2.5~2.5, 뒷벽 쪽이 -)이고 소수 둘째 자리까지 저장합니다. `rotation`은 도(0~315, 45도 단위, 없으면 0)이며 바닥·가구 위(`FLOOR`·`FURNITURE_TOP`)만 돌릴 수 있습니다.
  - 면과 아이템 종류(`slotType`): `FLOOR`←`FLOOR`, `WALL`←`WALL`, `WINDOW`←`WINDOW`, `FURNITURE_TOP`←`DESK`·`SHELF_TOP`, `CEILING`←`CEILING`.
  - 서버는 면 종류·방 범위·회전 단위만 봅니다. 그 면이 지금 단계 방의 어디인지(가구 윗면 등), 격자 맞추기, 물건끼리·가구와 겹침은 프론트(`components/shelf3d/placement.js`)가 계산합니다. 단계가 바뀌어 저장된 곳이 맞지 않게 되면 프론트가 그릴 때 가까운 빈 곳으로 옮겨 보여 줍니다.
  - 오류: 없는 아이템 `404 NOT_FOUND`, 아직 열리지 않음 `400 ITEM_LOCKED`(보관함으로 보내도 같음), 없는 면·종류가 맞지 않는 면 `400 SLOT_NOT_ALLOWED`("이 물건은 그 면에 놓을 수 없습니다."), 좌표 빠짐·방 밖·45도 단위가 아닌 회전 `400 SLOT_NOT_ALLOWED`("방 안의 위치와 45도 단위 회전으로 놓아 주세요.").
  - 아이템 놓기는 서재 갱신 시각을 올리지 않습니다(서재 탐색 "최근 갱신순"은 책장 변경만).
- **데이터와 화면 표현 분리**: API는 단계·놓은 곳(면·좌표·회전)·아이템 코드만 내려 줍니다. 3D 방은 `components/shelf3d/`, 2D 대체 화면은 `components/shelf/decorView.js`(좌표 → 정면 그림의 대략 위치)와 `ShelfRoom.jsx`가 같은 데이터를 그립니다.
- 다른 사람 서재(`GET /api/shelves/{shelfId}`)의 `decor`도 같은 값(놓인 아이템 포함)이며 화면은 읽기 전용입니다. 아이템 API는 `/api/shelves/me/**`라 주인만 부를 수 있습니다.

**표지 업로드**: jpg·png·webp, 2MB 이하(prd.md 4.4 가정). 응답은 바뀐 서재 책 한 권. 업로드 파일은 `/files/covers/...` 주소로 보여 줍니다. 응답의 `spineColor`는 올린 이미지의 대표 색으로 바뀝니다(JPEG·PNG만. WebP이거나 읽지 못하면 ISBN13 규칙 색).

**표지 업로드 구현 (2026-12-01, ⑧)** `POST /api/shelves/me/books/{shelfBookId}/cover` → `200`: 서재 책 한 권

```
Content-Type: multipart/form-data
file: (이미지 파일 한 개)
// 응답: { "shelfBookId": 5, ..., "coverSource": "UPLOAD", "coverUrl": "/files/covers/3f2a...e1.png", ... }
```

- 스키마 변경 없음: `shelf_book.cover_source = UPLOAD`, `cover_url`에 서버 기준 경로(`/files/covers/<UUID>.<확장자>`)를 저장합니다. 다른 사람 서재·책장 목록 응답에도 같은 주소가 나갑니다. 주소가 `/`로 시작하므로 프론트는 백엔드 주소를 앞에 붙여 씁니다(카카오 표지는 `https://`로 시작).
- **검사**: 확장자(`jpg`·`jpeg`·`png`·`webp`, 대소문자 무관), `Content-Type`(`image/jpeg`·`image/png`·`image/webp`), 파일 앞부분(매직 바이트: JPEG `FF D8 FF`, PNG `89 50 4E 47 0D 0A 1A 0A`, WebP `RIFF....WEBP`) **세 가지가 모두 같은 형식**이어야 받습니다. 이름만 바꾼 다른 파일(위장 파일)은 `400 INVALID_FILE_TYPE`. 저장하는 확장자는 파일 내용으로 확인한 형식의 것이고(`jpeg` → `jpg`), 사용자 파일 이름은 쓰지 않습니다.
- **오류**: `file` 칸이 없거나 빈 파일, multipart가 아닌 요청 `400 INVALID_INPUT`. 2MB 초과 `400 FILE_TOO_LARGE`(설정 `booktalk.upload.cover-max-size`). 서버 multipart 한도(5MB)를 넘는 요청도 `400 FILE_TOO_LARGE`이지만 아주 큰 파일은 서버가 연결을 끊을 수 있어, 프론트가 올리기 전에 형식·크기를 먼저 확인합니다. 그 밖에는 내 서재 공통(401·403·404). 파일 검사를 먼저 하므로 남의 책에 잘못된 파일을 보내면 `400`이 먼저 옵니다.
- **이전 파일 정리**: 표지를 다시 올리거나, `PATCH`로 `KAKAO`·`NONE`으로 바꾸거나, 서재에서 빼면 이전에 올린 파일을 **지웁니다**(커밋된 뒤). 요청이 실패해 되돌려지면 방금 저장한 파일을 지웁니다. 한 서재 책은 업로드 파일을 많아야 하나만 가집니다.
- 담기(`POST /api/shelves/me/books`)는 여전히 `UPLOAD`를 받지 않습니다. 책 추가 팝업(W-12)의 "직접 올리기"는 기본 표지(`NONE`)로 담은 뒤 이 API를 부르고, 업로드만 실패하면 책은 기본 표지로 담긴 채 "표지를 올리지 못했습니다"를 알립니다. 이미 담은 책은 내 서재 책 패널 아래 "서재 표지" → 표지 바꾸기 팝업(검색 결과 표지·직접 올리기·기본 표지)에서 바꿉니다.
- 업로드 파일은 `GET /files/**`(누구나, 10장)로 받습니다. 비공개 서재의 표지도 주소를 알면 받을 수 있습니다(주소는 추측할 수 없는 UUID).

**사진으로 책 등록 (2026-12-03, shelf-3d.md 5.2)** `POST /api/shelves/me/books/photo` → `201`: 서재 책 한 권

```
Content-Type: multipart/form-data
file: (표지 사진 한 개)   title: 바다의 책   author: (선택)   readStatus: BEFORE | READING | DONE (생략하면 BEFORE)
// 응답: { "shelfBookId": 9, "book": { "workId": 3040, "isbn13": null, "title": "바다의 책", "author": null },
//         "coverSource": "UPLOAD", "coverUrl": "/files/covers/....jpg", "readStatus": "BEFORE", ..., "unlocked": (완독일 때만) }
```

- 그 회원만 쓰는 작품·판본을 새로 만들어 담는다(`work.owner_member_id`, `edition.source = PHOTO`, `isbn13` 없음). 같은 제목을 두 번 등록해도 따로 담긴다.
- **응답의 `book.isbn13`이 `null`이면 사진으로 등록한 책**이다. 이 값은 내 서재·다른 사람 서재 책 목록에도 같다. 프론트는 책 상세 링크, 이 책의 대화방, "내 서재에 담기"를 보이지 않는다. 독서 노트·재독 가이드는 `workId`로 그대로 된다.
- **검사**: 사진은 표지 업로드와 같다(형식 세 가지 일치, 2MB, `INVALID_FILE_TYPE`·`FILE_TOO_LARGE`). `file`이 없거나 제목이 비었거나 200자를 넘으면, 저자가 100자를 넘으면 `400 INVALID_INPUT`. 프론트는 사진을 표지 비율(5:7, 750×1050)로 잘라 JPEG로 줄여 올린다.
- 사진 책은 "회원들이 많이 완독한 책"(3장)에 나오지 않는다. 대화방 개설·책추천 글은 ISBN13으로만 받으므로 이어지지 않는다.
- 서재에서 빼면 사진 파일은 지우지만 작품·판본 행은 남는다(독서 노트가 작품에 붙어 있음).
- 응답의 `spineColor`는 올린 사진의 대표 색 `#RRGGBB`입니다(2026-12-03, shelf-3d.md 5.2). 사진을 읽지 못하면 8가지 팔레트 중 작품 키로 고른 색입니다.

**독서 통계 (2026-12-01, ⑧)** `GET /api/shelves/me/stats?year=2026` → `200`

```json
{
  "year": 2026,
  "years": [2026, 2025, 2024],
  "finishedCount": 5,
  "bookCount": 3,
  "rereadCount": 3,
  "months": [{ "month": 1, "count": 1 }, { "month": 2, "count": 0 }, "... 12월까지 12개"],
  "topAuthors": [{ "name": "헤르만 헤세", "count": 2 }]
}
```

- prd.md 4.4 "월별 통계는 그 달의 완독 이력 수"를 따릅니다. 모든 수는 **그 해의 완독 이력(`reading_history`)** 기준이고, 같은 책을 두 번 완독하면 두 번 셉니다.
  - `finishedCount` 그 해 완독 이력 수, `bookCount` 그 해 완독한 서로 다른 서재 책 수, `rereadCount` 그 해 완독 중 두 번째 이상 완독(`round >= 2`) 수.
  - `months` 1~12월 완독 수, 이력이 없는 달도 0으로 **항상 12개**.
  - `topAuthors` 그 해 완독 이력의 판본 저자(공동 저자는 각각 1)를 센 상위 3명. 완독 수 많은 순, 같으면 이름순. 이력이 없으면 `[]`.
  - `years` 고를 수 있는 연도: 올해부터 그 서재의 가장 이른 완독 연도까지 내림차순. 이력이 없으면 `[올해]`.
- **월 구분은 한국 시간**: 완독일(`finished_date`)은 완독할 때 한국 날짜로 저장하므로(1.1) 그 날짜의 월을 그대로 씁니다. 12월 31일 완독은 그 해 12월, 1월 1일 완독은 다음 해 1월입니다.
- `year`: 빼면 올해(한국 시간). **2000~올해** 밖이거나 숫자가 아니면 `400 INVALID_INPUT`. 이력이 없는 해도 `200`(12달 0, `topAuthors: []`).
- 읽은 권수(`stats.readCount`, 회독 수 1 이상인 책 수)는 서재 정보에 이미 있어 여기서 다시 주지 않습니다. 장르 비율은 카카오 응답에 장르가 없어 제공하지 않습니다(prd.md 4.4).
- 스키마 변경 없음. 한 해 범위를 `(finished_date)` 인덱스로 읽고(db-design.md `reading_history`) 집계는 서비스가 합니다(한 서재의 한 해 이력은 많아야 수백 건).
- 화면: 내 서재(W-11) 요약 통계 아래 "독서 통계"를 펼치면 불러옵니다. 연도 고르기, 요약 4칸(완독·완독한 책·다시 읽기·가장 많이 읽은 달), 월별 막대 그래프(CSS, 가장 많은 달 강조), 많이 읽은 저자. 그 해 완독이 없으면 "OOOO년에 완독한 책이 없습니다". 완독·책 빼기로 요약 통계가 바뀌면 다시 불러옵니다. 다른 사람 서재(W-14)에도 읽기 전용으로 붙습니다(5.2).

### 5.2 서재 탐색과 다른 사람의 서재

| 메서드 | 경로 | 권한 | 설명 | 우선순위 |
|---|---|---|---|---|
| GET | `/api/shelves?sort=&page=&size=` | 누구나 | 서재 탐색 목록(공개 + 책 1권 이상, 무한 스크롤) | 중요 |
| GET | `/api/shelves/by-member/{memberId}` | 누구나 | 회원의 서재 찾기(닉네임에서 서재로 갈 때). `{ "shelfId", "isPublic" }`. 비공개여도 막지 않고(책·꾸미기는 서재 조회가 막음), 없는 회원은 `404 NOT_FOUND`(2026-12-03) | 후순위 |
| GET | `/api/shelves/{shelfId}` | 누구나 (비공개는 주인·관리자) | 서재 정보 | 중요 |
| GET | `/api/shelves/{shelfId}/books` | 누구나 (비공개는 주인·관리자) | 그 서재의 책장(읽기 전용) | 중요 |
| POST | `/api/shelves/{shelfId}/like` | 회원 | 좋아요(본인 서재는 `400 SELF_LIKE`) | 후순위 |
| DELETE | `/api/shelves/{shelfId}/like` | 회원 | 좋아요 취소 | 후순위 |
| GET | `/api/shelves/{shelfId}/guestbook?page=&size=` | 누구나 (비공개는 주인·관리자) | 방명록(페이지 번호) | 후순위 |
| POST | `/api/shelves/{shelfId}/guestbook` | 회원 | 방명록 작성 `{ "content": "..." }`(300자) | 후순위 |
| DELETE | `/api/guestbook/{guestbookId}` | 작성자·서재 주인·관리자 | 방명록 삭제 | 후순위 |
| GET | `/api/shelves/{shelfId}/stats?year=` | 누구나 (비공개는 주인·관리자) | 그 서재의 독서 통계(읽기 전용) | 후순위 |

- `sort`: `RECENT`(최근 갱신순, 기본) / `LIKES`(좋아요순). 홈 "구경해 볼 서재" 위젯은 `size=4`(개수 미확정)로 부릅니다.
- 서재 탐색 카드: `{ "shelfId", "nickname", "bookCount", "likeCount", "spinePreview": [{ "title", "spineColor" }] }`. 책등 미리보기는 최근 담은 5권입니다.
- 서재 정보에는 `liked`(내가 좋아요 했는지), `mine`(내 서재인지)이 붙습니다. 다른 사람 서재에서 "내 서재에 담기"는 5.1 책 담기 API를 그대로 씁니다.
- 비공개 서재를 주인·관리자가 아닌 사람이 부르면 `403 PRIVATE_SHELF`(화면: "비공개 서재입니다").

**구현 (2026-12-01, 탐색·서재 정보·책장)**

- 탐색 요청 값: `sort` = `RECENT`(기본)·`LIKES`, `page` 0 이상, `size` 1~50(기본 20). 벗어나면 `400 INVALID_INPUT` + `errors[].field`. 응답은 무한 스크롤 모양(1.3).
- 탐색 정렬: `RECENT`는 서재 갱신 시각 최신순 → id 큰 순, `LIKES`는 좋아요 수 → 갱신 시각 → id 순. 공개(`is_public`)이면서 `book_count` 1 이상인 서재만 나옵니다(인덱스 `idx_bookshelf_explore`).
- `spinePreview`: 최근 담은 순(서재 책 id 큰 순) 5권, 각 `{ "title", "spineColor" }`. `title`은 담은 판본 제목, `spineColor`는 담을 때 정한 `#RRGGBB`. 카드 한 페이지 몫을 쿼리 한 번(서재별 순번을 매기는 창 함수)으로 읽습니다.
- 서재 정보 `GET /api/shelves/{shelfId}`: 5.1 내 서재 정보와 같은 칸(`shelfId`, `nickname`, `isPublic`, `theme`, `stats`, `decor`)에 `liked`, `mine`을 더합니다. `liked`는 ⑧ 좋아요 구현 전까지 항상 `false`였고 지금은 실제 값입니다(아래 좋아요·방명록). 내 서재를 이 주소로 열면 `mine: true`이고, 비공개여도 볼 수 있습니다.
- 책장 `GET /api/shelves/{shelfId}/books`: 5.1 "서재 책 한 권"의 배열(꽂힌 순서). 한줄평·읽기 상태도 그대로 보입니다(공개 서재는 주인이 공개한 것).
- 관리자 여부는 토큰이 아니라 DB의 회원 권한으로 확인합니다(토큰 발급 뒤 권한이 바뀌었을 수 있음, 대화방 메시지 조회와 같은 방식). 없는 서재는 `404 NOT_FOUND`.

**구현 (2026-12-01, 좋아요·방명록, ⑧)**

- 서재 정보의 `liked`는 이제 실제 값입니다: 보는 회원이 그 서재에 좋아요를 눌렀으면 `true`, 비회원·내 서재는 `false`. `stats.likeCount`와 탐색 카드 `likeCount`, `sort=LIKES`는 `bookshelf.like_count`를 씁니다.
- 좋아요 `POST /api/shelves/{shelfId}/like`: `201 { "likeCount", "liked": true }`(바뀐 수를 바로 돌려줘 서재 정보를 다시 부르지 않음, 커뮤니티 추천과 같은 모양). 볼 수 없는 비공개 서재는 `403 PRIVATE_SHELF`, 내 서재는 `400 SELF_LIKE`, 이미 눌렀으면 `409 ALREADY_LIKED`("이미 좋아요를 누른 서재입니다."), 없는 서재 `404`.
- 좋아요 취소 `DELETE /api/shelves/{shelfId}/like`: `204`. 누르지 않았던 서재여도 `204`(두 번 눌러도 같은 결과), 수는 0 밑으로 내려가지 않습니다. 서재가 비공개로 바뀌었어도 내가 누른 좋아요는 거둘 수 있게 공개 여부는 보지 않습니다. 없는 서재 `404`.
- 좋아요·취소는 그 서재 행을 먼저 잠가 차례로 처리합니다. 같은 회원이 동시에 여러 번 눌러도 하나만 `201`, 나머지는 `409`입니다. 좋아요는 서재 갱신 시각을 올리지 않습니다(탐색 "최근 갱신순"은 주인이 서재를 바꾼 때만).
- 방명록 `GET /api/shelves/{shelfId}/guestbook?page=&size=`: 페이지 번호 모양(1.3), 최신순(같은 시각이면 id 큰 순). `page` 0~100000, `size` 1~50(기본 10), 벗어나면 `400 INVALID_INPUT`. 권한은 서재 정보와 같습니다(비공개는 주인·관리자, 아니면 `403 PRIVATE_SHELF`).
- 방명록 한 개: `{ "guestbookId", "writer": { "memberId", "nickname" }, "content", "createdAt", "deletable" }`. `deletable`은 보는 사람이 지울 수 있는지(작성자·서재 주인·관리자), 비회원은 `false`.
- 방명록 작성 `POST /api/shelves/{shelfId}/guestbook` `{ "content" }`: 앞뒤 공백을 빼고 1~300자, 틀리면 `400 INVALID_INPUT`(`errors[].field = content`). `201` + 방명록 한 개. 볼 수 있는 서재면 주인도 쓸 수 있습니다. 비공개 서재는 `403 PRIVATE_SHELF`. 고치기는 없습니다.
- 방명록 삭제 `DELETE /api/guestbook/{guestbookId}`: `204`. 작성자·서재 주인·관리자(DB 권한)가 아니면 `403 FORBIDDEN`, 없으면 `404`. 행을 실제로 지웁니다(db-design.md 1장).
- 권한표(10장)는 바뀌지 않습니다: 방명록 조회만 `permitAll`이고 좋아요·작성·삭제는 `/api/**` `authenticated`에 걸립니다.

**구현 (2026-12-01, 독서 통계, ⑧)**

- `GET /api/shelves/{shelfId}/stats?year=`: 응답·`year` 규칙은 5.1 독서 통계와 같습니다. 권한은 서재 정보와 같습니다(비공개는 주인·관리자, 아니면 `403 PRIVATE_SHELF`, 없는 서재 `404`).
- 비회원도 부를 수 있도록 서버 공개 GET 목록(`SecurityConfig`)에 `/api/shelves/*/stats`를 덧붙였습니다. 10장 권한표에는 합친 뒤 반영합니다.

## 6. 독서 노트와 재독 가이드 (`note`)

| 메서드 | 경로 | 권한 | 설명 | 우선순위 |
|---|---|---|---|---|
| GET | `/api/notes?workId=&page=&size=` | 회원 | 내 독서 노트. `workId`가 있으면 그 책만(책 패널), 없으면 전체(독서 노트 탭) | 중요 |
| POST | `/api/notes` | 회원 | 노트 작성 | 중요 |
| PATCH | `/api/notes/{noteId}` | 본인 | 노트 수정 | 중요 |
| DELETE | `/api/notes/{noteId}` | 본인 | 노트 삭제 | 중요 |
| GET | `/api/works/{workId}/reread-guide` | 회원 | 저장된 재독 가이드(없으면 `404 NOT_FOUND`) | 후순위 |
| POST | `/api/works/{workId}/reread-guide` | 회원 | 생성·다시 생성(AI 호출, 같은 줄을 덮어씀) | 후순위 |

**노트 작성** `POST /api/notes` → `201`

```json
{ "workId": 12, "page": "12~15", "quote": "가장 중요한 것은 눈에 보이지 않아", "thought": "...", "sourceRoomId": 7 }
```

- 대화방 빠른 메모로 저장할 때는 `sourceRoomId`를 함께 보냅니다(방의 작품이 `workId`).

**노트 한 건** (목록의 한 항목, 작성·수정 응답도 같은 모양. 2026-12-01 구현)

```json
{ "noteId": 31, "book": { "workId": 12, "title": "어린 왕자", "author": "앙투안 드 생텍쥐페리" },
  "page": "12~15", "quote": "가장 중요한 것은 눈에 보이지 않아", "thought": "...",
  "sourceRoom": { "roomId": 7, "title": "어린 왕자 다시 읽는 사람" },
  "createdAt": "2026-12-01T13:00:00", "updatedAt": "2026-12-01T13:00:00" }
```

- `book`은 작품 정보만 줍니다. 노트는 판본이 아니라 작품에 붙으므로(db-design.md 8장) 표지가 없고, 화면은 책 패널(표지가 이미 보임)과 독서 노트 탭(책 제목만 보임)에서 씁니다. `sourceRoom`은 빠른 메모가 아니면 `null`, `page`·`quote`는 비었으면 `null`입니다.
- **목록**: 무한 스크롤(`Slice`, 1.3) `{ items, page, size, hasNext }`. 최신순(같으면 id 내림차순). `size` 1~50(기본 20), `page` 0 이상. 노트가 없는 책이면 빈 목록입니다. 노트는 책 한 권에 몇 개, 전체로도 수십 개 수준이라 페이지 번호가 필요 없고, 책 패널·탭에서 "더 보기"로 이어 붙입니다.
- **입력 규칙**: `workId` 필수. 쪽수 20자·구절 1,000자 이하(앞뒤 공백을 빼고 비면 `null`로 저장), 내 생각은 필수·10,000자 이하. 어기면 `400 INVALID_INPUT` + `errors`(`workId`, `page`, `quote`, `thought`). 없는 작품이면 `404`.
- **책이 내 서재에 없어도 씁니다.** 서재에 담지 않은 책의 대화방에서도 빠른 메모를 남길 수 있어야 하기 때문입니다. 이런 노트는 독서 노트 탭에서 보이고, 나중에 그 책을 서재에 담으면 책 패널에도 보입니다(작품 단위).
- **빠른 메모(`sourceRoomId`)**: 지금 참여 중인 방이어야 합니다(나가기를 누르지 않은 방. 종료된 방도 참여 중이면 됨). 아니면 `403 NOT_PARTICIPANT`, 없는 방은 `404`, 방의 작품과 `workId`가 다르면 `400 INVALID_INPUT`. 서버가 방에서 작품을 꺼내 쓰지 않고 둘을 비교하는 이유는, 프론트가 엉뚱한 책을 보낸 실수를 조용히 덮지 않기 위해서입니다.
- **수정** `PATCH` → `200` 노트 한 건: `{ "page", "quote", "thought" }` 세 칸을 모두 보냅니다(빈 칸은 지운 것). 책과 출처 방은 바꾸지 않습니다. **삭제** `DELETE` → `204`(행을 지움, 되돌리기 없음).
- **남의 노트를 고치거나 지우려 하면 `403`이 아니라 `404 NOT_FOUND`** 입니다. 노트는 누구에게도 공개되지 않으므로, `403`으로 그 번호의 노트가 있다는 사실까지 알려 줄 이유가 없습니다(게시글은 공개라 `403 FORBIDDEN`).

**재독 가이드** (2026-12-01 구현, AI는 Google Gemini API 무료 등급, architecture.md 6장)

`GET /api/works/{workId}/reread-guide` → `200` 저장된 가이드, `POST` 같은 경로(본문 없음) → `200` 새로 만든 가이드. 둘 다 같은 모양입니다.

```json
{ "workId": 9,
  "perspectives": [ { "title": "관계와 책임", "description": "여우가 말한 '길들인다'를 ..." },
                    { "title": "어른들의 별", "description": "..." } ],
  "howToRead": "이번에는 속도를 늦추고 ...",
  "questions": [ "내가 길들인 것은 무엇일까?", "..." ],
  "createdAt": "2026-12-01T15:40:12.345678" }
```

- **모양**: prd.md 4.6 출력 그대로 주목할 관점(`perspectives`, 1~3개, `title`·`description`), 읽는 방법(`howToRead`), 생각해 볼 질문(`questions`, 1~3개)입니다. 화면이 칸별로 나눠 보여 주도록 글 하나가 아니라 칸으로 줍니다. `createdAt`은 마지막으로 만든 시각입니다.
- **조회**: 내 가이드만 봅니다. 아직 만들지 않았거나 없는 작품이면 `404 NOT_FOUND`(화면은 "생성 전" 상태). 노트처럼 남의 가이드는 볼 수 없습니다.
- **만들기·다시 만들기**: 회원·책마다 하나라 다시 만들면 같은 줄을 덮어씁니다. 새로 생기는 것처럼 보이지 않게 `201`이 아니라 `200`입니다. 책이 내 서재에 없어도 만들 수 있습니다(노트와 같은 이유).
- **AI에 보내는 것**: 작품 제목·저자, 이 작품 판본의 책소개(있으면 먼저 저장된 판본 것), 이 책의 내 노트 최근 20개(쪽수·구절 300자·내 생각 500자로 자르고 합계 6,000자까지). 닉네임·이메일 같은 회원 정보는 보내지 않습니다. 노트가 없어도 만듭니다.
- **횟수 제한(제안)**: 회원마다 하루 10번, 서버 전체 하루 300번(처음 만든 시각부터 하루, 서버 메모리에서 셈, 실패한 시도도 셈). 넘으면 `429 TOO_MANY_REQUESTS`(문구: "재독 가이드는 하루에 10번까지 …")이고 AI를 부르지 않습니다. Gemini 무료 등급 한도는 키(프로젝트) 하나에 걸리고 모델별 숫자가 공식 문서에 없어(AI Studio에서만 보임) 한 회원이 다 써 버리지 않게 우리 쪽에서 먼저 막습니다.
- **오류**

| 상황 | 응답 | 화면 |
|---|---|---|
| 없는 작품 | `404 NOT_FOUND` | — |
| 우리 쪽 횟수 초과 | `429 TOO_MANY_REQUESTS` (`Retry-After` 없음) | 서버 문구 그대로 |
| Gemini가 429(무료 등급 한도 초과) | `429 TOO_MANY_REQUESTS`, "지금은 AI 사용량이 많아 …" | 서버 문구 그대로 |
| 서버에 키가 없음(`GEMINI_API_KEY` 비어 있음) | `502 AI_API_ERROR`, "재독 가이드 기능이 아직 준비되지 않았습니다 …" (Gemini를 부르지 않음) | 서버 문구 그대로 |
| 연결 실패·시간 초과(연결 3초, 응답 30초) | `502 AI_API_ERROR`, "AI 응답이 늦어 …" | 서버 문구 그대로 |
| Gemini 400·403·5xx, 답이 차단되거나(`blockReason`) 잘리거나(`finishReason`이 `STOP`이 아님) 모양이 틀림 | `502 AI_API_ERROR` 기본 문구 | 서버 문구 그대로 |

  실패해도 저장된 가이드는 그대로입니다. 서버는 다시 시도하지 않고(무료 한도를 아낌) 사용자가 화면에서 다시 누릅니다. 새 오류 코드는 만들지 않고 1.4의 `TOO_MANY_REQUESTS`·`AI_API_ERROR`에 상황별 문구를 줍니다(1.4 표의 `429` 설명에 재독 가이드를 더하는 일은 합친 뒤).
- **저장**: `reread_guide.content`에 위 세 칸을 JSON 글로 저장합니다(db-design.md 8장). 스키마는 그대로입니다.

## 7. 커뮤니티 (`post`)

| 메서드 | 경로 | 권한 | 설명 | 우선순위 |
|---|---|---|---|---|
| GET | `/api/posts?view=&category=&searchType=&keyword=&page=&size=` | 누구나 | 게시글 목록(페이지 번호) | 핵심 |
| GET | `/api/posts/weekly-popular?size=5` | 누구나 | 이번 주 인기글(오른쪽 영역) | 중요 |
| GET | `/api/posts/{postId}` | 누구나 | 글 상세. 부를 때 조회 수 +1 | 핵심 |
| POST | `/api/posts` | 회원 | 글 작성 | 핵심 |
| PATCH | `/api/posts/{postId}` | 본인 | 글 수정 | 핵심 |
| DELETE | `/api/posts/{postId}` | 본인 | 글 삭제(소프트 삭제). 관리자 삭제는 9장 | 핵심 |
| POST | `/api/posts/{postId}/like` | 회원 | 추천(1인 1회, 취소 없음) | 핵심 |
| GET | `/api/posts/{postId}/comments` | 누구나 | 댓글 목록(전부, 오래된 순) | 핵심 |
| POST | `/api/posts/{postId}/comments` | 회원 | 댓글 작성 `{ "content": "..." }`(500자) | 핵심 |
| PATCH | `/api/comments/{commentId}` | 본인 | 댓글 수정 | 핵심 |
| DELETE | `/api/comments/{commentId}` | 본인 | 댓글 삭제(소프트 삭제). 관리자 삭제는 9장 | 핵심 |

**목록 요청 값**

| 값 | 선택지 | 기본 |
|---|---|---|
| `view` | `ALL`(전체글) / `POPULAR`(인기글: 추천 수, 같으면 최신) | `ALL` |
| `category` | `GENERAL` / `RECOMMEND` (생략하면 전체) | 전체 |
| `searchType` | `TITLE_CONTENT` / `TITLE` / `WRITER` | `TITLE_CONTENT` |
| `size` | 15 / 30 / 50 | 15 |

| `keyword` | 앞뒤 공백을 빼고 100자 이하. 비우면 검색하지 않음 | 없음 |
| `page` | 0~100000 | 0 |

- 검색은 부분 일치이고 영문 대소문자를 구분하지 않습니다. `%`·`_`는 특수 기호가 아니라 글자 그대로 찾습니다(2026-11-30).
- 정렬: `ALL`은 최신순, `POPULAR`는 추천 수가 많은 순(같으면 최신순)입니다. 작성 시각까지 같으면 `postId`가 큰 글이 먼저입니다. 삭제한 글은 목록에 나오지 않습니다.
- 위 범위를 벗어난 값(`size=20`, 없는 `view` 등)은 `400 INVALID_INPUT`입니다.
- 커뮤니티 "공지" 전환은 게시글 API가 아니라 8장 공지 API(`display=COMMUNITY`)를 씁니다. 목록 맨 위 고정 공지도 같은 API에서 가져옵니다.
- 목록 한 항목: `{ "postId", "category", "title", "writerId"(닉네임에서 서재로 갈 때, 2026-12-03), "nickname", "commentCount", "likeCount", "viewCount", "createdAt" }`. 응답은 페이지 번호 모양(1.3)이고, 범위를 넘는 `page`는 `items: []`입니다.
- 조회 수를 새로고침마다 올릴지(중복 방지)는 (미확정). 지금은 상세를 부를 때마다 1씩 올립니다.

**이번 주 인기글** `GET /api/posts/weekly-popular?size=5` → `200` (2026-12-01 H3 구현)

- 페이지 없이 배열 하나이고, 항목은 목록 한 항목과 같습니다. `size` 1~10(기본 5), 벗어나면 `400 INVALID_INPUT`.
- 대상: **지금부터 7일 전까지** 쓴 글 중 추천이 1개 이상이고 삭제하지 않은 글. 정렬은 인기글 전환과 같습니다(추천 수, 같으면 최신, 그다음 `postId`). 말머리는 가리지 않습니다.
- "이번 주"를 달력 기준(월요일부터)으로 잡으면 월요일마다 목록이 비므로 최근 7일로 잡았고, 추천이 없는 글은 "인기"라 부를 수 없어 뺐습니다(제안). 비어 있으면 `[]`이고 프론트는 위젯에 안내 문구를 보여 줍니다.

**글 작성** `POST /api/posts` → `201 { "postId": 31 }`

```json
{ "category": "RECOMMEND", "title": "겨울에 읽기 좋은 책", "content": "...", "isbn13": "9788932917245" }
```

| 칸 | 규칙 (2026-11-30) |
|---|---|
| `category` | 필수. `GENERAL` / `RECOMMEND` |
| `title` | 필수. 앞뒤 공백을 빼고 1~100자(DB 칼럼 길이) |
| `content` | 필수(공백만 있으면 안 됨). 10,000자 이하. 입력한 그대로(앞뒤 공백·줄바꿈 포함) 저장. 상한은 `TEXT` 칼럼에 한글이 가득 차도 넘지 않는 길이로 잡음 |
| `isbn13` | `RECOMMEND`면 필수. `GENERAL`이면 보내도 책을 연결하지 않음 |

- `RECOMMEND`면 서버가 작품·판본을 찾거나 저장해 연결합니다(1.5). `isbn13`이 없으면 `400 ISBN13_REQUIRED`, 형식이 틀리면 말머리와 관계없이 `400 INVALID_INPUT`(`errors[].field = "isbn13"`), 카카오에도 없으면 `404 NOT_FOUND`, 카카오 호출 실패는 `502 BOOK_API_ERROR`입니다.

**글 수정** `PATCH /api/posts/{postId}` → `200 { "postId": 31 }`

- 요청은 작성과 같은 모양이며 **네 칸을 모두 보냅니다**(바꾼 칸만 보내는 방식이 아님). 글쓰기 화면이 모든 값을 가지고 있고, 말머리와 책은 함께 바뀌어야 하기 때문입니다.
- 남의 글은 `403 FORBIDDEN`(관리자도 이 API로는 못 고침), 없거나 삭제한 글은 `404 NOT_FOUND`. 이 두 검사는 책을 찾기 전에 합니다.
- `updatedAt`은 이 API로 고칠 때만 바뀝니다. 조회·추천·댓글로 숫자가 바뀌어도 그대로입니다.

**글 삭제** `DELETE /api/posts/{postId}` → `204`. 남의 글은 `403`, 없거나 이미 삭제한 글은 `404`. 삭제한 글은 상세·댓글·추천이 모두 `404`가 됩니다.

**추천** `POST /api/posts/{postId}/like` → `201 { "likeCount": 6, "liked": true }`. 이미 추천했으면 `409 ALREADY_LIKED`, 없거나 삭제한 글이면 `404`. 자기 글도 추천할 수 있습니다(서재 좋아요와 달리 본인 제외 규칙이 prd.md에 없음, 제안).

**글 상세** `GET /api/posts/{postId}` → `200` (없거나 삭제한 글 `404`, 숫자가 아닌 `postId` `400`). `viewCount`는 이번 조회를 더한 값입니다.

```json
{
  "postId": 31, "category": "RECOMMEND", "title": "겨울에 읽기 좋은 책", "content": "...",
  "writer": { "memberId": 1, "nickname": "책벌레" },
  "book": { "workId": 12, "isbn13": "9788932917245", "title": "어린 왕자", "thumbnailUrl": "https://..." },
  "viewCount": 40, "likeCount": 5, "commentCount": 3,
  "createdAt": "2026-11-26T10:00:00", "updatedAt": "2026-11-26T10:00:00",
  "liked": false, "mine": false
}
```

- `GENERAL` 글은 `book`이 `null`입니다. `book`의 값은 글에 연결한 판본의 것이고, 표지가 없으면 `thumbnailUrl`은 `null`입니다.
- `mine`이 `true`일 때만 프론트가 수정·삭제 버튼을 보여 줍니다(권한 검사는 서버가 다시 함).
- "이 책의 대화방"은 `GET /api/works/{workId}/rooms`로 부릅니다.
- 삭제된 댓글은 목록에 남고 `"deleted": true`, 내용은 비워서 보냅니다("삭제된 댓글입니다").

**댓글** (2026-11-30)

```json
// GET /api/posts/{postId}/comments → 200: 페이지 없이 배열, 오래된 순(같으면 commentId 순)
[
  { "commentId": 5, "writer": { "memberId": 2, "nickname": "밤독서" }, "content": "저도 좋았어요",
    "createdAt": "2026-11-26T10:05:00", "updatedAt": "2026-11-26T10:05:00", "deleted": false, "mine": false },
  { "commentId": 6, "writer": null, "content": "",
    "createdAt": "2026-11-26T10:07:00", "updatedAt": "2026-11-26T10:07:00", "deleted": true, "mine": false }
]
```

- 작성 `POST /api/posts/{postId}/comments` `{ "content": "..." }` → `201`, 수정 `PATCH /api/comments/{commentId}` 같은 본문 → `200`. 둘 다 위 항목 한 건을 돌려줍니다.
- `content`는 앞뒤 공백을 빼고 1~500자입니다. 어기면 `400 INVALID_INPUT`(`errors[].field = "content"`).
- 삭제 `DELETE /api/comments/{commentId}` → `204`.
- 남의 댓글 수정·삭제는 `403 FORBIDDEN`. 없는 댓글, 이미 삭제한 댓글, 삭제한 글의 댓글은 `404 NOT_FOUND`입니다. 삭제한 글에는 댓글을 읽거나 쓸 수 없습니다(`404`).
- 삭제한 댓글은 작성자도 보내지 않습니다(`writer: null`). 글의 `commentCount`는 삭제하지 않은 댓글 수입니다.

## 8. 공지와 신고 (`notice`, `report`)

| 메서드 | 경로 | 권한 | 설명 | 우선순위 |
|---|---|---|---|---|
| GET | `/api/notices?display=&page=&size=` | 누구나 | 공지 목록. `display` = `HOME`(홈 공지사항) / `COMMUNITY`(커뮤니티). `BOTH` 공지는 양쪽에 다 나옴 | 중요 |
| GET | `/api/notices/{noticeId}` | 누구나 | 공지 상세 | 중요 |
| POST | `/api/reports` | 회원 | 신고 접수 | 중요 |

**신고** `POST /api/reports` → `201`

```json
{ "targetType": "POST", "targetId": 31, "reason": "ETC", "detail": "책과 관계없는 광고 링크" }
```

- `targetType`: `ROOM` / `POST` / `COMMENT`. `reason`: `SPAM` / `ABUSE` / `OBSCENE` / `OFF_TOPIC` / `ETC`(이때 `detail` 필수).
- 같은 대상을 다시 신고하면 `409 ALREADY_REPORTED`(prd.md 4.8).

구현(2026-12-01) 확정 내용:

```json
{ "reportId": 18, "targetType": "POST", "targetId": 31, "reason": "ETC", "status": "PENDING", "createdAt": "2026-12-01T13:04:00" }
```

- 응답은 접수된 신고 한 건이고 `status`는 항상 `PENDING`입니다(처리는 9장 관리자).
- `detail`은 앞뒤 공백을 빼고 비면 `null`로 봅니다. 500자 넘으면 `400 INVALID_INPUT`(`errors[].field = "detail"`), `ETC`인데 비었으면 `400 INVALID_INPUT`(칸 오류 없이 메시지만). 다른 사유에도 적으면 그대로 남깁니다.
- `targetType`·`reason`에 없는 값, `targetId` 누락·0 이하는 `400 INVALID_INPUT`.
- 대상이 없으면 `404 NOT_FOUND`: 없는 방, 없거나 삭제된 글, 없거나 삭제된 댓글·삭제된 글의 댓글. 대화방은 종료·폐쇄돼도 신고할 수 있습니다(지난 대화가 남아 있으므로).
- 내 글·댓글은 `400 INVALID_INPUT`(화면은 버튼을 숨김). 대화방은 방장도 신고할 수 있습니다(다른 참여자의 대화가 문제일 수 있음). 화면은 지금 방장에게만 버튼을 숨깁니다.
- 중복 신고는 DB 유니크 키 `uk_report_reporter_target`으로 막습니다. 미리 조회하지 않아 같은 신고가 동시에 와도 한 건만 들어가고 나머지는 `409`입니다.

**공지** 구현(2026-12-01) 확정 내용:

```json
// GET /api/notices?display=HOME&size=3  → 페이지 번호 방식(1.3)
{ "items": [{ "noticeId": 26, "title": "커뮤니티 이용 규칙", "display": "BOTH", "createdAt": "2026-12-01T13:03:00" }],
  "page": 0, "size": 3, "totalElements": 2, "totalPages": 1 }
// GET /api/notices/{noticeId}
{ "noticeId": 26, "title": "커뮤니티 이용 규칙", "content": "욕설과 광고는 신고해 주세요.", "display": "BOTH",
  "createdAt": "2026-12-01T13:03:00", "updatedAt": "2026-12-01T13:03:00" }
```

- `display`는 선택입니다. `HOME`이면 `HOME`·`BOTH`, `COMMUNITY`면 `COMMUNITY`·`BOTH`, 빼면 전체. 다른 값은 `400 INVALID_INPUT`.
- 최신순(`createdAt` 내림차순, 같으면 id 내림차순). `size`는 1~50, 기본 15(커뮤니티 목록과 같은 보기 개수). 홈 위젯은 `size=3`.
- 목록에는 본문을 넣지 않고 상세에서만 줍니다(목록은 제목만 보여 주므로). 작성 관리자는 화면에 "관리자"로만 보여 응답에 넣지 않습니다.
- 없는 공지는 `404 NOT_FOUND`. 공지 작성·수정·삭제는 9장 관리자 API입니다.

## 9. 관리자 (`admin`)

모든 경로가 `/api/admin`으로 시작하고 **관리자만** 부를 수 있습니다(일반 회원은 `403 FORBIDDEN`). 표는 모두 페이지 번호 방식입니다.

| 메서드 | 경로 | 설명 | 우선순위 |
|---|---|---|---|
| GET | `/api/admin/reports?status=&targetType=&page=&size=` | 신고 목록(기본 `PENDING`). 대상 요약과 같은 대상 누적 건수 포함 | 중요 |
| POST | `/api/admin/reports/{reportId}/resolve` | 처리: 대상 삭제·폐쇄 + 같은 대상 신고를 모두 `RESOLVED` | 중요 |
| POST | `/api/admin/reports/{reportId}/reject` | 반려 | 중요 |
| GET | `/api/admin/members?keyword=&page=&size=` | 회원 조회(닉네임·이메일 검색, 조회만) | 중요 |
| GET | `/api/admin/posts?keyword=&page=&size=` | 게시글 관리 목록(삭제된 글 포함) | 중요 |
| DELETE | `/api/admin/posts/{postId}` | 게시글 삭제(소프트 삭제) + 그 글의 대기 중 신고 `RESOLVED` | 중요 |
| GET | `/api/admin/comments?keyword=&page=&size=` | 댓글 관리 목록 | 중요 |
| DELETE | `/api/admin/comments/{commentId}` | 댓글 삭제(소프트 삭제) + 그 댓글의 대기 중 신고 `RESOLVED` | 중요 |
| GET | `/api/admin/rooms?status=&keyword=&page=&size=` | 대화방 관리 목록(방장·참여자 수·상태) | 중요 |
| POST | `/api/admin/rooms/{roomId}/close` | 대화방 폐쇄(`CLOSED`) | 중요 |
| POST | `/api/admin/notices` | 공지 작성 `{ "title", "content", "display" }` | 후순위 |
| PATCH | `/api/admin/notices/{noticeId}` | 공지 수정 | 후순위 |
| DELETE | `/api/admin/notices/{noticeId}` | 공지 삭제 | 후순위 |

- 관리자의 글·댓글 삭제는 7장의 본인 삭제 API와 나눠 위의 `/api/admin/**` API로 합니다. 글 상세 화면에서 관리자가 지울 때도 프론트는 이 API를 부릅니다. 이유: 관리자 행위(삭제·폐쇄·신고 처리)를 `admin` 서비스 한 곳에 모아, `post`·`chat`이 `report`를 부르지 않게 하려는 것입니다(순환 의존 방지, architecture.md 4.2).
- 관리자가 글·댓글을 직접 지우거나 방을 폐쇄하면 그 대상의 대기 중 신고도 함께 `RESOLVED`가 됩니다(prd.md 4.8, 제안). 신고 처리(`resolve`)도 같은 삭제·폐쇄 동작을 씁니다.
- 관리자 행위는 모두 로그에 남깁니다(개발_적용_가이드.md 7장).

**관리자 1차** 구현(2026-12-01, 공지 작성·수정·삭제 제외) 확정 내용:

```json
// GET /api/admin/reports?status=PENDING&targetType=POST&page=0&size=20  → 페이지 번호 방식(1.3)
{ "items": [{ "reportId": 18, "targetType": "POST", "targetId": 99,
    "target": { "text": "글 제목(댓글이면 내용 앞 80자)", "writerNickname": "작성자(방이면 방장, 없으면 null)",
                "state": "ACTIVE", "postId": 99 },
    "sameTargetCount": 2, "reason": "SPAM", "detail": null, "status": "PENDING", "reporterNickname": "신고자",
    "createdAt": "2026-12-01T13:06:00", "processedByNickname": null, "processedAt": null }],
  "page": 0, "size": 20, "totalElements": 1, "totalPages": 1 }
// GET /api/admin/members → items: { memberId, email, nickname, role, createdAt }
// GET /api/admin/posts → items: { postId, category, title, writerNickname, commentCount, createdAt, deletedAt }
// GET /api/admin/comments → items: { commentId, postId, postTitle, content, writerNickname, createdAt, deletedAt }
// GET /api/admin/rooms → items: { roomId, title, bookTitle, ownerNickname, participantCount, maxMembers, status, createdAt, lastMessageAt }
```

- 표는 모두 최신순(id 내림차순)이고 `page`는 0~100000, `size`는 1~50(기본 20)입니다. 범위를 벗어나면 `400 INVALID_INPUT`.
- 신고 목록 `status`는 기본 `PENDING`(`RESOLVED`·`REJECTED` 선택), `targetType`은 빼면 전체입니다. `target.state`는 방이면 `OPEN`·`ENDED`·`CLOSED`, 글·댓글이면 `ACTIVE`·`DELETED`이고, `target.postId`는 화면에서 글 상세로 갈 때 씁니다(댓글이면 달린 글). `sameTargetCount`는 같은 대상의 신고 수(상태 무관)입니다. 대상 요약과 건수는 한 페이지의 대상 id를 모아 종류별로 한 번씩 읽습니다.
- 검색: 회원은 닉네임·이메일, 게시글은 제목·작성자 닉네임, 댓글은 내용·작성자 닉네임, 대화방은 방 제목·책 제목. 대화방 `status`는 빼면 전체. 글·댓글 표에는 삭제된 것도 나오고(`deletedAt`), 대화방의 `ownerNickname`은 전원 퇴장으로 끝난 방이면 `null`입니다.
- 처리·반려·삭제·폐쇄는 모두 `204 No Content`입니다. 처리(`resolve`)는 대상이 방이면 폐쇄, 글·댓글이면 삭제하고 **같은 대상의 대기 중 신고를 모두** `RESOLVED`(처리자·처리 시각 기록)로 바꿉니다. 반려(`reject`)는 그 신고 한 건만 `REJECTED`로 바꾸고 대상은 그대로 둡니다.
- **이미 지운 글·댓글, 이미 폐쇄한 방**을 다시 지우거나 폐쇄해도 `204`입니다. 대상은 그대로 두고 남은 대기 중 신고만 처리 완료로 바꿉니다(신고가 여러 건 쌓인 대상을 처리하거나 두 관리자가 겹쳐 처리해도 한쪽이 오류를 보지 않게). 없는 신고·글·댓글·방은 `404 NOT_FOUND`, 처리 대기가 아닌 신고를 다시 처리·반려하면 `400 INVALID_INPUT`("이미 처리된 신고입니다.")입니다. 새 오류 코드는 만들지 않았습니다.
- 댓글 삭제는 글의 댓글 수를 하나 줄입니다(글이 이미 지워졌으면 그대로). 방 폐쇄는 상태를 `CLOSED`로 바꾸고 시스템 메시지("관리자가 대화방을 폐쇄했습니다.")를 `event: "ROOM_CLOSED"`로 보냅니다(4.2). 종료(`ENDED`)된 방도 폐쇄할 수 있고, 참여자는 지난 메시지를 계속 읽습니다.
- 글·댓글의 관리자 조회·삭제 쿼리는 `post` 패키지와 따로 `admin` 패키지 저장소에 둡니다(삭제된 행도 보여야 하고, 본인 글 기준으로 바뀌는 `post` 쪽 쿼리에 영향을 주지 않게).

**공지 관리** 구현(2026-12-01) 확정 내용:

```json
// POST /api/admin/notices → 201, PATCH /api/admin/notices/{noticeId} → 200 (요청 모양은 둘이 같음)
{ "title": "커뮤니티 이용 규칙", "content": "욕설과 광고는 신고해 주세요.", "display": "BOTH" }
// 응답은 8장 공지 상세와 같은 모양
{ "noticeId": 26, "title": "커뮤니티 이용 규칙", "content": "욕설과 광고는 신고해 주세요.", "display": "BOTH",
  "createdAt": "2026-12-01T13:03:00", "updatedAt": "2026-12-01T15:24:00" }
// DELETE /api/admin/notices/{noticeId} → 204
```

- 목록·상세용 관리자 API는 따로 두지 않고 8장 `GET /api/notices`(`display`를 빼면 전체)·`GET /api/notices/{noticeId}`를 씁니다. 관리자 화면도 같은 목록을 봅니다.
- 수정도 세 칸을 모두 받습니다(화면 폼이 늘 전체를 보내므로 일부만 바꾸는 규칙을 두지 않음). 작성 관리자(`admin_id`)는 처음 쓴 사람 그대로입니다.
- 제목·본문은 앞뒤 공백을 빼고 검사합니다. 제목 비었거나 100자 초과(`notice.title` 칼럼 길이), 본문 비었거나 10,000자 초과(게시글과 같은 한도), `display` 누락이면 `400 INVALID_INPUT`과 `errors[].field`(`title`·`content`·`display`). `display`에 없는 값은 `400 INVALID_INPUT`(칸 오류 없이 메시지만).
- 삭제는 행을 실제로 지웁니다(`notice`에 `deleted_at`이 없음, db-design.md). 없는 공지를 수정·삭제하면 `404 NOT_FOUND`.
- 목록 순서는 작성 시각(`createdAt`) 기준이라 수정해도 순서는 그대로이고 `updatedAt`만 바뀝니다.
- 작성·수정·삭제는 `admin` 패키지의 `AdminNoticeService`가 하고(관리자 행위를 admin에 모으는 위 규칙), 로그를 남깁니다. DB 스키마·`ErrorCode`·`SecurityConfig`는 그대로입니다(`/api/admin/**`가 이미 관리자만).

## 10. 권한 한눈에 보기 (Spring Security 설정용)

| 구분 | 경로 |
|---|---|
| `permitAll` | `POST /api/auth/**`, `GET /api/auth/**`, `GET /api/books/**`, `GET /api/works/*/rooms`, `GET /api/works/*/posts`, `GET /api/works/most-talked`, `GET /api/works/most-read`, `GET /api/rooms`, `GET /api/rooms/*`, `GET /api/shelves`, `GET /api/shelves/{id}`, `GET /api/shelves/by-member/{memberId}`, `GET /api/shelves/{id}/books`, `GET /api/shelves/{id}/guestbook`, `GET /api/posts/**`, `GET /api/notices/**`, `GET /files/**`, **`/ws/**`(WebSocket 연결 요청)** |
| `hasRole('ADMIN')` | `/api/admin/**` |
| `authenticated` | 나머지 `/api/**` 전부 |
| STOMP `ChannelInterceptor` | `CONNECT`(토큰 검증, 익명 거부), `SUBSCRIBE`(참여자 확인) |

- **`/ws/**`는 HTTP 단계에서 열어 둡니다.** 브라우저 WebSocket은 연결을 시작하는 HTTP 요청(업그레이드)에 `Authorization` 헤더를 붙일 수 없어서, 여기를 `authenticated`로 두면 회원도 연결 자체가 401로 실패합니다. 인증은 연결된 뒤 STOMP `CONNECT` 프레임의 헤더로 `ChannelInterceptor`가 합니다(4.2, 개발_적용_가이드.md 8장). 토큰을 URL 쿼리(`/ws?token=`)로 보내는 안은 토큰이 서버 접속 로그에 남아 버렸습니다.
| 서비스에서 추가 확인 | 비공개 서재(주인·관리자), 내 글·댓글·노트(작성자), 방명록 삭제(작성자·서재 주인·관리자), 방 설정·종료(방장), 메시지 조회(참여자·관리자) |

- `GET /api/shelves/me`처럼 `/api/shelves/{id}`와 겹치는 경로는 `me`를 먼저 등록해 `permitAll`에 걸리지 않게 합니다.
- `GET /api/rooms?scope=MINE`은 경로가 `permitAll`이므로 서비스에서 로그인 여부를 확인해 `401`을 돌려줍니다.

## 11. 미확정·확인할 점

- 방 제목·게시글 제목 글자 수(db-design.md 8장과 같이 정함). 토큰 방식과 비밀번호·닉네임 규칙은 2026-11-26 제안으로 정함(1.2, 2장).
- 홈 "내 대화방" 위젯 개수. (대화방 최대 인원 2~100, 목록 기본 `size` 20, 검색 대상, 종료된 방 입장 규칙은 2026-12-01 4.1에서 정함)
- 게시글 조회 수 중복 방지 여부.
- (확정 2026-12-03: 10초) STOMP 하트비트 간격(4.2). SockJS 미사용과 사건 알림(`event`) 형식은 2026-12-01에 정함.
- (확정, 2026-11-30) 게시글 제목은 1~100자, 본문 10,000자 이하, 댓글 500자 이하(7장).
- 재독 가이드 응답 형식.
- 책 검색 호출 제한 횟수: 2026-11-30 제안값으로 구현(3장). 실제 사용량을 보고 조정.
- 서재 꾸미기: 아이템 목록·기준값, `theme` 값 형식, 3D 보기용 표지 이미지 프록시 필요 여부.

## 변경 이력

- 2026-12-03(hyunbin PC, 3): 5.1 사진 등록·표지 업로드의 `spineColor`가 올린 이미지의 대표 색이 됨, 카카오·기본 표지로 되돌리면 ISBN13 규칙 색.
- 2026-12-03(hyunbin PC, 3): 5.1 아이템 예시를 스탠드(`FLOOR_LAMP`)로 바꿈(아이템 5개로 줄임, `V5`).
- 2026-12-03(hyunbin PC, 2): 5.1 사진으로 책 등록 `POST /api/shelves/me/books/photo` 추가(`book.isbn13` null = 사진 책), 3장 많이 완독한 책에서 사진 책 제외.
- 2026-12-03(hyunbin PC): 5.1 아이템 자유 배치(shelf-3d.md 6.2). `PUT .../items/{itemId}/slot`을 `.../placement`(면·좌표·회전)로 바꾸고, 아이템 목록·`decor.placedItems`의 `slot`을 `placement` 객체로, `decor.slots` 없앰. DB는 V3.
- 2026-12-01(12, ⑧ 통계): 5.1 `GET /api/shelves/me/stats`, 5.2 `GET /api/shelves/{shelfId}/stats` 추가(그 해 월별 완독 수 12개·완독 수·완독한 책 수·재독 수·많이 읽은 저자 3명·고를 연도, 한국 날짜 기준, 재독은 이력마다, `year` 2000~올해). 스키마 변경 없음.
- 2026-12-01(sihyeon PC): 6장 재독 가이드 구현에 맞춰 확정. AI는 Google Gemini API 무료 등급, 응답 모양(관점·읽는 방법·질문 칸, `createdAt`), 만들기도 200, AI에 보내는 값, 회원별·전체 하루 횟수 제한(제안), 상황별 429·502 문구, 저장 형식(JSON).
- 2026-12-01(sihyeon PC): 9장 공지 관리(작성·수정·삭제) 구현에 맞춰 확정. 요청·응답 모양(201·200·204), 수정도 세 칸 모두, 입력 검사와 오류 칸, 실제 삭제, 목록·상세는 8장 공개 API를 그대로 씀.
- 2026-12-01(sihyeon PC): 2장 마이페이지 W-17 구현에 맞춰 확정. 마이페이지 내 정보 `GET /api/members/me/profile` 추가(이메일·가입일), 닉네임 변경 응답·같은 닉네임은 200, 비밀번호 변경 오류 칸(`newPassword`·`newPasswordConfirm`, 현재 비밀번호 불일치는 errors 없는 400), 내가 쓴 글·내 댓글 응답 모양·`size` 15·30·50·삭제된 글과 댓글 제외, 조회는 `member` 패키지.
- 2026-12-01(sihyeon PC): 9장 관리자 1차(신고 처리·반려, 글·댓글 삭제, 방 폐쇄, 회원·글·댓글·방 표) 구현에 맞춰 확정. 응답 모양, 기본 페이지 크기 20, 이미 처리된 대상은 다시 해도 204, 처리 대기가 아닌 신고는 400, 폐쇄 시 ROOM_CLOSED 시스템 메시지.
- 2026-12-01(sihyeon PC): 8장 신고·공지 구현에 맞춰 확정. 신고 응답 모양, 기타 내용·대상 확인(없거나 삭제된 대상 404, 내 글·댓글 400, 종료·폐쇄된 방은 신고 가능), 중복은 유니크 키로 409. 공지 목록은 페이지 번호·본문 없음, `display` 선택·`BOTH` 포함, 상세 모양.
- 2026-12-01(sihyeon PC): 6장 독서 노트 구현에 맞춰 확정. 노트 한 건 응답 모양(작품 정보·출처 방), 목록은 무한 스크롤, 입력 규칙, 서재에 없는 책에도 작성 가능, 빠른 메모는 참여 중인 방·같은 작품만, 남의 노트는 404.
- 2026-12-01(11, ⑧ 표지 업로드): 5.1 표지 업로드 구현에 맞춰 확정(multipart `file`, 확장자·Content-Type·매직 바이트 모두 확인, 이전 업로드 파일 정리, 담기는 기본 표지로 담은 뒤 업로드). 1.4 오류 코드 `FILE_TOO_LARGE`·`INVALID_FILE_TYPE` 추가. 스키마 변경 없음.
- 2026-12-01(10, ⑧ 서재 꾸미기): 5.1 성장 단계 표현·아이템 해금·배치 구현에 맞춰 확정(`decor.maxReadCount`·`decor.slots` 추가, `placedItems`에 `name`, 완독 `unlocked.items` 실제 값, 아이템 목록·놓기 API의 오류·잠금·해금 판정, 스키마 변경 없음).
- 2026-12-01(9, ⑧ 서재 좋아요·방명록): 5.2 좋아요·취소·방명록 조회·작성·삭제 구현에 맞춰 확정(좋아요 응답 `201 { likeCount, liked }`, 취소는 누르지 않았어도 204, 동시 요청은 서재 행 잠금, 방명록 최신순·`size` 1~50 기본 10·`deletable`, 작성 1~300자, 비공개는 403 PRIVATE_SHELF). 서재 정보 `liked`를 실제 값으로.
- 2026-12-01(8, H3): 3장 `GET /api/works/{workId}/posts`(책추천 글만 최신순, 무한 스크롤, 없는 작품 404), 7장 `GET /api/posts/weekly-popular`(최근 7일·추천 1개 이상, 인기글 순서, size 1~10) 구현에 맞춰 확정.
- 2026-12-01(7, H2): 3장 "책" 메뉴 첫 화면 목록 구현에 맞춰 확정(`size` 1~20·400, 종료된 방 메시지도 셈, 같은 값일 때 순서, 완독 수는 서재 단위 중복 제거, 제목·저자는 작품 값, 1분 캐시, `book` 패키지 읽기 전용 쿼리). 둘째 목록 이름을 "회원들이 많이 완독한 책"으로 바꿈(사이트에서 읽는다는 오해 방지).
- 2026-12-01(6, H1): 5.1 공개 설정 `PATCH /api/shelves/me`(isPublic만, theme은 ⑧), 5.2 서재 탐색·서재 정보·책장 구현에 맞춰 확정(요청 범위, 정렬 기준, 책등 미리보기, liked는 ⑧ 전까지 false, 관리자는 DB 권한).
- 2026-12-01(5): 3장 `GET /api/works/{workId}/rooms` 구현에 맞춰 확정(진행 중인 방만, 인기순, 없는 작품 404).
- 2026-12-01(4): 4.2 실시간 채팅 구현에 맞춰 확정. 구독 주소로 오는 모양(`event` 포함), 보낸 사람도 같은 구독으로 받음, 보내기 오류 코드, 연결·구독 거부는 ERROR 프레임(`message` = 오류 코드, 본문 = 오류 JSON, 연결 닫힘), 보내기는 `/app/**`만·구독은 주소 전체 비교. 4.1 입장 순서를 "구독 → 메시지 불러오기"로 바로잡음(반대 순서는 그사이 메시지를 놓침).
- 2026-12-01(3): 4.1 메시지 불러오기(`size` 1~100, 관리자는 DB 권한 기준, 나간 사람은 403), 참여자 목록 응답 모양(제안), 방 설정 변경(보낸 값만, 태그는 통째로, 종료된 방 409, 빈 요청은 변경 없음), 방 종료(204, 참여자는 남아 읽기) 구현에 맞춰 확정.
- 2026-12-01(2): 4.1 대화방 목록·카드·개설·입장·나가기 구현에 맞춰 확정. 검색 대상(방 제목·태그·작품 제목), `page`·`size` 범위, 범위와 맞지 않는 정렬은 400, 같은 값일 때 id순, 개설 입력 규칙(제목 1~30자, 태그 3개·10자, 최대 인원 2~100)과 오류 칸, 종료된 방은 참여 중인 사람만 입장, 이미 참여 중이면 그대로 200, 나가기 규칙과 시스템 메시지 문구. 11장에서 정해진 항목 정리.
- 2026-12-01: SockJS를 쓰지 않기로 확정(4.2, 순수 WebSocket + STOMP).
- 2026-11-30(5, ⑤ 서재): 5.1 내 서재 구현에 맞춰 확정(공통 401·403·404, 책장 목록은 배열, 담기 기본값·표지 없는 판본, 변경·완독·순서·빼기 규칙, `unlocked`는 완독한 응답에만, `placedItems`·`unlocked.items`는 ⑧ 전까지 `[]`). 3장 `inMyShelf`·`readerCount`를 실제 값으로.
- 2026-11-30(⑥ 커뮤니티): 7장을 구현 전에 확정. 목록 요청 범위(`keyword` 100자, `page` 0~100000)·검색 방식·정렬, 작성·수정 입력 규칙과 응답 `{ "postId" }`, 수정은 모든 칸 전송, 추천 응답 `201 { "likeCount", "liked" }`·자기 글 추천 허용(제안), 댓글 응답 모양(배열, 삭제 댓글은 `writer: null`)·상태 코드·오류.
- 2026-11-30(4): 3장 책 검색·상세 구현에 맞춰 확정. 검색 입력 범위(`query` 1~100자, `page` 0~49, `size` 1~50, `target`·`sort` 허용값)와 오류 칸, 캐시 10분, 호출 제한 제안값(비회원 IP 1분 30·하루 500, 회원 1분 60·하루 1,000)과 `Retry-After`, 상세는 저장하지 않음, 상세 응답에 `translators` 추가, ISBN13 형식(검사 숫자)·오류 코드, `inMyShelf`·`readerCount`는 ⑤ 전까지 `false`·0. 1.5에 `getOrCreateEdition` 오류 코드.
- 2026-11-30(3): 2장 회원 API 구현에 맞춰 내 정보 응답 필드 확정(`memberId`·`nickname`·`role`, 로그인 `member`와 같은 DTO), `role`은 DB 기준, 회원이 없으면 `401 LOGIN_REQUIRED`. 중복 확인에도 형식 규칙 적용(틀리면 `400`), 비밀번호 확인 불일치는 `passwordConfirm` 칸으로 알림, 입력 규칙의 실제 정규식(완성형 한글만, 비밀번호 공백 불가) 명시.
- 2026-11-30(2): 2장에 내 정보 `GET /api/members/me` 응답의 최소 필드(`memberId`, `nickname`, `role`) 추가(프론트 뼈대가 새로고침 후 이 이름으로 읽음).
- 2026-11-30: 오류 코드 `405 METHOD_NOT_ALLOWED` 추가(지원하지 않는 메서드가 500으로 떨어지지 않게), `NOT_FOUND`에 없는 경로 포함.
- 2026-11-26(5): "책" 메뉴 첫 화면 API 2개 추가(`GET /api/works/most-talked`, `GET /api/works/most-read`, 배열 응답, 대표 판본은 가장 먼저 저장된 판본, 1분 캐시 제안), 10장 `permitAll`에 추가.
- 2026-11-26(4): 토큰 방식 제안(액세스 토큰만, 12시간, HS256, `localStorage`, 재발급 없음), 비밀번호·닉네임 입력 규칙 제안. 10장 권한표에 `/ws/**` `permitAll` 추가(브라우저 WebSocket은 업그레이드 요청에 헤더를 못 붙여 401로 연결이 실패하던 누락), STOMP 인증 행 분리.
- 2026-11-26(3): 서재 성장 단계·꾸미기 아이템 반영(prd 4.4). 서재 정보에 `decor`(단계·다음 단계·놓인 아이템), 아이템 목록·놓기 API, 완독 처리 응답에 `unlocked`, 오류 코드 `ITEM_LOCKED`·`SLOT_NOT_ALLOWED` 추가.

- 2026-11-26(2): 관리자의 게시글·댓글 삭제를 `DELETE /api/admin/posts/{postId}`, `DELETE /api/admin/comments/{commentId}`로 분리하고 7장 삭제 API는 본인만으로 변경(신고↔게시글 순환 의존 방지, architecture.md 4.2).

- 2026-11-26: 최초 작성. prd.md·db-design.md·wireframe.md 기준으로 REST 엔드포인트 9개 영역과 STOMP 경로, 공통 응답·오류·페이지 규칙, Security 경로 권한표 정리. 책은 `isbn13`만 보내고 서버가 카카오로 다시 조회하는 방식 제안.
