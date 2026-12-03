-- 아이템 자유 배치 (shelf-3d.md 6.2, db-design.md 4장 shelf_item)
-- 정해진 자리(slot) 대신 "놓은 면(surface) + 좌표(pos_x·pos_y·pos_z, 미터) + 회전(rotation, 도)"을 저장한다.
-- 한 면에 여러 물건을 놓으므로 자리 유니크 키를 지운다. 기존 배치(자리 이름)는 개발·시연 데이터뿐이라 보관함(NULL)으로 되돌린다.
ALTER TABLE shelf_item
  DROP INDEX uk_shelf_item_shelf_slot,
  DROP COLUMN slot,
  ADD COLUMN surface  VARCHAR(20)  NULL AFTER item_id,
  ADD COLUMN pos_x    DECIMAL(5,2) NULL AFTER surface,
  ADD COLUMN pos_y    DECIMAL(5,2) NULL AFTER pos_x,
  ADD COLUMN pos_z    DECIMAL(5,2) NULL AFTER pos_y,
  ADD COLUMN rotation SMALLINT     NULL AFTER pos_z;
