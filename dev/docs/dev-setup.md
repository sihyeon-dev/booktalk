# 북톡 개발 환경 설정

> 버전, 프로젝트 생성값, 설정 파일, DB 준비, 실행 방법을 정하는 문서입니다. 기능은 [prd.md](prd.md), 구조 규칙은 [개발_적용_가이드.md](개발_적용_가이드.md), 테이블은 [db-design.md](db-design.md)가 기준입니다.
> 표시: 확정되지 않은 값은 `(미확정)`, 제가 정한 설계 선택은 `(제안)`입니다. 프로젝트를 만들면서 확정하고 "변경 이력"에 남깁니다.

## 1. 버전 (2026-11-26, 제안)

| 구분 | 선택 | 이유 |
|---|---|---|
| Java | **25 (LTS)** | 개발 PC에 이미 설치된 LTS 버전. 따로 JDK를 받지 않아도 됨 |
| Spring Boot | **4.2.0** (2026-11-29 start.spring.io 기본값) | 3.5는 공개 지원이 2026-06에 끝남. 4.x는 Java 25를 정식 지원 |
| 빌드 | **Gradle 9.9.2 (Groovy DSL) + Gradle Wrapper** | Wrapper(`gradlew`)를 저장소에 넣으면 두 사람 모두 Gradle 설치 없이 같은 버전으로 빌드 |
| DB | MySQL 8.0 (로컬 `MySQL80` 서비스, 3306) | 이미 설치·계정 준비 완료(`dev/db/00_init_db_and_user.sql`) |
| Node.js | 24 (LTS) | 개발 PC에 설치된 버전 |
| 프론트 | React 19.3 + Vite 8.4 (`npm create vite@latest`, 템플릿 `react`, 2026-11-30 생성) | architecture.md 5장, 이 문서 5장 |

- 버린 안: Spring Boot 3.5 + Java 21. 자료는 더 많지만 공개 지원이 끝났고 JDK 21을 따로 설치해야 함. Boot 4에서 막히는 부분(Jackson 3, Security 7 설정 방식)이 생기면 이 문서에 적고 같이 해결합니다.
- 두 사람의 Java·Node 버전이 다르면 빌드 결과가 달라질 수 있으니 팀원도 같은 버전을 씁니다.

## 2. 백엔드 프로젝트 생성값 (2026-11-29 생성)

start.spring.io에서 아래 값으로 만들어 `dev/backend/`에 두었습니다. Boot 4부터 스타터가 기능별로 나뉘어 `spring-boot-starter-webmvc`, `spring-boot-starter-flyway`처럼 들어갑니다.

| 항목 | 값 |
|---|---|
| Project | Gradle - Groovy |
| Group / Artifact | `com.booktalk` / `booktalk` |
| 패키지 루트 | `com.booktalk` (도메인 패키지는 architecture.md 4.1) |
| Packaging | Jar |

| 의존성 | 쓰는 곳 |
|---|---|
| Spring Web | REST API |
| Spring Data JPA | 레파지토리 |
| MySQL Driver | DB 연결 |
| Spring Security | JWT 인증, 경로 권한 |
| WebSocket | STOMP 대화방 |
| Validation | `@Valid` 입력 검증 |
| Lombok | 생성자·getter (setter는 쓰지 않음, 가이드 2장 ⑧) |
| Spring Boot DevTools | 개발 중 자동 재시작 |
| Flyway Migration (`spring-boot-starter-flyway`, `flyway-mysql`) | 앱 시작 시 테이블 생성·변경 (4장) |
| `io.jsonwebtoken:jjwt-api`·`jjwt-impl`·`jjwt-jackson` (0.12.6, 2026-11-30 추가) | JWT 발급·검증 |
| `com.twelvemonkeys.imageio:imageio-webp` (3.12.0, 2026-12-03 추가) | WebP 표지 이미지 읽기(책등 색을 뽑는 `CoverColor`). JDK `ImageIO`는 JPEG·PNG만 읽어서. 읽기 전용 |
| `spring-boot-starter-cache` + `com.github.ben-manes.caffeine:caffeine` (버전은 Boot 관리, 2026-11-30 추가) | 카카오 검색 결과 캐시(10분, 최대 2,000건), 검색 호출 제한 카운터 (가이드 4장) |

