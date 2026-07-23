CREATE DATABASE IF NOT EXISTS medical_insurance_center
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE medical_insurance_center;

CREATE TABLE IF NOT EXISTS app_documents (
  collection_name VARCHAR(64) NOT NULL,
  document_id VARCHAR(191) NOT NULL,
  document JSON NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (collection_name, document_id),
  INDEX idx_app_documents_collection (collection_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS app_settings (
  setting_key VARCHAR(64) NOT NULL PRIMARY KEY,
  document JSON NOT NULL,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
