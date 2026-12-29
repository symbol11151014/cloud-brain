# 010 联调排班增量脚本临时库验证（随机临时库，只清理本次自建库）
# 覆盖：
#   1. 同一天重复执行不重复插入；
#   2. 模拟隔天执行，按实际日期补齐当天联调样本；
#   3. 已扣减余号的排班不被复位；
#   4. 已有关联挂号记录的排班不受影响；
#   5a. 预设 ID 被占用（自然键不冲突）显式报 ID_CONFLICT；
#   5b. 预设 ID 占用 + 自然键命中另一条，判双重冲突，两条行均保留；
#   5c. 自然键已有行（ID 与预设不同）跳过不覆盖，自检展示真实行 ID/余号/状态。
param(
    [string]$Mysql = "D:\Program Files\MySQL\mysql-8.0.26-winx64\bin\mysql.exe",
    [int]$Port = 33306
)
$ErrorActionPreference = "Stop"
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..\..")).Path
$Common = Join-Path $RepoRoot "database\common"
$Sql010 = (Join-Path $Common '010_seed_joint_demo_schedule.sql').Replace('\', '/')
$Suffix = -join ((1..8) | ForEach-Object { "0123456789abcdef"[(Get-Random -Maximum 16)] })
$DB = "cloud_hospital_010test_$Suffix"
$CreatedDb = $false
$results = New-Object System.Collections.Generic.List[object]

function Sql([string]$q, [string]$database = $DB) {
    $out = & $Mysql --protocol=tcp --host=127.0.0.1 --port=$Port --user=root --default-character-set=utf8mb4 `
        --database=$database --batch --raw --skip-column-names --execute="$q" 2>&1
    if ($LASTEXITCODE -ne 0) { throw "MySQL 失败（exit=$LASTEXITCODE）：$($out -join ' ') | SQL=$q" }
    @($out | ForEach-Object { "$_".Trim() })
}
function Scalar([string]$q, [string]$database = $DB) {
    @(Sql $q $database)[0]
}
function Source-010([switch]$NextDay) {
    $wrap = $null
    if ($NextDay) {
        $wrap = Join-Path $env:TEMP "010_wrap_$Suffix.sql"
        "SET @demo_today = DATE_ADD(CURDATE(), INTERVAL 1 DAY);" | Set-Content $wrap -Encoding Ascii
        "SOURCE $Sql010;" | Add-Content $wrap -Encoding Ascii
    }
    $source = if ($wrap) { "SOURCE $wrap" } else { "SOURCE $Sql010" }
    $out = & $Mysql --protocol=tcp --host=127.0.0.1 --port=$Port --user=root --default-character-set=utf8mb4 `
        --database=$DB --batch --raw --execute="$source" 2>&1
    if ($LASTEXITCODE -ne 0) { return [pscustomobject]@{ Ok = $false; Output = ($out -join "`n") } }
    [pscustomobject]@{ Ok = $true; Output = ($out -join "`n") }
}
function Check([string]$name, [bool]$ok, [string]$detail) {
    $results.Add([pscustomobject]@{ 结论 = if ($ok) { "PASS" } else { "FAIL" }; 用例 = $name; 实际 = $detail })
}
function ScenarioRow([string]$output, [int]$no) {
    foreach ($line in ($output -split "`n")) {
        if ([string]::IsNullOrWhiteSpace($line)) { continue }
        $f = $line -split "`t"
        if ($f[0] -eq "$no") { return $f }
    }
    return $null
}
function Drop-OwnDb {
    if ($script:CreatedDb) {
        try { Sql "DROP DATABASE IF EXISTS $($script:DB);" "mysql" | Out-Null; $script:CreatedDb = $false }
        catch { Write-Warning "清理临时库失败，请手工确认 $($script:DB)" }
    }
}

try {
    $exists = [int](Scalar "SELECT COUNT(*) FROM information_schema.SCHEMATA WHERE SCHEMA_NAME='$DB';" "mysql")
    if ($exists -ne 0) { throw "临时库 $DB 已存在，放弃本次测试" }

    Sql "CREATE DATABASE $DB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;" "mysql" | Out-Null
    $CreatedDb = $true

    # 顺序执行 001-009 基线
    Get-ChildItem $Common -Filter "00*.sql" | Sort-Object Name | ForEach-Object {
        $f = $_.FullName.Replace('\', '/')
        $r = & $Mysql --protocol=tcp --host=127.0.0.1 --port=$Port --user=root --default-character-set=utf8mb4 `
            --database=$DB --batch --raw -e "SOURCE $f" 2>&1
        if ($LASTEXITCODE -ne 0) { throw "基线脚本执行失败：$($_.Name) / $($r -join ' ')" }
    }

    # —— 首次执行 010 ——
    $first = Source-010
    if (-not $first.Ok) { throw "010 首次执行失败：`n$($first.Output)" }

    $cnt1 = [int](Scalar "SELECT COUNT(*) FROM base_schedule WHERE id >= 60000;")
    $dup1 = [int](Scalar "SELECT COUNT(*) FROM (SELECT doctor_id, visit_date, time_slot FROM base_schedule WHERE id>=60000 GROUP BY doctor_id, visit_date, time_slot HAVING COUNT(*)>1) t;")
    Check "010 样本 10 条" ($cnt1 -eq 10) "count=$cnt1"
    Check "自然键无重复" ($dup1 -eq 0) "dup=$dup1"

    # 1. 同一天重复执行：不重复插入、不复位
    $rerun = Source-010
    if (-not $rerun.Ok) { throw "010 重复执行失败：`n$($rerun.Output)" }
    $cnt2 = [int](Scalar "SELECT COUNT(*) FROM base_schedule WHERE id >= 60000;")
    $dup2 = [int](Scalar "SELECT COUNT(*) FROM (SELECT doctor_id, visit_date, time_slot FROM base_schedule WHERE id>=60000 GROUP BY doctor_id, visit_date, time_slot HAVING COUNT(*)>1) t;")
    Check "当天重跑仍 10 条" ($cnt2 -eq 10) "count=$cnt2"
    Check "当天重跑无重复自然键" ($dup2 -eq 0) "dup=$dup2"

    # 3. 已扣减余号的排班不被复位：扣掉场景 1（202 今天 MORNING）余号后重跑
    $row1 = Scalar "SELECT CONCAT(id,'|',remaining_quota,'/',quota,'|',visit_date,'|',time_slot) FROM base_schedule WHERE doctor_id=202 AND visit_date=CURDATE() AND time_slot='MORNING';"
    $rowParts = $row1 -split '\|'
    $id1 = $rowParts[0]
    Sql "UPDATE base_schedule SET remaining_quota=0 WHERE id=$id1;" | Out-Null
    $rerunDeduct = Source-010
    if (-not $rerunDeduct.Ok) { throw "扣减后重跑失败：`n$($rerunDeduct.Output)" }
    $after = Scalar "SELECT CONCAT(remaining_quota,'/',quota,'|',visit_date,'|',time_slot) FROM base_schedule WHERE id=$id1;"
    $afterParts = $after -split '\|'
    Check "扣减余号未被复位" ($afterParts[0] -eq '0/10' -and $afterParts[1] -eq $rowParts[2] -and $afterParts[2] -eq 'MORNING') "row=$after"

    # 4. 挂号关联记录不受影响：构造占位引用表，模拟 triage_registration.schedule_id 关联
    Sql "CREATE TABLE test_010_reg_ref (registration_id BIGINT, schedule_id BIGINT);" | Out-Null
    Sql "INSERT INTO test_010_reg_ref VALUES (9001, $id1);" | Out-Null
    $beforeRef = Scalar "SELECT CONCAT(registration_id,'-',schedule_id) FROM test_010_reg_ref;"
    $rerunRef = Source-010
    if (-not $rerunRef.Ok) { throw "带引用重跑失败：`n$($rerunRef.Output)" }
    $afterSched = Scalar "SELECT CONCAT(remaining_quota,'/',quota,'|',visit_date) FROM base_schedule WHERE id=$id1;"
    $afterRef = Scalar "SELECT CONCAT(registration_id,'-',schedule_id) FROM test_010_reg_ref;"
    $schedParts = $afterSched -split '\|'
    Check "被引用排班日期不变、余号未复位" ($schedParts[1] -eq $rowParts[2] -and $schedParts[0] -like '0/*') "row=$afterSched"
    Check "挂号关联记录仍存在" ($afterRef -eq $beforeRef) "ref=$afterRef"

    # 2. 模拟隔天执行：@demo_today = +1 天，补齐当天（offset 0）样本，旧日期样本保留
    $simDate = Scalar "SELECT DATE_ADD(CURDATE(), INTERVAL 1 DAY);"
    $naturalKey = "(doctor_id=202 AND time_slot IN ('MORNING','AFTERNOON')) OR (doctor_id=205 AND time_slot='EVENING') OR (doctor_id=212 AND time_slot='EVENING') OR (doctor_id=216 AND time_slot='EVENING')"
    $beforeSim = [int](Scalar "SELECT COUNT(*) FROM base_schedule WHERE id>=60000 AND visit_date='$simDate' AND ($naturalKey);")
    $nextDay = Source-010 -NextDay
    if (-not $nextDay.Ok) { throw "隔天模拟执行失败：`n$($nextDay.Output)" }
    $simCnt = [int](Scalar "SELECT COUNT(*) FROM base_schedule WHERE id>=60000 AND visit_date='$simDate' AND ($naturalKey);")
    $futureCnt = [int](Scalar "SELECT COUNT(*) FROM base_schedule WHERE id>=60000 AND visit_date=DATE_ADD('$simDate', INTERVAL 3 DAY);")
    $todayCnt = [int](Scalar "SELECT COUNT(*) FROM base_schedule WHERE id>=60000 AND visit_date=CURDATE();")
    Check "隔天补齐当天样本 5 条" ($simCnt -eq 5 -and $beforeSim -eq 0) "simDate=$simDate before=$beforeSim after=$simCnt"
    Check "未来日期样本已补齐" ($futureCnt -eq 1) "future=$futureCnt"
    Check "旧日期样本保留" ($todayCnt -eq 5) "today count=$todayCnt"
    $simIds = Scalar "SELECT GROUP_CONCAT(id) FROM base_schedule WHERE id>=60000 AND visit_date='$simDate' AND ($naturalKey);"
    $todayIds = Scalar "SELECT GROUP_CONCAT(id) FROM base_schedule WHERE id>=60000 AND visit_date=CURDATE();"
    Check "隔天样本 ID 与当天不冲突" ($simIds -ne $todayIds -and $simIds -ne '') "sim=$simIds"

    # 5a. ID 冲突显式提示：占用场景 1 的派生 ID（自然键不冲突），脚本应报 ID_CONFLICT 并以非零码退出
    $conflictId = Scalar "SELECT 60000 + TO_DAYS(CURDATE())*10 + 1;"
    Sql "DELETE FROM base_schedule WHERE id=$conflictId;" | Out-Null
    Sql "INSERT INTO base_schedule (id, doctor_id, department_id, visit_date, time_slot, quota, remaining_quota)
         VALUES ($conflictId, 203, 302, DATE_ADD(CURDATE(), INTERVAL 10 DAY), 'MORNING', 1, 1);" | Out-Null
    $conflict = Source-010
    $conflictReported = (-not $conflict.Ok) -and ($conflict.Output -match 'ID_CONFLICT|MISSING')
    Check "ID 冲突显式报错" $conflictReported "exitOk=$($conflict.Ok); output=$($conflict.Output.Substring(0, [Math]::Min(160, $conflict.Output.Length)))"
    Sql "DELETE FROM base_schedule WHERE id=$conflictId;" | Out-Null

    # 5b. 双重冲突：预设 ID 被其它排班占用，同时自然键命中另一条记录，应识别为 ID_CONFLICT，两条行都保留
    $preset3 = Scalar "SELECT 60000 + TO_DAYS(CURDATE())*10 + 3;"
    $natRow3 = Scalar "SELECT 60000 + TO_DAYS(CURDATE())*10 + 98;"
    Sql "DELETE FROM base_schedule WHERE id=$preset3;" | Out-Null
    Sql "INSERT INTO base_schedule (id, doctor_id, department_id, visit_date, time_slot, quota, remaining_quota)
         VALUES ($preset3, 203, 302, DATE_ADD(CURDATE(), INTERVAL 10 DAY), 'MORNING', 1, 1);" | Out-Null
    Sql "INSERT INTO base_schedule (id, doctor_id, department_id, visit_date, time_slot, quota, remaining_quota)
         VALUES ($natRow3, 205, 303, CURDATE(), 'EVENING', 8, 4);" | Out-Null
    $dual = Source-010
    $dualConflict = (-not $dual.Ok) -and ($dual.Output -match 'ID_CONFLICT')
    $row3 = ScenarioRow $dual.Output 3
    $dualPresetKept = [int](Scalar "SELECT COUNT(*) FROM base_schedule WHERE id=$preset3 AND doctor_id=203;")
    $dualNatKept = [int](Scalar "SELECT COUNT(*) FROM base_schedule WHERE id=$natRow3 AND remaining_quota=4;")
    Check "ID 占用+自然键另一条 判双重冲突" $dualConflict "exitOk=$($dual.Ok)"
    Check "双重冲突：两条行均保留未被改动" ($dualPresetKept -eq 1 -and $dualNatKept -eq 1) "preset=$dualPresetKept nat=$dualNatKept"
    if ($null -ne $row3) {
        Check "双重冲突：自检标记 ID_CONFLICT" ($row3[12] -eq 'ID_CONFLICT') "state=$($row3[12])"
        Check "双重冲突：展示自然键真实行 ID" ($row3[2] -eq "$natRow3") "realId=$($row3[2]) expect=$natRow3"
    } else {
        Check "双重冲突：自检标记 ID_CONFLICT" $false "未解析到场景 3 行"
        Check "双重冲突：展示自然键真实行 ID" $false "未解析到场景 3 行"
    }
    Sql "DELETE FROM base_schedule WHERE id IN ($preset3, $natRow3);" | Out-Null

    # 5c. 自然键已存在：预占场景 2 的自然键（ID 与预设不同），自检须展示真实行 ID、余号与可约状态，跳过且不覆盖
    $placeholderId = Scalar "SELECT 60000 + TO_DAYS(CURDATE())*10 + 99;"
    Sql "DELETE FROM base_schedule WHERE doctor_id=202 AND visit_date=CURDATE() AND time_slot='AFTERNOON';" | Out-Null
    Sql "INSERT INTO base_schedule (id, doctor_id, department_id, visit_date, time_slot, quota, remaining_quota)
         VALUES ($placeholderId, 202, 301, CURDATE(), 'AFTERNOON', 3, 2);" | Out-Null
    $preExist = Source-010
    $row2 = ScenarioRow $preExist.Output 2
    $preExistState = if ($preExist.Ok -and $null -ne $row2) {
        [int](Scalar "SELECT COUNT(*) FROM base_schedule WHERE doctor_id=202 AND visit_date=CURDATE() AND time_slot='AFTERNOON' AND remaining_quota=2;")
    } else { 0 }
    Check "自然键已有行跳过且未覆盖" ($preExist.Ok -and $preExistState -eq 1) "preExist=$preExistState"
    if ($null -ne $row2) {
        Check "自然键已有行：自检展示真实排班 ID" ($row2[2] -eq "$placeholderId") "realId=$($row2[2]) expect=$placeholderId"
        Check "自然键已有行：真实余号未被覆盖" ($row2[11] -eq '2') "actualRemaining=$($row2[11])"
        Check "自然键已有行：状态按真实行判定" ($row2[13] -ne '-') "status=$($row2[13])"
        Check "自然键已有行：标记 PRE_EXISTING" ($row2[12] -eq 'PRE_EXISTING') "state=$($row2[12])"
    } else {
        Check "自然键已有行：自检展示真实排班 ID" $false "未解析到场景 2 行"
        Check "自然键已有行：真实余号未被覆盖" $false "未解析到场景 2 行"
        Check "自然键已有行：状态按真实行判定" $false "未解析到场景 2 行"
        Check "自然键已有行：标记 PRE_EXISTING" $false "未解析到场景 2 行"
    }

    $results | Format-Table -AutoSize
    $fail = ($results | Where-Object 结论 -eq 'FAIL').Count
    if ($fail -gt 0) { throw "010 验证有 $fail 项 FAIL" }
    Write-Host "010 临时库验证全部 PASS（临时库 $DB 已清理）"
}
finally {
    Drop-OwnDb
}
