# 북톡 아키텍처

> 북톡이 **어떤 부품으로 나뉘고, 요청이 어떤 길로 흐르며, 왜 그렇게 나눴는지**를 한눈에 보는 지도입니다. 세부 규칙은 다시 쓰지 않고 해당 문서의 장으로 연결합니다.
> 표시: 확정되지 않은 값은 `(미확정)`, 제가 정한 설계 선택은 `(제안)`입니다. 아직 코드가 없으므로 구조는 설계 기준이며, 백엔드·프론트를 만들면서 맞춥니다.

## 1. 이 문서의 범위

| 문서 | 맡는 일 |
|---|---|
| [prd.md](prd.md) | **무엇을** 만드는가: 기능, 권한, 화면 원칙 (기준 문서) |
| [wireframe.md](wireframe.md) | 화면 목록, 상태, 이동 흐름 |
| [api-spec.md](api-spec.md) | 프론트와 백엔드 사이의 **약속**: 경로, 요청·응답, 오류 코드, STOMP 주소, 경로별 권한 |
| [db-design.md](db-design.md) | 테이블, 관계, 인덱스, ERD |
| [개발_적용_가이드.md](개발_적용_가이드.md) | 백엔드 **공통 구조 규칙**(3계층, 필터·인터셉터, 예외, 트랜잭션, 로그, JWT)과 각 결정의 근거 |
| **architecture.md (이 문서)** | 부품이 **어떻게 맞물리는가**: 시스템 구성, 요청 흐름 두 갈래, 백엔드·프론트 구조, 외부 연동 경계, 주요 설계 결정 |

## 2. 시스템 구성도

```mermaid
flowchart LR
    subgraph Browser["브라우저"]
        FE["React (Vite)<br/>localhost:5173"]
    end

    subgraph Server["Spring Boot 서버 (localhost:8080)"]
        REST["REST API<br/>/api/**"]
        WS["WebSocket + STOMP<br/>/ws"]
        FILES["정적 파일<br/>/files/**"]
    end

    DB[("MySQL 8.0<br/>booktalk")]
    UP[["업로드 폴더<br/>uploads/covers/"]]
    KAKAO["카카오 도서 검색 API"]
    AI["생성형 AI API<br/>(미확정)"]

    FE -- "JSON + JWT" --> REST
    FE <-- "STOMP 메시지 + JWT" --> WS
    FE -- "표지 이미지" --> FILES
    REST --> DB
    WS --> DB
    REST -- "KakaoAK 키 (서버만 보관)" --> KAKAO
    REST -- "재독 가이드" --> AI
    REST --> UP
    FILES --> UP
```

- **프론트와 백엔드는 별도 프로젝트**입니다. 백엔드는 화면을 만들지 않고 JSON만 돌려줍니다(개발_적용_가이드.md 1장).
- **외부 API 키는 서버에만 둡니다.** 프론트는 카카오·AI를 직접 부르지 않고 항상 우리 서버를 거칩니다(prd.md 6장).
- 오리진이 다르므로(5173 ↔ 8080) CORS 설정이 필요합니다. WebSocket 허용 오리진은 따로 설정합니다(개발_적용_가이드.md 3장).
- 서버는 한 대를 기준으로 합니다. 배포 환경은 (미확정)이며, 정해지면 이 그림에 추가합니다.

## 3. 요청 흐름

요청은 **HTTP(REST)** 와 **STOMP(실시간 채팅)** 두 갈래로 들어옵니다. 두 길은 거치는 단계가 달라서 따로 봐야 합니다.

### 3.1 HTTP 요청

