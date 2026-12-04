# 북톡 배포 (docker compose + Cloudflare Tunnel)

> 컨테이너 구성, 실행 방법, 주소를 한 곳으로 묶은 이유, 배포에서 겪은 문제와 해결을 적은 문서입니다. 실행 파일은 `dev/deploy/`, `dev/backend/Dockerfile`, `dev/frontend/Dockerfile`입니다. 제품 정의는 [prd.md](prd.md), 전체 구조는 [architecture.md](architecture.md) 2장을 따릅니다.
> 표시: `(미확정)`은 확인 전, `(제안)`은 확정 전입니다.

## 1. 구성

```
인터넷 → Cloudflare → cloudflared → proxy(nginx) ─┬→ frontend (nginx, 빌드된 정적 화면)
                                                   └→ backend (Spring Boot) → mysql (MySQL 8.0)
```

| 컨테이너 | 이미지 | 하는 일 | 바깥에 여는 포트 |
|---|---|---|---|
| `proxy` | `nginx:1.27-alpine` | 유일한 입구. `/`는 frontend로, `/api/`·`/files/`·`/ws`는 backend로 보낸다 | 이 PC의 `127.0.0.1:8088`만 (확인용) |
| `frontend` | `dev/frontend/Dockerfile` (Node로 빌드 → nginx) | `npm run build` 결과(`dist/`)를 내려 준다. React Router 경로는 새로고침해도 `index.html`로 돌려준다 | 없음 |
| `backend` | `dev/backend/Dockerfile` (Gradle `bootJar` → JRE 25) | REST, STOMP, Flyway 마이그레이션. 업로드 표지는 `uploads` 볼륨 | 없음 |
| `mysql` | `mysql:8.0` | `booktalk` DB, `booktalk_dev` 계정. 데이터는 `mysql-data` 볼륨 | 없음 |
| `cloudflared-quick` | `cloudflare/cloudflared` | 임시 공개 주소(`https://무작위.trycloudflare.com`)를 만든다. profile `quick` | 없음(바깥으로 연결을 먼저 연다) |
| `cloudflared-named` | `cloudflare/cloudflared` | 내 도메인의 고정 주소. profile `named`, 터널 토큰 필요 | 없음 |

MySQL과 백엔드는 호스트 포트를 열지 않습니다. 같은 compose 네트워크 안에서 이름(`mysql:3306`, `backend:8080`)으로만 서로 찾습니다. 이 PC에서 이미 쓰는 3306(MySQL80 서비스)·8080(`bootRun`)과 겹치지 않는 장점도 있습니다.

## 2. 실행

필요한 것: Docker Desktop(Windows는 WSL2). 아래는 `dev/deploy` 폴더에서 합니다.

1. `.env.example`을 복사해 `.env`를 만들고 값을 채웁니다. `.env`는 커밋하지 않습니다(루트 `.gitignore`). `dev/.env.local`(개발용)과 별개이고, **`JWT_SECRET`과 DB 비밀번호는 개발용과 다른 새 값**을 씁니다.
2. 띄우기

   ```powershell
   docker compose up -d --build
   ```

   로컬 확인: `http://localhost:8088`
3. 임시 공개 주소 열기 (계정·도메인 필요 없음)

   ```powershell
   docker compose --profile quick up -d
   docker compose logs cloudflared-quick
   ```

   로그에 나오는 `https://….trycloudflare.com`이 공개 주소입니다. **컨테이너를 다시 띄우면 주소가 바뀝니다.** 주소가 처음 열리기까지 DNS 반영으로 1분 안팎 걸릴 수 있습니다.
4. 내리기: `docker compose --profile quick down` (볼륨은 남음). 데이터까지 지우려면 `down -v`.

고정 주소(내 도메인)를 쓰려면 도메인의 DNS를 Cloudflare에 두고, 대시보드에서 터널을 만든 뒤 Public hostname의 서비스를 `http://proxy:80`으로 지정합니다. 받은 토큰을 `.env`의 `TUNNEL_TOKEN`에 넣고 `--profile named`로 띄웁니다. 이때 `CORS_ALLOWED_ORIGINS`에 그 주소를 더합니다(4.2). DuckDNS 같은 무료 DDNS 도메인은 DNS를 Cloudflare로 옮길 수 없어 이 방식에 쓸 수 없습니다.

## 3. 왜 이렇게 했나

