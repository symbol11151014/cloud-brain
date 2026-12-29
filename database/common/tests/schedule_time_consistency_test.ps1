# 排班时间 · 服务器时区 · 剩余号源 一致性检查
# 用法：pwsh -File .\时区与号源一致性.ps1 [-Base http://127.0.0.1:18080] [-Port 33306]
# 前置：后端已启动（默认 18080），数据库已按 001-009 初始化（33306 / cloud_hospital）。
# 校验点：
#   1) MySQL 时区、时钟、CURDATE() 与操作系统本地日期一致（统一 Asia/Shanghai 口径）；
#   2) 应用下发令牌的 iat/exp 与服务器时钟偏差在容差内（exp-iat 必须 3600）；
#   3) 排班日期窗口落在 CURDATE()..CURDATE()+7，无历史日期、无越界排班、余号不越界；
#   4) 查询端返回的每个 scheduleId 的余号、日期、时段、医生与数据库逐一一致；
#   5) 已过截止时间的排班对查询端不可见（MORNING 11:30 / AFTERNOON 16:30 / EVENING 20:30），
#      未过截止的（含满号、仅剩 1 号）必须可见。

param(
    [string]$Base = "http://127.0.0.1:18080",
    [int]$Port = 33306,
    [string]$Mysql = "D:\Program Files\MySQL\mysql-8.0.26-winx64\bin\mysql.exe",
    [string]$Database = "cloud_hospital"
)

$script:pass = 0
$script:fail = 0
$script:rows = @()

function Invoke-Sql {
    param([string]$Sql)
    $raw = & $Mysql --protocol=tcp --host=127.0.0.1 --port=$Port --user=root --database=$Database --batch --raw --skip-column-names --execute="$Sql" 2>&1
    if ($LASTEXITCODE -ne 0) { throw "SQL 执行失败：$($raw -join ' ') | SQL=$Sql" }
    @($raw | Where-Object { $null -ne $_ -and "$_".Trim() -ne "" })
}

function Check {
    param([string]$Name, [string]$Expect, [string]$Actual, [bool]$Ok, [string]$Note = "")
    if ($Ok) { $script:pass++ } else { $script:fail++ }
    $script:rows += [pscustomobject]@{
        结论   = if ($Ok) { "PASS" } else { "FAIL" }
        检查项 = $Name
        期望   = $Expect
        实际   = $Actual
        备注   = $Note
    }
}

Write-Host "目标：$Base"

# ---------- 1. 时区与日期口径 ----------
$osNow = Get-Date
$tzLine = @(Invoke-Sql "SELECT @@global.time_zone, @@session.time_zone, NOW(), CURDATE(), DATE_ADD(CURDATE(), INTERVAL 7 DAY);")[0]
$tzParts = $tzLine -split "`t"
$globalTz = $tzParts[0]
$sessionTz = $tzParts[1]
$dbNow = [datetime]$tzParts[2]
$dbToday = [datetime]$tzParts[3]
$dbLast = [datetime]$tzParts[4]

Check "MySQL 全局时区" "SYSTEM 或 Asia/Shanghai" $globalTz ($globalTz -match 'SYSTEM|Asia|CST|\+08:00')
Check "MySQL 会话时区" "SYSTEM 或 Asia/Shanghai" $sessionTz ($sessionTz -match 'SYSTEM|Asia|CST|\+08:00')
Check "数据库当前日期 = 操作系统本地日期" $osNow.ToString('yyyy-MM-dd') $dbToday.ToString('yyyy-MM-dd') ($dbToday.Date -eq $osNow.Date)
$skew = [Math]::Abs((New-TimeSpan -Start $osNow -End $dbNow).TotalSeconds)
Check "数据库时钟与本机偏差" "<= 120 秒" ("{0:N0} 秒" -f $skew) ($skew -le 120) "db NOW()=$dbNow"
Check "7 天窗口右端点" ($osNow.Date.AddDays(7).ToString('yyyy-MM-dd')) $dbLast.ToString('yyyy-MM-dd') ($dbLast.Date -eq $osNow.Date.AddDays(7))

