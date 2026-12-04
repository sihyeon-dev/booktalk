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
- 서버는 한 대를 기준으로 합니다. 배포는 프록시(nginx) 한 주소로 화면·API·WebSocket을 묶어 Cloudflare Tunnel로 공개하며, 이 경우 브라우저 입장에서 오리진이 하나라 REST는 CORS 검사를 받지 않습니다. 대화방(`/ws`)은 같은 주소여도 허용 오리진 목록에 있어야 연결됩니다(deploy.md 4.2).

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
- 발행은 **DB 커밋이 끝난 뒤**에 합니다. 저장이 롤백됐는데 메시지가 먼저 퍼지는 일을 막기 위해서입니다. 구현(2026-12-01): 서비스는 메시지를 저장하고 `ChatMessageCreatedEvent`를 발행만 하고, `ChatMessageBroadcaster`의 `@TransactionalEventListener(AFTER_COMMIT)`가 `/topic/rooms/{roomId}`로 보냅니다. REST(입장·나가기 등의 시스템 메시지)와 STOMP(일반 메시지)가 같은 길로 나갑니다.
- 인증 인터셉터(`StompAuthChannelInterceptor`)와 그 등록(`StompInterceptorConfig`)은 `chat` 패키지에, 브로커·엔드포인트 설정(`WebSocketConfig`)과 ERROR 프레임 처리기(`StompErrorHandler`)는 `common`에 둡니다. 인터셉터가 `chat` 서비스를 부르므로 `common`이 `chat`에 의존하지 않게 나눈 것입니다(스프링은 모든 `WebSocketMessageBrokerConfigurer`를 함께 적용).
- SockJS는 쓰지 않습니다(2026-12-01, 이유는 api-spec.md 4.2).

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
├─ library/   서재, 서재 책, 완독 이력, 좋아요, 방명록 (FileStorage를 씀. 저장소 구현은 common.storage, 6장)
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

## 5. 프론트 구조 (2026-11-30 뼈대 구현)

라이브러리 버전·폴더 구조·화면 경로는 [dev-setup.md](dev-setup.md) 5장에 있습니다. 여기는 부품의 역할과 동작 방식만 둡니다.

| 부품 | 하는 일 | 근거 |
|---|---|---|
| 레이아웃 3종 | **공통 레이아웃**(헤더 + 왼쪽 메인 + 오른쪽 로그인 영역·부가 정보, 메인만 스크롤), **내 서재 레이아웃**(오른쪽에 로그인 영역 대신 책 패널), **회원가입 레이아웃**(가입 폼만 가운데) | prd.md 5장 |
| API 클라이언트 | 모든 요청에 `Authorization: Bearer` 헤더를 붙이고, 오류 JSON의 `code`로 화면 처리를 나눔 | api-spec.md 1.2, 1.4 |
| 로그인 상태 | 토큰과 내 정보(닉네임, 권한)를 앱 전체에서 공유. 로그인 성공 시 **현재 화면의 API를 다시 부르기만** 하면 회원 기준 화면으로 바뀜 | prd.md 3장, api-spec.md 1.2 |
| 라우트 가드 + 401 처리 | 회원 전용 화면(내 서재, 마이페이지, 관리자)에 비회원·만료 토큰으로 들어오면 홈으로 보내고 로그인 안내 + 로그인 영역 강조 | prd.md 3장, 가이드 8장 |
| STOMP 클라이언트 | 대화방 화면에서만 연결, 화면을 떠나면 연결만 해제(참여는 유지). `/user/queue/errors`도 구독 (구현 2026-12-01: `chat/useRoomSocket.js`) | api-spec.md 4.2 |
| 목록 불러오기 | 무한 스크롤(`Slice`), 페이지 번호(`Page`), 이전 메시지(커서) 세 가지 | api-spec.md 1.3 |

- 라이브러리 (dev-setup.md 5장): 라우터 `react-router`, HTTP `axios`, STOMP `@stomp/stompjs`, 아이콘 `lucide-react`. 서재 책 순서 바꾸기는 라이브러리 없이 브라우저 기본 drag and drop을 씀.
- 토큰은 `localStorage`에 보관하고 재발급 없이 12시간 쓴다(api-spec.md 1.2). 회원 요약·만료 시각도 함께 둔다(dev-setup.md 5.1).

### 5.1 로그인 상태가 바뀔 때의 흐름 (2026-11-30)

