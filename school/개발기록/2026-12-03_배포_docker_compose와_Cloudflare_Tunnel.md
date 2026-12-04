# 배포: 노트북 한 대를 docker compose + Cloudflare Tunnel로 공개하기 (주소 통일 · WebSocket 403 · 2분 뒤 끊김)

- 날짜: 2026-12-03
- 단계: 4단계 끝 무렵 (기능 동결 전에 배포 방식을 먼저 정함)
- 관련: `dev/deploy/`(`docker-compose.yml`, `nginx/default.conf`, `.env.example`), `dev/backend/Dockerfile`, `dev/frontend/Dockerfile`·`nginx.conf`, `dev/frontend/src/api/client.js`·`chat/useRoomSocket.js`, `dev/backend/.../common/config/WebSocketConfig.java`·`SecurityConfig.java`, `dev/docs/deploy.md`
- 노션 반영: 미반영

## 상황 / 문제

"실제 서비스 배포 과정을 경험해 보는 것"이 목적이다(사용자). 배포할 곳은 **노트북 한 대**이고 고정 IP를 받을 수 없다(사용자). 12주차 녹취록에는 배포 기준을 적으라는 말만 있고 서비스를 지정한 발언은 없다. 프로젝트는 프론트(5173)와 백엔드(8080)의 오리진이 달라 CORS로 풀고 있었고, 배포 설정은 하나도 없었다(`localhost` 고정 주소, Dockerfile 없음).

## 고민한 선택지

- **어디에 올릴까**
  - A안: 클라우드 서버(VPS/EC2) 한 대에 docker compose. 가장 실제 서비스 같고 도메인·HTTPS·SSH까지 겪는다. 월 비용이 들고 지금 일정에는 과하다.
  - B안: 프론트는 Vercel(프론트 정적 파일 호스팅), 백엔드·DB는 따로. 도메인이 달라 CORS와 `wss` 설정이 늘고, 백엔드와 DB는 어차피 따로 올릴 곳이 필요하다.
  - C안: 노트북 + DuckDNS(무료 도메인) + 공유기 포트포워딩 + Nginx Proxy Manager. 실제 배포 요소는 많이 겪지만 그 집 공유기에 묶여 와이파이가 바뀌면 끊긴다. 인터넷 회사가 80/443을 막거나 공인 IP가 없으면 아예 안 된다.
  - D안: 노트북 + Cloudflare Tunnel. 노트북이 먼저 바깥으로 연결을 열어 두는 방식이라 공유기 설정·공인 IP가 필요 없고 와이파이가 바뀌어도 다시 연결된다. HTTPS 주소는 자동. 노트북이 꺼지면 끝이다.
- **컨테이너를 어떻게 나눌까**: Spring이 화면까지 서빙(가장 단순, 서비스 구조를 못 겪음) / 프론트·백엔드·DB·프록시를 각각 컨테이너로(사용자 선택).
- **CORS를 어떻게 피할까**: 터널 2개(프론트용·백엔드용)로 열고 CORS 허용 / 프록시 한 곳으로 주소 통일. 터널 2개는 임시 주소가 매번 바뀌어 허용 목록을 매번 고쳐야 한다.

## 결정과 이유

- **D안 Cloudflare Tunnel로 확정** (사용자 결정): 고정 IP가 없는 노트북이라는 조건을 채우는 방법이어서. DuckDNS는 DNS를 Cloudflare로 옮길 수 없어 고정 도메인 터널에는 못 쓴다. 고정 도메인은 도메인을 구입해야 하고 (미확정), 우선 계정·도메인 없이 되는 임시 터널(`trycloudflare.com`, 다시 띄우면 주소 바뀜)로 진행했다.
- **프론트·백엔드·MySQL·프록시를 각각 컨테이너로** (사용자 선택): 프론트를 프록시에 합치는 쪽이 컨테이너가 하나 줄어 더 단순했지만, 실제 배포 구조를 그대로 겪어 보려고 나눠 두었다.
- **프록시는 직접 쓴 nginx 설정 파일**로 했다. 설정이 코드로 남고, HTTPS는 Cloudflare가 처리하므로 Nginx Proxy Manager의 인증서 기능이 필요 없다. `(제안)`이었고 사용자가 이의를 말하지 않아 진행했다.
- **주소는 프록시 한 곳으로 통일**: `/`는 프론트, `/api`·`/files`·`/ws`는 백엔드. REST는 브라우저 입장에서 같은 오리진이라 CORS 검사를 받지 않는다.

