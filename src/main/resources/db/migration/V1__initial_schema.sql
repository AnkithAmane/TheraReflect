-- Initial schema: user_account, patients, therapists, appointments (starter)
CREATE TABLE IF NOT EXISTS user_account (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  email VARCHAR(255) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(50) NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS patient (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  name VARCHAR(255),
  FOREIGN KEY (user_id) REFERENCES user_account(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS therapist (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  specialty VARCHAR(255),
  availability JSON,
  FOREIGN KEY (user_id) REFERENCES user_account(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS appointment (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  patient_id BIGINT NOT NULL,
  therapist_id BIGINT NOT NULL,
  start_time DATETIME NOT NULL,
  end_time DATETIME NOT NULL,
  status VARCHAR(50) DEFAULT 'REQUESTED',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (patient_id) REFERENCES patient(id),
  FOREIGN KEY (therapist_id) REFERENCES therapist(id)
);

-- ================================================
-- V2: 2-Factor Authentication columns
-- (Appended to V1 for single-file projects;
--  split into V2__add_2fa.sql for Flyway projects)
-- ================================================
ALTER TABLE patient
    ADD COLUMN IF NOT EXISTS two_fa_enabled   TINYINT(1)   NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS two_fa_code      VARCHAR(10)  NULL,
    ADD COLUMN IF NOT EXISTS two_fa_code_expiry DATETIME   NULL;

ALTER TABLE therapist
    ADD COLUMN IF NOT EXISTS two_fa_enabled   TINYINT(1)   NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS two_fa_code      VARCHAR(10)  NULL,
    ADD COLUMN IF NOT EXISTS two_fa_code_expiry DATETIME   NULL;
