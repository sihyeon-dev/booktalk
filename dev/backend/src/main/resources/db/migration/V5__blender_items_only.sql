-- 꾸미기 아이템을 Blender로 만든 소품 5개로 바꾼다 (2026-12-03 사용자 결정, shelf-3d.md 6.2, prd.md 4.4)
-- 코드 도형으로 그리던 13개는 지우고(얻은·놓은 기록 포함), Blender 소품 중 앱에 없던 스탠드·꽃병·협탁을 더한다.
-- 해금 권수는 5개에 맞춰 다시 나눈다. 아이템이 열렸는지는 최고 읽은 권수로 계산하므로(Item.isUnlockedAt) 기존 회원도 바로 맞는다.
SET NAMES utf8mb4;

DELETE si FROM shelf_item si JOIN item i ON i.id = si.item_id
 WHERE i.code IN ('MUG', 'WINDOW_PLANT', 'DESK_LAMP', 'BOOKEND', 'RUG', 'CAT_FIGURE', 'WALL_CLOCK', 'GLOBE',
                  'LIBRARY_LADDER', 'CHANDELIER', 'READING_TABLE', 'STAINED_WINDOW', 'NAME_PLATE');
DELETE FROM item
 WHERE code IN ('MUG', 'WINDOW_PLANT', 'DESK_LAMP', 'BOOKEND', 'RUG', 'CAT_FIGURE', 'WALL_CLOCK', 'GLOBE',
                'LIBRARY_LADDER', 'CHANDELIER', 'READING_TABLE', 'STAINED_WINDOW', 'NAME_PLATE');

UPDATE item SET unlock_value = 1, min_stage = 'DESK', sort_order = 1 WHERE code = 'POSTCARD_FRAME';
UPDATE item SET unlock_value = 16, min_stage = 'SMALL_SHELF', sort_order = 5 WHERE code = 'ARMCHAIR';

INSERT INTO item (code, name, slot_type, unlock_type, unlock_value, min_stage, sort_order) VALUES
  ('FLOOR_LAMP', '스탠드', 'FLOOR', 'READ_COUNT',  3, 'DESK',        2),
  ('VASE',       '꽃병',   'FLOOR', 'READ_COUNT',  5, 'DESK',        3),
  ('SIDE_TABLE', '협탁',   'FLOOR', 'READ_COUNT', 10, 'SMALL_SHELF', 4);
