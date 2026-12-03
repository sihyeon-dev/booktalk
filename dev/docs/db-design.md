# 북톡 DB 설계

> 기능·권한의 기준은 [prd.md](prd.md)입니다. 이 문서는 prd.md 7장(데이터 모델 초안)을 실제 테이블로 옮긴 것이며, 화면은 [wireframe.md](wireframe.md), 트랜잭션·예외 처리 방식은 [개발_적용_가이드.md](개발_적용_가이드.md)를 따릅니다.
> 표시: 확정되지 않은 값은 `(미확정)`, 제가 정한 설계 선택은 `(제안)`입니다. 개발하면서 확정하고 아래 "변경 이력"에 남깁니다.

## 1. 공통 규칙 (제안)

- DBMS는 MySQL 8, 엔진 InnoDB, 문자셋 `utf8mb4`(이모지·한글), 정렬 `utf8mb4_0900_ai_ci`.
- 테이블·컬럼 이름은 영어 `snake_case`, JPA 엔티티는 `PascalCase`·`camelCase`로 매핑합니다.
- 기본 키는 모두 `id BIGINT AUTO_INCREMENT`(JPA `@GeneratedValue(strategy = IDENTITY)`).
- 상태·종류 값은 `VARCHAR(20)`에 영문 대문자로 저장합니다(JPA `@Enumerated(EnumType.STRING)`). 숫자(ORDINAL)로 저장하지 않는 이유는 enum 순서가 바뀌면 데이터가 꼬이기 때문입니다.
- 시각은 `DATETIME(6)`, 날짜만 필요한 값은 `DATE`. 생성·수정 시각은 공통 부모 엔티티(`BaseTimeEntity`, JPA Auditing의 `@CreatedDate`·`@LastModifiedDate`)로 넣습니다.
- **삭제 원칙**: 회원과 대화방은 지우지 않습니다(회원 탈퇴·삭제는 범위 밖, 대화방은 상태로 종료·폐쇄). 게시글·댓글은 `deleted_at`으로 표시만 하는 소프트 삭제입니다(신고 기록과 댓글 흐름을 남기기 위해). 서재 책·방명록·좋아요·추천은 실제로 지웁니다.
- **실제 테이블은 Flyway 마이그레이션 `dev/backend/src/main/resources/db/migration/V1__init_schema.sql`로 만듭니다**(JPA는 `ddl-auto: validate`, dev-setup.md 4장). 이 문서를 바꾸면 새 V 파일을 추가합니다(적용된 파일은 고치지 않음). 이름 규칙: 유니크 `uk_테이블_칼럼`, 인덱스 `idx_테이블_칼럼`, FK `fk_테이블_대상`. FK 칼럼에는 MySQL이 요구하는 인덱스가 있도록 이 문서에 없는 인덱스(`idx_edition_work`, `idx_shelf_book_edition`, `idx_post_member`)를 SQL에 이름을 붙여 넣었고, 공지 목록용 `idx_notice_display_created`도 더했습니다.
- 목록에 바로 보여야 하는 숫자(좋아요 수, 추천 수, 댓글 수)는 해당 테이블에 집계 칼럼으로 두고, 변경과 같은 트랜잭션에서 함께 갱신합니다. 정렬에 쓰이기 때문입니다(매번 COUNT하면 목록이 느려짐).

## 2. 작품 구분값 정규화 규칙 (제안, 2026-11-30 실제 카카오 데이터로 검증·구현)

같은 작품의 여러 판본을 하나로 묶는 `work.work_key`를 아래 순서로 만듭니다. 구현은 `book/support/WorkKeyNormalizer` 한 곳뿐이고, 규칙을 바꾸면 이미 저장된 `work_key`와 어긋나므로 이 문서를 먼저 고칩니다.

1. 유니코드 NFKC 정규화로 전각 괄호·호환 문자를 보통 문자로 맞추고, 소문자로 바꿉니다.
2. 괄호 `()`, `[]` 안의 문구를 지웁니다(여러 개, 겹친 괄호도). 예: "어린 왕자(초판본)(1943년 오리지널 초판본 표지디자인)" → "어린 왕자".
3. 닫히지 않은 괄호는 여는 괄호부터 끝까지 지웁니다. 카카오가 긴 제목을 "어린 왕자(별책부록1권포함)(… 시리즈 2..."처럼 잘라 보내기 때문입니다.
4. 글자·숫자가 아닌 문자(공백, 쉼표, 마침표, 콜론 등 기호)를 모두 지웁니다. 예: "총, 균, 쇠" → "총균쇠". 한글·영문 외의 글자(한자·가나 등)는 **남깁니다**.
5. 괄호를 지운 결과가 비면(제목 전체가 괄호 안) 괄호를 지우지 않은 값으로 만듭니다.
6. 첫 번째 저자에도 1~5를 똑같이 적용합니다. 저자가 없으면 빈 문자열입니다.
7. `정규화 제목(최대 200자) + "::" + 정규화 저자(최대 98자)`가 `work_key`입니다(칼럼 `VARCHAR(300)`). 예: `어린왕자::앙투안드생텍쥐페리`.

