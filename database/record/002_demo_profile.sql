-- 仅用于空白演示库。101 表示已询问无过敏，102 表示尚未询问。
INSERT INTO emr_health_profile(patient_id,past_history,allergies,current_medications)
VALUES (101,'虚构病史，待医生复核',JSON_ARRAY(),JSON_ARRAY('演示用药甲')),
       (102,NULL,NULL,NULL);