```mermaid
flowchart TD
    A["API 응답 401 LOGIN_REQUIRED<br/>(axios 응답 인터셉터)"] --> B{"요청에 실은 토큰이<br/>지금 저장된 토큰과 같은가"}
    B -- "같음(만료·위조)" --> C["토큰 삭제 → 비회원<br/>authVersion + 1<br/>'로그인이 만료되었습니다' 강조"]
    B -- "토큰 없이 보냄" --> D["그 자리에서 로그인 영역 강조만<br/>(authVersion 그대로)"]
    B -- "이미 지워졌거나 바뀜" --> E["무시(늦게 도착한 응답)"]
    C --> F{"지금 화면이 회원 전용인가"}
    F -- "예" --> G["가드가 홈으로 보내고<br/>홈의 로그인 영역 강조"]
    F -- "아니오" --> H["메인 영역을 다시 마운트 →<br/>같은 API를 비회원 기준으로 다시 부름"]
```

- **로그인 후 다시 불러오기**: 로그인·로그아웃·만료로 회원 ↔ 비회원이 바뀔 때마다 `authVersion`이 1 오르고, 레이아웃이 이것을 메인 영역 `<Outlet>`의 `key`로 줍니다. 메인 화면이 다시 마운트되어 자기 API를 다시 부르므로 화면마다 따로 처리하지 않아도 회원 기준 값(`joined`, `mine` 등)으로 바뀝니다(prd.md 3장, api-spec.md 1.2). 오른쪽 로그인 영역은 `key` 밖에 두어 입력값·포커스를 잃지 않습니다.
  - 고르지 않은 안: 화면마다 `useEffect` 의존성에 `authVersion`을 넣는 방식. 스크롤·입력 상태를 지킬 수 있지만, 화면을 만들 때마다 빠뜨릴 수 있고 빠뜨리면 로그인해도 버튼이 비회원 상태로 남습니다. 다시 마운트로 잃는 것은 메인 스크롤 위치와 불러온 목록뿐이고, 로그인 전에는 회원 전용 입력(댓글 등)을 시작할 수 없으므로(prd.md 3장 1번) 잃을 입력이 없습니다.
  - **무한 재요청 방지**: `authVersion`은 토큰이 실제로 있다가 지워질 때만 올립니다. 토큰 없이 보낸 요청의 `401`까지 올리면 "다시 마운트 → 같은 요청 → 401 → 다시 마운트"가 반복됩니다.
  - `401 LOGIN_FAILED`(로그인 실패)는 인터셉터가 건드리지 않고 로그인 영역이 입력칸 아래 오류로 보여 줍니다.
- **로그인 영역 강조**: 회원 전용 동작을 누르면 `requireLogin(문구)`을 부릅니다. 강조 요청에는 그 화면 주소가 붙어, 다른 메뉴로 옮기면 강조가 사라집니다. 가드가 홈으로 보낼 때는 주소를 `/`로 줍니다.
- **가드**: `RequireMember`는 비회원이면 홈으로 보내며 "로그인이 필요한 화면입니다"(만료면 "로그인이 만료되었습니다")를 강조합니다. 회원 전용 화면에서 직접 로그아웃한 경우에는 안내 없이 홈으로만 보냅니다. `RequireAdmin`은 일반 회원이면 홈으로 보내고 토스트로 "권한이 없습니다."를 띄웁니다.
- **오류 모양**: 모든 API 오류는 `ApiError { status, code, message, errors }`(api-spec.md 1.4)로 바뀌어 화면에 옵니다. 서버에 닿지 못하면 `status 0`, `code NETWORK_ERROR`입니다. 화면은 `code`로 처리를 나눕니다.
### 5.2 대화방 채팅 화면의 흐름 (2026-12-01)

- **여는 순서**: ① `POST /join`(이미 참여 중이면 그대로) ② STOMP 연결 → 방 주소·오류 큐 구독 ③ `GET /messages`(최근 30건). 구독을 먼저 해야 그사이 메시지를 놓치지 않고, 두 쪽에서 온 같은 메시지는 `messageId`로 합칩니다(api-spec.md 4.1).
- **재연결**: `@stomp/stompjs`가 3초마다 다시 연결합니다. 재연결된 연결에는 이전 구독이 없으므로 연결될 때마다(`onConnect`) 다시 구독하고 최근 메시지를 다시 불러와 끊긴 사이를 채웁니다. 토큰은 연결 시도마다 저장소에서 다시 읽습니다.
- **거부**: ERROR 프레임의 오류 코드가 `LOGIN_REQUIRED`·`NOT_PARTICIPANT`·`FORBIDDEN`이면 자동 재연결을 멈추고 안내합니다(그대로 두면 3초마다 같은 거부가 반복됨).
- **내 메시지**: 보내기 전에 화면에 미리 그리지 않고, 구독으로 돌아온 것만 그립니다. 서버에 저장된 것만 보이고 순서도 서버 `messageId`를 따릅니다. 대가: 보낸 뒤 돌아오기까지 아주 짧은 지연이 있습니다.
- **사건 알림**: `JOIN`·`LEAVE`·`OWNER_CHANGED`면 참여자 목록을, 방 상태·설정 사건이면 방 카드를 다시 불러옵니다. `ROOM_ENDED`·`ROOM_CLOSED`면 입력창이 읽기 전용 안내로 바뀝니다.
- **한글 입력**: Enter로 보낼 때 한글 조합 중(`isComposing`)이면 무시합니다. 그러지 않으면 조합 중인 마지막 글자가 입력창에 남거나 따로 보내집니다(개설 팝업의 태그 입력도 같음).
- **스크롤**: 메시지 영역만 스크롤합니다. 새 메시지는 보던 곳이 맨 아래거나 내가 보낸 것일 때만 맨 아래로 따라가고, 이전 메시지를 위에 붙일 때는 늘어난 높이만큼 내려 보던 곳을 지킵니다.