- **처음 제안과 달라진 점(2026-11-30)**: ① 3번 "한글·영문·숫자만 남기기"를 "글자·숫자 남기기"로 바꿨습니다. 한글·영문만 남기면 일본어·한자 제목이 빈 문자열이 되어 같은 저자의 다른 책이 `::저자`로 한 작품에 묶입니다. ② 닫히지 않은 괄호, NFKC, 길이 제한을 더했습니다(실제 데이터에서 나온 경우).
- **고르지 않은 규칙**: 콜론(`:`) 뒤 부제 지우기. "데미안: 오리지널 초판본 표지디자인"은 묶이지만 "사피엔스: 그래픽 히스토리 Vol.1"이 "사피엔스"(같은 저자)와 한 작품이 되어 버립니다. **다른 작품이 하나로 묶이면 엉뚱한 책의 대화방·추천글이 보이고, 같은 작품이 갈라지면 목록이 둘로 나뉠 뿐**이므로, 애매하면 지우지 않는 쪽을 골랐습니다.
- 검증(실제 카카오 검색 결과, `WorkKeyNormalizerTest`): 묶임 — 어린 왕자 여러 출판사·번역자·초판본·미니북·원제 병기, 데미안 리커버·특별판, "총, 균, 쇠(기프트 에디션)"와 "총 균 쇠", "로버트 C. 마틴"과 "로버트 C 마틴", 해리 포터 1권 개정판과 1권. 안 묶임 — 해리 포터 1권·2권·한 권짜리, 사피엔스(하라리)와 사피엔스(다른 저자), 사피엔스와 "사피엔스: 그래픽 히스토리", "파이썬 클린 코드"와 "클린 코드".
- 받아들인 한계(갈라짐): 저자 표기가 다르면(예: "생텍쥐페리" / "앙투안 드 생텍쥐페리") 다른 작품입니다. 원제가 앞에 오고 우리말 제목이 괄호 안이면("Clean Code(클린 코드)") 우리말 제목 판본과 갈라집니다. 콜론 뒤 부제가 붙은 판본도 갈라집니다.
- 권수 표시(1, 2, 상, 하)는 지우지 않으므로 여러 권짜리 책은 권마다 다른 작품이 됩니다. 관리자 보정 기능은 만들지 않습니다(prd.md 4.2).

## 3. 테이블 목록

| 영역 | 테이블 | 설명 | 구현 순서 (prd 8장) |
|---|---|---|---|
| 회원 | `member` | 회원 계정 | 핵심 |
| 책 | `work`, `edition` | 작품, 판본(ISBN13) | 핵심 |
| 대화방 | `chat_room`, `chat_room_tag`, `chat_participant`, `chat_message` | 방, 태그, 참여자, 메시지 | 핵심 |
| 커뮤니티 | `post`, `comment`, `post_like` | 게시글, 댓글, 추천 | 핵심 |
| 서재 | `bookshelf`, `shelf_book`, `reading_history` | 서재, 서재에 담은 책, 완독 이력 | 중요 |
| 서재 상호작용 | `bookshelf_like`, `guestbook` | 서재 좋아요, 방명록 | 후순위 |
| 서재 꾸미기 | `item`, `shelf_item` | 꾸미기 아이템 정의, 서재가 얻은 아이템과 놓은 곳(면·좌표·회전) | 후순위 |
| 기록 | `reading_note`, `reread_guide` | 독서 노트, 재독 가이드(AI) | 중요 / 후순위 |
| 운영 | `notice`, `report` | 공지, 신고 | 중요 |

## 4. 테이블 정의

### member (회원)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| email | VARCHAR(100) | NOT NULL, UNIQUE | 로그인 아이디, 변경 불가 |
| password | VARCHAR(100) | NOT NULL | BCrypt 해시(60자) |
| nickname | VARCHAR(20) | NOT NULL, UNIQUE | 입력은 2~12자(api-spec.md 2장, 제안). 칼럼은 여유 있게 20 |
| role | VARCHAR(20) | NOT NULL, 기본 `USER` | `USER` / `ADMIN` |
| created_at, updated_at | DATETIME(6) | NOT NULL | |

정지 여부 칼럼은 없습니다(정지 기능 제외, prd.md 3장).

### work (작품)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| work_key | VARCHAR(300) | NOT NULL, UNIQUE | 2장 정규화 규칙. 사진으로 등록한 책은 `PHOTO:{memberId}:{UUID}` |
| title | VARCHAR(255) | NOT NULL | 대표 제목(처음 저장된 판본의 제목) |
| author | VARCHAR(255) | NULL | 대표 저자(첫 번째 저자) |
| owner_member_id | BIGINT | NULL, FK → member | 사진으로 등록한 책(shelf-3d.md 5.2)의 주인. `NULL`이면 공용 책. 값이 있으면 그 회원만 쓰는 책이라 책 메뉴 순위에서 뺀다(`V4`, 2026-12-03) |
| created_at | DATETIME(6) | NOT NULL | |

### edition (판본)

카카오 검색 결과를 대화방 개설·서재 담기·책추천 글 작성 시점에 저장합니다(prd.md 4.2). 책 상세 조회(`GET /api/books/{isbn13}`)는 저장하지 않습니다. 저장은 `BookService.getOrCreateEdition`(작품·판본 찾기, 없으면 카카오 재조회 후 저장) 한 곳에서만 합니다.

