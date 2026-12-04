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

## 5. ERD (논리 설계)

테이블 21개, 실제 FK 36개(V1 35개 + V4 `fk_work_owner`)와 FK 없는 논리 참조 3개(`report` → 대상)를 모두 그렸습니다. 4장의 테이블 정의가 기준이고, 이 장은 그 관계를 눈으로 보게 한 것입니다.

### 5.1 읽는 법

- **선의 양 끝(카디널리티)**: `||` 정확히 1, `|o` 0 또는 1(선택), `o{` 0개 이상, `|{` 1개 이상. 부모(1) 쪽에서 자식(다) 쪽으로 읽습니다. 예: `member ||--o{ post`는 "회원 한 명은 글을 0개 이상 쓰고, 글은 반드시 한 회원이 쓴다".
- **실선(종속)**: 자식이 부모 없이는 의미가 없는 관계(태그·참여자·메시지·완독 이력 등). 부모 데이터와 같이 다룹니다.
- **점선(참조)**: 자식이 독립적으로 존재하고 부모는 참조만 하는 관계. 점선 중 `report`의 세 줄은 **FK가 없는 논리 참조**입니다(`target_type`에 따라 셋 중 하나만 가리킴).
- 모든 PK가 대리키(`id`)라 물리적으로는 전부 비식별 관계입니다. 실선·점선은 논리적 종속 여부를 나타냅니다.
- 같은 두 테이블 사이에 FK가 둘이면 선도 둘입니다(`member`–`chat_room`: 개설자·방장, `member`–`report`: 신고자·처리자).
- 아래 속성 그림에서 `created_at`·`updated_at`(공통 시각)은 생략했습니다.

### 5.2 전체 관계도

```mermaid
erDiagram
    member ||--|| bookshelf : "서재 소유(가입 때 생성)"
    member ||--o{ chat_participant : "대화방 참여"
    member ||..o{ chat_room : "개설 creator_id"
    member |o..o{ chat_room : "방장 owner_id"
    member |o..o{ chat_message : "발신 sender_id(시스템은 NULL)"
    member ||..o{ post : "작성"
    member ||..o{ comment : "작성"
    member ||..o{ post_like : "추천"
    member ||..o{ bookshelf_like : "서재 좋아요"
    member ||..o{ guestbook : "방명록 작성 writer_id"
    member ||..o{ reading_note : "기록"
    member ||..o{ reread_guide : "AI 가이드 생성"
    member ||..o{ notice : "공지 작성(관리자)"
    member ||..o{ report : "신고 reporter_id"
    member |o..o{ report : "처리 processed_by(관리자)"
    member |o..o{ work : "사진 책 주인 owner_member_id"

    work ||--|{ edition : "판본(1개 이상 저장됨)"
    work ||..o{ chat_room : "작품별 방"
    work ||..o{ reading_note : "작품 단위 노트"
    work ||..o{ reread_guide : "작품 단위 가이드"
    work |o..o{ post : "책추천 글"
    edition ||..o{ shelf_book : "서재에 담김"
    edition ||..o{ chat_room : "카드 표지"
    edition |o..o{ post : "책 카드 표지"

    chat_room ||--o{ chat_room_tag : "태그(최대 3)"
    chat_room ||--o{ chat_participant : "참여자"
    chat_room ||--o{ chat_message : "메시지"
    chat_room |o..o{ reading_note : "빠른 메모 출처"

    bookshelf ||--o{ shelf_book : "책장에 꽂힌 책"
    bookshelf ||--o{ shelf_item : "얻은 아이템"
    bookshelf ||--o{ bookshelf_like : "받은 좋아요"
    bookshelf ||--o{ guestbook : "받은 방명록"
    shelf_book ||--o{ reading_history : "완독 이력"
    item ||..o{ shelf_item : "아이템 정의"

    post ||--o{ comment : "댓글"
    post ||--o{ post_like : "추천"

    report }o..o| chat_room : "target_type=ROOM"
    report }o..o| post : "target_type=POST"
    report }o..o| comment : "target_type=COMMENT"
```