- 캐시는 처음에 Spring 기본(`ConcurrentMap`)으로 충분하다고 봤으나, 기본 캐시는 유지 시간·개수 제한이 없어 "짧게 캐시"를 할 수 없어 Caffeine을 더했습니다(2026-11-30). 설정은 `application.yml`의 `spring.cache`.
- 테스트(JUnit 5, `spring-boot-starter-test`)는 기본 포함·추가 설정 없이 씁니다.
- 생성형 AI SDK는 서비스를 정한 뒤 추가합니다 (미확정).

## 3. 설정 파일

### 3.1 비밀 값: `dev/.env.local` (커밋 금지)

`.env.local`은 `KEY=값` 한 줄씩이라 Java properties 형식과 같습니다. Spring이 이 파일을 **그대로 설정으로 읽게** 합니다(제안). 별도 라이브러리나 IDE 환경변수 설정이 필요 없습니다.

| 키 | 내용 | 상태 |
|---|---|---|
| `KAKAO_REST_API_KEY` | 카카오 도서 검색 | 있음 |
| `NL_API_KEY` | 국립중앙도서관 (사용 안 함, 보관만) | 있음 |
| `DB_PASSWORD` | `booktalk_dev` 계정 비밀번호 | **추가 필요** |
| `JWT_SECRET` | JWT 서명 키(HS256, 32바이트 이상 무작위 문자열) | **추가 필요** |
| `GEMINI_API_KEY` | Google Gemini API(재독 가이드, 무료 등급). Google AI Studio에서 발급. 없어도 서버는 뜨고 재독 가이드 만들기만 `502`(2026-12-01) | sihyeon PC 있음 |

키 이름만 적은 [`.env.example`](../.env.example)을 저장소에 둡니다. 팀원은 이것을 복사해 `.env.local`을 만들고 값을 채웁니다.

### 3.2 `backend/src/main/resources/application.yml`

```yaml
spring:
  config:
    import: optional:file:../.env.local[.properties]   # backend/에서 실행할 때 dev/.env.local
  datasource:
    url: jdbc:mysql://localhost:3306/booktalk?serverTimezone=Asia/Seoul&characterEncoding=UTF-8
    username: booktalk_dev
    password: ${DB_PASSWORD}
  flyway:
    locations: classpath:db/migration   # 4장
  jpa:
    hibernate:
      ddl-auto: validate          # 테이블은 Flyway가 만들고, JPA는 엔티티와 맞는지만 확인 (4장)
    open-in-view: false           # 가이드 6장
    properties:
      hibernate:
        jdbc.time_zone: Asia/Seoul
  jackson:
    time-zone: Asia/Seoul

booktalk:
  cors:
    allowed-origins: http://localhost:5173
  jwt:
    secret: ${JWT_SECRET}
    access-token-validity-seconds: 43200   # 12시간 (api-spec.md 1.2)
  kakao:
    rest-api-key: ${KAKAO_REST_API_KEY}
  shelf:
    stage-thresholds: 6, 21               # 서재 성장 단계 경계값 (prd.md 4.4)
  upload:
    dir: uploads                          # LocalFileStorage (prd.md 4.4)
```

- 북톡 전용 값은 `booktalk.*` 아래에 모으고 `@ConfigurationProperties`로 읽습니다.
- 실행 위치가 `dev/backend/`가 아니면 `.env.local`을 못 찾습니다. IntelliJ 실행 구성의 Working directory를 `dev/backend`로 둡니다.
- **시간대**: API 명세가 시각을 "한국 시간, 오프셋 없이"로 정했으므로(api-spec.md 1.1) 엔티티 시각은 `LocalDateTime`, DB 연결·Hibernate·Jackson을 모두 `Asia/Seoul`로 맞춥니다.

## 4. DB 스키마와 초기 데이터 (2026-11-29 Flyway로 변경)

**테이블은 Flyway 마이그레이션 SQL로 만들고, JPA는 `ddl-auto: validate`로 엔티티가 테이블과 맞는지만 확인합니다.** 앱이 시작될 때 Flyway가 아직 적용되지 않은 V 파일만 번호 순서대로 실행하고 `flyway_schema_history` 표에 기록합니다. 그다음 JPA가 검증합니다.

| 파일 | 내용 | 실행 |
|---|---|---|
| `dev/db/00_init_db_and_user.sql` | `booktalk` DB(utf8mb4), `booktalk_dev` 계정 | 각 PC에서 root로 1회 |
| `backend/src/main/resources/db/migration/V1__init_schema.sql` | 테이블 21개, 제약, 인덱스 (db-design.md 4장 그대로) | 앱 시작 시 Flyway가 자동 |
| `backend/src/main/resources/db/migration/V2__seed_items.sql` | 꾸미기 아이템 15개 (prd.md 4.4 초안) | 앱 시작 시 Flyway가 자동 |
| `dev/db/01_drop_all_tables.sql` | 테이블과 Flyway 기록을 모두 삭제 | DB를 처음 상태로 되돌릴 때만. **데이터가 지워짐** |
| `dev/db/03_make_admin.sql` | 가입한 회원 한 명을 관리자로 바꿈 | 회원가입 API로 가입한 뒤 |