- 값 정리(2026-11-30): 카카오 `isbn`("ISBN10 ISBN13")에서 **유효한 ISBN13**(13자리 숫자, 978·979로 시작, 검사 숫자 맞음)만 고릅니다. 카카오에는 `2090000162851` 같은 서점 내부 코드, `880…` 상품 바코드, `480D…` 전자책 코드가 13자리로 섞여 와서 자리 수만 보면 이런 값이 판본이 됩니다. 판매가·정가 `-1`(판매 안 함)과 빈 문자열은 `NULL`, 칼럼보다 긴 글자는 잘라 저장하고 표지 URL은 잘리면 못 쓰므로 길면 `NULL`입니다.

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| work_id | BIGINT | NOT NULL, FK → work | |
| isbn13 | CHAR(13) | NULL, UNIQUE | 카카오 `isbn`에서 유효한 ISBN13만. 사진으로 등록한 책은 `NULL`(유니크 키는 `NULL`을 여러 개 허용, `V4`) |
| source | VARCHAR(10) | NOT NULL, 기본 `KAKAO` | `KAKAO`(검색으로 저장) / `PHOTO`(사진으로 등록, 제목·저자는 회원이 쓴 값). `V4` |
| title | VARCHAR(255) | NOT NULL | |
| authors | VARCHAR(500) | NULL | 여러 명은 `, `로 이어 저장 |
| translators | VARCHAR(500) | NULL | |
| publisher | VARCHAR(100) | NULL | |
| published_date | DATE | NULL | 카카오 `datetime` |
| thumbnail_url | VARCHAR(500) | NULL | 카카오 `thumbnail` |
| description | VARCHAR(1000) | NULL | 카카오 `contents`(250자 안팎) |
| price | INT | NULL | 정가 |
| sale_price | INT | NULL | 판매가 |
| created_at | DATETIME(6) | NOT NULL | |

### chat_room (대화방)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| work_id | BIGINT | NOT NULL, FK → work | 방이 속한 작품 |
| edition_id | BIGINT | NOT NULL, FK → edition | 개설 때 고른 판본(카드 표지) |
| creator_id | BIGINT | NOT NULL, FK → member | 개설자(바뀌지 않음) |
| owner_id | BIGINT | NULL, FK → member | 현재 방장. 아무도 없이 종료되면 NULL |
| title | VARCHAR(50) | NOT NULL | 입력은 1~30자(2026-12-01 제안, api-spec.md 4.1). 칼럼은 여유를 둠 |
| max_members | INT | NOT NULL, 기본 30 | 현재 참여자 수 이상만 허용 |
| status | VARCHAR(20) | NOT NULL, 기본 `OPEN` | `OPEN` / `ENDED`(방장 종료·전원 퇴장) / `CLOSED`(관리자 폐쇄) |
| last_message_at | DATETIME(6) | NULL | 최근 일반 메시지 시각(내 대화방 정렬, 인기 동률 정렬) |
| created_at, updated_at | DATETIME(6) | NOT NULL | |

인덱스: `(status, created_at)` 최신순, `(work_id, status)` 책 상세의 대화방 목록, `(owner_id)`.

### chat_room_tag (대화방 태그)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| room_id | BIGINT | NOT NULL, FK → chat_room | |
| name | VARCHAR(20) | NOT NULL | `#` 없이 저장 |

유니크: `(room_id, name)`. 방마다 최대 3개는 서비스에서 검사합니다. 인덱스 `(name)`은 태그 검색용입니다.

### chat_participant (대화방 참여자)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| room_id | BIGINT | NOT NULL, FK → chat_room | |
| member_id | BIGINT | NOT NULL, FK → member | |
| joined_at | DATETIME(6) | NOT NULL | 마지막 입장 시각. 방장 위임 순서 기준 |
| left_at | DATETIME(6) | NULL | 비어 있으면 참여 중 |

유니크: `(room_id, member_id)`. 회원과 방 한 쌍에 한 줄만 두고, 나갔다가 다시 들어오면 같은 줄의 `joined_at`을 새로 쓰고 `left_at`을 비웁니다(제안). 인덱스: `(member_id, left_at)` 내 대화방, `(room_id, left_at, joined_at)` 참여자 수·방장 위임.

### chat_message (채팅 메시지)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| room_id | BIGINT | NOT NULL, FK → chat_room | |
| sender_id | BIGINT | NULL, FK → member | 시스템 메시지는 NULL |
| type | VARCHAR(20) | NOT NULL | `TALK` / `SYSTEM` |
| content | VARCHAR(1000) | NOT NULL | |
| created_at | DATETIME(6) | NOT NULL | |

인덱스: `(room_id, created_at)` 인기 정렬(최근 24시간 `TALK` 수)과 이전 메시지 불러오기, `(room_id, id)` id 기준 이어 불러오기.

### bookshelf (서재)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| member_id | BIGINT | NOT NULL, UNIQUE, FK → member | 회원당 1개, 가입 때 생성 |
| is_public | BOOLEAN | NOT NULL, 기본 false | 기본 비공개 |
| book_count | INT | NOT NULL, 기본 0 | 담은 책 수(탐색 카드, "책 1권 이상" 조건) |
| like_count | INT | NOT NULL, 기본 0 | 좋아요순 정렬 |
| theme | VARCHAR(50) | NULL | 꾸미기 단순 설정(책장 재질·벽·조명, 후순위). 아이템은 `shelf_item`. 값 형식은 (미확정) |
| max_read_count | INT | NOT NULL, 기본 0 | 지금까지의 최고 읽은 권수. 성장 단계를 이 값으로 계산해 단계가 내려가지 않게 함(prd 4.4) |
| updated_at | DATETIME(6) | NOT NULL | 최근 갱신순 정렬(책을 담거나 바꿀 때 갱신) |
| created_at | DATETIME(6) | NOT NULL | |