**다대다를 푼 곳**: `member`–`chat_room`은 `chat_participant`, `member`–`post`는 `post_like`, `member`–`bookshelf`는 `bookshelf_like`, `bookshelf`–`edition`은 `shelf_book`, `bookshelf`–`item`은 `shelf_item`이 연결 테이블입니다. 연결 테이블마다 한 쌍에 한 줄만 두는 유니크 키가 있습니다(4장).

### 5.3 영역별 논리 ERD (속성 포함)

표기: `PK` 기본키, `FK` 외래키, `UK` 유니크. 따옴표 안은 논리명(칼럼 설명)입니다. 다른 영역의 테이블은 `id`만 보입니다.

#### 회원·책·기록

```mermaid
erDiagram
    member {
        bigint id PK "회원번호"
        varchar email UK "이메일(로그인 ID)"
        varchar password "비밀번호(BCrypt)"
        varchar nickname UK "닉네임"
        varchar role "권한 USER/ADMIN"
    }
    work {
        bigint id PK "작품번호"
        varchar work_key UK "작품 구분값"
        varchar title "대표 제목"
        varchar author "대표 저자"
        bigint owner_member_id FK "사진 책 주인(NULL이면 공용)"
    }
    edition {
        bigint id PK "판본번호"
        bigint work_id FK "작품"
        char isbn13 UK "ISBN13(사진 책은 NULL)"
        varchar source "등록 출처 KAKAO/PHOTO"
        varchar title "제목"
        varchar authors "저자들"
        varchar publisher "출판사"
        date published_date "출간일"
        varchar thumbnail_url "표지 URL"
        int price "정가"
        int sale_price "판매가"
    }
    reading_note {
        bigint id PK "노트번호"
        bigint member_id FK "작성 회원"
        bigint work_id FK "작품"
        bigint source_room_id FK "빠른 메모 출처 방(선택)"
        varchar page "쪽수"
        varchar quote "구절"
        text thought "내 생각"
    }
    reread_guide {
        bigint id PK "가이드번호"
        bigint member_id FK "생성 회원"
        bigint work_id FK "작품"
        text content "AI 응답(JSON)"
    }
    chat_room {
        bigint id PK
    }

    member |o..o{ work : "사진 책 주인"
    work ||--|{ edition : "판본"
    member ||..o{ reading_note : "기록"
    work ||..o{ reading_note : "작품 단위"
    chat_room |o..o{ reading_note : "빠른 메모 출처"
    member ||..o{ reread_guide : "생성"
    work ||..o{ reread_guide : "작품 단위(회원당 1개)"
```

#### 대화방

```mermaid
erDiagram
    member {
        bigint id PK
    }
    work {
        bigint id PK
    }
    edition {
        bigint id PK
    }
    chat_room {
        bigint id PK "방번호"
        bigint work_id FK "작품"
        bigint edition_id FK "개설 때 고른 판본"
        bigint creator_id FK "개설자(불변)"
        bigint owner_id FK "현재 방장(없으면 NULL)"
        varchar title "방 제목"
        int max_members "최대 인원"
        varchar status "상태 OPEN/ENDED/CLOSED"
        datetime last_message_at "최근 메시지 시각"
    }
    chat_room_tag {
        bigint id PK "태그번호"
        bigint room_id FK "방"
        varchar name "태그(UK: room_id+name)"
    }
    chat_participant {
        bigint id PK "참여번호"
        bigint room_id FK "방(UK: room_id+member_id)"
        bigint member_id FK "회원"
        datetime joined_at "마지막 입장 시각"
        datetime left_at "퇴장 시각(NULL이면 참여 중)"
    }
    chat_message {
        bigint id PK "메시지번호"
        bigint room_id FK "방"
        bigint sender_id FK "보낸 회원(시스템은 NULL)"
        varchar type "TALK/SYSTEM"
        varchar content "내용"
    }

    work ||..o{ chat_room : "작품별 방"
    edition ||..o{ chat_room : "카드 표지"
    member ||..o{ chat_room : "개설 creator_id"
    member |o..o{ chat_room : "방장 owner_id"
    chat_room ||--o{ chat_room_tag : "태그(최대 3)"
    chat_room ||--o{ chat_participant : "참여자"
    member ||--o{ chat_participant : "참여"
    chat_room ||--o{ chat_message : "메시지"
    member |o..o{ chat_message : "발신"
```