- **스키마를 바꿀 때**: 적용된 V 파일은 고치지 않고 `V3__add_xxx.sql`처럼 **다음 번호의 새 파일**을 추가합니다. db-design.md와 엔티티도 함께 고칩니다. 팀원은 `git pull` 후 앱만 실행하면 같은 구조가 됩니다(데이터 유지).
- 적용된 파일을 고치면 다음 시작 때 체크섬 오류로 앱이 멈춥니다. 두 사람 DB가 몰래 달라지는 것을 막는 장치이므로 파일을 되돌리고 새 V 파일로 고칩니다.
- 두 사람이 같은 번호를 동시에 만들면 병합 때 충돌하므로, 새 V 파일을 만들기 전에 `git pull`로 마지막 번호를 확인합니다.
- `baseline-on-migrate`는 켜지 않습니다. 이미 테이블이 있는 DB에서 V1을 건너뛰어 버려 PC마다 구조가 달라질 수 있기 때문입니다. 예전 방식으로 만든 테이블이 있으면 `01_drop_all_tables.sql`로 비우고 앱을 시작합니다.
- `flyway clean`(전체 삭제 명령)은 Spring Boot가 기본으로 막아 두므로 초기화는 위 SQL로 합니다.
- 고른 이유: 2명이 각자 PC에서 개발하므로 "스키마가 바뀔 때마다 두 DB를 맞추는 일"이 반복됩니다. Flyway는 이를 데이터 삭제 없이 자동으로 하고, SQL이 그대로 기준이라 db-design.md의 제약·인덱스 이름도 유지됩니다(개발기록 2026-11-29).
- 버린 안: `ddl-auto: update`(빠뜨린 인덱스·유니크가 조용히 사라지고 칼럼 삭제·이름 변경은 반영 안 됨), SQL 파일 손 실행(바꿀 때마다 전부 지우고 다시 만들어 상대 데이터가 사라짐, 누가 언제 실행했는지 모름), Docker Compose(MySQL 설치 자체를 맞추는 도구라 스키마 변경 문제는 따로 남음. 팀원 PC에 MySQL 설치가 어려우면 그때 추가), 공용 원격 DB(한 사람의 변경이 상대 작업을 바로 깨뜨림).
- 관리자 계정을 만드는 API는 없습니다(prd.md 3장). 회원가입 후 `03_make_admin.sql`로 권한만 바꿉니다. 비밀번호 해시를 SQL에 적지 않기 위해서입니다.
- 시연용 계정(읽은 권수 3·12·26권, prd.md 4.4)은 실제 카카오 책 데이터가 필요하므로 서재 기능을 만든 뒤 API로 만듭니다 (미확정).

### 4.1 `validate`에서 걸리기 쉬운 엔티티 매핑

Hibernate의 MySQL 기본 타입이 SQL과 달라 `validate`가 실패할 수 있는 곳입니다. 엔티티를 만들 때 실제로 확인하고 이 표를 고칩니다.

| SQL 타입 | 엔티티 | 맞추는 방법 |
|---|---|---|
| `VARCHAR(20)` 상태·종류 값 | `@Enumerated(EnumType.STRING)` | **확인됨(2026-11-30, `Member.role`)**: 추가 설정 없이 통과. `@JdbcTypeCode`는 붙이지 않음 |
| `DATETIME(6)` 시각 | `LocalDateTime` | **확인됨(2026-11-30)**: 통과. `created_at`·`updated_at`은 `BaseCreatedEntity`·`BaseTimeEntity`를 상속(JPA Auditing이 채움) |
| `BOOLEAN`(= `TINYINT(1)`) | `boolean` | **확인됨(2026-11-30, `Bookshelf.is_public`)**: 추가 설정 없이 통과. 자바 필드 이름은 `publicShelf`, 칼럼은 `@Column(name = "is_public")`로 맞춤(자바 쪽 이름은 뜻이 드러나게 정한 것으로, 매핑과는 관계없음) |
| `TEXT` | `String` | **확인됨(2026-11-30, `Post.content`)**: `@Column(columnDefinition = "TEXT")`로 통과 |
| `CHAR(13)` | `String` | **확인됨(2026-11-30, `Edition.isbn13`)**: `@Column(length = 13, columnDefinition = "CHAR(13)")`로 통과 |

