-- MySQL 8.4，先执行 001。可用于已有病历库。初稿和归档快照仍取自原表。
CREATE TABLE IF NOT EXISTS emr_record_revision (
  record_id BIGINT NOT NULL,
  version INT NOT NULL,
  snapshot JSON NOT NULL,
  saved_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  -- 同一份病历的每个修订版本只能保存一次，其他病历可以使用相同版本号。
  PRIMARY KEY (record_id, version),
  FOREIGN KEY (record_id) REFERENCES emr_record(id),
  CHECK (version > 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 旧系统只保留当前草稿，补存升级时仍能查到的修改版。重复执行不覆盖已有版本。
-- 只能补回旧库当前保留的草稿，过去被覆盖的中间版本没有原始内容可供恢复。
INSERT INTO emr_record_revision(record_id,version,snapshot,saved_at)
SELECT r.id,r.version,
       JSON_OBJECT('summary',JSON_SET(r.draft_response->'$.summary','$.version',r.version),
                   'clinicalInfo',r.clinical_info,'diagnoses',r.diagnoses,
                   'prescriptions',r.prescriptions,'assessment',r.assessment),
       r.updated_at
FROM emr_record r
WHERE r.status='DRAFT' AND r.version>1 AND r.draft_response IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM emr_record_revision v WHERE v.record_id=r.id AND v.version=r.version);
