-- 북톡 테이블 전부 삭제 (데이터도 모두 지워짐). 개발용입니다.
-- 테이블은 Flyway가 만듭니다(backend/src/main/resources/db/migration). 이 파일은 DB를 처음 상태로 되돌릴 때만 씁니다.
-- 실행 후 앱을 시작하면 Flyway가 V1부터 다시 적용합니다. DB 자체(문자셋 설정)는 지우지 않습니다.
-- 실행: mysql --login-path=booktalk booktalk -e "source dev/db/01_drop_all_tables.sql"

SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS report, notice, post_like, comment, post,
  reread_guide, reading_note, guestbook, bookshelf_like,
  shelf_item, item, reading_history, shelf_book, bookshelf,
  chat_message, chat_participant, chat_room_tag, chat_room,
  edition, work, member, flyway_schema_history;

SET FOREIGN_KEY_CHECKS = 1;