#### 서재

```mermaid
erDiagram
    member {
        bigint id PK
    }
    edition {
        bigint id PK
    }
    bookshelf {
        bigint id PK "서재번호"
        bigint member_id FK "주인(UK, 회원당 1개)"
        boolean is_public "공개 여부"
        int book_count "담은 책 수"
        int like_count "좋아요 수"
        int max_read_count "최고 읽은 권수(성장 단계)"
        varchar theme "꾸미기 설정"
    }
    shelf_book {
        bigint id PK "담은 책 번호"
        bigint bookshelf_id FK "서재(UK: bookshelf_id+edition_id)"
        bigint edition_id FK "판본"
        varchar read_status "BEFORE/READING/DONE"
        int read_count "회독 수"
        date last_finished_date "최근 완독일"
        int sort_order "꽂힌 순서"
        varchar one_line_review "한줄평"
        varchar spine_color "책등 색"
        varchar cover_source "표지 출처"
        varchar cover_url "표지 URL"
    }
    reading_history {
        bigint id PK "이력번호"
        bigint shelf_book_id FK "담은 책(삭제 시 CASCADE)"
        int round "몇 번째 완독"
        date finished_date "완독일"
    }
    item {
        bigint id PK "아이템번호"
        varchar code UK "아이템 코드"
        varchar name "이름"
        varchar slot_type "놓을 수 있는 자리 종류"
        varchar unlock_type "해금 조건 종류"
        int unlock_value "해금 기준 권수"
        varchar min_stage "최소 성장 단계"
    }
    shelf_item {
        bigint id PK "보유 아이템 번호"
        bigint bookshelf_id FK "서재(UK: bookshelf_id+item_id)"
        bigint item_id FK "아이템"
        varchar surface "놓은 면(NULL이면 보관함)"
        decimal pos_x "x 좌표"
        decimal pos_y "y 좌표"
        decimal pos_z "z 좌표"
        smallint rotation "회전각"
        datetime acquired_at "획득 시각"
    }
    bookshelf_like {
        bigint id PK "좋아요번호"
        bigint bookshelf_id FK "서재(UK: bookshelf_id+member_id)"
        bigint member_id FK "누른 회원"
    }
    guestbook {
        bigint id PK "방명록번호"
        bigint bookshelf_id FK "서재"
        bigint writer_id FK "작성 회원"
        varchar content "내용"
    }

    member ||--|| bookshelf : "소유"
    bookshelf ||--o{ shelf_book : "책장"
    edition ||..o{ shelf_book : "담김"
    shelf_book ||--o{ reading_history : "완독 이력"
    bookshelf ||--o{ shelf_item : "얻은 아이템"
    item ||..o{ shelf_item : "정의"
    bookshelf ||--o{ bookshelf_like : "받은 좋아요"
    member ||..o{ bookshelf_like : "누름"
    bookshelf ||--o{ guestbook : "받은 방명록"
    member ||..o{ guestbook : "작성"
```

#### 커뮤니티·운영

