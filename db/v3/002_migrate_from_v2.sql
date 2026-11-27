-- V3.0 数据迁移脚本：从原单体库 interest_activity 迁移至 4 个微服务逻辑库
-- 特点：幂等（INSERT IGNORE），不修改或删除原 interest_activity 库数据，末尾附带行数核对查询。

SET SESSION time_zone = '+00:00';

-- 1. 用户服务库：funmeet_user.`User`
INSERT IGNORE INTO funmeet_user.`User` (
    id, username, password_hash, nickname, avatar_url, role_code, status, created_at, updated_at
)
SELECT
    id, username, password_hash, nickname, avatar_url, role_code, status, created_at, updated_at
FROM interest_activity.`User`;

-- 2. 活动服务库：funmeet_activity.activity_categories（status ACTIVE/DISABLED -> enabled 1/0）
INSERT IGNORE INTO funmeet_activity.activity_categories (
    id, name, enabled, created_at, updated_at
)
SELECT
    id, name, CASE WHEN status = 'ACTIVE' THEN 1 ELSE 0 END, created_at, updated_at
FROM interest_activity.activity_categories;

-- 3. 活动服务库：funmeet_activity.activities
INSERT IGNORE INTO funmeet_activity.activities (
    id, organizer_id, category_id, title, description,
    start_at, end_at, signup_deadline, venue_name, address,
    max_participants, current_participants, status,
    review_reason, reviewed_by, reviewed_at, canceled_at, completed_at,
    created_at, updated_at
)
SELECT
    id, organizer_id, category_id, title, description,
    start_at, end_at, signup_deadline, venue_name, address,
    max_participants, current_participants, status,
    review_reason, reviewed_by, reviewed_at, canceled_at, completed_at,
    created_at, updated_at
FROM interest_activity.activities;

-- 4. 报名服务库：funmeet_registration.activity_registrations
INSERT IGNORE INTO funmeet_registration.activity_registrations (
    id, activity_id, user_id, status, registered_at, canceled_at, created_at, updated_at
)
SELECT
    id, activity_id, user_id, status, registered_at, canceled_at, created_at, updated_at
FROM interest_activity.activity_registrations;

-- 5. 报名服务库：funmeet_registration.activity_waitlists（原表名 activity_waitlist）
INSERT IGNORE INTO funmeet_registration.activity_waitlists (
    id, activity_id, user_id, status, created_at, updated_at
)
SELECT
    id, activity_id, user_id, status, created_at, updated_at
FROM interest_activity.activity_waitlist;

-- 6. 报名服务库：funmeet_registration.outbox_events
INSERT IGNORE INTO funmeet_registration.outbox_events (
    id, event_id, event_type, aggregate_id, payload, status, retry_count, created_at, updated_at
)
SELECT
    id, event_id, event_type, aggregate_id, payload, status, retry_count, created_at, updated_at
FROM interest_activity.outbox_events;

-- 7. 消息服务库：funmeet_notification.notifications（related_activity_id -> activity_id, dedupe_key -> dedup_key, read_at -> is_read）
INSERT IGNORE INTO funmeet_notification.notifications (
    id, user_id, activity_id, type, title, content, is_read, dedup_key, created_at
)
SELECT
    id, user_id, related_activity_id, type, title, content,
    CASE WHEN read_at IS NOT NULL THEN 1 ELSE 0 END,
    dedupe_key, created_at
FROM interest_activity.notifications;

-- 8. 迁移前后行数核对
SELECT 'User' AS table_name,
       (SELECT COUNT(*) FROM interest_activity.`User`) AS v2_count,
       (SELECT COUNT(*) FROM funmeet_user.`User`) AS v3_count
UNION ALL
SELECT 'activity_categories',
       (SELECT COUNT(*) FROM interest_activity.activity_categories),
       (SELECT COUNT(*) FROM funmeet_activity.activity_categories)
UNION ALL
SELECT 'activities',
       (SELECT COUNT(*) FROM interest_activity.activities),
       (SELECT COUNT(*) FROM funmeet_activity.activities)
UNION ALL
SELECT 'activity_registrations',
       (SELECT COUNT(*) FROM interest_activity.activity_registrations),
       (SELECT COUNT(*) FROM funmeet_registration.activity_registrations)
UNION ALL
SELECT 'activity_waitlists',
       (SELECT COUNT(*) FROM interest_activity.activity_waitlist),
       (SELECT COUNT(*) FROM funmeet_registration.activity_waitlists)
UNION ALL
SELECT 'outbox_events',
       (SELECT COUNT(*) FROM interest_activity.outbox_events),
       (SELECT COUNT(*) FROM funmeet_registration.outbox_events)
UNION ALL
SELECT 'notifications',
       (SELECT COUNT(*) FROM interest_activity.notifications),
       (SELECT COUNT(*) FROM funmeet_notification.notifications);