- **오른쪽 영역 내용**: 화면은 `<AsideExtra>`로 오른쪽 영역에 내용을 넣습니다(공통 레이아웃에서는 로그인 영역 아래 부가 정보, 내 서재에서는 책 패널).

## 6. 외부 연동 경계

바뀔 수 있는 외부 연동은 **인터페이스 뒤에 두고**, 서비스는 인터페이스에만 의존합니다(가이드 2장 ③). 구현을 바꿔도 서비스 코드는 그대로입니다.

| 인터페이스 | 지금 구현 | 바뀔 수 있는 경우 | 보호 장치 |
|---|---|---|---|
| `BookSearchClient` | 카카오 도서 검색 API | 다른 도서 API로 교체 | 검색 결과 짧게 캐시(Spring Cache, 서버 메모리), 검색 호출 제한 인터셉터, 책을 고른 시점에 DB 저장 후 이후에는 DB에서 읽기 |
| `FileStorage` | `LocalFileStorage` (서버 `uploads/covers/`, `/files/**`로 제공) | 배포 시 S3 등 | jpg·png·webp, 2MB 이하, 확장자·Content-Type·매직 바이트 확인(2026-12-01 구현, 아래) |
| `RereadGuideClient` (`note`) | `GeminiRereadGuideClient`: Google Gemini API 무료 등급(`gemini-3.5-flash-lite`, `generateContent`, 키는 `x-goog-api-key` 헤더, 답 모양은 JSON 스키마로 지정) (2026-12-01) | 다른 생성형 AI나 유료 등급으로 교체 | 결과는 DB에 저장해 다시 부르지 않음, 회원별·전체 하루 생성 횟수 제한, AI 호출 중에는 트랜잭션을 잡지 않음, 실패 시 `502 AI_API_ERROR`·한도 초과는 `429`(api-spec.md 6장), 다시 시도 안 함, 로그에 키·노트 내용 안 남김 |

- 외부 호출 실패는 서비스에서 `BusinessException`(`BOOK_API_ERROR`, `AI_API_ERROR`)으로 바꿔 던지고, 원인은 로그에만 남깁니다.

**파일 저장 구현 (2026-12-01, ⑧ 표지 업로드)**

- **위치**: 인터페이스 `FileStorage`와 `LocalFileStorage`, 설정 `UploadProperties`(`booktalk.upload.dir`·`cover-max-size`), 정적 제공 `FileStorageWebConfig`는 `common.storage`에 둡니다. 저장소는 서재에 묶인 규칙이 없는 기반 부품이고, 나중에 다른 업로드(프로필 등)가 생겨도 같은 것을 쓰게 하려는 것입니다. "무엇을 받을지"(형식·크기 검사, `CoverImage`)와 "언제 지울지"는 `library`가 정합니다.
- **인터페이스**: `store(폴더, 확장자, 내용) → 주소`, `delete(주소)` 둘뿐입니다. 서비스는 돌려받은 주소(`/files/covers/<UUID>.png`)를 `shelf_book.cover_url`에 그대로 저장하고 응답에도 그대로 줍니다. S3로 바꾸면 구현이 전체 URL을 돌려주고 `delete`가 그 URL을 알아보면 되며, 서비스·DB·프론트는 그대로입니다(프론트는 `/`로 시작하는 주소에만 백엔드 주소를 붙임).
- **파일 이름·경로**: 서버가 UUID + 확인한 형식의 확장자로 정합니다. 사용자 파일 이름은 쓰지 않습니다. 폴더·확장자·지울 주소는 정해진 모양(정규식)만 받고, 합친 경로를 정규화해 저장 폴더 밖이면 거절합니다. `/files/**` 제공은 Spring 정적 리소스 처리(폴더 밖 경로 거절)이고 파일 이름이 바뀌지 않으므로 30일 캐시합니다.
- **파일과 트랜잭션**: 파일 쓰기는 DB 트랜잭션에 묶이지 않으므로 트랜잭션이 끝난 결과를 보고 정리합니다(`TransactionSynchronization.afterCompletion`). 커밋되면 더 쓰지 않는 이전 업로드 파일을, 되돌려지면 방금 저장한 파일을 지웁니다. 서버가 그 사이에 죽으면 쓰이지 않는 파일이 남을 수 있지만(되돌릴 DB 값은 없음) 화면에는 영향이 없어 정리 작업은 두지 않았습니다.
- **고르지 않은 안**: DB에 이미지 저장(BLOB)은 서재 책 목록을 읽을 때마다 큰 칸을 다루게 되고 정적 캐시를 못 씁니다. 사용자 파일 이름 유지는 경로 조작·겹침 위험이 있고 화면에 쓸 일이 없습니다. 지금 바로 S3는 배포 환경이 정해지지 않아(8장) 미룹니다.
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