# ---------- 2. 应用时钟（用令牌时间戳推断） ----------
$login = Invoke-RestMethod -Uri "$Base/api/v1/auth/login" -Method POST -ContentType "application/json" -Body (@{ username = "demo_patient"; password = "demo-only" } | ConvertTo-Json -Compress) -TimeoutSec 15
$token = $login.data.accessToken
$payloadB64 = $token.Split(".")[1]
$pad = $payloadB64.Length % 4
if ($pad -gt 0) { $payloadB64 += ("=" * (4 - $pad)) }
$payload = ([Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($payloadB64.Replace('-', '+').Replace('_', '/'))) | ConvertFrom-Json)
$ttl = [int]$payload.exp - [int]$payload.iat
$iatTime = [DateTimeOffset]::FromUnixTimeSeconds([int]$payload.iat).LocalDateTime
$iatSkew = [Math]::Abs((New-TimeSpan -Start $osNow -End $iatTime).TotalSeconds)
Check "令牌有效期 exp-iat" "3600 秒" "$ttl 秒" ($ttl -eq 3600)
Check "令牌签发时间与服务器时钟偏差" "<= 120 秒" ("{0:N0} 秒" -f $iatSkew) ($iatSkew -le 120) "iat=$iatTime"
Check "令牌 iss" "cloud-hospital" "$($payload.iss)" ($payload.iss -eq "cloud-hospital")

# ---------- 3. 排班日期窗口与数据合法性 ----------
$histCount = [int](@(Invoke-Sql "SELECT COUNT(*) FROM base_schedule WHERE visit_date < CURDATE();")[0])
Check "无历史日期排班" "0 条" "$histCount 条" ($histCount -eq 0)

$outCount = [int](@(Invoke-Sql "SELECT COUNT(*) FROM base_schedule WHERE visit_date > DATE_ADD(CURDATE(), INTERVAL 7 DAY);")[0])
Check "无超出 7 天窗口的排班" "0 条" "$outCount 条" ($outCount -eq 0)

$badQuota = [int](@(Invoke-Sql "SELECT COUNT(*) FROM base_schedule WHERE remaining_quota < 0 OR remaining_quota > quota;")[0])
Check "余号均在 [0, quota] 区间内" "0 条越界" "$badQuota 条" ($badQuota -eq 0)

# ---------- 4. 查询端与数据库逐条对齐 ----------
$ruleDeadline = @{ MORNING = "11:30"; AFTERNOON = "16:30"; EVENING = "20:30" }

$scheduleRows = @(Invoke-Sql "SELECT id, doctor_id, department_id, DATE_FORMAT(visit_date,'%Y-%m-%d'), time_slot, remaining_quota, quota FROM base_schedule ORDER BY id;")
$schedules = foreach ($line in $scheduleRows) {
    $f = $line -split "`t"
    [pscustomobject]@{
        Id         = [int]$f[0]
        DoctorId   = [int]$f[1]
        DeptId     = [int]$f[2]
        Date       = $f[3]
        Slot       = $f[4]
        Remaining  = [int]$f[5]
        Total      = [int]$f[6]
    }
}

function Test-Expired {
    param([pscustomobject]$s, [datetime]$now)
    $d = [datetime]::ParseExact($s.Date, "yyyy-MM-dd", $null)
    if ($d.Date -lt $now.Date) { return $true }
    if ($d.Date -gt $now.Date) { return $false }
    if (-not $ruleDeadline.ContainsKey($s.Slot)) { return $true }
    $deadline = [datetime]::ParseExact(($s.Date + " " + $ruleDeadline[$s.Slot]), "yyyy-MM-dd HH:mm", $null)
    return ($now -ge $deadline)
}

