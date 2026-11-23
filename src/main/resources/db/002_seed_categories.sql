USE interest_activity;
SET SESSION time_zone = '+00:00';

INSERT INTO activity_categories (name, description, sort_order, status)
VALUES
  ('运动健身', '羽毛球约场、夜跑和周末飞盘。', 10, 'ACTIVE'),
  ('户外探索', '近郊徒步、骑行和自然观察。', 20, 'ACTIVE'),
  ('阅读交流', '主题共读、新书分享和旧书交换。', 30, 'ACTIVE'),
  ('手作体验', '陶艺、编织和木工入门。', 40, 'ACTIVE'),
  ('影音艺术', '电影放映、摄影漫步和展览交流。', 50, 'ACTIVE'),
  ('桌游聚会', '新手教学、推理游戏和策略桌游。', 60, 'ACTIVE')
ON DUPLICATE KEY UPDATE name = activity_categories.name;
