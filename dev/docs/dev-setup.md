# 북톡 개발 환경 설정

> 버전, 프로젝트 생성값, 설정 파일, DB 준비, 실행 방법을 정하는 문서입니다. 기능은 [prd.md](prd.md), 구조 규칙은 [개발_적용_가이드.md](개발_적용_가이드.md), 테이블은 [db-design.md](db-design.md)가 기준입니다.
> 표시: 확정되지 않은 값은 `(미확정)`, 제가 정한 설계 선택은 `(제안)`입니다. 프로젝트를 만들면서 확정하고 "변경 이력"에 남깁니다.

## 1. 버전 (2026-11-26, 제안)

| 구분 | 선택 | 이유 |
|---|---|---|
| Java | **25 (LTS)** | 개발 PC에 이미 설치된 LTS 버전. 따로 JDK를 받지 않아도 됨 |
| Spring Boot | **4.x 최신 안정판** (start.spring.io 기본값, 패치 번호는 만들 때 기록) | 3.5는 공개 지원이 2026-06에 끝남. 4.x는 Java 25를 정식 지원 |
| 빌드 | **Gradle (Groovy DSL) + Gradle Wrapper** | Wrapper(`gradlew`)를 저장소에 넣으면 두 사람 모두 Gradle 설치 없이 같은 버전으로 빌드 |
| DB | MySQL 8.0 (로컬 `MySQL80` 서비스, 3306) | 이미 설치·계정 준비 완료(`dev/db/00_init_db_and_user.sql`) |
| Node.js | 24 (LTS) | 개발 PC에 설치된 버전 |
| 프론트 | React 19 + Vite (`npm create vite@latest`, 템플릿 `react`) | architecture.md 5장 |

- 버린 안: Spring Boot 3.5 + Java 21. 자료는 더 많지만 공개 지원이 끝났고 JDK 21을 따로 설치해야 함. Boot 4에서 막히는 부분(Jackson 3, Security 7 설정 방식)이 생기면 이 문서에 적고 같이 해결합니다.
- 두 사람의 Java·Node 버전이 다르면 빌드 결과가 달라질 수 있으니 팀원도 같은 버전을 씁니다.

## 2. 백엔드 프로젝트 생성값 (제안)

start.spring.io에서 아래 값으로 만들고 `dev/backend/`에 둡니다.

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
| `io.jsonwebtoken:jjwt-api`·`jjwt-impl`·`jjwt-jackson` (0.12.x, 직접 추가) | JWT 발급·검증 |

- 캐시(Spring Cache), 테스트(JUnit 5, `spring-boot-starter-test`)는 기본 포함·추가 설정 없이 씁니다.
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

키 이름만 적은 [`.env.example`](../.env.example)을 저장소에 둡니다. 팀원은 이것을 복사해 `.env.local`을 만들고 값을 채웁니다.

### 3.2 `backend/src/main/resources/application.yml` (제안)