인덱스: `(is_public, book_count, updated_at)` 서재 탐색, `(is_public, like_count)`.

### shelf_book (서재에 담은 책)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| bookshelf_id | BIGINT | NOT NULL, FK → bookshelf | |
| edition_id | BIGINT | NOT NULL, FK → edition | |
| read_status | VARCHAR(20) | NOT NULL, 기본 `BEFORE` | `BEFORE` / `READING` / `DONE` |
| read_count | INT | NOT NULL, 기본 0 | 회독 수. 1 이상이면 "읽은 책" |
| last_finished_date | DATE | NULL | 최근 완독일 |
| sort_order | INT | NOT NULL | 책장에 꽂힌 순서. 새 책은 맨 끝(최댓값+1) |
| one_line_review | VARCHAR(100) | NULL | 한줄평 |
| spine_color | VARCHAR(7) | NOT NULL | 책등 색 `#RRGGBB`. 담을 때 자동 배정(ISBN13 규칙), 표지가 올린 이미지면 그 이미지의 대표 색(2026-12-03) |
| cover_source | VARCHAR(20) | NOT NULL | `KAKAO` / `UPLOAD` / `NONE` |
| cover_url | VARCHAR(500) | NULL | 카카오 표지 URL 또는 업로드 파일 경로 |
| created_at, updated_at | DATETIME(6) | NOT NULL | created_at = 담은 시각 |

유니크: `(bookshelf_id, edition_id)` 같은 판본은 한 번만. 인덱스: `(bookshelf_id, sort_order)`.
"칸 위치"는 줄·칸 좌표 대신 순서 하나로 둡니다. 책장 몇 단에 나눠 보일지는 화면 너비에 따라 프론트가 계산합니다(제안).

### reading_history (완독 이력)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| shelf_book_id | BIGINT | NOT NULL, FK → shelf_book (ON DELETE CASCADE) | |
| round | INT | NOT NULL | 몇 번째 완독인지 |
| finished_date | DATE | NOT NULL | |
| created_at | DATETIME(6) | NOT NULL | |

인덱스: `(shelf_book_id)`, `(finished_date)` 월별 통계. 서재에서 책을 빼면 이력도 함께 지웁니다.

### item (꾸미기 아이템 정의, 후순위)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| code | VARCHAR(50) | NOT NULL, UNIQUE | 프론트가 그림·3D 모델을 찾는 키(예: `FLOOR_LAMP`) |
| name | VARCHAR(50) | NOT NULL | 화면 이름(예: "스탠드") |
| slot_type | VARCHAR(20) | NOT NULL | 놓을 수 있는 자리 종류 `DESK` / `WINDOW` / `WALL` / `SHELF_TOP` / `FLOOR` / `CEILING`(초안, prd 4.4) |
| unlock_type | VARCHAR(20) | NOT NULL, 기본 `READ_COUNT` | 해금 조건 종류. 1차는 `READ_COUNT`만 |
| unlock_value | INT | NOT NULL | 해금 기준값(읽은 권수) |
| min_stage | VARCHAR(20) | NOT NULL, 기본 `DESK` | 쓸 수 있는 최소 단계 `DESK` / `SMALL_SHELF` / `LIBRARY` |
| sort_order | INT | NOT NULL | 보관함 표시 순서 |

아이템 정의는 Flyway 시드(`V2__seed_items.sql`)로 넣고 관리 화면은 두지 않습니다(제안). 2026-12-03 `V5__blender_items_only.sql`로 Blender 모델이 있는 5개(`POSTCARD_FRAME`·`FLOOR_LAMP`·`VASE`·`SIDE_TABLE`·`ARMCHAIR`)만 남기고 나머지 13개는 `shelf_item` 기록과 함께 지웠습니다. 목록과 기준값은 prd 4.4.

### shelf_item (서재가 얻은 아이템, 후순위)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| bookshelf_id | BIGINT | NOT NULL, FK → bookshelf | |
| item_id | BIGINT | NOT NULL, FK → item | |
| surface | VARCHAR(20) | NULL | 놓은 면 `FLOOR` / `WALL` / `WINDOW` / `FURNITURE_TOP` / `CEILING`. NULL이면 보관함 (V3, shelf-3d.md 6.2) |
| pos_x | DECIMAL(5,2) | NULL | 놓은 곳 x(미터, 방 가운데 바닥이 원점, -4~4) |
| pos_y | DECIMAL(5,2) | NULL | 놓은 곳 y(미터, 바닥 0 ~ 천장 3.4) |
| pos_z | DECIMAL(5,2) | NULL | 놓은 곳 z(미터, 뒷벽 쪽이 -, -2.5~2.5) |
| rotation | SMALLINT | NULL | 회전(도, 0~315, 45도 단위). 바닥·가구 위만 0이 아닐 수 있음 |
| acquired_at | DATETIME(6) | NOT NULL | 얻은 시각 |

