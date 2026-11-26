-- 북톡 로컬 개발 DB와 전용 계정 생성 (root로 1회 실행)
-- 실행 전: 아래 '여기에_비밀번호' 를 원하는 비밀번호로 바꾸세요.
-- 실행 후: 바꾼 비밀번호를 이 파일에 저장하지 말고 되돌려 두세요.

CREATE DATABASE IF NOT EXISTS booktalk
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;

-- 다시 실행해도 되도록 기존 계정을 지우고 새로 만듭니다 (DB와 데이터는 그대로 둠)
DROP USER IF EXISTS 'booktalk_dev'@'localhost';
CREATE USER 'booktalk_dev'@'localhost' IDENTIFIED BY '여기에_비밀번호';

-- booktalk DB에만 전체 권한 (다른 DB에는 접근 불가)
GRANT ALL PRIVILEGES ON booktalk.* TO 'booktalk_dev'@'localhost';

FLUSH PRIVILEGES;
