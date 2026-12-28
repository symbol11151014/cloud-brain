# 010 联调排班增量脚本临时库验证（随机临时库，只清理本次自建库）
param(
    [string]$Mysql = "D:\Program Files\MySQL\mysql-8.0.26-winx64\bin\mysql.exe",
    [int]$Port = 33306
)
$ErrorActionPreference = "Stop"
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..\..")).Path
$Common = Join-Path $RepoRoot "database\common"
$Suffix = -join ((1..8) | ForEach-Object { "0123456789abcdef"[(Get-Random -Maximum 16)] })
$DB = "cloud_hospital_010test_$Suffix"
$CreatedDb = $false
$results = New-Object System.Collections.Generic.List[object]

function Sql([string]$q, [string]$database = $DB) {
    $out = & $Mysql --protocol=tcp --host=127.0.0.1 --port=$Port --user=root --default-character-set=utf8mb4 `
        --database=$database --batch --raw --skip-column-names --execute="$q" 2>&1
    if ($LASTEXITCODE -ne 0) { throw "MySQL 失败（exit=$LASTEXITCODE）：$($out -join ' ') | SQL=$q" }
    $out
}
function Check([string]$name, [bool]$ok, [string]$detail) {
    $results.Add([pscustomobject]@{ 结论 = if ($ok) { "PASS" } else { "FAIL" }; 用例 = $name; 实际 = $detail })
}
function Drop-OwnDb {
    if ($script:CreatedDb) {
        try { Sql "DROP DATABASE IF EXISTS $($script:DB);" "mysql" | Out-Null; $script:CreatedDb = $false }
        catch { Write-Warning "清理临时库失败，请手工确认 $($script:DB)" }
    }
}

try {
    $exists = [int](Sql "SELECT COUNT(*) FROM information_schema.SCHEMATA WHERE SCHEMA_NAME='$DB';" "mysql")
    if ($exists -ne 0) { throw "临时库 $DB 已存在，放弃本次测试" }

    Sql "CREATE DATABASE $DB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;" "mysql" | Out-Null
    $CreatedDb = $true

    # 顺序执行 001-009 基线，再补 010
    Get-ChildItem $Common -Filter "00*.sql" | Sort-Object Name | ForEach-Object {
        $f = $_.FullName.Replace('\', '/')
        & $Mysql --protocol=tcp --host=127.0.0.1 --port=$Port --user=root --default-character-set=utf8mb4 `
            --database=$DB --batch --raw -e "SOURCE $f" | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "基线脚本执行失败：$($_.Name)" }
    }
    $Sql010 = (Join-Path $Common '010_seed_joint_demo_schedule.sql').Replace('\', '/')
    & $Mysql --protocol=tcp --host=127.0.0.1 --port=$Port --user=root --default-character-set=utf8mb4 `
        --database=$DB --batch --raw -e "SOURCE $Sql010" | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "010 脚本首次执行失败" }

    # 1. 501-510 共 10 条
    $cnt = [int](Sql "SELECT COUNT(*) FROM base_schedule WHERE id BETWEEN 501 AND 510;")
    Check "010 样本 10 条" ($cnt -eq 10) "count=$cnt"

    # 2. 场景形态：504 满号、505 仅剩一号、其余有号
    $full = Sql "SELECT GROUP_CONCAT(id) FROM base_schedule WHERE id BETWEEN 501 AND 510 AND remaining_quota=0;"
    $last = Sql "SELECT GROUP_CONCAT(id) FROM base_schedule WHERE id BETWEEN 501 AND 510 AND remaining_quota=1;"
    Check "晚间满号=504" ($full -eq '504') "full=$full"
    Check "晚间仅剩一号=505" ($last -eq '505') "last=$last"

    # 3. 日期落在 [今天, +7 天]，号源不变量成立
    $badDate = [int](Sql "SELECT COUNT(*) FROM base_schedule WHERE id BETWEEN 501 AND 510 AND (visit_date < CURDATE() OR visit_date > CURDATE()+INTERVAL 7 DAY);")
    $badQuota = [int](Sql "SELECT COUNT(*) FROM base_schedule WHERE id BETWEEN 501 AND 510 AND (remaining_quota<0 OR remaining_quota>quota);")
    Check "日期窗口合规" ($badDate -eq 0) "bad=$badDate"
    Check "号源不变量" ($badQuota -eq 0) "bad=$badQuota"

    # 4. 医生/科室归属一致
    $orphan = [int](Sql "SELECT COUNT(*) FROM base_schedule s JOIN base_doctor d ON d.id=s.doctor_id WHERE s.id BETWEEN 501 AND 510 AND d.department_id<>s.department_id;")
    Check "医生科室一致" ($orphan -eq 0) "orphan=$orphan"

    # 5. 重跑 010：仍 10 条，余号与日期不被复位
    & $Mysql --protocol=tcp --host=127.0.0.1 --port=$Port --user=root --default-character-set=utf8mb4 `
        --database=$DB --batch --raw -e "SOURCE $Sql010" | Out-Null
    $cnt2 = [int](Sql "SELECT COUNT(*) FROM base_schedule WHERE id BETWEEN 501 AND 510;")
    $r501 = Sql "SELECT CONCAT(remaining_quota,'/',quota,'|',visit_date,'|',time_slot) FROM base_schedule WHERE id=501;"
    Check "重跑仍 10 条" ($cnt2 -eq 10) "count=$cnt2"
    Check "重跑未复位 501" ($r501 -eq '6/10|' + (Sql "SELECT CURDATE();") + '|MORNING') "501=$r501"

    $results | Format-Table -AutoSize
    $fail = ($results | Where-Object 结论 -eq 'FAIL').Count
    if ($fail -gt 0) { throw "010 验证有 $fail 项 FAIL" }
    Write-Host "010 临时库验证全部 PASS（临时库 $DB 已清理）"
}
finally {
    Drop-OwnDb
}
