-- Run once against an existing interest_activity database.
-- This renames the existing table and preserves its rows and foreign-key relationships.
USE interest_activity;
RENAME TABLE users TO `User`;