$mismatch = @()
$missing = @()
$extra = @()
$apiTotal = 0
$deptDates = $schedules | Group-Object -Property @{ Expression = { "$($_.DeptId)|$($_.Date)" } }
foreach ($g in $deptDates) {
    $parts = $g.Name -split '\|'
    $deptId = $parts[0]
    $date = $parts[1]
    $url = "$Base/api/v1/schedules?visitDate=$date&departmentId=$deptId&pageNum=1&pageSize=100"
    $resp = Invoke-WebRequest -Uri $url -Headers @{ Authorization = "Bearer $token" } -SkipHttpErrorCheck -TimeoutSec 15
    $json = $resp.Content | ConvertFrom-Json
    if ([int]$resp.StatusCode -ne 200 -or [int]$json.code -ne 0) {
        $mismatch += "dept=$deptId date=$date 接口异常 status=$($resp.StatusCode) code=$($json.code)"
        continue
    }
    $apiRecs = @($json.data.records)
    $apiTotal += $apiRecs.Count
    $expected = @($g.Group | Where-Object { -not (Test-Expired -s $_ -now $osNow) })
    $expIds = @($expected | ForEach-Object { $_.Id })
    $apiIds = @($apiRecs | ForEach-Object { [int]$_.scheduleId })

    foreach ($e in $expected) {
        if ($expIds -notcontains $e.Id) { continue }
        $rec = $apiRecs | Where-Object { [int]$_.scheduleId -eq $e.Id } | Select-Object -First 1
        if ($null -eq $rec) {
            $missing += "scheduleId=$($e.Id) dept=$($e.DeptId) date=$($e.Date) slot=$($e.Slot) 未过期但接口未返回"
            continue
        }
        if ([int]$rec.remainingQuota -ne $e.Remaining) { $mismatch += "scheduleId=$($e.Id) 余号 库=$($e.Remaining) 接口=$($rec.remainingQuota)" }
        if ("$($rec.visitDate)" -ne $e.Date) { $mismatch += "scheduleId=$($e.Id) 日期 库=$($e.Date) 接口=$($rec.visitDate)" }
        if ("$($rec.timeSlot)" -ne $e.Slot) { $mismatch += "scheduleId=$($e.Id) 时段 库=$($e.Slot) 接口=$($rec.timeSlot)" }
        if ([int]$rec.doctorId -ne $e.DoctorId) { $mismatch += "scheduleId=$($e.Id) 医生 库=$($e.DoctorId) 接口=$($rec.doctorId)" }
    }
    foreach ($id in $apiIds) {
        $row = $schedules | Where-Object { $_.Id -eq $id } | Select-Object -First 1
        $expired = $true
        if ($row) { $expired = Test-Expired -s $row -now $osNow }
        if ($expired) { $extra += "scheduleId=$id date=$($row.Date) slot=$($row.Slot) 已过截止仍被接口返回" }
    }
}

Check "查询端余号/日期/时段/医生与数据库一致" "0 处不一致" "$($mismatch.Count) 处" ($mismatch.Count -eq 0) (($mismatch | Select-Object -First 3) -join '；')
Check "未过截止的排班查询端全部可见" "0 条缺失" "$($missing.Count) 条" ($missing.Count -eq 0) (($missing | Select-Object -First 3) -join '；')
Check "已过截止的排班查询端不可见" "0 条泄漏" "$($extra.Count) 条" ($extra.Count -eq 0) (($extra | Select-Object -First 3) -join '；')

# ---------- 5. 关键演示场景：满号 / 仅剩 1 号 ----------
$visibleRows = @($schedules | Where-Object { -not (Test-Expired -s $_ -now $osNow) })
$fullRows = @($visibleRows | Where-Object { $_.Remaining -eq 0 })
$oneRows = @($visibleRows | Where-Object { $_.Remaining -eq 1 })
Check "存在未过期的满号排班" ">= 1 条" "$($fullRows.Count) 条" ($fullRows.Count -ge 1) (($fullRows.Id) -join ',')
Check "存在未过期的仅剩 1 号排班" ">= 1 条" "$($oneRows.Count) 条" ($oneRows.Count -ge 1) (($oneRows.Id) -join ',')

$expiredCount = $schedules.Count - $visibleRows.Count
Write-Host ("-" * 60)
$script:rows | Format-Table -Wrap -AutoSize | Out-String -Width 200
"排班总数 $($schedules.Count) 条；未过期可见 $($visibleRows.Count) 条；接口返回 $apiTotal 条；已过截止 $expiredCount 条（当前 $($osNow.ToString('yyyy-MM-dd HH:mm:ss'))）"
"通过 $($script:pass) 项，失败 $($script:fail) 项"
if ($script:fail -gt 0) { exit 1 }
