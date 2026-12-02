-- 사진으로 책 등록 (shelf-3d.md 5.2 B안·B-2, db-design.md 4장 work·edition)
-- 표지 사진과 직접 쓴 제목·저자만으로 서재에 책을 담는다. 그 회원만 쓰는 작품·판본 행을 만든다.
--  - work.owner_member_id: NULL이면 공용 책(카카오), 값이 있으면 그 회원이 사진으로 등록한 책
--  - edition.isbn13: 사진 책은 ISBN이 없어 NULL (유니크 키는 NULL을 여러 개 허용)
--  - edition.source: KAKAO(검색으로 저장) / PHOTO(사진으로 등록)
ALTER TABLE work
  ADD COLUMN owner_member_id BIGINT NULL AFTER author,
  ADD KEY idx_work_owner (owner_member_id),
  ADD CONSTRAINT fk_work_owner FOREIGN KEY (owner_member_id) REFERENCES member (id);

ALTER TABLE edition
  MODIFY COLUMN isbn13 CHAR(13) NULL,
  ADD COLUMN source VARCHAR(10) NOT NULL DEFAULT 'KAKAO' AFTER isbn13;