막히는 시간이 길어지면 `ddl-auto: none`(검증 생략)으로 바꾸고 이 문서에 남깁니다.

## 5. 프론트 프로젝트 (2026-11-30 생성)

```powershell
cd dev; npm create vite@latest frontend -- --template react
```

`create-vite` 9.4.0이 만든 React 템플릿(Vite 8.4, `@vitejs/plugin-react` 6.3, 린트는 ESLint 대신 `oxlint`)에서 시작해 예시 파일(`App.jsx`·`App.css`·`index.css`·`assets/`)을 지웠습니다.

| 라이브러리 | 버전 | 쓰는 곳 |
|---|---|---|
| `react`, `react-dom` | 19.3.1 | 화면 |
| `react-router` | 8.5.3 | 화면 이동(`createBrowserRouter`), 회원 전용 화면 가드. 한 패키지로 통합되어 `react-router-dom`은 넣지 않음 |
| `axios` | 1.21.1 | API 호출. 요청 인터셉터로 `Authorization` 헤더, 응답 인터셉터로 오류 모양 통일·`401 LOGIN_REQUIRED` 처리 |
| `@stomp/stompjs` | 7.5.0 | 대화방 실시간 채팅(④에서 사용) |
| `lucide-react` | 1.84.0 | 아이콘 (design-system.md 4장) |
| `three` | 0.187.0 | 3D 내 서재(shelf-3d.md 7장). 3D 화면 덩어리(`MyShelf3D`)만 lazy로 불러와 다른 화면 첫 로드에는 들어가지 않음 |
| `@react-three/fiber` | 9.8.2 | three를 React 부품으로 씀(`Canvas`, `useFrame`) |
| `@react-three/drei` | 10.7.9 | `Hud`(크게 보는 책을 방 위에 겹쳐 그림), `RoundedBox`(가구), `useGLTF`(모델 교체 지점, 모델을 넣을 때만) |
| 드래그 라이브러리 | 쓰지 않음 (2026-11-30) | 서재 책 순서는 브라우저 기본 drag and drop과 책 패널의 "앞으로·뒤로" 버튼으로 바꿈. 옮기는 대상이 책장 목록 하나이고 데스크톱 기준이라 라이브러리(`dnd-kit` 등)를 더하지 않음. 터치 화면에서 끌어 놓기가 필요해지면 다시 검토 |

- 상태 관리 라이브러리는 쓰지 않고 로그인 상태만 React Context로 공유합니다. 전역으로 나눌 상태가 로그인 정보 하나뿐이기 때문입니다. 토스트도 Context 하나(한 번에 하나만 띄움)로 둡니다.
- API 주소는 `http://localhost:8080`을 코드의 기본값으로 둡니다(`src/api/client.js`). 비밀 값이 아니므로 프론트에 `.env`가 필요 없습니다. 서버 CORS가 5173을 허용하므로 Vite 프록시는 쓰지 않습니다(개발_적용_가이드.md 3장).
- **포트 고정**: `vite.config.js`에 `port: 5173, strictPort: true`. 5173이 사용 중이면 Vite가 5174로 넘어가는데, 그러면 CORS에서 모든 요청이 막혀 원인을 찾기 어렵기 때문에 바로 실패하게 했습니다.
- **CORS 헤더**: 서버가 허용하는 요청 헤더는 `Authorization`, `Content-Type`뿐입니다. axios에 다른 사용자 정의 헤더를 넣으면 사전 요청(OPTIONS)에서 막힙니다. 쿠키를 쓰지 않으므로 `withCredentials`도 기본값(false)입니다.
- **린트**: `npm run lint`(oxlint). `react/no-danger`를 오류로 켜서 `dangerouslySetInnerHTML`을 쓰면 린트가 실패합니다(api-spec.md 1.2: 토큰을 `localStorage`에 두므로 XSS를 막기 위해).

### 5.1 `localStorage`에 두는 값

토큰은 `localStorage`에 둡니다(api-spec.md 1.2). 같은 곳에 로그인 응답의 회원 요약과 만료 시각도 둡니다(`src/api/tokenStorage.js`).