## 진행 과정

1. Dockerfile 2개(백엔드: Gradle `bootJar` → JRE 25, 프론트: Node 빌드 → nginx)와 compose를 만들어 5개 컨테이너를 띄웠다. Flyway 마이그레이션 5개가 새 MySQL 컨테이너에 그대로 적용되고 `GET /api/rooms`가 200이었다. DB 주소는 코드를 고치지 않고 환경변수(`SPRING_DATASOURCE_URL`)로 덮어썼다.
2. **프론트 API 주소**: `client.js`의 `http://localhost:8080`을 개발(`import.meta.env.DEV`)에만 두고 배포 빌드는 같은 주소(빈 문자열)를 쓰게 했다. `.env.production`은 쓰지 않았다. 루트 `.gitignore`가 `.env.*`를 무시해 커밋되지 않기 때문이다.
3. **막힘 1: 같은 주소인데 WebSocket이 403.** 터널 주소로 접속하는 상황을 `curl`로 흉내 내(`Origin: https://…`, `X-Forwarded-Proto: https`) 확인하다가, 로컬 `http://localhost:8088`로 접속한 같은 오리진 요청도 403이고 목록에 있는 5173만 101(성공)인 것을 발견했다. REST는 같은 오리진이면 CORS를 건너뛰지만, WebSocket 연결 확인(`/ws`)은 같은 오리진이어도 **허용 목록에 있는 오리진만** 받는다. 해결: 허용 목록을 패턴으로 등록해(`setAllowedOriginPatterns`) 임시 터널의 `https://*.trycloudflare.com`을 환경변수 `BOOKTALK_CORS_ALLOWED_ORIGINS`로 허용했다. `https://trycloudflare.com.evil.io` 같은 비슷한 주소와 남의 오리진은 403임을 확인했다. localhost 테스트만 했다면 못 찾았을 문제다.
4. **막힘 2: 터널 뒤에서 요청이 `http`로 보임.** 프록시가 `X-Forwarded-Proto`를 항상 `$scheme`(http)으로 덮어쓰면 Spring이 요청을 `https`로 알지 못한다. cloudflared가 넣은 값을 그대로 넘기도록 `map`으로 처리하고, 백엔드는 `server.forward-headers-strategy=framework`로 그 헤더를 믿게 했다. `Host`도 포트가 붙은 `$http_host`로 넘겼다.
5. 실제 Cloudflare 임시 터널을 띄워(주소가 열리기까지 DNS 반영으로 1분쯤 걸림) 브라우저로 회원가입(201)·로그인(200)·`wss` 연결과 STOMP `CONNECTED`까지 확인했다.
6. **막힘 3: 조용한 WebSocket이 약 2분 뒤 끊김.** 연결을 열어 두고 아무 말도 하지 않았더니 121초 뒤 코드 1006으로 끊겼다(Cloudflare가 오래 조용한 연결을 정리하는 것으로 보임). 말하는 사람이 없는 대화방에서는 그대로 끊긴다. 지금까지 하트비트는 "아직 두지 않는다(미확정)"였다. 서버와 프론트에 STOMP 하트비트를 10초로 켜고(서버는 `heart-beat:10000,10000`으로 응답), 같은 터널에서 181초 넘게 연결이 유지되는 것을 확인했다.
7. 그 밖에 nginx 업로드 한도(기본 1MB라 표지가 413 → `client_max_body_size 6m`), Windows `node_modules`를 이미지에 복사하면 깨지는 문제(`.dockerignore`), DB 준비 전 백엔드 기동(healthcheck + `depends_on`), 컨테이너를 다시 만들면 프록시가 옛 IP로 보내는 문제(Docker 내장 DNS로 다시 찾기)를 처리했다.

## 남은 일 / 확인할 점

- 고정 도메인(`named` 터널)을 쓸지는 도메인 구입 여부에 달렸다 (미확정). 쓰면 허용 목록에서 `*.trycloudflare.com` 패턴을 빼고 정확한 주소만 둔다.
- `mysql-data`·`uploads` 볼륨은 이 노트북에만 있다. 발표 전 백업 방법은 정하지 않았다.
- 노트북이 꺼지거나 잠들면 서비스도 멈춘다(전원·절전 설정은 사용자 몫).
- 발표 소재: 교수님은 일반적인 배포 방법이 아니라 **배포에서 겪은 문제와 해결**을 말하라고 했다(13주차). 위 막힘 1~3이 해당한다. 프록시·CORS는 직접 설명할 수 있어야 한다고도 했다.
