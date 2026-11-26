# CLAUDE.md (dev: 개발 전용)

북톡(BookTalk) 개발 폴더입니다. 코드와 개발 설계 문서만 둡니다.
Word·노션·녹취록·제출 규칙은 여기서 다루지 않습니다(필요하면 `../school/`을 읽기만 함).

## 구조

| 경로 | 내용 |
|---|---|
| `frontend/` | React (아직 없음, 새로 시작 예정) |
| `backend/` | Spring Boot (아직 없음, 새로 시작 예정) |
| `docs/` | 개발 설계 문서 |
| `db/` | DB 초기화 SQL (`00_init_db_and_user.sql`: `booktalk` DB와 `booktalk_dev` 계정 생성) |
| `.env.local` | API 키(국립중앙도서관 `NL_API_KEY`, 카카오 `KAKAO_REST_API_KEY`). 값은 출력·커밋 금지 |

## 문서 라우팅

| 이럴 때 | 읽을 문서 |
|---|---|
| 기능, 권한, 화면, 기술 구성, 데이터 모델을 확인할 때 (제품 정의의 기준 문서) | [docs/prd.md](docs/prd.md) |
| 화면 목록, 화면별 상태, 화면 이동 흐름, 와이어프레임을 확인하거나 그릴 때 (원본은 문서 안의 캔버스 링크) | [docs/wireframe.md](docs/wireframe.md) |
| 테이블·칼럼·제약·인덱스·ERD, 엔티티를 만들거나 쿼리를 짤 때 | [docs/db-design.md](docs/db-design.md) |
| 교수님 요구(3계층, 필터·인터셉터, 예외 처리, 트랜잭션, 로그, CORS, JWT, 발표 준비)를 어떻게 적용할지 볼 때 | [docs/개발_적용_가이드.md](docs/개발_적용_가이드.md) |
| 설계·고민·기술 선택·막힘과 해결 과정을 남기거나, 이전 개발 과정을 확인할 때 | [../school/개발기록/README.md](../school/개발기록/README.md) (기록 규칙·템플릿·목록) |
| 교수님 발언 원문이나 제출 요건이 필요할 때 (읽기 전용) | [../school/CLAUDE.md](../school/CLAUDE.md)의 라우팅 표 참고 |

## 작업 규칙

- 사용자에게 보이는 출력은 한국어로 작성합니다. 코드·명령어·경로는 원문 그대로 둡니다.
- 기능이 바뀌면 `docs/prd.md`를 먼저 맞추고 코드를 고칩니다. 개발 중 확정된 적용 방식은 `docs/개발_적용_가이드.md`에 갱신합니다.
- 불확실한 내용은 사실처럼 쓰지 않고 `(미확정)`으로 표시합니다. 바뀐 점은 문서 맨 아래 "변경 이력"에 `날짜: 한 줄 요약`으로 남깁니다.
- **DB 접속**: 로컬 MySQL 8.0(서비스 `MySQL80`, 3306)에 `"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" --login-path=booktalk booktalk -e "..."`로 접속합니다. 계정은 `booktalk` DB 전용인 `booktalk_dev`이고, 비밀번호는 `mysql_config_editor`가 암호화해 저장하므로 명령·파일에 비밀번호를 쓰지 않습니다. root 계정은 쓰지 않습니다.
- `.env.local`의 키 값은 대화·로그·커밋에 노출하지 않습니다. 프론트 코드에 키를 직접 넣지 않습니다(백엔드에서 호출).
- **개발 과정 기록 (필수)**: 설계, 고민, 기술 선택, 막힘·해결이 대화에서 나오면 사용자가 말하지 않아도 `../school/개발기록/`에 [README](../school/개발기록/README.md) 규칙대로 그날 안에 직접 기록하고 목록에 한 줄 추가합니다. dev 안에는 기록을 따로 쌓지 않습니다. 이 폴더 외의 school 파일, 노션, Word는 수정하지 않습니다(노션으로 옮기는 일은 school 세션이 처리).
- 기록을 남겼으면 답변 끝에 어느 파일에 무엇을 적었는지 한 줄로 알립니다.
