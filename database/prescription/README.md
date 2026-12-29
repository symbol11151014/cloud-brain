# 处方模块数据库

在 MySQL 8.4 数据库中，按顺序执行 `001_prescription.sql`、`003_evidence.sql`、`006_diagnosis_alias.sql`、`007_calamine_training.sql` 和 `008_idempotency.sql`。建表脚本用于新库，已有库请勿重复执行。已有处方表的库只需补执行 `008_idempotency.sql` 一次。

药品目录和诊断关联由 `training/seed.py` 生成 SQL，建表后导入同一数据库即可；该导入用于空药库，不要重复导入。

使用 `TW-` 药品目录时，需在启动后端前设置 `RX_TRAINING_RULES`，指向与本次导入对应的 `training/rules.txt` 绝对路径。`catalog.jsonl` 和 `adult-usage.json` 与规则文件放在同一目录。导入目录后执行 `training/add_demo_indications.sql`，补充上呼吸道感染和急性胃肠炎的教学候选。已有教学库也可执行一次。数据库保存药品关联，后端还需用规则文件核对诊断编码和名称。缺少索引时，这些候选药品不会通过匹配。

在仓库根目录的 PowerShell 会话中执行以下命令，再从同一会话启动后端。用 IDE 启动时，在运行配置中填入同一绝对路径。

```powershell
$env:RX_TRAINING_RULES = (Resolve-Path 'database/prescription/training/rules.txt').Path
```

处方模块可使用环境变量 `RX_AI_MODE`、`RX_AI_BASE_URL`、`RX_AI_API_KEY` 和 `RX_AI_MODEL` 单独配置模型。未设置时沿用公共配置。使用独立服务地址时需设置对应的处方专用 Key，密钥不要提交到仓库。
