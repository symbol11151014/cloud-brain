-- 仅供本地虚构患者联调。先在同一连接设置一组提供的患者编号，不能使用账号或就诊编号。
-- 未设置、非正整数或两个编号相同均不写入。已有资料原样保留。
SET NAMES utf8mb4;
SET SESSION time_zone = '+08:00';
INSERT INTO emr_health_profile(patient_id,past_history,allergies,current_medications)
SELECT sample.patient_id,sample.history,sample.allergies,sample.medications
FROM (
  SELECT @record_known_id AS patient_id,'虚构病史，待医生复核' AS history,
         JSON_ARRAY() AS allergies,JSON_ARRAY('演示用药甲') AS medications
  UNION ALL
  SELECT @record_unknown_id,NULL,NULL,NULL
) AS sample
LEFT JOIN emr_health_profile AS existing ON existing.patient_id=sample.patient_id
WHERE existing.patient_id IS NULL
  AND CAST(@record_known_id AS CHAR) REGEXP '^[1-9][0-9]{0,18}$'
  AND CAST(@record_unknown_id AS CHAR) REGEXP '^[1-9][0-9]{0,18}$'
  AND @record_known_id <> @record_unknown_id;

SELECT ROW_COUNT() AS inserted_profiles;
-- 仅显示编号和资料状态，避免把病史正文打印到联调日志。
SELECT patient_id, allergies IS NULL AS allergies_unknown,
       current_medications IS NULL AS medications_unknown
FROM emr_health_profile
WHERE patient_id IN (@record_known_id,@record_unknown_id)
ORDER BY patient_id;
