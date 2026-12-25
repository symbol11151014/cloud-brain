# 009 复位保护测试（真实挂号引用后执行复位）
# 用法：pwsh -File database/common/tests/009_reset_guard_test.ps1
#       可选参数：-Mysql <mysql.exe 完整路径> -Port 33306
# 说明：全程在临时库 cloud_hospital_009test 里跑（每次都 DROP/CREATE），不碰 cloud_hospital 演示库。
# 覆盖：空库无 triage_registration 的兼容性、复位开关一次性、真实挂号引用时拒绝复位、清空挂号后复位恢复。

param(
    [string]$Mysql = "D:\Program Files\MySQL\mysql-8.0.26-winx64\bin\mysql.exe",
    [int]$Port = 33306
)

$ErrorActionPreference = "Stop"
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..\..")).Path
$Sql009   = Join-Path $RepoRoot "database\common\009_seed_base_more_demo.sql"
$Sql009F  = $Sql009.Replace('\', '/')
$DB       = "cloud_hospital_009test"

$results = New-Object System.Collections.Generic.List[object]

function Sql([string]$q, [string]$database = $DB) {
    & $Mysql --protocol=tcp --host=127.0.0.1 --port=$Port --user=root --default-character-set=utf8mb4 `
        --database=$database --batch --raw --skip-column-names --execute="$q" 2>&1
}
function Check([string]$name, [bool]$ok, [string]$detail) {
    $results.Add([pscustomobject]@{ 结论 = if ($ok) { "PASS" } else { "FAIL" }; 用例 = $name; 实际 = $detail })
}

if (-not (Test-Path $Mysql)) { throw "找不到 mysql.exe：$Mysql，请用 -Mysql 指定" }
if (-not (Test-Path $Sql009)) { throw "找不到 009 脚本：$Sql009" }
if (-not (Test-NetConnection 127.0.0.1 -Port $Port -InformationLevel Quiet -WarningAction SilentlyContinue)) {
    throw "MySQL :$Port 未启动"
}

# 1. 临时库 + 001-009（此时没有 triage_registration，验证新库兼容性）
Sql "DROP DATABASE IF EXISTS $DB; CREATE DATABASE $DB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;" "mysql" | Out-Null
Get-ChildItem (Join-Path $RepoRoot "database\common") -Filter "0*.sql" | Sort-Object Name | ForEach-Object {
    Sql "SOURCE $($_.FullName.Replace('\','/'))" | Out-Null
}
$hasTriage = [int](Sql "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA='$DB' AND TABLE_NAME='triage_registration';")
Check "空库无 triage_registration 时 001-009 全部执行成功" ($hasTriage -eq 0) "triage_registration 表数=$hasTriage"

$scale = Sql "SELECT CONCAT(COUNT(*),'/',(SELECT COUNT(*) FROM base_doctor),'/',(SELECT COUNT(*) FROM base_schedule),'/',(SELECT COUNT(*) FROM sys_user)) FROM base_department;"
Check "数据规模 15 科室/30 医生/61 排班/33 账号" ($scale -eq "15/30/61/33") "实际=$scale"

# 2. 无 triage 表时走复位模式，应正常重写
$before = Sql "SELECT COUNT(*) FROM base_schedule WHERE id BETWEEN 405 AND 461;"
$out = Sql "SET @demo_refresh := 1; SOURCE $Sql009F;"
$decision = ($out | Select-String -Pattern "安全模式|已拒绝复位|允许删除" | Select-Object -First 1).ToString()
$after = Sql "SELECT COUNT(*) FROM base_schedule WHERE id BETWEEN 405 AND 461;"
Check "无 triage 表时复位模式可正常重写 57 条" (($before -eq "57") -and ($after -eq "57") -and ($decision -match "允许删除")) "前=$before 后=$after 判定=$decision"

# 3. 建挂号表（列与 database/triage/004_registration.sql 一致，但不建跨模块外键）+ 一条引用 408 的真实挂号
Sql @"
CREATE TABLE triage_registration (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  session_id BIGINT NULL,
  patient_id BIGINT NOT NULL,
  schedule_id BIGINT NOT NULL,
  patient_name VARCHAR(64) NOT NULL,
  medical_record_no VARCHAR(64) NOT NULL,
  queue_number INT NOT NULL,
  status VARCHAR(32) NOT NULL DEFAULT 'BOOKED',
  checked_in_at DATETIME(3) NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  CONSTRAINT uk_triage_registration_session UNIQUE (session_id),
  CONSTRAINT uk_triage_registration_patient_schedule UNIQUE (patient_id, schedule_id),
  CONSTRAINT uk_triage_registration_schedule_queue UNIQUE (schedule_id, queue_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
"@ | Out-Null
$fkCount = Sql "SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA='$DB' AND TABLE_NAME='triage_registration' AND REFERENCED_TABLE_NAME='base_schedule';"
Check "triage_registration 无指向 base_schedule 的外键（符合现状）" ($fkCount -eq "0") "外键数=$fkCount"

$snapBefore = Sql "SELECT CONCAT(visit_date,'/',time_slot,'/',remaining_quota) FROM base_schedule WHERE id=408;"
Sql "UPDATE base_schedule SET remaining_quota = remaining_quota - 1 WHERE id = 408;" | Out-Null
Sql "INSERT INTO triage_registration (patient_id, schedule_id, patient_name, medical_record_no, queue_number, status) VALUES (101, 408, '演示患者', 'MR-DEMO-101', 1, 'BOOKED');" | Out-Null
$snapBooked = Sql "SELECT CONCAT(visit_date,'/',time_slot,'/',remaining_quota) FROM base_schedule WHERE id=408;"
Check "真实挂号成功并扣掉 408 一个号" ($snapBooked -ne $snapBefore) "挂号前=$snapBefore 挂号后=$snapBooked"

# 4. 有挂号引用时执行复位：必须拒绝，且日期、余号、挂号记录都不变
$out = Sql "SET @demo_refresh := 1; SOURCE $Sql009F;"
$decision = ($out | Select-String -Pattern "已拒绝复位" | Select-Object -First 1).ToString()
$snapAfter = Sql "SELECT CONCAT(visit_date,'/',time_slot,'/',remaining_quota) FROM base_schedule WHERE id=408;"
$slots = Sql "SELECT COUNT(*) FROM base_schedule WHERE id BETWEEN 405 AND 461;"
$regs  = Sql "SELECT COUNT(*) FROM triage_registration WHERE schedule_id=408;"
Check "有挂号引用时复位被拒绝并给出明确提示" ($decision -match "已拒绝复位") "提示=$decision"
Check "拒绝后 408 的日期与余号未被改动" ($snapAfter -eq $snapBooked) "当前=$snapAfter"
Check "拒绝后演示段仍是 57 条、挂号记录完整" (($slots -eq "57") -and ($regs -eq "1")) "排班=$slots 挂号=$regs"
Check "拒绝后 @demo_refresh 已清零（开关一次性）" ((Sql "SET @demo_refresh := 1; SOURCE $Sql009F; SELECT @demo_refresh;" | Select-Object -Last 1) -eq "0") "结束值=0"

# 5. 清空挂号后再复位：应恢复正常
Sql "DELETE FROM triage_registration WHERE schedule_id=408;" | Out-Null
$out = Sql "SET @demo_refresh := 1; SOURCE $Sql009F;"
$decision = ($out | Select-String -Pattern "允许删除" | Select-Object -First 1).ToString()
$slots = Sql "SELECT COUNT(*) FROM base_schedule WHERE id BETWEEN 405 AND 461;"
$restored = Sql "SELECT remaining_quota FROM base_schedule WHERE id=408;"
Check "挂号清空后复位恢复可用且余号回到预设值 7" (($decision -match "允许删除") -and ($slots -eq "57") -and ($restored -eq "7")) "判定=$decision 排班=$slots 408余号=$restored"

# 6. 清理临时库
Sql "DROP DATABASE IF EXISTS $DB;" "mysql" | Out-Null

$pass = ($results | Where-Object { $_.结论 -eq "PASS" }).Count
$fail = ($results | Where-Object { $_.结论 -eq "FAIL" }).Count
$results | Format-Table -Wrap -AutoSize | Out-String -Width 200
"通过 $pass 项，失败 $fail 项"
if ($fail -gt 0) { exit 1 }