| 고른 것 | 이유 | 고르지 않은 안과 이유 |
|---|---|---|
| **Cloudflare Tunnel** | 배포 PC가 노트북이라 고정 IP가 없고, 와이파이가 바뀌어도 터널이 다시 연결된다. 공유기 설정·공인 IP가 필요 없고 HTTPS 주소가 자동으로 생긴다 | DDNS + 포트포워딩은 그 집 공유기에 묶여 다른 곳으로 옮기면 끊기고, 인터넷 회사가 80/443을 막거나 공인 IP가 없으면(CGNAT) 안 된다. 클라우드 서버(VPS)는 비용이 들고 지금 규모에는 과하다 |
| **프록시 한 곳으로 주소 통일** | 브라우저가 보는 주소가 하나라 REST는 CORS 검사를 받지 않는다. 프론트·백엔드를 터널 2개로 열면 임시 주소가 매번 바뀌어 CORS 목록을 매번 고쳐야 한다 | Vercel 같은 프론트 분리 배포는 도메인이 달라 CORS와 `wss` 설정이 늘고, 백엔드·DB는 어차피 따로 필요하다 |
| **프론트·백엔드·MySQL 각각 컨테이너** | 실제 서비스 배포 구조(프록시·정적 파일·서버·DB 분리, 비밀 값 환경변수, 볼륨)를 그대로 경험한다. 다른 PC에서도 같은 파일로 같은 환경이 된다 | 한 프로세스(Spring이 화면까지 서빙)는 가장 단순하지만 위 구조를 겪어 볼 수 없다 |
| **프록시는 직접 쓴 nginx 설정 파일** | 설정이 코드로 남아 리뷰·재현이 된다. HTTPS는 Cloudflare가 처리하므로 인증서 관리가 필요 없다 | Nginx Proxy Manager는 화면에서 설정하고 상태가 볼륨에 남아 재현이 어렵다. 인증서 발급도 터널 뒤에서는 쓸 일이 없다 |

## 4. 배포하면서 겪은 문제와 해결

### 4.1 프론트가 API 주소를 `localhost:8080`으로 알고 있음
`client.js`에 `http://localhost:8080`이 박혀 있어, 접속한 사람의 브라우저는 자기 PC의 8080으로 요청을 보낸다. 개발(`import.meta.env.DEV`)은 그대로 `localhost:8080`을 쓰고, 배포 빌드는 빈 문자열(접속한 주소 그대로)로 바꿨다. 대화방 WebSocket 주소(`/ws`)도 접속 주소에서 만든다(https면 `wss`). `.env` 파일로 나누지 않은 이유는 루트 `.gitignore`가 `.env.*`를 무시해 커밋되지 않기 때문이다.

### 4.2 같은 주소인데도 WebSocket이 403으로 막힘
REST는 요청 주소와 `Origin`이 같으면 CORS 검사를 건너뛰어 `allowed-origins`에 없어도 통과한다. 그런데 대화방 연결(`/ws`)은 같은 주소여도 **허용 목록에 있는 오리진만** 받는다(로컬 `http://localhost:8088`로 접속해도 403, 목록에 있는 5173은 101 성공으로 확인). 터널 주소는 매번 달라 목록에 미리 적을 수도 없다.
- 허용 목록을 패턴으로 등록하도록 바꿨다(`setAllowedOriginPatterns`, REST CORS도 같은 목록). `https://*.trycloudflare.com` 패턴과 정확한 주소를 함께 받는다.
- 목록은 환경변수 `BOOKTALK_CORS_ALLOWED_ORIGINS`(compose의 `CORS_ALLOWED_ORIGINS`)로 정한다. 기본값은 `http://localhost:8088`, `https://*.trycloudflare.com`.
- 임시 터널 패턴은 다른 사람의 trycloudflare 주소에서 온 WebSocket 연결도 받는다는 뜻이다. 인증은 로그인 토큰(STOMP `CONNECT`)이 하고 그 토큰은 우리 오리진의 `localStorage`에 있어 다른 사이트가 읽을 수 없으므로 위험은 낮다고 보지만, 고정 도메인으로 옮기면 패턴을 빼고 정확한 주소만 둔다.