```mermaid
erDiagram
    member {
        bigint id PK
    }
    work {
        bigint id PK
    }
    edition {
        bigint id PK
    }
    chat_room {
        bigint id PK
    }
    post {
        bigint id PK "글번호"
        bigint member_id FK "작성자"
        bigint work_id FK "책추천이면 필수"
        bigint edition_id FK "책 카드 표지"
        varchar category "GENERAL/RECOMMEND"
        varchar title "제목"
        text content "내용"
        int view_count "조회수"
        int like_count "추천 수"
        int comment_count "댓글 수"
        datetime deleted_at "삭제 시각(소프트 삭제)"
    }
    comment {
        bigint id PK "댓글번호"
        bigint post_id FK "글"
        bigint member_id FK "작성자"
        varchar content "내용"
        datetime deleted_at "삭제 시각(소프트 삭제)"
    }
    post_like {
        bigint id PK "추천번호"
        bigint post_id FK "글(UK: post_id+member_id)"
        bigint member_id FK "누른 회원"
    }
    notice {
        bigint id PK "공지번호"
        bigint admin_id FK "작성 관리자"
        varchar title "제목"
        text content "내용"
        varchar display "HOME/COMMUNITY/BOTH"
    }
    report {
        bigint id PK "신고번호"
        bigint reporter_id FK "신고자(UK: reporter_id+target_type+target_id)"
        bigint processed_by FK "처리 관리자(선택)"
        varchar target_type "ROOM/POST/COMMENT"
        bigint target_id "대상 id(FK 없음)"
        varchar reason "사유"
        varchar detail "상세"
        varchar status "PENDING/RESOLVED/REJECTED"
        datetime processed_at "처리 시각"
    }

    member ||..o{ post : "작성"
    work |o..o{ post : "책추천"
    edition |o..o{ post : "책 카드"
    post ||--o{ comment : "댓글"
    member ||..o{ comment : "작성"
    post ||--o{ post_like : "추천"
    member ||..o{ post_like : "누름"
    member ||..o{ notice : "작성(관리자)"
    member ||..o{ report : "신고 reporter_id"
    member |o..o{ report : "처리 processed_by"
    report }o..o| chat_room : "ROOM"
    report }o..o| post : "POST"
    report }o..o| comment : "COMMENT"
```

### 5.4 관계 명세표

부모 → 자식 순서입니다. 카디널리티는 "부모 1 : 자식 N", **필수**는 자식의 FK가 `NOT NULL`인지입니다. 물리 FK는 `reading_history`만 `ON DELETE CASCADE`이고 나머지는 기본(RESTRICT)이라, 아래 "지울 때"는 서비스가 지키는 규칙입니다.