```mermaid
flowchart TB
    C["React"] --> F1["① 요청 로그 필터"]
    F1 --> F2["② CORS"]
    F2 --> F3["③ JWT 인증 필터<br/>토큰 → 로그인 사용자"]
    F3 --> F4{"④ 경로 권한<br/>(Security 설정)"}
    F4 -- "거절" --> E1["401 AuthenticationEntryPoint<br/>403 AccessDeniedHandler"]
    F4 -- "통과" --> DS["DispatcherServlet"]
    DS --> I1["⑤ 검색 호출 제한 인터셉터<br/>(/api/books/search만)"]
    I1 --> CT["⑥ Controller<br/>입력 검증·서비스 호출"]
    CT --> SV["⑦ Service<br/>규칙·소유자 확인·트랜잭션·DTO 변환"]
    SV --> RP["⑧ Repository (JPA)"]
    RP --> DB[("MySQL")]
    CT -. "예외" .-> AD["@RestControllerAdvice<br/>오류 JSON"]
    SV -. "BusinessException" .-> AD
```

| 단계 | 위치 | 하는 일 | 자세히 |
|---|---|---|---|
| ①~③ | 필터 (서블릿 컨테이너) | 모든 요청 기록, CORS, 토큰을 읽어 로그인 사용자 세팅 | 가이드 3장, 8장 |
| ④ | Spring Security | 로그인 여부·관리자 여부를 경로 규칙으로 판정 | api-spec.md 10장 |
| ⑤ | 인터셉터 (스프링 컨테이너) | 카카오 쿼터 보호용 검색 호출 제한 | 가이드 4장 |
| ⑥~⑧ | 3계층 | 컨트롤러 → 서비스 → 레파지토리 | 가이드 2장 ①~⑧ |
| 오류 | 두 곳 | 컨트롤러 이후 오류는 `@RestControllerAdvice`, 필터에서 거절된 401·403은 Security 처리기. **둘 다 같은 오류 JSON**을 돌려줌 | 가이드 5장, api-spec.md 1.4 |

- 요청 로그를 맨 앞 필터에 두는 이유: ④에서 거절된 요청은 인터셉터까지 오지 않기 때문입니다.
- 권한 확인은 두 단계입니다. ④는 "로그인했는가, 관리자인가"만 보고, "방장인가, 내 글인가, 비공개 서재의 주인인가"는 ⑦ 서비스가 엔티티를 불러온 김에 확인합니다.

### 3.2 STOMP 메시지 (실시간 채팅)

```mermaid
sequenceDiagram
    participant FE as React (STOMP 클라이언트)
    participant CI as ChannelInterceptor
    participant MC as @MessageMapping 컨트롤러
    participant SV as ChatMessageService
    participant DB as MySQL
    participant BR as 메시지 브로커 (/topic)

    FE->>CI: CONNECT (Authorization: Bearer)
    CI-->>FE: 토큰 없음·위조면 연결 거부
    FE->>CI: SUBSCRIBE /topic/rooms/{roomId}
    CI->>SV: 참여자인지 확인 (서비스에 위임)
    CI-->>FE: 참여자가 아니면 구독 거부
    FE->>MC: SEND /app/rooms/{roomId}/messages
    MC->>SV: 메시지 저장 요청
    SV->>DB: 참여자·방 상태 확인 후 저장 (트랜잭션)
    SV->>BR: 커밋 후 저장된 메시지 발행
    BR-->>FE: 같은 방 구독자 전원에게 전달
    MC-->>FE: 실패 시 /user/queue/errors (@MessageExceptionHandler)
```

