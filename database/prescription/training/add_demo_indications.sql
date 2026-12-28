-- 适用于已导入 TFDA 教学目录的新库及已有测试库。可重复执行。
-- https://www.cdc.gov/common-cold/treatment/
-- https://www.nice.org.uk/guidance/ng84/chapter/recommendations
-- https://www.idsociety.org/practice-guideline/infectious-diarrhea
-- https://www.medicines.org.uk/emc/product/2771/smpc
START TRANSACTION;

INSERT INTO rx_drug(drug_code,name,specification,unit,ingredient,source_version)
SELECT 'EDU-ORS-DIORALYTE','口服补液盐·Dioralyte Natural',
       '口服溶液用粉剂，每袋配制 200 mL。葡萄糖 3.56 g、氯化钠 0.47 g、氯化钾 0.30 g、枸橼酸氢二钠 0.53 g','袋',
       '葡萄糖','Dioralyte Natural SmPC 2/4.2/4.3'
WHERE NOT EXISTS (SELECT 1 FROM rx_drug WHERE drug_code='EDU-ORS-DIORALYTE');

INSERT INTO rx_ingredient_edge(drug_id,ingredient,source_version)
SELECT d.id,c.ingredient,'Dioralyte Natural SmPC 2'
FROM rx_drug d CROSS JOIN (
    SELECT '氯化钠' AS ingredient UNION ALL SELECT '氯化钾' UNION ALL SELECT '枸橼酸氢二钠'
) c
WHERE d.drug_code='EDU-ORS-DIORALYTE'
AND NOT EXISTS (SELECT 1 FROM rx_ingredient_edge e WHERE e.drug_id=d.id AND e.ingredient=c.ingredient);

INSERT INTO rx_indication(diagnosis_code,drug_id,allowed,reason)
SELECT c.code,d.id,TRUE,
       '缓解上呼吸道症状中的咽痛或发热。说明书索引「咽喉痛」 · CDC 普通感冒症状处理 · NICE NG84 1.2.1。'
FROM rx_drug d CROSS JOIN (SELECT 'J00' AS code UNION ALL SELECT 'J06.9') c
WHERE d.drug_code='TW-DHY05106239400'
AND NOT EXISTS (SELECT 1 FROM rx_indication i WHERE i.diagnosis_code=c.code AND i.drug_id=d.id);

INSERT INTO rx_indication(diagnosis_code,drug_id,allowed,reason)
SELECT c.code,d.id,TRUE,
       '补充腹泻丢失的水分与电解质，每袋按说明配制并少量分次饮用。后续评估水合状态与持续丢失量。严重脱水或不能口服需升级处理。依据 IDSA 指南及 Dioralyte Natural SmPC。'
FROM rx_drug d CROSS JOIN (SELECT 'A09' AS code UNION ALL SELECT 'A09.0' UNION ALL SELECT 'A09.9') c
WHERE d.drug_code='EDU-ORS-DIORALYTE'
AND NOT EXISTS (SELECT 1 FROM rx_indication i WHERE i.diagnosis_code=c.code AND i.drug_id=d.id);

COMMIT;
