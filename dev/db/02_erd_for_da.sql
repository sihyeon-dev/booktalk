-- 북톡 ERD용 DDL (DA# 역공학 전용, 실제 DB에 실행하는 파일이 아님)
-- 원본: dev/backend/src/main/resources/db/migration/V1__init_schema.sql 에서 생성, V3(shelf_item 자유 배치)·V4(사진 책) 반영
-- COMMENT = DA# 논리명. 인덱스·엔진 옵션은 ERD에 필요 없어 뺐고, FK는 맨 아래 ALTER로 모았습니다.

CREATE TABLE member (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'ID',
  email       VARCHAR(100) NOT NULL COMMENT '이메일',
  password    VARCHAR(100) NOT NULL COMMENT '비밀번호',
  nickname    VARCHAR(20)  NOT NULL COMMENT '닉네임',
  role        VARCHAR(20)  NOT NULL DEFAULT 'USER' COMMENT '권한',
  created_at  DATETIME(6)  NOT NULL COMMENT '생성일시',
  updated_at  DATETIME(6)  NOT NULL COMMENT '수정일시',
  PRIMARY KEY (id)
) COMMENT = '회원';

CREATE TABLE work (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'ID',
  work_key    VARCHAR(300) NOT NULL COMMENT '작품구분키',
  title       VARCHAR(255) NOT NULL COMMENT '대표제목',
  author      VARCHAR(255) NULL COMMENT '대표저자',
  owner_member_id BIGINT   NULL COMMENT '사진등록회원ID',
  created_at  DATETIME(6)  NOT NULL COMMENT '생성일시',
  PRIMARY KEY (id)
) COMMENT = '작품';

CREATE TABLE edition (
  id              BIGINT        NOT NULL AUTO_INCREMENT COMMENT 'ID',
  work_id         BIGINT        NOT NULL COMMENT '작품ID',
  isbn13          CHAR(13)      NULL COMMENT 'ISBN13',
  source          VARCHAR(10)   NOT NULL DEFAULT 'KAKAO' COMMENT '등록출처',
  title           VARCHAR(255)  NOT NULL COMMENT '제목',
  authors         VARCHAR(500)  NULL COMMENT '저자',
  translators     VARCHAR(500)  NULL COMMENT '역자',
  publisher       VARCHAR(100)  NULL COMMENT '출판사',
  published_date  DATE          NULL COMMENT '출간일',
  thumbnail_url   VARCHAR(500)  NULL COMMENT '표지URL',
  description     VARCHAR(1000) NULL COMMENT '소개',
  price           INT           NULL COMMENT '정가',
  sale_price      INT           NULL COMMENT '판매가',
  created_at      DATETIME(6)   NOT NULL COMMENT '생성일시',
  PRIMARY KEY (id)
) COMMENT = '판본';

CREATE TABLE chat_room (
  id               BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'ID',
  work_id          BIGINT      NOT NULL COMMENT '작품ID',
  edition_id       BIGINT      NOT NULL COMMENT '대표판본ID',
  creator_id       BIGINT      NOT NULL COMMENT '개설자ID',
  owner_id         BIGINT      NULL COMMENT '방장ID',
  title            VARCHAR(50) NOT NULL COMMENT '방제목',
  max_members      INT         NOT NULL DEFAULT 30 COMMENT '최대인원',
  status           VARCHAR(20) NOT NULL DEFAULT 'OPEN' COMMENT '상태',
  last_message_at  DATETIME(6) NULL COMMENT '최근메시지일시',
  created_at       DATETIME(6) NOT NULL COMMENT '생성일시',
  updated_at       DATETIME(6) NOT NULL COMMENT '수정일시',
  PRIMARY KEY (id)
) COMMENT = '대화방';

CREATE TABLE chat_room_tag (
  id       BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'ID',
  room_id  BIGINT      NOT NULL COMMENT '대화방ID',
  name     VARCHAR(20) NOT NULL COMMENT '태그명',
  PRIMARY KEY (id)
) COMMENT = '대화방태그';

CREATE TABLE chat_participant (
  id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'ID',
  room_id    BIGINT      NOT NULL COMMENT '대화방ID',
  member_id  BIGINT      NOT NULL COMMENT '회원ID',
  joined_at  DATETIME(6) NOT NULL COMMENT '입장일시',
  left_at    DATETIME(6) NULL COMMENT '퇴장일시',
  PRIMARY KEY (id)
) COMMENT = '대화방참여자';

CREATE TABLE chat_message (
  id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT 'ID',
  room_id     BIGINT        NOT NULL COMMENT '대화방ID',
  sender_id   BIGINT        NULL COMMENT '보낸회원ID',
  type        VARCHAR(20)   NOT NULL COMMENT '메시지종류',
  content     VARCHAR(1000) NOT NULL COMMENT '내용',
  created_at  DATETIME(6)   NOT NULL COMMENT '생성일시',
  PRIMARY KEY (id)
) COMMENT = '채팅메시지';

CREATE TABLE bookshelf (
  id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'ID',
  member_id       BIGINT      NOT NULL COMMENT '회원ID',
  is_public       BOOLEAN     NOT NULL DEFAULT FALSE COMMENT '공개여부',
  book_count      INT         NOT NULL DEFAULT 0 COMMENT '책수',
  like_count      INT         NOT NULL DEFAULT 0 COMMENT '좋아요수',
  theme           VARCHAR(50) NULL COMMENT '테마',
  max_read_count  INT         NOT NULL DEFAULT 0 COMMENT '최고읽은권수',
  created_at      DATETIME(6) NOT NULL COMMENT '생성일시',
  updated_at      DATETIME(6) NOT NULL COMMENT '수정일시',
  PRIMARY KEY (id)
) COMMENT = '서재';

CREATE TABLE shelf_book (
  id                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'ID',
  bookshelf_id        BIGINT       NOT NULL COMMENT '서재ID',
  edition_id          BIGINT       NOT NULL COMMENT '판본ID',
  read_status         VARCHAR(20)  NOT NULL DEFAULT 'BEFORE' COMMENT '읽기상태',
  read_count          INT          NOT NULL DEFAULT 0 COMMENT '회독수',
  last_finished_date  DATE         NULL COMMENT '최근완독일',
  sort_order          INT          NOT NULL COMMENT '정렬순서',
  one_line_review     VARCHAR(100) NULL COMMENT '한줄평',
  spine_color         VARCHAR(7)   NOT NULL COMMENT '책등색',
  cover_source        VARCHAR(20)  NOT NULL COMMENT '표지출처',
  cover_url           VARCHAR(500) NULL COMMENT '표지URL',
  created_at          DATETIME(6)  NOT NULL COMMENT '담은일시',
  updated_at          DATETIME(6)  NOT NULL COMMENT '수정일시',
  PRIMARY KEY (id)
) COMMENT = '서재책';

CREATE TABLE reading_history (
  id             BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'ID',
  shelf_book_id  BIGINT      NOT NULL COMMENT '서재책ID',
  round          INT         NOT NULL COMMENT '완독회차',
  finished_date  DATE        NOT NULL COMMENT '완독일',
  created_at     DATETIME(6) NOT NULL COMMENT '생성일시',
  PRIMARY KEY (id)
) COMMENT = '완독이력';

CREATE TABLE item (
  id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'ID',
  code          VARCHAR(50) NOT NULL COMMENT '아이템코드',
  name          VARCHAR(50) NOT NULL COMMENT '아이템명',
  slot_type     VARCHAR(20) NOT NULL COMMENT '자리종류',
  unlock_type   VARCHAR(20) NOT NULL DEFAULT 'READ_COUNT' COMMENT '해금조건',
  unlock_value  INT         NOT NULL COMMENT '해금기준값',
  min_stage     VARCHAR(20) NOT NULL DEFAULT 'DESK' COMMENT '최소단계',
  sort_order    INT         NOT NULL COMMENT '정렬순서',
  PRIMARY KEY (id)
) COMMENT = '꾸미기아이템';

CREATE TABLE shelf_item (
  id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'ID',
  bookshelf_id  BIGINT      NOT NULL COMMENT '서재ID',
  item_id       BIGINT      NOT NULL COMMENT '아이템ID',
  surface       VARCHAR(20)  NULL COMMENT '놓은면',
  pos_x         DECIMAL(5,2) NULL COMMENT '놓은x좌표',
  pos_y         DECIMAL(5,2) NULL COMMENT '놓은y좌표',
  pos_z         DECIMAL(5,2) NULL COMMENT '놓은z좌표',
  rotation      SMALLINT     NULL COMMENT '회전각',
  acquired_at   DATETIME(6) NOT NULL COMMENT '획득일시',
  PRIMARY KEY (id)
) COMMENT = '서재아이템';

CREATE TABLE bookshelf_like (
  id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'ID',
  bookshelf_id  BIGINT      NOT NULL COMMENT '서재ID',
  member_id     BIGINT      NOT NULL COMMENT '누른회원ID',
  created_at    DATETIME(6) NOT NULL COMMENT '생성일시',
  PRIMARY KEY (id)
) COMMENT = '서재좋아요';

CREATE TABLE guestbook (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'ID',
  bookshelf_id  BIGINT       NOT NULL COMMENT '서재ID',
  writer_id     BIGINT       NOT NULL COMMENT '작성자ID',
  content       VARCHAR(300) NOT NULL COMMENT '내용',
  created_at    DATETIME(6)  NOT NULL COMMENT '생성일시',
  PRIMARY KEY (id)
) COMMENT = '방명록';

CREATE TABLE reading_note (
  id              BIGINT        NOT NULL AUTO_INCREMENT COMMENT 'ID',
  member_id       BIGINT        NOT NULL COMMENT '회원ID',
  work_id         BIGINT        NOT NULL COMMENT '작품ID',
  page            VARCHAR(20)   NULL COMMENT '쪽수',
  quote           VARCHAR(1000) NULL COMMENT '구절',
  thought         TEXT          NOT NULL COMMENT '내생각',
  source_room_id  BIGINT        NULL COMMENT '출처대화방ID',
  created_at      DATETIME(6)   NOT NULL COMMENT '생성일시',
  updated_at      DATETIME(6)   NOT NULL COMMENT '수정일시',
  PRIMARY KEY (id)
) COMMENT = '독서노트';

CREATE TABLE reread_guide (
  id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'ID',
  member_id   BIGINT      NOT NULL COMMENT '회원ID',
  work_id     BIGINT      NOT NULL COMMENT '작품ID',
  content     TEXT        NOT NULL COMMENT '가이드내용',
  created_at  DATETIME(6) NOT NULL COMMENT '생성일시',
  PRIMARY KEY (id)
) COMMENT = '재독가이드';

CREATE TABLE post (
  id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'ID',
  member_id      BIGINT       NOT NULL COMMENT '작성자ID',
  category       VARCHAR(20)  NOT NULL COMMENT '말머리',
  title          VARCHAR(100) NOT NULL COMMENT '제목',
  content        TEXT         NOT NULL COMMENT '내용',
  work_id        BIGINT       NULL COMMENT '추천작품ID',
  edition_id     BIGINT       NULL COMMENT '추천판본ID',
  view_count     INT          NOT NULL DEFAULT 0 COMMENT '조회수',
  like_count     INT          NOT NULL DEFAULT 0 COMMENT '추천수',
  comment_count  INT          NOT NULL DEFAULT 0 COMMENT '댓글수',
  deleted_at     DATETIME(6)  NULL COMMENT '삭제일시',
  created_at     DATETIME(6)  NOT NULL COMMENT '생성일시',
  updated_at     DATETIME(6)  NOT NULL COMMENT '수정일시',
  PRIMARY KEY (id)
) COMMENT = '게시글';

CREATE TABLE comment (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'ID',
  post_id     BIGINT       NOT NULL COMMENT '게시글ID',
  member_id   BIGINT       NOT NULL COMMENT '작성자ID',
  content     VARCHAR(500) NOT NULL COMMENT '내용',
  deleted_at  DATETIME(6)  NULL COMMENT '삭제일시',
  created_at  DATETIME(6)  NOT NULL COMMENT '생성일시',
  updated_at  DATETIME(6)  NOT NULL COMMENT '수정일시',
  PRIMARY KEY (id)
) COMMENT = '댓글';

CREATE TABLE post_like (
  id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'ID',
  post_id     BIGINT      NOT NULL COMMENT '게시글ID',
  member_id   BIGINT      NOT NULL COMMENT '추천회원ID',
  created_at  DATETIME(6) NOT NULL COMMENT '생성일시',
  PRIMARY KEY (id)
) COMMENT = '게시글추천';

CREATE TABLE notice (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'ID',
  admin_id    BIGINT       NOT NULL COMMENT '작성관리자ID',
  title       VARCHAR(100) NOT NULL COMMENT '제목',
  content     TEXT         NOT NULL COMMENT '내용',
  display     VARCHAR(20)  NOT NULL COMMENT '노출위치',
  created_at  DATETIME(6)  NOT NULL COMMENT '생성일시',
  updated_at  DATETIME(6)  NOT NULL COMMENT '수정일시',
  PRIMARY KEY (id)
) COMMENT = '공지';

CREATE TABLE report (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'ID',
  reporter_id   BIGINT       NOT NULL COMMENT '신고자ID',
  target_type   VARCHAR(20)  NOT NULL COMMENT '대상종류',
  target_id     BIGINT       NOT NULL COMMENT '대상ID',
  reason        VARCHAR(20)  NOT NULL COMMENT '신고사유',
  detail        VARCHAR(500) NULL COMMENT '상세내용',
  status        VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT '처리상태',
  processed_by  BIGINT       NULL COMMENT '처리관리자ID',
  processed_at  DATETIME(6)  NULL COMMENT '처리일시',
  created_at    DATETIME(6)  NOT NULL COMMENT '생성일시',
  PRIMARY KEY (id)
) COMMENT = '신고';

ALTER TABLE edition ADD CONSTRAINT fk_edition_work FOREIGN KEY (work_id) REFERENCES work (id);
ALTER TABLE chat_room ADD CONSTRAINT fk_chat_room_work FOREIGN KEY (work_id) REFERENCES work (id);
ALTER TABLE chat_room ADD CONSTRAINT fk_chat_room_edition FOREIGN KEY (edition_id) REFERENCES edition (id);
ALTER TABLE chat_room ADD CONSTRAINT fk_chat_room_creator FOREIGN KEY (creator_id) REFERENCES member (id);
ALTER TABLE chat_room ADD CONSTRAINT fk_chat_room_owner FOREIGN KEY (owner_id) REFERENCES member (id);
ALTER TABLE chat_room_tag ADD CONSTRAINT fk_chat_room_tag_room FOREIGN KEY (room_id) REFERENCES chat_room (id);
ALTER TABLE chat_participant ADD CONSTRAINT fk_chat_participant_room FOREIGN KEY (room_id) REFERENCES chat_room (id);
ALTER TABLE chat_participant ADD CONSTRAINT fk_chat_participant_member FOREIGN KEY (member_id) REFERENCES member (id);
ALTER TABLE chat_message ADD CONSTRAINT fk_chat_message_room FOREIGN KEY (room_id) REFERENCES chat_room (id);
ALTER TABLE chat_message ADD CONSTRAINT fk_chat_message_sender FOREIGN KEY (sender_id) REFERENCES member (id);
ALTER TABLE bookshelf ADD CONSTRAINT fk_bookshelf_member FOREIGN KEY (member_id) REFERENCES member (id);
ALTER TABLE shelf_book ADD CONSTRAINT fk_shelf_book_bookshelf FOREIGN KEY (bookshelf_id) REFERENCES bookshelf (id);
ALTER TABLE shelf_book ADD CONSTRAINT fk_shelf_book_edition FOREIGN KEY (edition_id) REFERENCES edition (id);
ALTER TABLE reading_history ADD CONSTRAINT fk_reading_history_shelf_book FOREIGN KEY (shelf_book_id) REFERENCES shelf_book (id) ON DELETE CASCADE;
ALTER TABLE shelf_item ADD CONSTRAINT fk_shelf_item_bookshelf FOREIGN KEY (bookshelf_id) REFERENCES bookshelf (id);
ALTER TABLE shelf_item ADD CONSTRAINT fk_shelf_item_item FOREIGN KEY (item_id) REFERENCES item (id);
ALTER TABLE bookshelf_like ADD CONSTRAINT fk_bookshelf_like_bookshelf FOREIGN KEY (bookshelf_id) REFERENCES bookshelf (id);
ALTER TABLE bookshelf_like ADD CONSTRAINT fk_bookshelf_like_member FOREIGN KEY (member_id) REFERENCES member (id);
ALTER TABLE guestbook ADD CONSTRAINT fk_guestbook_bookshelf FOREIGN KEY (bookshelf_id) REFERENCES bookshelf (id);
ALTER TABLE guestbook ADD CONSTRAINT fk_guestbook_writer FOREIGN KEY (writer_id) REFERENCES member (id);
ALTER TABLE reading_note ADD CONSTRAINT fk_reading_note_member FOREIGN KEY (member_id) REFERENCES member (id);
ALTER TABLE reading_note ADD CONSTRAINT fk_reading_note_work FOREIGN KEY (work_id) REFERENCES work (id);
ALTER TABLE reading_note ADD CONSTRAINT fk_reading_note_room FOREIGN KEY (source_room_id) REFERENCES chat_room (id);
ALTER TABLE reread_guide ADD CONSTRAINT fk_reread_guide_member FOREIGN KEY (member_id) REFERENCES member (id);
ALTER TABLE reread_guide ADD CONSTRAINT fk_reread_guide_work FOREIGN KEY (work_id) REFERENCES work (id);
ALTER TABLE post ADD CONSTRAINT fk_post_member FOREIGN KEY (member_id) REFERENCES member (id);
ALTER TABLE post ADD CONSTRAINT fk_post_work FOREIGN KEY (work_id) REFERENCES work (id);
ALTER TABLE post ADD CONSTRAINT fk_post_edition FOREIGN KEY (edition_id) REFERENCES edition (id);
ALTER TABLE comment ADD CONSTRAINT fk_comment_post FOREIGN KEY (post_id) REFERENCES post (id);
ALTER TABLE comment ADD CONSTRAINT fk_comment_member FOREIGN KEY (member_id) REFERENCES member (id);
ALTER TABLE post_like ADD CONSTRAINT fk_post_like_post FOREIGN KEY (post_id) REFERENCES post (id);
ALTER TABLE post_like ADD CONSTRAINT fk_post_like_member FOREIGN KEY (member_id) REFERENCES member (id);
ALTER TABLE notice ADD CONSTRAINT fk_notice_admin FOREIGN KEY (admin_id) REFERENCES member (id);
ALTER TABLE report ADD CONSTRAINT fk_report_reporter FOREIGN KEY (reporter_id) REFERENCES member (id);
ALTER TABLE report ADD CONSTRAINT fk_report_processor FOREIGN KEY (processed_by) REFERENCES member (id);
ALTER TABLE work ADD CONSTRAINT fk_work_owner FOREIGN KEY (owner_member_id) REFERENCES member (id);