- **STOMP 메시지는 HTTP 필터·인터셉터를 지나지 않습니다.** 처음 연결할 때의 HTTP 업그레이드 요청만 필터를 지나고(브라우저가 이 요청에 토큰 헤더를 못 붙이므로 `/ws/**`는 `permitAll`, api-spec.md 10장), 그 뒤 오가는 메시지는 별도 통로입니다. 그래서 인증은 `ChannelInterceptor`에서 `CONNECT`·`SUBSCRIBE` 때 따로 합니다(가이드 4장, 8장). 빠뜨리기 쉬운 부분입니다.
- `SUBSCRIBE` 때 "이 방의 참여자인가"는 DB를 봐야 알 수 있으므로, `ChannelInterceptor`가 직접 조회하지 않고 `chat` 서비스의 확인 메서드를 부릅니다. 소유자·참여자 확인은 서비스가 한다는 원칙(가이드 8장)과 같습니다.
- STOMP 처리 중 오류는 HTTP의 `@RestControllerAdvice`에 닿지 않습니다. 메시지 컨트롤러의 `@MessageExceptionHandler`가 받아 같은 오류 모양으로 `/user/queue/errors`에 보냅니다(api-spec.md 4.2).
- 입장·나가기·방장 위임·방 설정 변경·종료는 **REST로 처리**하고, 서비스가 결과를 시스템 메시지로 같은 `/topic`에 발행합니다(api-spec.md 4.2). 화면 상태를 바꾸는 일은 REST, 알림은 STOMP로 나눈 것입니다.
- 메시지 브로커는 **스프링 내장 브로커(`enableSimpleBroker`)** 를 씁니다(제안). 서버 한 대 기준이라 외부 브로커(RabbitMQ 등)는 필요 없습니다. 서버를 여러 대로 늘리면 그때 바꿉니다.
- 발행은 **DB 커밋이 끝난 뒤**에 합니다(제안). 저장이 롤백됐는데 메시지가 먼저 퍼지는 일을 막기 위해서입니다.
- SockJS 사용 여부는 (미확정, api-spec.md 11장).

## 4. 백엔드 구조

### 4.1 패키지와 3계층

도메인별 패키지이고, 각 도메인 안에 `controller / service / repository / entity / dto`를 둡니다. 계층별 책임, DTO 변환 위치, 트랜잭션, 예외, 엔티티 작성 규칙은 **개발_적용_가이드.md 2장 ①~⑧**(2026-11-26 확정)을 따릅니다.

```
com.booktalk                (패키지 루트, dev-setup.md 2장)
├─ common/    설정(Security·CORS·WebSocket·JPA), 필터, 인터셉터, 예외(BusinessException·ErrorCode·전역 처리기), 공통 응답
├─ auth/      회원가입(서재 함께 생성), 이메일·닉네임 중복 확인, 로그인, JWT 발급·검증
├─ member/    내 정보, 닉네임·비밀번호 변경
├─ book/      카카오 검색, 작품·판본 저장 (BookSearchClient)
├─ chat/      대화방, 참여자, 메시지, STOMP 컨트롤러
├─ library/   서재, 서재 책, 완독 이력, 좋아요, 방명록 (FileStorage)
├─ note/      독서 노트, 재독 가이드 (AI 클라이언트)
├─ post/      게시글, 댓글, 추천
├─ notice/    공지
├─ report/    신고
└─ admin/     관리자 화면용 조회·처리 (다른 도메인 서비스를 조합)
```

**URL 앞부분과 패키지는 다를 수 있습니다.** 패키지는 "어느 데이터를 다루는가"로 정합니다. 경로만 보고 나누면 아래 API가 엉뚱한 패키지에 들어가 의존 방향이 꼬입니다.

| 경로 | 담당 패키지 | 이유 |
|---|---|---|
| `GET /api/works/{workId}/rooms` | `chat` | 대화방 목록이므로 |
| `GET /api/works/{workId}/posts` | `post` | 추천글 목록이므로 |
| `GET /api/works/most-talked` | `chat` | 메시지 수를 세는 대화방 데이터이므로. 작품·대표 판본 정보는 `book` 서비스로 채움 |
| `GET /api/works/most-read` | `library` | 완독 회원 수를 세는 서재 데이터이므로. 작품·대표 판본 정보는 `book` 서비스로 채움 |
| `GET·POST /api/works/{workId}/reread-guide` | `note` | 재독 가이드이므로 |
| `GET /api/members/me/posts`, `/me/comments` | `post` | 내가 쓴 글·댓글 목록이므로 |
| `GET /api/rooms?scope=MINE` | `chat` | 마이페이지 "참여한 대화방"도 이것을 씀 |

### 4.2 도메인 의존 방향