| 키 | 값 | 이유 |
|---|---|---|
| `booktalk.accessToken` | 액세스 토큰 | 요청 헤더 `Authorization: Bearer` |
| `booktalk.member` | `{ memberId, nickname, role }` (로그인 응답의 `member`) | 새로고침 직후 서버 응답을 기다리지 않고 로그인 영역·헤더·가드를 바로 그림. 화면이 비회원으로 깜빡였다가 회원으로 바뀌는 것을 막음 |
| `booktalk.expiresAt` | 만료 시각(ms) = 로그인 시각 + `expiresIn` | 새로고침 때 만료된 토큰을 바로 버림. 화면을 연 채 12시간이 지나면 타이머로 비회원 전환 |

- 앱을 열 때 저장된 토큰이 있으면 `GET /api/members/me`로 한 번 확인합니다. `401`이면 만료로 처리하고, 응답이 오면 닉네임·권한을 맞춥니다. 서버가 꺼져 있는 등 다른 오류면 저장된 정보로 계속 씁니다.
- `role`을 고쳐 관리자 버튼이 보이게 해도 관리자 API는 서버가 막습니다(api-spec.md 10장). 저장값은 화면 표시용입니다.
- 만료 타이머가 필요한 이유: `누구나` API는 만료 토큰을 비회원으로 처리해 `401`을 돌려주지 않으므로(개발기록 2026-11-30 BE 뼈대), 타이머가 없으면 화면만 회원으로 남습니다.

### 5.2 폴더 구조 (`dev/frontend/src`)

