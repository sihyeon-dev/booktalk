-- 서재 꾸미기 아이템 15개 (prd.md 4.4 초안, 확정 전). Flyway가 V1 다음에 적용
-- 목록·기준값이 바뀌면 이 파일을 고치지 말고 새 V 파일로 UPDATE·INSERT하고 prd.md 4.4를 함께 고칩니다.
-- slot_type: DESK / WINDOW / WALL / SHELF_TOP / FLOOR / CEILING
-- min_stage: DESK / SMALL_SHELF / LIBRARY

SET NAMES utf8mb4;

INSERT INTO item (code, name, slot_type, unlock_type, unlock_value, min_stage, sort_order) VALUES
  ('MUG',            '머그잔',          'DESK',      'READ_COUNT',  1, 'DESK',         1),
  ('WINDOW_PLANT',   '창가 화분',       'WINDOW',    'READ_COUNT',  2, 'DESK',         2),
  ('DESK_LAMP',      '독서등',          'DESK',      'READ_COUNT',  3, 'DESK',         3),
  ('POSTCARD_FRAME', '엽서 액자',       'WALL',      'READ_COUNT',  5, 'DESK',         4),
  ('BOOKEND',        '북엔드',          'SHELF_TOP', 'READ_COUNT',  6, 'SMALL_SHELF',  5),
  ('RUG',            '러그',            'FLOOR',     'READ_COUNT',  8, 'SMALL_SHELF',  6),
  ('CAT_FIGURE',     '고양이 인형',     'SHELF_TOP', 'READ_COUNT', 10, 'SMALL_SHELF',  7),
  ('WALL_CLOCK',     '벽시계',          'WALL',      'READ_COUNT', 13, 'SMALL_SHELF',  8),
  ('ARMCHAIR',       '안락의자',        'FLOOR',     'READ_COUNT', 16, 'SMALL_SHELF',  9),
  ('GLOBE',          '지구본',          'DESK',      'READ_COUNT', 20, 'SMALL_SHELF', 10),
  ('LIBRARY_LADDER', '책장 사다리',     'FLOOR',     'READ_COUNT', 21, 'LIBRARY',     11),
  ('CHANDELIER',     '샹들리에',        'CEILING',   'READ_COUNT', 25, 'LIBRARY',     12),
  ('READING_TABLE',  '열람 책상',       'FLOOR',     'READ_COUNT', 30, 'LIBRARY',     13),
  ('STAINED_WINDOW', '스테인드글라스 창', 'WINDOW',  'READ_COUNT', 40, 'LIBRARY',     14),
  ('NAME_PLATE',     '서재 이름 명판',  'WALL',      'READ_COUNT', 50, 'LIBRARY',     15);
