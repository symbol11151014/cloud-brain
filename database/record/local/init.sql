-- 在仓库根目录启动 mysql 客户端，并先选中本地联调库。
-- 仅适用于尚未创建 emr 表的新库。旧库升级请按 README 单独执行 003、004。
SET NAMES utf8mb4;
SET SESSION time_zone = '+08:00';
SOURCE database/record/001_create_record.sql
SOURCE database/record/003_record_revision.sql

SOURCE database/record/004_workspace.sql

-- 正常结果为 12。没有资料时不要自动为患者填写“无过敏”。
SELECT COUNT(*) AS record_tables FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name IN
  ('emr_health_profile','emr_workflow','emr_step','emr_note',
   'emr_record','emr_archive','emr_record_revision',
   'emr_working_copy','emr_review','emr_reference','emr_audit_event','emr_workspace_receipt');
