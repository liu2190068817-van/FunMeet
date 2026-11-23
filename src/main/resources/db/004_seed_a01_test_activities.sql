-- A01 后台活动列表专用测试数据，共 10 条，每种活动状态各 2 条。
-- 请先确认 interest_activity 数据库中至少有 1 个 ACTIVE 用户和 1 个活动分类；本脚本不创建或修改其他表。
-- 脚本只用于本地测试，建议仅执行一次。所有时间按 UTC 写入，与项目数据库时间约定一致。
USE interest_activity;
SET SESSION time_zone = '+00:00';

INSERT INTO activities (
  organizer_id,
  category_id,
  title,
  description,
  start_at,
  end_at,
  signup_deadline,
  venue_name,
  address,
  max_participants,
  current_participants,
  status,
  review_reason,
  reviewed_by,
  reviewed_at,
  created_at,
  updated_at,
  canceled_at,
  completed_at
)
SELECT
  organizer.id,
  category.id,
  seed.title,
  seed.description,
  DATE_ADD(UTC_TIMESTAMP(), INTERVAL seed.start_offset_days DAY),
  DATE_ADD(
    DATE_ADD(UTC_TIMESTAMP(), INTERVAL seed.start_offset_days DAY),
    INTERVAL seed.duration_hours HOUR
  ),
  DATE_ADD(UTC_TIMESTAMP(), INTERVAL seed.deadline_offset_days DAY),
  seed.venue_name,
  seed.address,
  seed.max_participants,
  0,
  seed.status,
  seed.review_reason,
  CASE
    WHEN seed.status = 'PENDING_REVIEW' THEN NULL
    ELSE COALESCE(admin.id, organizer.id)
  END,
  CASE
    WHEN seed.status = 'PENDING_REVIEW' THEN NULL
    ELSE DATE_ADD(UTC_TIMESTAMP(), INTERVAL seed.reviewed_offset_days DAY)
  END,
  DATE_ADD(UTC_TIMESTAMP(), INTERVAL seed.created_offset_days DAY),
  UTC_TIMESTAMP(),
  CASE
    WHEN seed.status = 'CANCELED' THEN DATE_ADD(UTC_TIMESTAMP(), INTERVAL seed.canceled_offset_days DAY)
    ELSE NULL
  END,
  CASE
    WHEN seed.status = 'COMPLETED' THEN DATE_ADD(
      DATE_ADD(UTC_TIMESTAMP(), INTERVAL seed.start_offset_days DAY),
      INTERVAL seed.duration_hours HOUR
    )
    ELSE NULL
  END
FROM (
  SELECT 1 AS seed_no, 'A01测试-待审核-01' AS title, '用于测试管理端待审核活动列表。' AS description,
         'PENDING_REVIEW' AS status, 7 AS deadline_offset_days, 10 AS start_offset_days,
         2 AS duration_hours, 30 AS max_participants, NULL AS review_reason,
         NULL AS canceled_offset_days, -1 AS created_offset_days, NULL AS reviewed_offset_days,
         '市民活动中心' AS venue_name, '测试地址 1 号' AS address
  UNION ALL
  SELECT 2, 'A01测试-待审核-02', '用于测试同一状态下的多条活动及排序。',
         'PENDING_REVIEW', 9, 12, 2, 20, NULL, NULL, -2, NULL,
         '城市文化广场', '测试地址 2 号'
  UNION ALL
  SELECT 3, 'A01测试-已拒绝-01', '用于测试已拒绝活动及审核原因展示。',
         'REJECTED', 8, 14, 2, 25, '活动信息不完整，请补充活动安排。',
         NULL, -4, -3, '社区活动室', '测试地址 3 号'
  UNION ALL
  SELECT 4, 'A01测试-已拒绝-02', '用于测试另一条已拒绝活动。',
         'REJECTED', 12, 18, 3, 40, '活动地点信息需要进一步确认。',
         NULL, -6, -5, '滨河公园入口', '测试地址 4 号'
  UNION ALL
  SELECT 5, 'A01测试-已发布-01', '用于测试已发布活动列表。',
         'PUBLISHED', 5, 9, 2, 35, NULL, NULL, -7, -6,
         '青年活动中心', '测试地址 5 号'
  UNION ALL
  SELECT 6, 'A01测试-已发布-02', '用于测试另一条已发布活动。',
         'PUBLISHED', 10, 15, 3, 50, NULL, NULL, -9, -8,
         '城市运动公园', '测试地址 6 号'
  UNION ALL
  SELECT 7, 'A01测试-已取消-01', '用于测试已取消活动列表。',
         'CANCELED', 6, 13, 2, 25, NULL, -1, -15, -12,
         '社区广场', '测试地址 7 号'
  UNION ALL
  SELECT 8, 'A01测试-已取消-02', '用于测试另一条已取消活动。',
         'CANCELED', 10, 18, 3, 40, NULL, -2, -20, -18,
         '城市图书馆活动区', '测试地址 8 号'
  UNION ALL
  SELECT 9, 'A01测试-已完成-01', '用于测试已完成活动列表。',
         'COMPLETED', -20, -16, 2, 30, NULL, NULL, -30, -25,
         '社区文化中心', '测试地址 9 号'
  UNION ALL
  SELECT 10, 'A01测试-已完成-02', '用于测试另一条已完成活动。',
         'COMPLETED', -15, -11, 3, 45, NULL, NULL, -25, -20,
         '市民公园东门', '测试地址 10 号'
) AS seed
INNER JOIN (
  SELECT id
  FROM `User`
  WHERE status = 'ACTIVE'
  ORDER BY CASE role_code WHEN 'USER' THEN 0 ELSE 1 END, id
  LIMIT 1
) AS organizer ON 1 = 1
INNER JOIN (
  SELECT id
  FROM activity_categories
  ORDER BY id
  LIMIT 1
) AS category ON 1 = 1
LEFT JOIN (
  SELECT id
  FROM `User`
  WHERE role_code = 'ADMIN' AND status = 'ACTIVE'
  ORDER BY id
  LIMIT 1
) AS admin ON 1 = 1;

-- 执行后检查：应新增 10 条，且五种状态各 2 条。
SELECT status, COUNT(*) AS test_count
FROM activities
WHERE title LIKE 'A01测试-%'
GROUP BY status
ORDER BY status;