다른 도메인은 **그 도메인의 서비스를 거쳐서만** 부르고, 실선 화살표 방향으로만 의존합니다. 순환 의존은 금지합니다(가이드 2장 ⑥). 점선은 아래 "화면 조합용 조회" 예외입니다.

```mermaid
flowchart BT
    member["member"]
    book["book<br/>(작품·판본)"]
    chat["chat"] --> book
    chat --> member
    library["library"] --> book
    library --> member
    note["note"] --> book
    note --> member
    note --> chat
    auth["auth"] --> member
    auth --> library
    post["post"] --> book
    post --> member
    notice["notice"] --> member
    report["report"] -- "대상 확인(읽기)" --> post
    report -- "대상 확인(읽기)" --> chat
    book -. "화면 조합(읽기 전용)" .-> library
    admin["admin"] --> report
    admin --> post
    admin --> chat
    admin --> notice
    admin --> member
```

- `book`은 가장 아래 층입니다. 대화방 개설·서재 담기·책추천 글은 모두 `BookService`의 "ISBN13으로 판본 찾기, 없으면 카카오 조회 후 작품·판본 저장" 하나를 씁니다(api-spec.md 1.5). 작품 정규화 규칙(db-design.md 2장)이 이 한 곳에만 있게 하려는 것입니다.
- **관리자 행위는 `admin` 한 곳에서 조합합니다.** 관리자의 글·댓글 삭제, 방 폐쇄, 신고 처리(`resolve`)는 모두 `admin` 서비스가 ① `post`·`chat`의 삭제·폐쇄 메서드와 ② `report`의 "같은 대상 신고 모두 처리" 메서드를 한 트랜잭션에서 부릅니다. 그래서 관리자 삭제 API는 본인 삭제 API와 따로 둡니다(api-spec.md 9장).
- `report`는 신고 기록만 다루고, 신고 접수 때 대상이 있는지 확인하려고 `post`·`chat`을 읽습니다. `post`·`chat`은 `report`를 부르지 않습니다. 버린 안: 글 삭제 서비스가 신고까지 처리(`post → report`와 순환), 이벤트로 끊기(이 한 곳만 흐름을 따라가기 어려움), 대상 확인 생략(없는 글에 대한 신고가 쌓임).
- **화면 조합용 조회는 예외로 둡니다.** 책 상세·검색 결과의 `readerCount`(완독한 회원 수)와 `inMyShelf`(내 서재에 담았는지)는 서재 데이터입니다. 이 값은 `book` 안의 조합 전용 서비스(`BookDetailService` 등)가 `library`의 조회 메서드를 읽기 전용으로 불러 채웁니다(그림의 점선). 핵심 서비스(`BookService`: 작품·판본 찾기·저장)는 아무 도메인도 부르지 않고, 다른 서비스는 조합 서비스를 부르지 않으므로(맨 끝) 실제 호출에는 순환이 없습니다. 버린 안: 프론트가 서재 API를 따로 부름(화면마다 호출 증가), `book` 쿼리가 `shelf_book`을 직접 조인(⑥ 규칙 위반).
- `auth`는 회원가입 때 회원 추가와 서재 생성을 한 트랜잭션으로 하므로 `member`·`library`를 부릅니다(db-design.md 7장).
- `note`는 대화방 빠른 메모(`sourceRoomId`)를 저장할 때 그 방의 작품과 참여 여부를 확인하므로 `chat`을 부릅니다(api-spec.md 6장).

### 4.3 공통 기능 배치

| 기능 | 위치 | 자세히 |
|---|---|---|
| 요청 로그 | 필터 (맨 앞) | 가이드 3장, 7장 |
| CORS | Security 설정 + WebSocket 허용 오리진 | 가이드 3장 |
| JWT 인증 | 필터(HTTP), `ChannelInterceptor`(STOMP) | 가이드 8장 |
| 경로 권한 | Security 설정 | api-spec.md 10장 |
| 소유자·방장 확인 | 서비스 | 가이드 8장 |
| 검색 호출 제한 | 인터셉터 | 가이드 4장 |
| 트랜잭션 | 서비스 (클래스 `readOnly`, 변경 메서드 `@Transactional`) | 가이드 6장 |
| 예외 → 오류 JSON | `@RestControllerAdvice` + Security 401·403 처리기 | 가이드 5장 |
| 파일 로그 | Logback (일반·에러 파일 분리, 날짜별 보관) | 가이드 7장 |