- 배포 환경은 docker compose + Cloudflare Tunnel로 정했습니다(deploy.md). 파일 저장소는 `LocalFileStorage`를 볼륨(`uploads`)에 두는 것으로 이어 갑니다. S3 전환은 서버를 클라우드로 옮길 때 다시 정합니다.
- 생성형 AI 서비스.

## 변경 이력

- 2026-12-03: 2장에 배포(프록시 한 주소, Cloudflare Tunnel)와 REST·WebSocket 오리진 차이 추가, 8장 미확정의 배포 항목 정리(deploy.md).
- 2026-12-01(sihyeon PC): 6장 AI 클라이언트 줄을 Gemini 구현으로 확정(`RereadGuideClient`). 8장 미확정의 AI 줄 정리는 합친 뒤.
- 2026-12-01(4, ⑧ 표지 업로드): 6장 `FileStorage` 구현 확정(`common.storage` 배치, 서버가 정하는 UUID 이름·경로 조작 방어, 커밋 뒤 이전 파일 정리, 고르지 않은 안). 4.1 `library` 줄의 저장소 위치 표시.
- 2026-12-01(3): 5.2 대화방 채팅 화면의 흐름 추가(여는 순서, 재연결, 거부, 내 메시지, 사건 알림, 한글 입력, 스크롤).
- 2026-12-01(2): 3.2 STOMP 구현 반영(커밋 후 발행을 이벤트 리스너로, 인터셉터·설정의 패키지 배치).
- 2026-12-01: SockJS를 쓰지 않기로 확정(3.2, 8장에서 제거).
- 2026-11-30(⑤ 서재): 5장의 서재 드래그 라이브러리 미확정 해소(쓰지 않음, dev-setup.md 5장).
- 2026-11-30: 프론트 뼈대 구현에 따라 5장을 제안에서 구현으로 바꾸고 5.1(401 처리 흐름, 로그인 후 메인 영역 다시 마운트, 강조·가드 규칙, 오류 모양, 오른쪽 영역 내용) 추가.
- 2026-11-26(6): "책" 메뉴 첫 화면 API 2개의 담당 패키지 추가(`most-talked`는 `chat`, `most-read`는 `library`). 기존 의존 방향(`chat`·`library` → `book`) 안에서 처리되어 그림은 그대로.
- 2026-11-26(5): dev-setup.md 작성에 따라 패키지 루트·프론트 라이브러리·토큰 보관 위치 반영, 3.2에 `/ws/**` `permitAll` 이유 추가, 미확정에서 정해진 항목 제거.
- 2026-11-26(4): 외부 요구 사항을 근거로 든 문장을 빼고 북톡 기준 근거로 바꿈(1장 문서 표, 7장 3계층·JWT 결정 이유).
- 2026-11-26(3): 순환 의존 2건 해소. 관리자 삭제·폐쇄·신고 처리는 `admin`이 조합하고 `post`·`chat`은 `report`를 부르지 않음(관리자 삭제 API 분리, api-spec.md 9장). 책 상세의 서재 값은 `book`의 조합 전용 서비스가 `library`를 읽기 전용으로 부르는 예외로 둠.
- 2026-11-26(2): api-spec·db-design과 정합성 점검. 회원가입을 `auth`로 옮김, URL 앞부분과 담당 패키지 대응표 추가, 의존 방향에 `note → chat`·`auth → member, library` 추가, STOMP 구독 확인은 서비스에 위임·STOMP 오류는 `@MessageExceptionHandler`로 명시.

- 2026-11-26: 최초 작성. 시스템 구성도, HTTP·STOMP 요청 흐름, 백엔드 패키지와 도메인 의존 방향, 공통 기능 배치, 프론트 구조(제안), 외부 연동 경계, 주요 설계 결정.