유니크: `(bookshelf_id, item_id)` 같은 아이템은 한 번만 얻음. 한 면에 여러 물건을 놓으므로 V1의 자리 유니크 `(bookshelf_id, slot)`은 V3에서 지웠습니다. 서비스는 아이템의 `slot_type`과 면이 맞는지(`DESK`·`SHELF_TOP` → `FURNITURE_TOP`, `WINDOW` → `WINDOW` 등), 좌표가 방 안인지, 회전이 45도 단위인지만 확인하고, 물건끼리·가구와 겹치는지는 프론트가 막습니다(방·가구 크기를 서버가 알 필요가 없게). 보관함이면 `surface`·좌표·회전이 모두 NULL입니다. 한 번 얻은 아이템은 읽은 권수가 줄어도 지우지 않습니다.

### bookshelf_like (서재 좋아요), guestbook (방명록)

| 테이블 | 컬럼 | 제약 |
|---|---|---|
| bookshelf_like | id, bookshelf_id(FK), member_id(FK), created_at | 유니크 `(bookshelf_id, member_id)`. 본인 서재는 서비스에서 막음 |
| guestbook | id, bookshelf_id(FK), writer_id(FK → member), content VARCHAR(300), created_at | 인덱스 `(bookshelf_id, created_at)`. 삭제는 작성자·서재 주인·관리자 |

### reading_note (독서 노트)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| member_id | BIGINT | NOT NULL, FK → member | |
| work_id | BIGINT | NOT NULL, FK → work | 판본이 아니라 작품 단위(판본을 바꿔 다시 읽어도 노트가 이어짐) |
| page | VARCHAR(20) | NULL | 쪽수(예: "12", "12~15") |
| quote | VARCHAR(1000) | NULL | 구절 |
| thought | TEXT | NOT NULL | 내 생각 |
| source_room_id | BIGINT | NULL, FK → chat_room | 대화방 빠른 메모로 저장했을 때 그 방(제안) |
| created_at, updated_at | DATETIME(6) | NOT NULL | |

인덱스: `(member_id, work_id, created_at)`.

### reread_guide (재독 가이드, 후순위)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| member_id | BIGINT | NOT NULL, FK → member | |
| work_id | BIGINT | NOT NULL, FK → work | |
| content | TEXT | NOT NULL | AI 응답(관점·읽는 법·질문). JSON 글 `{"perspectives":[{"title","description"}],"howToRead","questions":[]}` (2026-12-01, api-spec.md 6장) |
| created_at | DATETIME(6) | NOT NULL | 마지막 생성 시각(다시 만들면 바뀜, 엔티티가 직접 채움) |

유니크: `(member_id, work_id)`. 다시 생성하면 같은 줄을 덮어씁니다(제안).

### post (게시글)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| member_id | BIGINT | NOT NULL, FK → member | 작성자 |
| category | VARCHAR(20) | NOT NULL | `GENERAL`(일반) / `RECOMMEND`(책추천) |
| title | VARCHAR(100) | NOT NULL | |
| content | TEXT | NOT NULL | |
| work_id | BIGINT | NULL, FK → work | 책추천이면 필수(책 상세의 추천글 조회) |
| edition_id | BIGINT | NULL, FK → edition | 책추천 글의 책 카드 표지 |
| view_count | INT | NOT NULL, 기본 0 | |
| like_count | INT | NOT NULL, 기본 0 | 추천 수(인기글 정렬) |
| comment_count | INT | NOT NULL, 기본 0 | 목록의 [댓글 N] |
| deleted_at | DATETIME(6) | NULL | 소프트 삭제(본인 삭제·관리자 삭제) |
| created_at, updated_at | DATETIME(6) | NOT NULL | |

인덱스: `(deleted_at, created_at)` 전체글, `(category, deleted_at, created_at)` 말머리, `(deleted_at, like_count)` 인기글, `(work_id)` 책 상세 추천글. 검색은 `LIKE`로 시작하고 느리면 FULLTEXT(ngram)를 검토합니다(제안).

### comment (댓글)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| post_id | BIGINT | NOT NULL, FK → post | |
| member_id | BIGINT | NOT NULL, FK → member | |
| content | VARCHAR(500) | NOT NULL | |
| deleted_at | DATETIME(6) | NULL | 지워지면 "삭제된 댓글입니다"로 표시 |
| created_at, updated_at | DATETIME(6) | NOT NULL | |

인덱스: `(post_id, created_at)`, `(member_id, created_at)` 마이페이지 내 댓글. 대댓글은 없습니다.

### post_like (게시글 추천)

id, post_id(FK), member_id(FK), created_at. 유니크 `(post_id, member_id)`로 1인 1회를 DB에서도 막습니다.

### notice (공지)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| admin_id | BIGINT | NOT NULL, FK → member | 작성 관리자 |
| title | VARCHAR(100) | NOT NULL | |
| content | TEXT | NOT NULL | |
| display | VARCHAR(20) | NOT NULL | `HOME` / `COMMUNITY` / `BOTH` |
| created_at, updated_at | DATETIME(6) | NOT NULL | |

공지는 게시글과 별도 테이블입니다. 커뮤니티 "공지" 전환과 목록 맨 위 고정은 이 테이블에서 `COMMUNITY`·`BOTH`를 읽습니다(prd.md 7장의 "게시글 공지 여부"는 없앰, 제안).