## 5. 프론트 구조 (제안)

프론트는 아직 시작 전이라 큰 틀만 적습니다. 라이브러리 이름과 폴더 구조는 프로젝트를 만들 때 정합니다.

| 부품 | 하는 일 | 근거 |
|---|---|---|
| 레이아웃 3종 | **공통 레이아웃**(헤더 + 왼쪽 메인 + 오른쪽 로그인 영역·부가 정보, 메인만 스크롤), **내 서재 레이아웃**(오른쪽에 로그인 영역 대신 책 패널), **회원가입 레이아웃**(가입 폼만 가운데) | prd.md 5장 |
| API 클라이언트 | 모든 요청에 `Authorization: Bearer` 헤더를 붙이고, 오류 JSON의 `code`로 화면 처리를 나눔 | api-spec.md 1.2, 1.4 |
| 로그인 상태 | 토큰과 내 정보(닉네임, 권한)를 앱 전체에서 공유. 로그인 성공 시 **현재 화면의 API를 다시 부르기만** 하면 회원 기준 화면으로 바뀜 | prd.md 3장, api-spec.md 1.2 |
| 라우트 가드 + 401 처리 | 회원 전용 화면(내 서재, 마이페이지, 관리자)에 비회원·만료 토큰으로 들어오면 홈으로 보내고 로그인 안내 + 로그인 영역 강조 | prd.md 3장, 가이드 8장 |
| STOMP 클라이언트 | 대화방 화면에서만 연결, 나가면 해제. `/user/queue/errors`도 구독 | api-spec.md 4.2 |
| 목록 불러오기 | 무한 스크롤(`Slice`), 페이지 번호(`Page`), 이전 메시지(커서) 세 가지 | api-spec.md 1.3 |

- 라이브러리 (제안, dev-setup.md 5장): 라우터 `react-router`, HTTP `axios`, STOMP `@stomp/stompjs`, 아이콘 `lucide-react`. 서재 드래그 라이브러리는 (미확정).
- 토큰은 `localStorage`에 보관하고 재발급 없이 12시간 쓴다(제안, api-spec.md 1.2).

## 6. 외부 연동 경계

바뀔 수 있는 외부 연동은 **인터페이스 뒤에 두고**, 서비스는 인터페이스에만 의존합니다(가이드 2장 ③). 구현을 바꿔도 서비스 코드는 그대로입니다.

| 인터페이스 | 지금 구현 | 바뀔 수 있는 경우 | 보호 장치 |
|---|---|---|---|
| `BookSearchClient` | 카카오 도서 검색 API | 다른 도서 API로 교체 | 검색 결과 짧게 캐시(Spring Cache, 서버 메모리), 검색 호출 제한 인터셉터, 책을 고른 시점에 DB 저장 후 이후에는 DB에서 읽기 |
| `FileStorage` | `LocalFileStorage` (서버 `uploads/covers/`, `/files/**`로 제공) | 배포 시 S3 등 | jpg·png·webp, 2MB 이하 (미확정) |
| AI 클라이언트 (이름 미정) | (미확정, 서비스 미정) | 다른 생성형 AI로 교체 | 실패 시 `502 AI_API_ERROR`, 결과는 DB에 저장해 다시 부르지 않음 |

- 외부 호출 실패는 서비스에서 `BusinessException`(`BOOK_API_ERROR`, `AI_API_ERROR`)으로 바꿔 던지고, 원인은 로그에만 남깁니다.
- 키는 서버 환경변수(`.env.local`의 값)에서만 읽습니다.

## 7. 주요 설계 결정

