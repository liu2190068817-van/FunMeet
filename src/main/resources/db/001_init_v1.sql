-- V1.0 database bootstrap script for MySQL 8.0.16+.
-- Run manually once. It intentionally fails if the database already exists.
-- Keep application sessions and stored DATETIME values in UTC.
CREATE DATABASE interest_activity
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;
USE interest_activity;
SET SESSION time_zone = '+00:00';

CREATE TABLE `User` (
  id BIGINT NOT NULL AUTO_INCREMENT,
  username VARCHAR(32) NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  nickname VARCHAR(32) NOT NULL,
  avatar_url VARCHAR(512) NULL,
  role_code VARCHAR(16) NOT NULL DEFAULT 'USER',
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uq_users_username UNIQUE (username),
  CONSTRAINT chk_users_role CHECK (role_code IN ('USER', 'ADMIN')),
  CONSTRAINT chk_users_status CHECK (status IN ('ACTIVE', 'BANNED'))
) ENGINE=InnoDB;

CREATE TABLE activity_categories (
  id BIGINT NOT NULL AUTO_INCREMENT,
  name VARCHAR(50) NOT NULL,
  description VARCHAR(255) NULL,
  sort_order INT NOT NULL DEFAULT 0,
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uq_activity_categories_name UNIQUE (name),
  CONSTRAINT chk_activity_categories_status CHECK (status IN ('ACTIVE', 'DISABLED'))
) ENGINE=InnoDB;

CREATE TABLE activities (
  id BIGINT NOT NULL AUTO_INCREMENT,
  organizer_id BIGINT NOT NULL,
  category_id BIGINT NOT NULL,
  title VARCHAR(100) NOT NULL,
  description TEXT NOT NULL,
  start_at DATETIME NOT NULL,
  end_at DATETIME NOT NULL,
  signup_deadline DATETIME NOT NULL,
  venue_name VARCHAR(120) NOT NULL,
  address VARCHAR(255) NOT NULL,
  max_participants INT NOT NULL,
  current_participants INT NOT NULL DEFAULT 0,
  status VARCHAR(24) NOT NULL DEFAULT 'PENDING_REVIEW',
  review_reason VARCHAR(500) NULL,
  reviewed_by BIGINT NULL,
  reviewed_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  canceled_at DATETIME NULL,
  completed_at DATETIME NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_activities_organizer FOREIGN KEY (organizer_id) REFERENCES `User` (id) ON DELETE RESTRICT,
  CONSTRAINT fk_activities_category FOREIGN KEY (category_id) REFERENCES activity_categories (id) ON DELETE RESTRICT,
  CONSTRAINT fk_activities_reviewer FOREIGN KEY (reviewed_by) REFERENCES `User` (id) ON DELETE RESTRICT,
  CONSTRAINT chk_activities_status CHECK (status IN ('PENDING_REVIEW', 'REJECTED', 'PUBLISHED', 'CANCELED', 'COMPLETED')),
  CONSTRAINT chk_activities_time CHECK (signup_deadline < start_at AND start_at < end_at),
  CONSTRAINT chk_activities_capacity CHECK (max_participants > 0 AND current_participants BETWEEN 0 AND max_participants),
  INDEX idx_activities_public (status, start_at, id),
  INDEX idx_activities_category (category_id, status, start_at),
  INDEX idx_activities_organizer (organizer_id, created_at)
) ENGINE=InnoDB;

CREATE TABLE activity_registrations (
  id BIGINT NOT NULL AUTO_INCREMENT,
  activity_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  registered_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  canceled_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uq_activity_registrations_activity_user UNIQUE (activity_id, user_id),
  CONSTRAINT fk_registrations_activity FOREIGN KEY (activity_id) REFERENCES activities (id) ON DELETE RESTRICT,
  CONSTRAINT fk_registrations_user FOREIGN KEY (user_id) REFERENCES `User` (id) ON DELETE RESTRICT,
  CONSTRAINT chk_registrations_status CHECK (status IN ('ACTIVE', 'CANCELED')),
  INDEX idx_registrations_user_status_time (user_id, status, registered_at),
  INDEX idx_registrations_activity_status (activity_id, status)
) ENGINE=InnoDB;

SHOW TABLES;