### report (신고)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| reporter_id | BIGINT | NOT NULL, FK → member | |
| target_type | VARCHAR(20) | NOT NULL | `ROOM` / `POST` / `COMMENT` |
| target_id | BIGINT | NOT NULL | 대상 id(종류가 여럿이라 FK 없음) |
| reason | VARCHAR(20) | NOT NULL | `SPAM` / `ABUSE` / `OBSCENE` / `OFF_TOPIC` / `ETC` |
| detail | VARCHAR(500) | NULL | 기타면 필수(서비스에서 검사) |
| status | VARCHAR(20) | NOT NULL, 기본 `PENDING` | `PENDING` / `RESOLVED`(삭제·폐쇄) / `REJECTED`(반려) |
| processed_by | BIGINT | NULL, FK → member | 처리한 관리자 |
| processed_at | DATETIME(6) | NULL | |
| created_at | DATETIME(6) | NOT NULL | |

유니크: `(reporter_id, target_type, target_id)` 중복 신고 방지. 인덱스: `(status, created_at)` 처리 대기 목록, `(target_type, target_id)` 같은 대상 신고 일괄 처리·누적 건수.

## 5. ERD

```mermaid
erDiagram
    member ||--|| bookshelf : "가입 때 생성"
    member ||--o{ chat_room : "개설·방장"
    member ||--o{ chat_participant : "참여"
    member ||--o{ chat_message : "보냄"
    member ||--o{ post : "작성"
    member ||--o{ comment : "작성"
    member ||--o{ post_like : "추천"
    member ||--o{ bookshelf_like : "좋아요"
    member ||--o{ guestbook : "작성"
    member ||--o{ reading_note : "기록"
    member ||--o{ reread_guide : "생성"
    member ||--o{ notice : "작성(관리자)"
    member ||--o{ report : "신고"

    work ||--o{ edition : "판본"
    work ||--o{ chat_room : "작품별 방"
    work ||--o{ reading_note : ""
    work ||--o{ reread_guide : ""
    work |o--o{ post : "책추천"
    edition ||--o{ shelf_book : "담김"
    edition ||--o{ chat_room : "카드 표지"
    edition |o--o{ post : "책 카드"

    chat_room ||--o{ chat_room_tag : "태그(최대 3)"
    chat_room ||--o{ chat_participant : ""
    chat_room ||--o{ chat_message : ""
    chat_room |o--o{ reading_note : "빠른 메모 출처"

    bookshelf ||--o{ shelf_book : "책장"
    bookshelf ||--o{ bookshelf_like : ""
    bookshelf ||--o{ guestbook : ""
    bookshelf ||--o{ shelf_item : "얻은 아이템"
    item ||--o{ shelf_item : ""
    shelf_book ||--o{ reading_history : "완독 이력"

    post ||--o{ comment : ""
    post ||--o{ post_like : ""
```

`report`는 대상(`ROOM`·`POST`·`COMMENT`)을 `target_type` + `target_id`로 가리키므로 ERD에 선으로 잇지 않았습니다.

컬럼까지 보이는 ERD는 [db/02_erd_for_da.sql](../db/02_erd_for_da.sql)을 DA#에서 DDL 스크립트로 역공학해 그립니다(칼럼 COMMENT가 논리명). 이 파일은 V1 스키마에서 인덱스를 빼고 FK를 ALTER로 모은 것이라, 테이블을 바꾸면 함께 다시 만듭니다.

## 6. 기능별 조회 방법 (화면 → 쿼리 대응)

| 화면 값 | 계산 방법 |
|---|---|
| 대화방 카드의 참여자 수 | `chat_participant`에서 `left_at IS NULL` 개수 |
| 대화방 카드의 메시지 수 | `chat_message`에서 `type = 'TALK'` 개수 |
| 대화방 카드의 최근 메시지 | 그 방의 최신 `TALK` 메시지 1건 |
| 인기 정렬 | 최근 24시간 `TALK` 메시지 수 내림차순, 같으면 `last_message_at` 내림차순 |
| 내 대화방 | `chat_participant`에서 내 줄 중 `left_at IS NULL`, `last_message_at` 또는 `joined_at` 정렬 |
| 책 상세의 "읽은 회원 수" | 그 작품의 판본이 담긴 `shelf_book` 중 `read_count ≥ 1`인 서재 주인 수(중복 제거) |
| 서재 "읽은 책" | `shelf_book.read_count ≥ 1` 개수 |
| 책 메뉴 "지금 대화가 많은 책" | 최근 24시간 `TALK` 메시지를 `chat_room.work_id`별로 묶어 개수 내림차순 상위 10 (prd 4.2) |
| 책 메뉴 "회원들이 많이 완독한 책" | `read_count ≥ 1`인 `shelf_book`을 `edition.work_id`별로 묶어 서재 수(중복 제거) 내림차순 상위 10 |
| 작품의 대표 판본 | 그 작품의 `edition` 중 `id`가 가장 작은 것(제안). 책 메뉴 카드의 표지·ISBN13 |
| 이번 달 완독 | 그 서재의 `reading_history`에서 이번 달 `finished_date` 개수 |
| 서재 성장 단계 | `bookshelf.max_read_count`를 서버 설정 경계값(기본 6, 21)과 비교: 5 이하 `DESK`, 6~20 `SMALL_SHELF`, 21 이상 `LIBRARY` |
| 열린 아이템·놓인 아이템 | 그 서재의 `shelf_item` + `item` (놓인 것은 `surface IS NOT NULL`) |
| 서재 탐색 목록 | `is_public = true AND book_count ≥ 1`, `updated_at` 또는 `like_count` 정렬 |
| 신고 누적 건수 | 같은 `(target_type, target_id)`의 `report` 개수 |