| 결정 | 이유 | 근거 문서 |
|---|---|---|
| 3계층 (컨트롤러 → 서비스 → 레파지토리) | 같은 규칙을 여러 입구(REST·STOMP, 개설·담기·추천글)가 쓰고, 한 동작이 여러 테이블을 바꾸며, 외부 API를 교체할 수 있어야 함 | 가이드 2장 |
| 응답은 서비스가 만든 DTO, 엔티티는 서비스 밖으로 안 나감 | 카드·상세 응답이 지연 로딩되는 연관 엔티티를 많이 쓰므로 트랜잭션 안에서 변환해야 안전 | 가이드 2장 ②, 6장 |
| JWT, 세션 없음(`STATELESS`) | 프론트·백엔드 오리진이 달라 쿠키 세션이 번거롭고, STOMP 연결까지 토큰 하나로 인증, 로그인 후 새로고침 없이 화면 전환 | 가이드 8장 |
| STOMP도 JWT로 인증, 익명 연결 없음 | 비회원은 대화방 겉만 보는 규칙을 연결 단계에서 지킴 | prd.md 4.3 |
| 작품과 판본 분리 | 같은 작품의 여러 판본(ISBN)을 대화방·추천글에서는 하나로 묶고, 서재에는 판본으로 담기 위해 | prd.md 4.2, db-design.md 2장 |
| 카카오 도서 API (국립중앙도서관 대신) | 표지·소개 비율이 월등히 높음 | prd.md 4.2, 6장 |
| MySQL만 사용, Redis 없음 | 서버 한 대 규모라 캐시는 서버 메모리로 충분 | 가이드 1장 |
| 상태 변경은 REST, 실시간 알림은 STOMP | 입장·나가기 같은 사건을 오류 처리·트랜잭션이 명확한 REST로 하고, 결과만 방 안에 알림 | api-spec.md 4.2 |
| 스프링 내장 STOMP 브로커 (제안) | 서버 한 대 기준, 외부 브로커 운영 부담 없음 | 이 문서 3.2 |

## 8. 미확정

- 배포 환경(로컬 시연 / 클라우드)과 그에 따른 파일 저장소·CORS 오리진.
- 생성형 AI 서비스.
- SockJS 사용 여부.

## 변경 이력

- 2026-11-26(6): "책" 메뉴 첫 화면 API 2개의 담당 패키지 추가(`most-talked`는 `chat`, `most-read`는 `library`). 기존 의존 방향(`chat`·`library` → `book`) 안에서 처리되어 그림은 그대로.
- 2026-11-26(5): dev-setup.md 작성에 따라 패키지 루트·프론트 라이브러리·토큰 보관 위치 반영, 3.2에 `/ws/**` `permitAll` 이유 추가, 미확정에서 정해진 항목 제거.
- 2026-11-26(4): 외부 요구 사항을 근거로 든 문장을 빼고 북톡 기준 근거로 바꿈(1장 문서 표, 7장 3계층·JWT 결정 이유).
- 2026-11-26(3): 순환 의존 2건 해소. 관리자 삭제·폐쇄·신고 처리는 `admin`이 조합하고 `post`·`chat`은 `report`를 부르지 않음(관리자 삭제 API 분리, api-spec.md 9장). 책 상세의 서재 값은 `book`의 조합 전용 서비스가 `library`를 읽기 전용으로 부르는 예외로 둠.
- 2026-11-26(2): api-spec·db-design과 정합성 점검. 회원가입을 `auth`로 옮김, URL 앞부분과 담당 패키지 대응표 추가, 의존 방향에 `note → chat`·`auth → member, library` 추가, STOMP 구독 확인은 서비스에 위임·STOMP 오류는 `@MessageExceptionHandler`로 명시.

- 2026-11-26: 최초 작성. 시스템 구성도, HTTP·STOMP 요청 흐름, 백엔드 패키지와 도메인 의존 방향, 공통 기능 배치, 프론트 구조(제안), 외부 연동 경계, 주요 설계 결정.
