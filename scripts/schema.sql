CREATE DATABASE IF NOT EXISTS settlement_db;
USE settlement_db;

-- Akka Persistence Journal Table
CREATE TABLE IF NOT EXISTS event_journal (
  ordering BIGINT NOT NULL AUTO_INCREMENT,
  deleted BOOLEAN DEFAULT false NOT NULL,
  persistence_id VARCHAR(255) NOT NULL,
  sequence_number BIGINT NOT NULL,
  writer VARCHAR(255) NOT NULL,
  write_timestamp BIGINT NOT NULL,
  adapter_manifest VARCHAR(255) NOT NULL,
  event_payload BLOB NOT NULL,
  event_ser_id INT NOT NULL,
  event_ser_manifest VARCHAR(255) NOT NULL,
  meta_payload BLOB,
  meta_ser_id INT,
  meta_ser_manifest VARCHAR(255),
  PRIMARY KEY (persistence_id, sequence_number),
  UNIQUE KEY event_journal_ordering_idx (ordering)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Akka Persistence Snapshot Table
CREATE TABLE IF NOT EXISTS event_snapshot (
  persistence_id VARCHAR(255) NOT NULL,
  sequence_number BIGINT NOT NULL,
  created BIGINT NOT NULL,
  snapshot_ser_id INT NOT NULL,
  snapshot_ser_manifest VARCHAR(255) NOT NULL,
  snapshot_payload BLOB NOT NULL,
  meta_ser_id INT,
  meta_ser_manifest VARCHAR(255),
  meta_payload BLOB,
  PRIMARY KEY (persistence_id, sequence_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Akka Persistence Event Tag Table (for projections)
CREATE TABLE IF NOT EXISTS event_tag (
  event_id BIGINT NOT NULL,
  persistence_id VARCHAR(255) NOT NULL,
  sequence_number BIGINT NOT NULL,
  tag VARCHAR(255) NOT NULL,
  PRIMARY KEY (persistence_id, sequence_number, tag),
  CONSTRAINT fk_event_journal FOREIGN KEY (persistence_id, sequence_number)
    REFERENCES event_journal (persistence_id, sequence_number)
    ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX event_tag_tag_idx ON event_tag (tag);

-- Settlement Audit Log Table
CREATE TABLE IF NOT EXISTS settlement_audit_log (
  id VARCHAR(36) NOT NULL,
  entity_id VARCHAR(36) NOT NULL,
  context_id VARCHAR(36),
  action VARCHAR(50) NOT NULL,
  message VARCHAR(500),
  timestamp TIMESTAMP(6) NOT NULL,
  PRIMARY KEY (id),
  INDEX idx_audit_entity_id (entity_id),
  INDEX idx_audit_context_id (context_id),
  INDEX idx_audit_timestamp (timestamp)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