```yaml
spring:
  config:
    import: optional:file:../.env.local[.properties]   # backend/에서 실행할 때 dev/.env.local
  datasource:
    url: jdbc:mysql://localhost:3306/booktalk?serverTimezone=Asia/Seoul&characterEncoding=UTF-8
    username: booktalk_dev
    password: ${DB_PASSWORD}
  jpa:
    hibernate:
      ddl-auto: validate          # 테이블은 SQL로 만들고, JPA는 엔티티와 맞는지만 확인 (4장)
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

## 4. DB 스키마와 초기 데이터 (2026-11-26, 제안)

**테이블은 SQL 파일로 만들고, JPA는 `ddl-auto: validate`로 엔티티가 테이블과 맞는지만 확인합니다.**

| 파일 | 내용 | 실행 |
|---|---|---|
| `dev/db/00_init_db_and_user.sql` | `booktalk` DB, `booktalk_dev` 계정 | root로 1회 (완료) |
| `dev/db/01_schema.sql` | 테이블 21개, 제약, 인덱스 (db-design.md 4장 그대로) | 스키마가 바뀔 때마다. **모든 테이블을 지우고 다시 만듦** |
| `dev/db/02_seed_items.sql` | 꾸미기 아이템 15개 (prd.md 4.4 초안) | `01` 다음 |
| `dev/db/03_make_admin.sql` | 가입한 회원 한 명을 관리자로 바꿈 | 회원가입 API로 가입한 뒤 |

```powershell
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" --login-path=booktalk booktalk -e "source dev/db/01_schema.sql"
```

- 고른 이유: db-design.md가 그대로 스키마의 기준이 되고, 두 사람의 DB가 같은 SQL로 만들어집니다. 유니크·인덱스 이름도 문서와 같게 유지됩니다.
- 버린 안: `ddl-auto: update`. 칼럼을 바꿀 때 SQL을 안 고쳐도 되지만, 엔티티에서 빠뜨린 인덱스·유니크가 조용히 사라지고 두 사람의 DB가 서로 달라집니다. 칼럼 삭제·이름 변경은 반영하지도 않습니다.
- 대가: 칼럼을 바꾸면 **`01_schema.sql`과 db-design.md와 엔티티를 함께** 고쳐야 합니다. 바꾼 사람은 팀원에게 `01`을 다시 실행하라고 알립니다(데이터가 지워짐).
- 관리자 계정을 만드는 API는 없습니다(prd.md 3장). 회원가입 후 `03_make_admin.sql`로 권한만 바꿉니다. 비밀번호 해시를 SQL에 적지 않기 위해서입니다.
- 시연용 계정(읽은 권수 3·12·26권, prd.md 4.4)은 실제 카카오 책 데이터가 필요하므로 서재 기능을 만든 뒤 API로 만듭니다 (미확정).

### 4.1 `validate`에서 걸리기 쉬운 엔티티 매핑 (확인 필요)

Hibernate의 MySQL 기본 타입이 SQL과 달라 `validate`가 실패할 수 있는 곳입니다. 첫 엔티티를 만들 때 실제로 확인하고 이 표를 고칩니다.

| SQL 타입 | 엔티티 | 맞추는 방법 (후보) |
|---|---|---|
| `VARCHAR(20)` 상태·종류 값 | `@Enumerated(EnumType.STRING)` | Hibernate가 MySQL `ENUM`을 기대할 수 있음 → `@JdbcTypeCode(SqlTypes.VARCHAR)` |
| `BOOLEAN`(= `TINYINT(1)`) | `boolean` | `bit`를 기대할 수 있음 → `@JdbcTypeCode(SqlTypes.TINYINT)` 또는 `columnDefinition` |
| `TEXT` | `String` | `@Column(columnDefinition = "TEXT")` |
| `CHAR(13)` | `String` | `@Column(columnDefinition = "CHAR(13)")` |

막히는 시간이 길어지면 `ddl-auto: none`(검증 생략)으로 바꾸고 이 문서에 남깁니다.

## 5. 프론트 프로젝트 (제안)

```powershell
cd dev; npm create vite@latest frontend -- --template react
```

| 라이브러리 | 쓰는 곳 |
|---|---|
| `react-router` | 화면 이동, 회원 전용 화면 가드 |
| `axios` | API 호출. 요청 인터셉터로 `Authorization` 헤더, 응답 인터셉터로 `401` 처리 |
| `@stomp/stompjs` | 대화방 실시간 채팅 |
| `lucide-react` | 아이콘 (design-system.md 4장) |
| 드래그 라이브러리 | 서재 책 순서 바꾸기. 서재 단계에서 정함 (미확정) |

- 상태 관리 라이브러리는 쓰지 않고 로그인 상태만 React Context로 공유합니다. 전역으로 나눌 상태가 로그인 정보 하나뿐이기 때문입니다.
- 토큰은 `localStorage`에 둡니다(api-spec.md 1.2).
- API 주소는 `http://localhost:8080`을 코드의 기본값으로 둡니다. 비밀 값이 아니므로 프론트에 `.env`가 필요 없습니다.

## 6. 실행 방법

| 순서 | 명령 (`dev/` 기준) | 확인 |
|---|---|---|
| 1 | MySQL 서비스 `MySQL80` 실행 중인지 확인 | |
| 2 | `cd backend; ./gradlew bootRun` | `http://localhost:8080` |
| 3 | `cd frontend; npm install; npm run dev` | `http://localhost:5173` |

## 7. 저장소에 넣지 않는 것

`.gitignore`에 등록되어 있습니다: `.env.local`(비밀 값), `backend/build/`·`.gradle/`, `frontend/node_modules/`·`dist/`, `uploads/`(업로드 표지), `logs/`(Logback 파일).

## 8. 미확정

- Spring Boot 패치 버전(만들 때 기록).
- 4.1의 매핑 방법(첫 엔티티에서 확인).
- 시연용 계정 만드는 방법.
- 배포 환경과 그에 따른 설정 프로필.

## 변경 이력

- 2026-11-26: 최초 작성. Java 25·Spring Boot 4.x·Gradle Wrapper, 패키지 루트 `com.booktalk`, `.env.local`을 Spring 설정으로 직접 읽기, 스키마는 SQL + `ddl-auto: validate`, 관리자는 가입 후 SQL로 권한 변경, 프론트 라이브러리, 실행 방법(모두 제안).