| 부모 | 자식 | FK 칼럼 | 관계 | 필수 | 지울 때 |
|---|---|---|---|---|---|
| member | bookshelf | member_id (UK) | 1 : 1 | 필수 | 회원은 지우지 않음 |
| member | chat_room | creator_id | 1 : N | 필수 | 방·회원 모두 지우지 않음 |
| member | chat_room | owner_id | 1 : N | 선택 | 전원 퇴장하면 NULL |
| member | chat_participant | member_id | 1 : N | 필수 | 한 쌍에 한 줄(재입장은 같은 줄 갱신) |
| member | chat_message | sender_id | 1 : N | 선택 | 시스템 메시지는 NULL |
| member | post | member_id | 1 : N | 필수 | 소프트 삭제 |
| member | comment | member_id | 1 : N | 필수 | 소프트 삭제 |
| member | post_like | member_id | 1 : N | 필수 | 추천 취소 시 실제 삭제 |
| member | bookshelf_like | member_id | 1 : N | 필수 | 취소 시 실제 삭제, 본인 서재는 서비스가 막음 |
| member | guestbook | writer_id | 1 : N | 필수 | 실제 삭제(작성자·서재 주인·관리자) |
| member | reading_note | member_id | 1 : N | 필수 | 실제 삭제 |
| member | reread_guide | member_id | 1 : N | 필수 | 다시 만들면 같은 줄 덮어씀 |
| member | notice | admin_id | 1 : N | 필수 | 관리자만 작성 |
| member | report | reporter_id | 1 : N | 필수 | 중복 신고는 유니크로 막음 |
| member | report | processed_by | 1 : N | 선택 | 처리 전엔 NULL |
| member | work | owner_member_id | 1 : N | 선택 | NULL이면 공용 책, 값이 있으면 사진 책 |
| work | edition | work_id | 1 : N | 필수 | 작품·판본은 지우지 않음(사진 책도 남김) |
| work | chat_room | work_id | 1 : N | 필수 | |
| work | reading_note | work_id | 1 : N | 필수 | 작품 단위라 판본을 바꿔도 이어짐 |
| work | reread_guide | work_id | 1 : N | 필수 | `(member_id, work_id)` 유니크 |
| work | post | work_id | 1 : N | 선택 | 책추천이면 필수(서비스가 검사) |
| edition | shelf_book | edition_id | 1 : N | 필수 | `(bookshelf_id, edition_id)` 유니크 |
| edition | chat_room | edition_id | 1 : N | 필수 | 개설 때 고른 판본(카드 표지) |
| edition | post | edition_id | 1 : N | 선택 | 책추천 글만 |
| chat_room | chat_room_tag | room_id | 1 : N | 필수 | 방 설정 변경 시 모두 지우고 다시 넣음, 최대 3개 |
| chat_room | chat_participant | room_id | 1 : N | 필수 | `left_at`으로 퇴장 표시 |
| chat_room | chat_message | room_id | 1 : N | 필수 | 지우지 않음 |
| chat_room | reading_note | source_room_id | 1 : N | 선택 | 빠른 메모로 저장했을 때만 |
| bookshelf | shelf_book | bookshelf_id | 1 : N | 필수 | 책 빼기는 실제 삭제 |
| bookshelf | shelf_item | bookshelf_id | 1 : N | 필수 | 얻은 아이템은 지우지 않음 |
| bookshelf | bookshelf_like | bookshelf_id | 1 : N | 필수 | |
| bookshelf | guestbook | bookshelf_id | 1 : N | 필수 | |
| shelf_book | reading_history | shelf_book_id | 1 : N | 필수 | **ON DELETE CASCADE**(책을 빼면 이력도 삭제) |
| item | shelf_item | item_id | 1 : N | 필수 | `(bookshelf_id, item_id)` 유니크 |
| post | comment | post_id | 1 : N | 필수 | 소프트 삭제, 대댓글 없음 |
| post | post_like | post_id | 1 : N | 필수 | `(post_id, member_id)` 유니크 |
| chat_room / post / comment | report | target_id (+ target_type) | 1 : N | **FK 없음** | 종류가 셋이라 FK를 걸 수 없음. 서비스가 존재를 검사 |

### 5.5 설계 판단

- **`work` 1 : N `edition`으로 나눈 이유**: 같은 작품의 여러 판본(출판사·표지)을 한 방·한 노트로 묶기 위해서입니다. 대화방·독서 노트·재독 가이드는 작품 단위, 서재·표지는 판본 단위입니다(2장).
- **`member` 1 : 1 `bookshelf`로 나눈 이유**: 서재 전용 값(공개 여부, 책 수, 좋아요 수, 성장 단계)이 많고, 좋아요·방명록·책이 서재를 가리키기 때문입니다. 회원 정보를 읽을 때마다 서재 칼럼을 끌고 다니지 않습니다.
- **`chat_room`에 `creator_id`와 `owner_id`가 둘인 이유**: 개설자는 바뀌지 않는 기록이고, 방장은 위임·퇴장으로 바뀌며 비어 있을 수 있기 때문입니다.
- **`report`에 FK를 걸지 않은 이유**: 대상이 방·글·댓글 세 가지입니다. 대상마다 신고 테이블을 나누면 처리 대기 목록을 한 번에 못 보고, 대상 칼럼을 셋 두면 항상 둘이 비게 됩니다. 신고는 "종류 + id"로 가리키고 존재 검사는 서비스가 맡는 쪽을 골랐습니다(데이터가 작아 정합성 위험이 작음).
- **`post_like`·`bookshelf_like`를 연결 테이블로 둔 이유**: "누가 눌렀는지"를 남겨 1인 1회를 DB 유니크 키로 막기 위해서입니다. 개수는 `like_count` 집계 칼럼에 같은 트랜잭션으로 함께 씁니다(1장).