책 메뉴 두 목록은 전체 메시지·서재 책을 묶는 쿼리라 데이터가 많아지면 느려질 수 있습니다. 처음에는 쿼리 + 1분 캐시(api-spec.md 3장)로 하고, 느리면 작품별 집계 테이블을 검토합니다(제안). 새 인덱스는 추가하지 않았습니다(`chat_message`의 시각 조건은 기존 인덱스로 방별로 걸러짐).

카드 숫자는 처음에는 쿼리로 계산하고, 느리면 `chat_room`에 집계 칼럼(`participant_count`, `message_count`)을 추가합니다(제안).

## 7. 함께 바뀌어야 하는 값 (트랜잭션 묶음)

[개발_적용_가이드.md](개발_적용_가이드.md) 6장의 트랜잭션 표를 이 테이블 기준으로 적으면 아래와 같습니다.

| 동작 | 함께 바뀌는 테이블 |
|---|---|
| 회원가입 | `member` 추가 + `bookshelf` 생성 |
| 서재에 책 담기 | `work`·`edition` 없으면 추가 + `shelf_book` 추가 + `bookshelf.book_count`·`updated_at` |
| 완독 처리 | `shelf_book`(상태·회독 수·최근 완독일) + `reading_history` 추가 + (읽은 권수가 늘면) `bookshelf.max_read_count` 갱신 + 새로 기준값에 닿은 `item`을 `shelf_item`에 추가(보관함) |
| 대화방 개설 | `work`·`edition` 없으면 추가 + `chat_room` + `chat_room_tag` + `chat_participant`(방장) + 시스템 메시지 |
| 대화방 입장 | (방 행 잠금) 정원 확인 + `chat_participant` 추가 또는 같은 줄 `joined_at` 갱신·`left_at` 비움 + 시스템 메시지 |
| 대화방 나가기 | (방 행 잠금) `chat_participant.left_at` + (방장이면) `chat_room.owner_id` 위임 + 시스템 메시지, 남은 사람이 없으면 `chat_room.status = ENDED`·`owner_id = NULL` |
| 방 설정 변경 | (방 행 잠금) 방장 확인 + 최대 인원 ≥ 참여자 수 확인 + `chat_room` 제목·인원 + (`tags`를 보내면) `chat_room_tag` 모두 지우고 다시 추가 + 시스템 메시지 |
| 방 종료(방장) | (방 행 잠금) `chat_room.status = ENDED` + 시스템 메시지. 참여자 줄은 그대로 둠 |
| 메시지 보내기 | `chat_message` 추가 + `chat_room.last_message_at` |
| 게시글 추천 | `post_like` 추가 + `post.like_count` |
| 댓글 작성·삭제 | `comment` + `post.comment_count` |
| 서재 좋아요 | `bookshelf_like` + `bookshelf.like_count` |
| 신고 처리 | 대상 삭제(`deleted_at`)·폐쇄(`status = CLOSED`) + 같은 대상의 `report`를 모두 `RESOLVED` |

- **서재를 바꾸는 트랜잭션은 `bookshelf` 행을 먼저 잠급니다(2026-11-30, ⑤ 서재).** 담기·상태 변경·완독·순서 저장·빼기는 모두 `SELECT … FOR UPDATE`로 내 서재 행을 잠근 뒤 처리합니다. `book_count`·`sort_order`(최댓값+1)·`read_count`·`reading_history.round`·`max_read_count`는 "읽고 계산해서 쓰는" 값이라 같은 서재의 요청이 겹치면 어긋나기 때문입니다.
- `shelf_book.sort_order`는 담을 때 최댓값+1, 순서를 저장하면 1부터 다시 매깁니다. 책을 빼면 번호에 빈 곳이 생기지만 순서만 보므로 다시 매기지 않습니다. `spine_color`는 design-system.md 4장 식으로 정한 `#RRGGBB`입니다.
- `shelf_item`(아이템 해금)은 서재 꾸미기를 만들 때 채웁니다. 그 전에도 `max_read_count`는 갱신하므로, 나중에 이 값으로 조건을 채운 아이템을 한꺼번에 넣을 수 있습니다(2026-11-30).
- **예외: `work`·`edition` 추가는 별도 트랜잭션입니다(2026-11-30).** 서재 담기·대화방 개설의 "없으면 추가"는 그 동작의 트랜잭션에 묶지 않고 `EditionWriter`의 새 트랜잭션에서 먼저 커밋합니다. 같은 책을 두 사람이 동시에 처음 고르면 한쪽이 유니크 키(`uk_work_work_key`, `uk_edition_isbn13`)에 걸리는데, 서재 담기 트랜잭션 안에서 걸리면 예외를 잡아도 그 트랜잭션이 롤백 전용이 되어 담기 자체가 실패하기 때문입니다. 그래서 담기·개설이 뒤에서 실패해도 작품·판본은 남습니다. 누구의 것도 아닌 책 정보이고 다음에 같은 책을 고르면 그대로 쓰므로 문제가 없습니다(개발_적용_가이드.md 6장).