| 경로 | 내용 |
|---|---|
| `main.jsx` | CSS를 `tokens.css` → `components.css` → `layout.css` 순서로 불러오고 라우터 시작 |
| `router.jsx`, `AppRoot.jsx` | 화면 경로와 레이아웃 연결. `AppRoot`가 토스트·로그인 상태 Provider를 라우터 안쪽 맨 위에 둠 |
| `routes.js` | 회원 전용 화면 경로(`/shelf`, `/mypage`, `/admin`, `/rooms`) |
| `api/` | `client.js`(axios 인스턴스, `ApiError`, 인터셉터), `tokenStorage.js`(5.1), `auth.js`(중복 확인·회원가입·로그인·내 정보), `books.js`(책 검색·상세), `rooms.js`(대화방 REST), `shelves.js`(내 서재). 기능 묶음마다 `api/<도메인>.js`를 추가 |
| `auth/` | `AuthProvider.jsx`(로그인 상태), `authContext.js`(`useAuth`, 안내 문구), `guards.jsx`(`RequireMember`, `RequireAdmin`, 회원가입용 `RequireGuest`), `signupRules.js`(가입 입력 규칙, 백엔드 `SignupRules`와 같은 정규식·문구) |
| `layouts/` | 레이아웃 3종: `CommonLayout`, `LibraryLayout`, `SignupLayout` (architecture.md 5장) |
| `chat/` | 대화방 부품: `useRoomSocket.js`(STOMP 연결·구독·재연결·보내기), `RoomCard.jsx`(대화방 카드), `RoomFormModal.jsx`(개설 W-05·방 설정 팝업), `useSliceList.js`(무한 스크롤 목록 상태·맨 아래 감지), `roomRules.js`(입력 규칙·시각 표시, 서버와 같은 값) |
| `components/` | `Modal`(팝업: 고정 덮개·Esc·초점), `Header`, `LoginPanel`, `AsideExtra`(화면별 오른쪽 영역 내용), `ToastProvider`, `PagePlaceholder`, `BookCover`(카카오 표지, 없거나 못 불러오면 기본 표지), `bookFormat.js`(책등 색 번호·저자/날짜/가격 문구). `components/shelf/`: 책장 `Bookcase`, 책 패널 `BookPanel`, 책 추가 팝업 `AddBookModal`, 책 상세의 `AddToShelfButton`, 내 서재 상태 `useMyShelf.js`, 상태 문구·단 나누기·순서 계산 `shelfFormat.js` |
| `pages/` | 화면. `SignupPage`(W-02), `BooksPage`(W-20 검색 전·W-03 검색 결과), `BookDetailPage`(W-04, 이 책의 대화방·개설 팝업), `HomePage`(W-01·W-19), `ChatRoomPage`(W-06), `ShelfPages`의 내 서재(W-11) 완료, 나머지는 뼈대 자리(`ShelfPages`의 서재 탐색, `SimplePages`)이고 묶음마다 자기 파일로 채움 |
| `styles/` | `tokens.css`·`components.css`(디자인 시스템 사본, 손대지 않음), `layout.css`(북톡 화면 틀과 보완 규칙), `shelf.css`(서재 화면 규칙, 서재 화면·팝업이 불러옴) (design-system.md 4장) |
| 커뮤니티(⑥) | `api/posts.js`, `pages/CommunityPage.jsx`(W-08)·`PostDetailPage.jsx`(W-09)·`PostWritePage.jsx`(W-10), `components/community/`(글 표, 댓글, 책 고르기, 목록 조건 `listParams.js`), `styles/community.css`. 여러 화면이 쓸 `components/Pagination.jsx`·`ConfirmDialog.jsx` |
| 신고·공지(⑦) | `api/reports.js`·`notices.js`, `components/report/`(`ReportButton`: 신고 버튼 + 팝업 W-07, 비회원은 로그인 안내. 대화방·글 상세·댓글이 함께 씀), `components/notice/NoticeWidget.jsx`(홈 오른쪽 공지사항, 제목을 누르면 본문 팝업), `styles/report.css` |
| 관리자(⑦) | `api/admin.js`, `pages/AdminPage.jsx`(W-18, 탭은 `?tab=`, `SimplePages`가 다시 내보내 `router.jsx`는 그대로), `components/admin/`(신고·회원·게시글·댓글·대화방 탭, 버튼형 페이지 번호·검색·필터 부품 `adminParts.jsx`, 목록 상태 `useAdminList.js`), `styles/admin.css` |
| 재독 가이드(⑧) | `api/rereadGuides.js`(만들기는 AI를 기다리므로 요청 시간 제한 60초), `components/note/RereadGuide.jsx`(W-16, 책 패널 안. 생성 전·생성 중·실패·결과, 다시 만들기 확인 팝업, Gemini 전송 안내), 스타일은 `styles/note.css` 끝 |
| 마이페이지(⑧) | `api/members.js`, `pages/MyPage.jsx`(W-17, 활동 내역 탭·페이지는 `?tab=&page=`, `SimplePages`가 다시 내보내 `router.jsx`는 그대로), `components/mypage/`(닉네임·비밀번호 폼, 활동 내역 `ActivitySection`, 칸 도움말 `FieldHelp`), `styles/mypage.css`. 닉네임을 바꾸면 `AuthProvider`의 `updateMember`로 저장된 내 정보를 맞춤 |
| 3D 내 서재 | `components/shelf3d/`: 화면 `MyShelf3D`(lazy, 상태·메뉴·크게 보기 버튼), 장면 `Bookcase3D`(Canvas·카메라·가구 자람), `Room`·`Furniture`·`Books`·`FocusBook`·`Items3D`, 크기·자리 계산 `roomSpec.js`, 캔버스 질감 `textures.js`, WebGL·움직임 줄이기 확인 `support.js`, 모델·방 질감 불러오기 `models.js`(시안의 `buildModel`을 옮김, 못 불러오면 기본 도형·캔버스 무늬). 모델·질감 파일은 `public/shelf3d/`(models: 책상·책장 Kenney Furniture Kit CC0, 책·안락의자·액자는 직접 만든 모델 / textures: 바닥·회벽·판벽 Poly Haven CC0, 2026-12-03 사용자가 저장소에 올리기로 함). `components/shelf/ShelfHeaderParts.jsx`(2D·3D가 함께 쓰는 서재 전환·공개 설정·숫자). `styles/shelf3d.css`. 데이터·동작은 2D와 같은 `useMyShelf`·`useShelfItems` |
| 서재 탐색(⑦ H1) | `pages/ShelfPages.jsx`의 `ShelvesPage`(W-13)·`OtherShelfPage`(W-14), `components/shelf/`의 `ShelfCard`(탐색 카드)·`ShelfBookView`(다른 사람 서재의 읽기 전용 책 패널)·`ShelvesWidget`(홈 "구경해 볼 서재" 부품, 홈에는 합친 뒤 넣음), `api/shelves.js`의 탐색·공개 설정 함수. 화면 경로 `/shelves/:shelfId`(누구나, 탐색 정렬은 `?sort=LIKES`) |

| 화면 경로 | 레이아웃 | 권한 |
|---|---|---|
| `/` 대화방(홈, `?scope=MINE&sort=&q=` 목록 조건), `/books`(`?q=&target=&sort=` 검색 조건), `/books/:isbn13`(책 상세), `/community`, `/shelves`(서재 탐색) | 공통 | 누구나 |
| `/rooms/:roomId`(대화방 채팅) | 공통 | 회원 (`RequireMember`) |
| `/mypage` | 공통 | 회원 (`RequireMember`) |
| `/admin` | 공통 | 관리자 (`RequireAdmin`) |
| `/shelf`(내 서재) | 내 서재 | 회원 (`RequireMember`) |
| `/signup` | 회원가입 | 비회원 (`RequireGuest`, 회원이면 홈으로) |
| `/community/:postId`(글 상세) | 공통 | 누구나 |
| `/community/write`(글쓰기), `/community/:postId/edit`(글 수정) | 공통 | 회원 (`RequireMember`) |