**그림 파일(PNG)**: 위 Mermaid 그림 5장을 이미지로 내보낸 것이 [erd/](erd/) 폴더에 있습니다(`00-overview` 전체 관계도, `01-member-book-note`, `02-chatroom`, `03-bookshelf`, `04-community-admin`). 5장 그림을 바꾸면 다시 내보냅니다.

**DA# 논리 모델**: 칼럼까지 보이는 논리 ERD는 DA# 모델 파일 [db/booktalk_logical.damx](../db/booktalk_logical.damx)입니다. 손으로 그리지 않고 [db/make_da_model.ps1](../db/make_da_model.ps1)이 [db/02_erd_for_da.sql](../db/02_erd_for_da.sql)을 읽어 DA#의 COM API로 만듭니다(DA#을 켜 둔 채 `pwsh -File dev/db/make_da_model.ps1`). 테이블을 바꾸면 `02_erd_for_da.sql`(V1 스키마에 V3·V4 변경을 반영하고 인덱스를 빼고 FK를 ALTER로 모은 것)을 고친 뒤 스크립트를 다시 돌립니다.

- 엔터티 이름·속성 이름은 테이블·칼럼 COMMENT(논리명), 물리명은 테이블·칼럼 이름 그대로입니다. 속성 순서는 DDL과 같습니다.
- FK 칼럼은 속성으로 따로 만들지 않고 관계로 이관합니다. 부모 PK와 이름이 다른 FK(`creator_id`·`owner_id`·`processed_by` 등)는 역할명으로 칼럼 논리명을 붙입니다. 관계 이름은 5.4 관계 명세표의 이름입니다.
- 관계 36개 중 NULL을 허용하는 FK 7개는 선택 관계, `work`→`edition`·`member`→`bookshelf` 2개는 부모 쪽도 필수, `member`–`bookshelf`는 1:1입니다.
- 주제영역은 5개입니다: 전체(21개), 회원·책·기록, 대화방, 서재, 커뮤니티·운영(5.3과 같은 묶음). 전체는 관계선이 많아 겹치므로 개요로만 보고, 읽을 때는 영역별 다이어그램을 봅니다. 커뮤니티·운영에는 `report`의 대상이 FK 없는 논리 참조라는 메모를 붙였습니다(`chat_room`은 이 영역에 넣지 않음).
- 영역별 다이어그램 4장을 DA# 화면에서 캡처해 [erd/da/](erd/da/)에 두었습니다(`01-member-book-note`, `02-chatroom`, `03-bookshelf`, `04-community-admin`). 모델을 다시 만들면 다시 캡처합니다. 전체 다이어그램은 선이 겹쳐 그림으로 두지 않았습니다.
- DA#의 선은 IE 표기라 **실선 = 필수(NOT NULL FK), 점선 = 선택(NULL FK)**입니다. 위 Mermaid 그림의 실선·점선(논리적 종속·참조)과 뜻이 다릅니다.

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

- 2026-12-04: 5장 ERD를 논리 설계로 다시 그림(영역별 속성 ERD, 관계 명세표, 설계 판단). 빠져 있던 관계 추가(`work.owner_member_id`, 방장 `owner_id`, 신고 `processed_by`, `report`의 논리 참조 3개). `db/02_erd_for_da.sql`에 V3·V4 반영(`shelf_item` 자유 배치, `work.owner_member_id`, `edition.source`·`isbn13` NULL). 테이블 변경 없음. 그림 5장을 PNG로 내보내 `docs/erd/`에 둠.
- 2026-12-04: DA# 논리 모델 파일 `db/booktalk_logical.damx`와 생성 스크립트 `db/make_da_model.ps1` 추가(5장 끝), 영역별 다이어그램 캡처 4장을 `docs/erd/da/`에 둠. 테이블 변경 없음.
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
