-- 북톡 스키마 (테이블 21개). 기준 문서: dev/docs/db-design.md 4장
-- 주의: 실행하면 모든 테이블을 지우고 다시 만듭니다(데이터 삭제). 개발용입니다.
-- 실행: mysql --login-path=booktalk booktalk -e "source dev/db/01_schema.sql"
-- 칼럼을 바꾸면 db-design.md, 이 파일, 엔티티를 함께 고칩니다(dev-setup.md 4장).

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS report, notice, post_like, comment, post,
  reread_guide, reading_note, guestbook, bookshelf_like,
  shelf_item, item, reading_history, shelf_book, bookshelf,
  chat_message, chat_participant, chat_room_tag, chat_room,
  edition, work, member;

SET FOREIGN_KEY_CHECKS = 1;

-- ========== 회원 ==========
CREATE TABLE member (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  email       VARCHAR(100) NOT NULL,
  password    VARCHAR(100) NOT NULL,
  nickname    VARCHAR(20)  NOT NULL,
  role        VARCHAR(20)  NOT NULL DEFAULT 'USER',
  created_at  DATETIME(6)  NOT NULL,
  updated_at  DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_member_email (email),
  UNIQUE KEY uk_member_nickname (nickname)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ========== 책 ==========
CREATE TABLE work (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  work_key    VARCHAR(300) NOT NULL,
  title       VARCHAR(255) NOT NULL,
  author      VARCHAR(255) NULL,
  created_at  DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_work_work_key (work_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE edition (
  id              BIGINT        NOT NULL AUTO_INCREMENT,
  work_id         BIGINT        NOT NULL,
  isbn13          CHAR(13)      NOT NULL,
  title           VARCHAR(255)  NOT NULL,
  authors         VARCHAR(500)  NULL,
  translators     VARCHAR(500)  NULL,
  publisher       VARCHAR(100)  NULL,
  published_date  DATE          NULL,
  thumbnail_url   VARCHAR(500)  NULL,
  description     VARCHAR(1000) NULL,
  price           INT           NULL,
  sale_price      INT           NULL,
  created_at      DATETIME(6)   NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_edition_isbn13 (isbn13),
  KEY idx_edition_work (work_id),
  CONSTRAINT fk_edition_work FOREIGN KEY (work_id) REFERENCES work (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ========== 대화방 ==========
CREATE TABLE chat_room (
  id               BIGINT      NOT NULL AUTO_INCREMENT,
  work_id          BIGINT      NOT NULL,
  edition_id       BIGINT      NOT NULL,
  creator_id       BIGINT      NOT NULL,
  owner_id         BIGINT      NULL,
  title            VARCHAR(50) NOT NULL,
  max_members      INT         NOT NULL DEFAULT 30,
  status           VARCHAR(20) NOT NULL DEFAULT 'OPEN',
  last_message_at  DATETIME(6) NULL,
  created_at       DATETIME(6) NOT NULL,
  updated_at       DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_chat_room_status_created (status, created_at),
  KEY idx_chat_room_work_status (work_id, status),
  KEY idx_chat_room_owner (owner_id),
  CONSTRAINT fk_chat_room_work    FOREIGN KEY (work_id)    REFERENCES work (id),
  CONSTRAINT fk_chat_room_edition FOREIGN KEY (edition_id) REFERENCES edition (id),
  CONSTRAINT fk_chat_room_creator FOREIGN KEY (creator_id) REFERENCES member (id),
  CONSTRAINT fk_chat_room_owner   FOREIGN KEY (owner_id)   REFERENCES member (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE chat_room_tag (
  id       BIGINT      NOT NULL AUTO_INCREMENT,
  room_id  BIGINT      NOT NULL,
  name     VARCHAR(20) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_chat_room_tag_room_name (room_id, name),
  KEY idx_chat_room_tag_name (name),
  CONSTRAINT fk_chat_room_tag_room FOREIGN KEY (room_id) REFERENCES chat_room (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE chat_participant (
  id         BIGINT      NOT NULL AUTO_INCREMENT,
  room_id    BIGINT      NOT NULL,
  member_id  BIGINT      NOT NULL,
  joined_at  DATETIME(6) NOT NULL,
  left_at    DATETIME(6) NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_chat_participant_room_member (room_id, member_id),
  KEY idx_chat_participant_member_left (member_id, left_at),
  KEY idx_chat_participant_room_left_joined (room_id, left_at, joined_at),
  CONSTRAINT fk_chat_participant_room   FOREIGN KEY (room_id)   REFERENCES chat_room (id),
  CONSTRAINT fk_chat_participant_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE chat_message (
  id          BIGINT        NOT NULL AUTO_INCREMENT,
  room_id     BIGINT        NOT NULL,
  sender_id   BIGINT        NULL,
  type        VARCHAR(20)   NOT NULL,
  content     VARCHAR(1000) NOT NULL,
  created_at  DATETIME(6)   NOT NULL,
  PRIMARY KEY (id),
  KEY idx_chat_message_room_created (room_id, created_at),
  KEY idx_chat_message_room_id (room_id, id),
  CONSTRAINT fk_chat_message_room   FOREIGN KEY (room_id)   REFERENCES chat_room (id),
  CONSTRAINT fk_chat_message_sender FOREIGN KEY (sender_id) REFERENCES member (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ========== 서재 ==========
CREATE TABLE bookshelf (
  id              BIGINT      NOT NULL AUTO_INCREMENT,
  member_id       BIGINT      NOT NULL,
  is_public       BOOLEAN     NOT NULL DEFAULT FALSE,
  book_count      INT         NOT NULL DEFAULT 0,
  like_count      INT         NOT NULL DEFAULT 0,
  theme           VARCHAR(50) NULL,
  max_read_count  INT         NOT NULL DEFAULT 0,
  created_at      DATETIME(6) NOT NULL,
  updated_at      DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_bookshelf_member (member_id),
  KEY idx_bookshelf_explore (is_public, book_count, updated_at),
  KEY idx_bookshelf_public_likes (is_public, like_count),
  CONSTRAINT fk_bookshelf_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE shelf_book (
  id                  BIGINT       NOT NULL AUTO_INCREMENT,
  bookshelf_id        BIGINT       NOT NULL,
  edition_id          BIGINT       NOT NULL,
  read_status         VARCHAR(20)  NOT NULL DEFAULT 'BEFORE',
  read_count          INT          NOT NULL DEFAULT 0,
  last_finished_date  DATE         NULL,
  sort_order          INT          NOT NULL,
  one_line_review     VARCHAR(100) NULL,
  spine_color         VARCHAR(7)   NOT NULL,
  cover_source        VARCHAR(20)  NOT NULL,
  cover_url           VARCHAR(500) NULL,
  created_at          DATETIME(6)  NOT NULL,
  updated_at          DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_shelf_book_shelf_edition (bookshelf_id, edition_id),
  KEY idx_shelf_book_shelf_order (bookshelf_id, sort_order),
  KEY idx_shelf_book_edition (edition_id),
  CONSTRAINT fk_shelf_book_bookshelf FOREIGN KEY (bookshelf_id) REFERENCES bookshelf (id),
  CONSTRAINT fk_shelf_book_edition   FOREIGN KEY (edition_id)   REFERENCES edition (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE reading_history (
  id             BIGINT      NOT NULL AUTO_INCREMENT,
  shelf_book_id  BIGINT      NOT NULL,
  round          INT         NOT NULL,
  finished_date  DATE        NOT NULL,
  created_at     DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_reading_history_shelf_book (shelf_book_id),
  KEY idx_reading_history_finished (finished_date),
  CONSTRAINT fk_reading_history_shelf_book FOREIGN KEY (shelf_book_id)
    REFERENCES shelf_book (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ========== 서재 꾸미기 (후순위) ==========
CREATE TABLE item (
  id            BIGINT      NOT NULL AUTO_INCREMENT,
  code          VARCHAR(50) NOT NULL,
  name          VARCHAR(50) NOT NULL,
  slot_type     VARCHAR(20) NOT NULL,
  unlock_type   VARCHAR(20) NOT NULL DEFAULT 'READ_COUNT',
  unlock_value  INT         NOT NULL,
  min_stage     VARCHAR(20) NOT NULL DEFAULT 'DESK',
  sort_order    INT         NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_item_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE shelf_item (
  id            BIGINT      NOT NULL AUTO_INCREMENT,
  bookshelf_id  BIGINT      NOT NULL,
  item_id       BIGINT      NOT NULL,
  slot          VARCHAR(30) NULL,
  acquired_at   DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_shelf_item_shelf_item (bookshelf_id, item_id),
  UNIQUE KEY uk_shelf_item_shelf_slot (bookshelf_id, slot),
  CONSTRAINT fk_shelf_item_bookshelf FOREIGN KEY (bookshelf_id) REFERENCES bookshelf (id),
  CONSTRAINT fk_shelf_item_item      FOREIGN KEY (item_id)      REFERENCES item (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ========== 서재 상호작용 (후순위) ==========
CREATE TABLE bookshelf_like (
  id            BIGINT      NOT NULL AUTO_INCREMENT,
  bookshelf_id  BIGINT      NOT NULL,
  member_id     BIGINT      NOT NULL,
  created_at    DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_bookshelf_like_shelf_member (bookshelf_id, member_id),
  CONSTRAINT fk_bookshelf_like_bookshelf FOREIGN KEY (bookshelf_id) REFERENCES bookshelf (id),
  CONSTRAINT fk_bookshelf_like_member    FOREIGN KEY (member_id)    REFERENCES member (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE guestbook (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  bookshelf_id  BIGINT       NOT NULL,
  writer_id     BIGINT       NOT NULL,
  content       VARCHAR(300) NOT NULL,
  created_at    DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  KEY idx_guestbook_shelf_created (bookshelf_id, created_at),
  CONSTRAINT fk_guestbook_bookshelf FOREIGN KEY (bookshelf_id) REFERENCES bookshelf (id),
  CONSTRAINT fk_guestbook_writer    FOREIGN KEY (writer_id)    REFERENCES member (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ========== 기록 ==========
CREATE TABLE reading_note (
  id              BIGINT        NOT NULL AUTO_INCREMENT,
  member_id       BIGINT        NOT NULL,
  work_id         BIGINT        NOT NULL,
  page            VARCHAR(20)   NULL,
  quote           VARCHAR(1000) NULL,
  thought         TEXT          NOT NULL,
  source_room_id  BIGINT        NULL,
  created_at      DATETIME(6)   NOT NULL,
  updated_at      DATETIME(6)   NOT NULL,
  PRIMARY KEY (id),
  KEY idx_reading_note_member_work_created (member_id, work_id, created_at),
  CONSTRAINT fk_reading_note_member FOREIGN KEY (member_id)      REFERENCES member (id),
  CONSTRAINT fk_reading_note_work   FOREIGN KEY (work_id)        REFERENCES work (id),
  CONSTRAINT fk_reading_note_room   FOREIGN KEY (source_room_id) REFERENCES chat_room (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE reread_guide (
  id          BIGINT      NOT NULL AUTO_INCREMENT,
  member_id   BIGINT      NOT NULL,
  work_id     BIGINT      NOT NULL,
  content     TEXT        NOT NULL,
  created_at  DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_reread_guide_member_work (member_id, work_id),
  CONSTRAINT fk_reread_guide_member FOREIGN KEY (member_id) REFERENCES member (id),
  CONSTRAINT fk_reread_guide_work   FOREIGN KEY (work_id)   REFERENCES work (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ========== 커뮤니티 ==========
CREATE TABLE post (
  id             BIGINT       NOT NULL AUTO_INCREMENT,
  member_id      BIGINT       NOT NULL,
  category       VARCHAR(20)  NOT NULL,
  title          VARCHAR(100) NOT NULL,
  content        TEXT         NOT NULL,
  work_id        BIGINT       NULL,
  edition_id     BIGINT       NULL,
  view_count     INT          NOT NULL DEFAULT 0,
  like_count     INT          NOT NULL DEFAULT 0,
  comment_count  INT          NOT NULL DEFAULT 0,
  deleted_at     DATETIME(6)  NULL,
  created_at     DATETIME(6)  NOT NULL,
  updated_at     DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  KEY idx_post_deleted_created (deleted_at, created_at),
  KEY idx_post_category_deleted_created (category, deleted_at, created_at),
  KEY idx_post_deleted_likes (deleted_at, like_count),
  KEY idx_post_work (work_id),
  KEY idx_post_member (member_id),
  CONSTRAINT fk_post_member  FOREIGN KEY (member_id)  REFERENCES member (id),
  CONSTRAINT fk_post_work    FOREIGN KEY (work_id)    REFERENCES work (id),
  CONSTRAINT fk_post_edition FOREIGN KEY (edition_id) REFERENCES edition (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE comment (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  post_id     BIGINT       NOT NULL,
  member_id   BIGINT       NOT NULL,
  content     VARCHAR(500) NOT NULL,
  deleted_at  DATETIME(6)  NULL,
  created_at  DATETIME(6)  NOT NULL,
  updated_at  DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  KEY idx_comment_post_created (post_id, created_at),
  KEY idx_comment_member_created (member_id, created_at),
  CONSTRAINT fk_comment_post   FOREIGN KEY (post_id)   REFERENCES post (id),
  CONSTRAINT fk_comment_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE post_like (
  id          BIGINT      NOT NULL AUTO_INCREMENT,
  post_id     BIGINT      NOT NULL,
  member_id   BIGINT      NOT NULL,
  created_at  DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_post_like_post_member (post_id, member_id),
  CONSTRAINT fk_post_like_post   FOREIGN KEY (post_id)   REFERENCES post (id),
  CONSTRAINT fk_post_like_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ========== 운영 ==========
CREATE TABLE notice (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  admin_id    BIGINT       NOT NULL,
  title       VARCHAR(100) NOT NULL,
  content     TEXT         NOT NULL,
  display     VARCHAR(20)  NOT NULL,
  created_at  DATETIME(6)  NOT NULL,
  updated_at  DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  KEY idx_notice_display_created (display, created_at),
  CONSTRAINT fk_notice_admin FOREIGN KEY (admin_id) REFERENCES member (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE report (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  reporter_id   BIGINT       NOT NULL,
  target_type   VARCHAR(20)  NOT NULL,
  target_id     BIGINT       NOT NULL,
  reason        VARCHAR(20)  NOT NULL,
  detail        VARCHAR(500) NULL,
  status        VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
  processed_by  BIGINT       NULL,
  processed_at  DATETIME(6)  NULL,
  created_at    DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_report_reporter_target (reporter_id, target_type, target_id),
  KEY idx_report_status_created (status, created_at),
  KEY idx_report_target (target_type, target_id),
  CONSTRAINT fk_report_reporter  FOREIGN KEY (reporter_id)  REFERENCES member (id),
  CONSTRAINT fk_report_processor FOREIGN KEY (processed_by) REFERENCES member (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