- 헤더 "서재" 메뉴는 회원이면 `/shelf`, 비회원이면 `/shelves`로 갑니다(prd.md 5장). `/shelf`와 `/shelves`는 앞부분이 달라(`shelf`/`shelv`) 둘 다 서재 메뉴로 표시하도록 따로 비교합니다.
- 세부 경로는 각 묶음에서 추가합니다(2026-12-01 `/rooms/:roomId` 추가).
- 책 검색 조건은 주소(`?q=`)에 둡니다. 책 상세에서 돌아오거나 새로고침해도 같은 검색이 다시 열리게 하기 위해서입니다(2026-11-30).

## 6. 실행 방법

| 순서 | 명령 (`dev/` 기준) | 확인 |
|---|---|---|
| 1 | MySQL 서비스 `MySQL80` 실행 중인지, `.env.local`에 키 4개가 있는지 확인 | |
| 2 | `cd backend; ./gradlew bootRun` | `http://localhost:8080`. 처음 실행하면 Flyway가 테이블을 만듦 |
| 3 | `cd frontend; npm install; npm run dev` | `http://localhost:5173` |

- **테스트(`./gradlew test`)는 이 PC의 로컬 DB(`booktalk`)를 그대로 씁니다**(테스트용 DB·프로필 없음). DB에 쓰는 테스트는 클래스에 `@Transactional`을 붙여 끝나면 롤백하고, 이메일·닉네임처럼 유니크한 값은 매번 새로 만듭니다(`AuthControllerTest`). 롤백돼도 `AUTO_INCREMENT` 번호는 올라갑니다.
- **devtools 재시작 주의(2026-11-30)**: `bootRun` 중에 코드를 다시 컴파일하면 devtools가 앱을 자동으로 다시 띄우는데, 이렇게 다시 뜬 앱에서 `@RestControllerAdvice`가 적용되지 않고 Spring 기본 오류 JSON(`trace` 포함)이 나온 적이 있습니다. API 응답을 확인할 때는 서버를 끄고 새로 띄웁니다.
- **별도 트랜잭션(`REQUIRES_NEW`)으로 커밋하는 저장은 테스트 롤백으로 지워지지 않습니다**(예: `EditionWriter`의 작품·판본). 이런 테스트는 실제 책과 겹치지 않는 테스트 ISBN(`979119999…`, `BookFixtures`)을 쓰고 `@AfterEach`에서 직접 지웁니다(`BookServiceStorageTest`).
- **실제 카카오 키로 판본 저장 확인**: 평소에는 건너뛰는 수동 테스트 `BookServiceLiveKakaoTest`를 환경변수로 켭니다. PowerShell에서 `$env:BOOKTALK_LIVE_KAKAO='true'; ./gradlew test --tests '*BookServiceLiveKakaoTest'`. 저장한 실제 책(어린 왕자 3판본, 데미안)은 지우지 않습니다.
- **호출 제한(429) 확인**: 한도를 낮춰 띄웁니다. `./gradlew bootRun --args='--booktalk.book.search-limit.guest-per-minute=5'`. 빈 검색어처럼 400이 나는 검색도 횟수에 들어갑니다(인터셉터가 입력 검증보다 먼저 셈).
- `bootRun`을 멈춘 뒤에도 자바 프로세스가 8080을 잡고 남을 수 있습니다. `Get-NetTCPConnection -LocalPort 8080 -State Listen`으로 확인하고 남았으면 그 PID를 종료합니다(2026-11-30).
- 8080이 이미 쓰이고 있으면(앞서 띄운 `bootRun`이 남아 있음) `./gradlew bootRun --args='--server.port=8081'`로 다른 포트에 띄울 수 있습니다. 이때 프론트 CORS·주소는 8080 기준이므로 프론트 연결 확인에는 쓰지 않습니다.

## 7. 저장소에 넣지 않는 것

`.gitignore`에 등록되어 있습니다: `.env.local`(비밀 값), `backend/build/`·`.gradle/`, `frontend/node_modules/`·`dist/`, `uploads/`(업로드 표지), `logs/`(Logback 파일).

## 8. 미확정