### 4.3 터널 뒤에서 요청 스킴이 http로 보임
터널과 프록시 구간은 평범한 http라 Spring은 요청을 `http`로 안다. 프록시가 `X-Forwarded-Proto`를 `$scheme`(항상 http)으로 덮어쓰지 않고 cloudflared가 붙인 값을 그대로 넘기도록 했다(`nginx/default.conf`의 `map`). 백엔드는 `server.forward-headers-strategy=framework`(환경변수 `SERVER_FORWARDHEADERSSTRATEGY`)로 그 헤더를 믿는다. `Host`는 `$host`(포트 제외)가 아니라 `$http_host`로 넘겨, 로컬 확인(포트 8088)에서도 `Origin`과 맞게 했다.

### 4.4 업로드 표지가 1MB에서 413
nginx 기본 본문 한도가 1MB라 표지(최대 2MB 판정, 서버 한도 5MB)가 프록시에서 막힌다. 프록시에 `client_max_body_size 6m`을 두었다(3MB 본문은 통과, 7MB는 413 확인).

### 4.5 Windows에서 만든 `node_modules`를 이미지에 복사하면 깨짐
`.dockerignore`로 `node_modules`·`dist`를 제외하고, 이미지 안에서 `npm ci`를 새로 한다. musl(alpine)의 네이티브 모듈 문제를 피하려 빌드 단계는 `node:24-slim`(glibc)을 쓴다. Gradle 빌드도 `gradlew` 줄바꿈과 실행 권한이 Windows 체크아웃에서 불안정해 `bash ./gradlew`로 부른다.

### 4.6 조용한 WebSocket 연결이 약 2분 뒤 끊김
실제 임시 터널에서 로그인한 뒤 WebSocket을 열어 두고 아무 말도 하지 않았더니 약 121초 뒤 코드 1006으로 끊겼다(Cloudflare가 오래 조용한 연결을 정리). 말하는 사람이 없는 대화방에서는 그대로 끊긴다. 서버와 프론트에 STOMP 하트비트를 10초 간격으로 켰다(`WebSocketConfig`의 `setHeartbeatValue`와 전용 스케줄러, `useRoomSocket.js`의 `heartbeatIncoming/Outgoing`). 서버가 `heart-beat:10000,10000`으로 응답하는 것을 확인했다. nginx에는 `proxy_read_timeout 1h`를 둬서 프록시가 먼저 끊지 않게 했다.

### 4.7 컨테이너를 다시 만들면 프록시가 옛 IP로 보냄
nginx는 시작할 때 `backend`·`frontend` 이름을 한 번만 IP로 바꿔 기억한다. `docker compose up -d --build backend`처럼 하나만 다시 만들면 IP가 바뀔 수 있어 502가 난다. Docker 내장 DNS(`resolver 127.0.0.11`)와 변수(`set $backend backend:8080`)로 요청마다 다시 찾게 했고, 상대 컨테이너가 꺼져 있어도 nginx는 뜬다.

### 4.8 DB가 준비되기 전에 백엔드가 떠서 Flyway 실패
`mysql`에 healthcheck를 두고 `backend`를 `depends_on: condition: service_healthy`로 묶었다.

## 5. 확인한 것 (2026-12-03)

- 5개 컨테이너 기동, Flyway 5개 마이그레이션 적용, `GET /api/rooms` 200, 새로고침 경로(`/rooms/1`) 200.
- 실제 Cloudflare 임시 터널 주소에서 브라우저로 화면 로드, 회원가입(201)·로그인(200), WebSocket `wss` 연결과 STOMP `CONNECTED` 확인.
- 남의 오리진(`https://evil.example.com`, `https://trycloudflare.com.evil.io`)의 REST POST·WebSocket은 403.
- 하트비트 없이 조용히 둔 WebSocket은 약 121초 뒤 터널이 끊음(코드 1006). 하트비트(10초)를 켠 뒤에는 같은 터널에서 181초 넘게 연결이 유지되고 서버가 `heart-beat:10000,10000`으로 응답함.
- `./gradlew test` 통과, `npm run lint`·`npm run build` 통과.
- 확인이 끝나 터널과 컨테이너를 `down -v`로 내리고 확인용 회원 데이터를 지움.

## 6. 시연용 데모 데이터

시연할 때 빈 화면이 아니라 "쓰던 서비스"처럼 보이도록 가상의 회원·서재·대화방·글을 배포 DB에 넣는다. 파일은 `dev/db/`에 있다.

| 파일 | 역할 |
|---|---|
| `run_demo_seed.ps1` | 실행 스크립트. 백업 → 데모 비밀번호 준비 → 시드 실행을 한 번에 한다 |
| `04_demo_seed.sql` | 넣을 SQL(생성물, 직접 고치지 않음) |
| `make_demo_seed.py` | 위 SQL을 만드는 스크립트. 회원·서재·대화 내용은 여기서 고친다 |
| `demo_books.json` | 카카오 책 검색으로 받아 둔 실제 책 34권(ISBN·표지 주소). SQL을 다시 만들 때 카카오를 다시 부르지 않는다 |

