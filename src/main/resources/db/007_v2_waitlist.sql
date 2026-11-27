-- V2.0 Stage 5: Activity waitlist table for auto-promotion (MySQL 8.0+).
-- All DATETIME values are stored in UTC.

USE interest_activity;
SET SESSION time_zone = '+00:00';

CREATE TABLE IF NOT EXISTS activity_waitlist (
  id BIGINT NOT NULL AUTO_INCREMENT,
  activity_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'WAITING',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  promoted_at DATETIME NULL,
  canceled_at DATETIME NULL,
  PRIMARY KEY (id),
  CONSTRAINT uq_waitlist_activity_user UNIQUE (activity_id, user_id),
  CONSTRAINT fk_waitlist_activity FOREIGN KEY (activity_id) REFERENCES activities (id) ON DELETE RESTRICT,
  CONSTRAINT fk_waitlist_user FOREIGN KEY (user_id) REFERENCES `User` (id) ON DELETE RESTRICT,
  CONSTRAINT chk_waitlist_status CHECK (status IN ('WAITING', 'PROMOTED', 'CANCELED', 'EXPIRED')),
  INDEX idx_waitlist_queue (activity_id, status, id),
  INDEX idx_waitlist_user (user_id, created_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