- 시연용 계정 만드는 방법.
- 배포 환경과 그에 따른 설정 프로필.

## 변경 이력

- 2026-12-03(hyunbin PC): 백엔드 라이브러리 표에 TwelveMonkeys `imageio-webp` 3.12.0 추가(표지 이미지 대표 색).
- 2026-12-03(hyunbin PC, 2): 3D 모델·질감을 `public/shelf3d/`에 넣고 저장소에 올림(사용자 결정). 7장에서 `public/models/` 제외 줄 삭제.
- 2026-12-03(hyunbin PC): 5장 라이브러리 표에 `three`·`@react-three/fiber`·`@react-three/drei`, 5.2에 3D 내 서재 줄, 7장에 `frontend/public/models/`.
- 2026-12-01(sihyeon PC): 3.1 비밀 값 표에 `GEMINI_API_KEY` 추가(`application.yml`의 `booktalk.gemini`, 비어 있어도 서버 시작), 5장 프론트 폴더 표에 재독 가이드(⑧) 줄 추가.
- 2026-12-01(sihyeon PC): 5장 프론트 폴더 표에 마이페이지(⑧) 줄 추가.
- 2026-12-01(sihyeon PC): 5장 프론트 폴더 표에 관리자(⑦) 줄 추가.
- 2026-12-01(sihyeon PC): 5장 프론트 폴더 표에 신고·공지(⑦) 줄 추가.
- 2026-12-01(H1): 5.2에 서재 탐색 파일과 `/shelves/:shelfId` 경로 줄 추가.
- 2026-12-01: ④ 대화방 FE 반영. `chat/` 폴더, `api/rooms.js`, `Modal`, 화면 경로 `/rooms/:roomId`(회원), 홈 목록 조건 주소.
- 2026-11-30(⑤ 서재): 5장에 드래그 라이브러리를 쓰지 않기로 한 이유, 5.2에 서재 파일 추가.
- 2026-11-30(⑥ 커뮤니티): 4.1 `TEXT` 매핑 확인, 5.2에 커뮤니티 파일과 화면 경로 추가.
- 2026-11-30(5): ③ 책 BE. Caffeine 캐시 의존성 추가(기본 캐시는 유지 시간이 없어서), 4.1 `CHAR(13)` 매핑 확인, 6장에 별도 트랜잭션 저장의 테스트 정리·실제 카카오 수동 테스트·429 확인 방법·남는 8080 프로세스 추가.
- 2026-11-30(4): 5.2 폴더 구조에 회원가입 화면(`SignupPage`, `signupRules.js`, `RequireGuest`) 반영, `/signup`은 비회원만.
- 2026-11-30(4): 5.2에 ③ 책 FE 파일(`api/books.js`, `BookCover`, `bookFormat.js`, `BooksPage`, `BookDetailPage`)과 `/books/:isbn13` 경로, 검색 조건을 주소에 두는 이유 추가.
- 2026-11-30(3): 4.1에 `BOOLEAN` 매핑 확인 결과 반영. 6장에 테스트가 로컬 DB를 쓰는 점(롤백·고유 값), devtools 자동 재시작 후 오류 형식이 달라진 사례, 8080이 쓰일 때 다른 포트로 띄우기 추가.
- 2026-11-30(2): 프론트 프로젝트 생성(create-vite 9.4, React 19.3, Vite 8.4, oxlint). 5장에 실제 라이브러리 버전, 포트 고정·CORS 헤더 제약·`no-danger` 린트, `localStorage` 키 3개(5.1), 폴더 구조·화면 경로(5.2) 추가.
- 2026-11-30: jjwt 0.12.6 추가. 4.1에 enum·`DATETIME(6)` 매핑 확인 결과 반영. 로그 파일은 실행 폴더의 `logs/`(`logback-spring.xml`).
- 2026-11-29: 백엔드 프로젝트 생성(Spring Boot 4.2.0, Gradle 9.9.2). 테이블 생성을 SQL 손 실행에서 Flyway 마이그레이션으로 변경(`01_schema`·`02_seed_items` → `V1`·`V2`, 초기화용 `01_drop_all_tables.sql` 추가). application.yml에 Flyway 설정 추가.
- 2026-11-26: 최초 작성. Java 25·Spring Boot 4.x·Gradle Wrapper, 패키지 루트 `com.booktalk`, `.env.local`을 Spring 설정으로 직접 읽기, 스키마는 SQL + `ddl-auto: validate`, 관리자는 가입 후 SQL로 권한 변경, 프론트 라이브러리, 실행 방법(모두 제안).