```powershell
pwsh -File dev\db\run_demo_seed.ps1                     # compose가 떠 있는 상태에서
python -X utf8 dev\db\make_demo_seed.py                 # 내용을 고친 뒤 SQL 다시 만들기
```

- **넣는 것**: 회원 12명(관리자 1명, 시연용 `presenter` 1명, 광고 글 쓰는 계정 1명 포함), 서재 3단계(책상·작은 책장·도서관)와 해금 아이템 배치, 완독 기록(반년 치), 서재 좋아요·방명록, 대화방 7개(종료된 방 1개, 정원 거의 찬 방 1개)와 메시지, 글 10개·댓글·좋아요, 공지 3개, 독서 노트, 신고 6건(처리 대기·처리 완료·반려).
- **계정**: 이메일은 `<이름>@demo.booktalk.dev`(예: `presenter`, `dust`, `admin`), 비밀번호는 모두 `dev/deploy/.env`의 `DEMO_PASSWORD`. 처음 실행하면 무작위로 만들어 `.env`에 적는다. 저장소에는 비밀번호도 해시도 남기지 않는다(공개 저장소 + 공개 주소라 관리자 계정이 열리면 안 됨).
- **시연 포인트**: `presenter`는 5권 완독 상태이고 「지구 끝의 온실」을 읽는 중이다. 이 책을 완독 처리하면 6권이 되어 서재가 작은 책장으로 바뀌는 장면을 보여 줄 수 있다.
- **다시 넣기**: 시드는 데모 회원(`@demo.booktalk.dev`)과 그들이 만든 방·글·서재만 지우고 다시 넣으므로 여러 번 실행해도 된다. 날짜는 실행 시각 기준 상대값이라 시연 직전에 다시 넣으면 "최근 대화"로 보인다. 다른 회원이 데모 방·글에 남긴 메시지·댓글은 함께 지워진다. 회원 id는 실행할 때마다 바뀌므로 데모 계정으로 로그인해 둔 브라우저는 다시 로그인한다.
- **건드리지 않는 것**: `work`·`edition`·`item`과 실제 회원의 데이터. 책은 ISBN이 같으면 기존 행을 쓰고(예: 이미 있던 「어린 왕자」), `work_key`는 `WorkKeyNormalizer`와 같은 규칙으로 만들어 나중에 같은 책을 검색해 담아도 작품이 둘로 갈라지지 않는다.
- **숫자 맞추기**: 서재 책 수·최고 읽은 권수·좋아요 수, 글 좋아요·댓글 수(삭제 댓글 제외), 방의 마지막 메시지 시각은 시드 끝에서 실제 행으로 다시 계산한다.
- **백업과 되돌리기**: 실행할 때마다 `dev/deploy/backups/booktalk-날짜시각.sql`에 덤프가 남는다(커밋 안 함). 되돌리려면 `dev/deploy`에서 `docker compose cp <백업파일> mysql:/tmp/restore.sql` 후 `docker compose exec mysql sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysql -uroot booktalk < /tmp/restore.sql'`.
- 2026-12-04 확인: 두 번 연속 실행해 결과가 같음, 기존 회원 3명과 방 1개 그대로, 데모 계정 로그인 200·틀린 비밀번호 401, 도서관 단계 3D 서재에 아이템 5개 표시, 대화방 메시지·참여자, 커뮤니티 글·댓글 수 화면 확인.

## 7. 미확정

- 고정 도메인(`named` 터널)을 쓸지. 쓴다면 도메인 구입이 필요하다.
- 백업: `mysql-data`·`uploads` 볼륨은 이 PC에만 있다. DB는 `run_demo_seed.ps1`이 실행할 때마다 덤프를 남기지만, 정기 백업과 `uploads` 백업 방법은 정하지 않았다.

## 변경 이력

- 2026-12-03: 최초 작성. docker compose 5개 컨테이너 + Cloudflare Tunnel 구성, 주소 통일 이유, 배포 문제 8건과 해결, 임시 터널 확인 결과.
- 2026-12-04: 6장 시연용 데모 데이터 추가(run_demo_seed.ps1, 04_demo_seed.sql). 미확정을 7장으로.
