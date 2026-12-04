# CLAUDE.md (dev: 개발 전용)

북톡(BookTalk) 개발 폴더입니다. 코드와 개발 설계 문서만 둡니다.
Word·노션·녹취록·제출 규칙은 여기서 다루지 않습니다(필요하면 `../school/`을 읽기만 함).

## 구조

| 경로 | 내용 |
|---|---|
| `frontend/` | React 19 + Vite. `npm run dev`(5173)·`npm run build`·`npm run lint`. 라이브러리·폴더 구조는 `docs/dev-setup.md` 5장 |
| `backend/` | Spring Boot 4.2 + Gradle Wrapper. 테이블은 Flyway 마이그레이션(`src/main/resources/db/migration/V*.sql`)이 앱 시작 시 만듦 |
| `docs/` | 개발 설계 문서. `docs/erd/`는 db-design.md 5장 ERD를 내보낸 PNG 5장, `docs/erd/da/`는 DA# 논리 모델 영역별 다이어그램 캡처 4장 |
| `deploy/` | 배포 구성: `docker-compose.yml`(mysql·backend·frontend·proxy·cloudflared), `nginx/default.conf`(앞단 프록시), `.env.example`(키 이름 목록, 실제 `.env`는 커밋 금지). 컨테이너 이미지 정의는 `backend/Dockerfile`·`frontend/Dockerfile`. 설명은 `docs/deploy.md` |
| `db/` | DB SQL: `00_init_db_and_user.sql`(DB·계정, root 1회), `01_drop_all_tables.sql`(테이블 전부 삭제, DB를 처음 상태로 되돌릴 때만), `02_erd_for_da.sql`(DA# 역공학용 ERD 스크립트, 실행용 아님. V1에서 생성, 테이블이 바뀌면 다시 만듦), `03_make_admin.sql`(가입한 회원을 관리자로), `make_da_model.ps1`(DA#을 켜 둔 채 실행하면 `02_erd_for_da.sql`로 DA# 논리 모델을 만들어 저장), `booktalk_logical.damx`(그 결과인 DA# 논리 모델 파일: 엔터티 21개, 관계 36개, 주제영역 5개), 시연용 데모 데이터 `run_demo_seed.ps1`(배포 DB 백업 후 실행)·`04_demo_seed.sql`(생성물)·`make_demo_seed.py`(생성 스크립트)·`demo_books.json`(카카오 책 34권). 설명은 `docs/deploy.md` 6장 |
| `.env.local` | 비밀 값(`KAKAO_REST_API_KEY`, `NL_API_KEY`, `DB_PASSWORD`, `JWT_SECRET`, `GEMINI_API_KEY`). 값은 출력·커밋 금지. 키 이름 목록은 `.env.example` |

## 문서 라우팅

| 이럴 때 | 읽을 문서 |
|---|---|
| 기능, 권한, 화면, 기술 구성, 데이터 모델을 확인할 때 (제품 정의의 기준 문서) | [docs/prd.md](docs/prd.md) |
| 화면 목록, 화면별 상태, 화면 이동 흐름, 와이어프레임을 확인하거나 그릴 때 (원본은 문서 안의 캔버스 링크) | [docs/wireframe.md](docs/wireframe.md) |
| 색·글꼴·간격·모서리 토큰, 컴포넌트 모양, 문구 규칙을 확인하거나 React 화면·CSS를 만들 때 (원본은 문서 안의 디자인 시스템 링크) | [docs/design-system.md](docs/design-system.md) |
| 테이블·칼럼·제약·인덱스·ERD, 엔티티를 만들거나 쿼리를 짤 때 | [docs/db-design.md](docs/db-design.md) |
| REST 엔드포인트, 요청·응답 JSON, 오류 코드, 페이지 방식, STOMP 경로, 경로별 권한을 확인하거나 컨트롤러·프론트 API 호출을 만들 때 | [docs/api-spec.md](docs/api-spec.md) |
| 시스템 구성도, 요청 흐름(HTTP·STOMP), 패키지·도메인 의존 방향, 공통 기능 배치, 외부 연동 경계, 주요 설계 결정을 확인할 때 | [docs/architecture.md](docs/architecture.md) |
| 내 서재를 3D 방으로 바꾸는 계획(화면·조작 흐름, 기존 기능 대응표, 성장 단계 표현, 아이템 놓는 방식, React Three Fiber 구성, 작업 순서)을 확인하거나 3D 서재를 만들 때 | [docs/shelf-3d.md](docs/shelf-3d.md) |
| 다음에 할 작업, 작업 순서·담당, 진척 체크, 완료 기준, 기능을 버리는 기준을 확인하거나 작업을 끝내고 체크할 때 | [docs/plan.md](docs/plan.md) |
| (종료, 기록용) 나눠 하기 기간에 sihyeon PC가 맡았던 ⑦·⑧ 진척과 합친 뒤 할 일(5장)을 볼 때 | [docs/plan-sihyeon.md](docs/plan-sihyeon.md) |
| (종료, 기록용) 나눠 하기 기간에 hyunbin PC가 맡았던 ⑦·⑧ 진척과 합친 뒤 할 일(5장)을 볼 때 | [docs/plan-hyunbin.md](docs/plan-hyunbin.md) |
| 버전, 프로젝트 생성값, `application.yml`, `.env.local` 읽는 방법, DB 스키마·시드 실행, 엔티티 매핑 주의, 실행 명령을 확인할 때 | [docs/dev-setup.md](docs/dev-setup.md) |
| 배포(docker compose 구성, 실행 방법, 한 주소로 묶은 이유, Cloudflare Tunnel, 배포에서 겪은 문제와 해결)를 확인하거나 배포 파일을 고칠 때 | [docs/deploy.md](docs/deploy.md) |
| Docker가 없는 새 Windows PC에서 배포를 처음 띄울 때(WSL2·Docker Desktop 설치, 가상 머신 플랫폼·재부팅 문제, 공개 주소 열기, 다시 띄우기) | [docs/deploy-windows.md](docs/deploy-windows.md) |
| 백엔드 공통 구조 규칙(3계층 세부, 필터·인터셉터, 예외 처리, 트랜잭션, 로그, CORS, JWT)과 그 근거를 볼 때 | [docs/개발_적용_가이드.md](docs/개발_적용_가이드.md) |
| 설계·고민·기술 선택·막힘과 해결 과정을 남기거나, 이전 개발 과정을 확인할 때 | [../school/개발기록/README.md](../school/개발기록/README.md) (기록 규칙·템플릿·목록) |

## 작업 규칙

- 사용자에게 보이는 출력은 한국어로 작성합니다. 코드·명령어·경로는 원문 그대로 둡니다.
- 기능이 바뀌면 `docs/prd.md`를 먼저 맞추고 코드를 고칩니다. 개발 중 확정된 적용 방식은 `docs/개발_적용_가이드.md`에 갱신합니다.
- **설계 근거는 북톡 자체에서 찾습니다.** dev 문서에는 교수님 요구·수업 예제·발표·제출 같은 학교 쪽 근거를 쓰지 않고, 북톡의 기능·데이터·규모(2명, 18일, 서버 1대)에서 나온 이유와 고르지 않은 안의 이유를 적습니다. 학교 요건과의 대응은 school 쪽이 dev 문서를 읽어 정리합니다.
- **세션을 시작하면 `git status`·현재 브랜치, `docs/plan.md` 0장("지금 하던 일·다음 할 일"), `gh pr list`(열린 PR)를 먼저 확인합니다.** 새 작업이면 최신 `main`에서 작업 브랜치를 땁니다(`../COMMIT_CONVENTION.md` 10장). 다른 PC의 열린 PR과 같은 묶음·파일을 잡지 않습니다. 사용 한도가 차면 다른 계정에서 이어서 하므로 이전 대화·메모리가 없을 수 있습니다.
- 묶음 하나를 끝내면 같은 브랜치에서 `docs/plan.md`의 해당 항목을 `[x]`로 바꾸고 0장을 갱신한 뒤, **묻지 않고 커밋 → push → PR 열기까지 합니다**(`../COMMIT_CONVENTION.md` 10·11장). merge는 사람이 합니다. 중간에 멈출 때도 0장에 어디까지 했는지 적고 브랜치를 push해 둡니다(plan.md 5장). plan.md에는 기능 설명을 쓰지 않고 다른 문서의 장 번호로만 연결합니다.
- 테이블·칼럼을 바꾸면 `docs/db-design.md`, 새 Flyway 파일(`V다음번호__설명.sql`), 엔티티를 함께 고칩니다(JPA는 `ddl-auto: validate`). **이미 적용된 V 파일은 고치지 않습니다**(체크섬 오류). `db/01_drop_all_tables.sql`은 데이터를 지우므로 실행하기 전에 사용자에게 알립니다.
- 불확실한 내용은 사실처럼 쓰지 않고 `(미확정)`으로 표시합니다. 바뀐 점은 문서 맨 아래 "변경 이력"에 `날짜: 한 줄 요약`으로 남깁니다.
- **DB 접속**: 로컬 MySQL 8.0(서비스 `MySQL80`, 3306)에 `"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" --login-path=booktalk booktalk -e "..."`로 접속합니다. 계정은 `booktalk` DB 전용인 `booktalk_dev`이고, 비밀번호는 `mysql_config_editor`가 암호화해 저장하므로 명령·파일에 비밀번호를 쓰지 않습니다. root 계정은 쓰지 않습니다.
- `.env.local`의 키 값은 대화·로그·커밋에 노출하지 않습니다. 프론트 코드에 키를 직접 넣지 않습니다(백엔드에서 호출).
- **개발 과정 기록 (필수)**: 설계, 고민, 기술 선택, 막힘·해결이 대화에서 나오면 사용자가 말하지 않아도 `../school/개발기록/`에 [README](../school/개발기록/README.md) 규칙대로 그날 안에 직접 기록하고 목록에 한 줄 추가합니다. dev 안에는 기록을 따로 쌓지 않습니다. 이 폴더 외의 school 파일, 노션, Word는 수정하지 않습니다(노션으로 옮기는 일은 school 세션이 처리).
- 기록을 남겼으면 답변 끝에 어느 파일에 무엇을 적었는지 한 줄로 알립니다.