## 8. 미확정·확인할 점

- 게시글 제목 등 글자 수 제한(현재 칼럼 길이는 최대치로 잡아 둠). 닉네임은 2~12자(2026-11-26), 방 제목은 1~30자(2026-12-01)로 정함.
- 서재 꾸미기 `theme`의 값 형식(후순위 기능이라 구현할 때 정함).
- 아이템 목록·해금 기준값, 아이템 종류(`slot_type`: `DESK`·`WINDOW`·`WALL`·`SHELF_TOP`·`FLOOR`·`CEILING`). 초안은 prd.md 4.4(확정 전).
- 재독 가이드 AI 응답 저장 형식(텍스트 / JSON).
- 카드 숫자를 쿼리로 계산할지, 집계 칼럼으로 둘지(성능을 보고 결정).
- 작품 구분 규칙: 유명 도서 7권(어린 왕자, 데미안, 해리 포터와 마법사의 돌, 사피엔스, 채식주의자, 총 균 쇠, 클린 코드)의 실제 카카오 결과로 검증함(2장, 2026-11-30). 서비스에서 쌓이는 실제 데이터로 잘못 묶인 사례가 나오는지는 계속 확인.

## 변경 이력

- 2026-12-03(hyunbin PC): `shelf_book.spine_color` 설명에 올린 표지 이미지의 대표 색 규칙 추가(테이블 변경 없음).
- 2026-12-03(hyunbin PC, 3): `V5__blender_items_only.sql` — 아이템을 Blender로 만든 5개로 줄임(13개 삭제와 그 `shelf_item` 삭제, 스탠드·꽃병·협탁 추가, 엽서 액자·안락의자 기준값 변경). 테이블 변경 없음.
- 2026-12-03(hyunbin PC, 2): 사진으로 책 등록(shelf-3d.md 5.2 B-2) — `V4__photo_books.sql`로 `work.owner_member_id`, `edition.isbn13` NULL 허용, `edition.source` 추가. 사진 책의 작품·판본은 서재에서 빼도 남는다(독서 노트가 작품에 붙어 있음).
- 2026-12-03(hyunbin PC): `V3__free_item_placement.sql`로 `shelf_item`을 자유 배치로 바꿈(shelf-3d.md 6.2). `slot`과 자리 유니크 키를 지우고 `surface`·`pos_x`·`pos_y`·`pos_z`·`rotation` 추가. 기존 배치는 보관함으로.
- 2026-12-01(sihyeon PC): `reread_guide.content` 저장 형식을 JSON으로 정함(테이블 변경 없음). 8장 미확정 줄 정리는 합친 뒤.
- 2026-12-01(H2): 7장 책 메뉴 둘째 목록 이름을 prd에 맞춰 "회원들이 많이 완독한 책"으로 변경(쿼리 기준은 그대로).
- 2026-12-01(2): 7장에 방 설정 변경·방장 종료 묶음 추가(테이블 변경 없음).
- 2026-12-01: ④ 대화방 BE(목록·카드·개설·입장·나가기) 구현. 방 제목 입력 1~30자, 7장에 입장 묶음과 방 행 잠금 추가, 나가며 종료될 때 `owner_id`를 비움(테이블 변경 없음).
- 2026-11-30(⑤ 서재): 7장에 서재 변경의 행 잠금, `sort_order`·`spine_color` 값 규칙, `shelf_item`은 꾸미기에서 채운다는 점 추가(테이블 변경 없음).
- 2026-11-30: ③ 책 BE 구현. 2장 정규화 규칙을 실제 카카오 데이터로 검증해 보완(한글·영문만 → 글자·숫자 남기기, 닫히지 않은 괄호, NFKC, 길이 제한, 콜론 뒤 부제는 지우지 않음과 그 이유, 받아들인 한계). `edition.isbn13`은 유효한 ISBN13만(검사 숫자), 판본 값 정리 규칙 추가. 7장에 작품·판본 추가만 별도 트랜잭션인 이유 추가(테이블 변경 없음).

- 2026-11-29: 스키마·시드 SQL을 Flyway 마이그레이션(`V1__init_schema.sql`, `V2__seed_items.sql`)으로 옮김. 테이블 변경은 새 V 파일로 함(테이블 변경 없음).
- 2026-11-26(4): 6장에 책 메뉴 첫 화면 두 목록과 대표 판본 계산 방법 추가(테이블 변경 없음).
- 2026-11-26(3): 스키마 SQL(`dev/db/01_schema.sql`, 21개 테이블·FK 35개)과 아이템 시드(`02_seed_items.sql`) 작성, 로컬 DB에 적용 확인. 제약·인덱스 이름 규칙과 SQL에만 더한 인덱스 4개 명시, 닉네임 입력 길이 연결.
- 2026-11-26(2): 서재 성장 단계·꾸미기 아이템 반영(prd 4.4). `bookshelf.max_read_count` 추가, `item`·`shelf_item` 테이블 추가(후순위), 조회 방법·완독 처리 트랜잭션·ERD 갱신. 테이블 21개.
- 2026-11-26: 최초 작성. prd.md 7장 초안을 테이블 19개로 구체화, 작품 구분값 정규화 규칙 제안, 공지를 게시글과 분리, 게시글·댓글 소프트 삭제, 집계 칼럼(좋아요·추천·댓글·책 수) 도입.
