# 处方模块数据库

在 MySQL 8.4 数据库中，按顺序执行 `001_prescription.sql`、`003_evidence.sql`、`006_diagnosis_alias.sql`、`007_calamine_training.sql` 和 `008_idempotency.sql`。建表脚本用于新库，已有库请勿重复执行。已有处方表的库只需补执行 `008_idempotency.sql` 一次。

药品目录和诊断关联由 `training/seed.py` 生成 SQL，建表后导入同一数据库即可；该导入用于空药库，不要重复导入。

处方模块可使用环境变量 `RX_AI_MODE`、`RX_AI_BASE_URL`、`RX_AI_API_KEY` 和 `RX_AI_MODEL` 单独配置模型。未设置时沿用公共配置。使用独立服务地址时需设置对应的处方专用 Key，密钥不要提交到仓库。
