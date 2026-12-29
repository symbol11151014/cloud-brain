# 认证失效、权限隔离与越权访问验证
# 用法：pwsh -File .\认证与权限验证.ps1 [-Base http://127.0.0.1:18080] [-Secret <JWT_SECRET>]
# 前置：
#   1) 后端已启动（默认 18080），数据库已按 001-009 初始化；
#   2) base_encounter 中存在 patient_id=101 与 doctor_id=201 的 IN_PROGRESS 记录
#      （医生读取患者档案只认 IN_PROGRESS；只有 WAITING 时该用例会按设计返回 403）。
# 覆盖：口令错误/为空、无令牌、乱码令牌、篡改签名、篡改载荷、过期令牌、签发者不符、
#       患者间越权、医生读无关患者、角色隔离（患者令牌拿不到医生身份）、伪造提权令牌。

param(
    [string]$Base = "http://127.0.0.1:18080",
    [string]$Secret = "local-dev-only-secret-0123456789abcdef"
)

$ErrorActionPreference = "Continue"
$script:pass = 0
$script:fail = 0
$script:rows = @()

function Call-Api {
    param([string]$Method, [string]$Path, [string]$Token, $Body)
    $headers = @{}
    if ($Token) { $headers["Authorization"] = "Bearer $Token" }
    $params = @{
        Uri                = "$Base/api/v1$Path"
        Method             = $Method
        Headers            = $headers
        SkipHttpErrorCheck = $true
        TimeoutSec         = 15
    }
    if ($null -ne $Body) {
        $params["ContentType"] = "application/json"
        $params["Body"] = ($Body | ConvertTo-Json -Compress)
    }
    $resp = Invoke-WebRequest @params
    $json = $null
    try { $json = $resp.Content | ConvertFrom-Json } catch { }
    [pscustomobject]@{
        Status  = [int]$resp.StatusCode
        Code    = if ($json) { $json.code } else { $null }
        Message = if ($json) { $json.message } else { $resp.Content }
        Data    = if ($json) { $json.data } else { $null }
    }
}

function Check {
    param([string]$Name, [string]$Method, [string]$Path, [string]$Token, $Body,
          [int]$ExpectStatus, [int]$ExpectCode, [scriptblock]$Then)
    $r = Call-Api -Method $Method -Path $Path -Token $Token -Body $Body
    $ok = ($r.Status -eq $ExpectStatus) -and ($r.Code -eq $ExpectCode)
    $extra = ""
    if ($ok -and $Then) {
        try { $extra = & $Then $r } catch { $ok = $false; $extra = "断言异常：$($_.Exception.Message)" }
    }
    if ($ok) { $script:pass++ } else { $script:fail++ }
    $script:rows += [pscustomobject]@{
        结论 = if ($ok) { "PASS" } else { "FAIL" }
        用例 = $Name
        请求 = "$Method $Path"
        期望 = "$ExpectStatus / $ExpectCode"
        实际 = "$($r.Status) / $($r.Code)"
        附注 = if ($ok) { $extra } else { "message=$($r.Message) $extra" }
    }
    $script:last = $r
}

function Get-Last { $script:last }

# ---------- 自制令牌工具（HS256，仅用于构造非法/过期令牌做负向验证） ----------
function ConvertTo-B64Url([byte[]]$bytes) {
    [Convert]::ToBase64String($bytes).TrimEnd('=').Replace('+', '-').Replace('/', '_')
}
function New-Jwt {
    param([hashtable]$Claims, [string]$SignSecret = $Secret, [string]$Alg = "HS256")
    $header = @{ alg = $Alg; typ = "JWT" } | ConvertTo-Json -Compress
    $payload = $Claims | ConvertTo-Json -Compress
    $h = ConvertTo-B64Url ([Text.Encoding]::UTF8.GetBytes($header))
    $p = ConvertTo-B64Url ([Text.Encoding]::UTF8.GetBytes($payload))
    $unsigned = "$h.$p"
    $mac = [System.Security.Cryptography.HMACSHA256]::new([Text.Encoding]::UTF8.GetBytes($SignSecret))
    $sig = ConvertTo-B64Url ($mac.ComputeHash([Text.Encoding]::UTF8.GetBytes($unsigned)))
    "$unsigned.$sig"
}

Write-Host "目标：$Base`n"

# ---------- 1. 登录层面 ----------
Check "患者正确口令登录" "POST" "/auth/login" $null @{ username = "demo_patient"; password = "demo-only" } 200 0 {
    param($r) "role=$($r.Data.user.role) patientId=$($r.Data.user.patientId) expiresIn=$($r.Data.expiresIn)"
}
$patientToken = (Get-Last).Data.accessToken

Check "医生正确口令登录" "POST" "/auth/login" $null @{ username = "demo_doctor"; password = "demo-only" } 200 0 {
    param($r) "role=$($r.Data.user.role) doctorId=$($r.Data.user.doctorId)"
}
$doctorToken = (Get-Last).Data.accessToken

Check "另一患者登录（用于越权对比）" "POST" "/auth/login" $null @{ username = "other_patient"; password = "demo-only" } 200 0 {
    param($r) "patientId=$($r.Data.user.patientId)"
}
$otherToken = (Get-Last).Data.accessToken

Check "错误口令登录失败" "POST" "/auth/login" $null @{ username = "demo_patient"; password = "wrong-pass" } 401 20002
Check "空口令登录返回参数错误" "POST" "/auth/login" $null @{ username = "demo_patient"; password = "" } 400 10001
Check "不存在的账号登录失败" "POST" "/auth/login" $null @{ username = "no_such_user"; password = "demo-only" } 401 20002

# ---------- 2. 令牌失效的各种形态 ----------
Check "无令牌访问受保护接口" "GET" "/auth/me" $null $null 401 20001
Check "乱码令牌被拒" "GET" "/auth/me" "not-a-jwt" $null 401 20001

$tamperedSig = $patientToken.Substring(0, $patientToken.Length - 2) + $(if ($patientToken.EndsWith("AA")) { "BB" } else { "AA" })
Check "篡改签名的令牌被拒" "GET" "/auth/me" $tamperedSig $null 401 20001

$parts = $patientToken.Split(".")
$forgedPayload = ConvertTo-B64Url ([Text.Encoding]::UTF8.GetBytes((@{
    iss = "cloud-hospital"; sub = "1301"
    iat = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
    exp = [DateTimeOffset]::UtcNow.AddHours(1).ToUnixTimeSeconds()
    role = "DOCTOR"; did = "201"
} | ConvertTo-Json -Compress)))
Check "篡改载荷（患者令牌改成医生身份）被拒" "GET" "/auth/me" "$($parts[0]).$forgedPayload.$($parts[2])" $null 401 20001

$now = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
$expired = New-Jwt @{ iss = "cloud-hospital"; sub = "1301"; iat = ($now - 7200); exp = ($now - 3600); role = "DOCTOR"; did = "201" }
Check "过期令牌（签名正确但 exp 已过）被拒" "GET" "/auth/me" $expired $null 401 20001

$wrongIssuer = New-Jwt @{ iss = "evil-issuer"; sub = "1301"; iat = $now; exp = ($now + 3600); role = "DOCTOR"; did = "201" }
Check "签发者不符的令牌被拒" "GET" "/auth/me" $wrongIssuer $null 401 20001

$wrongKey = New-Jwt @{ iss = "cloud-hospital"; sub = "1301"; iat = $now; exp = ($now + 3600); role = "DOCTOR"; did = "201" } "another-secret-key-0123456789abcdef"
Check "用其它密钥伪造的令牌被拒" "GET" "/auth/me" $wrongKey $null 401 20001

$noRole = New-Jwt @{ iss = "cloud-hospital"; sub = "1301"; iat = $now; exp = ($now + 3600) }
Check "缺少 role 声明的令牌被拒" "GET" "/auth/me" $noRole $null 401 20001

# ---------- 3. 身份隔离 ----------
Check "患者读取本人档案" "GET" "/patients/101" $patientToken $null 200 0 {
    param($r) "name=$($r.Data.name)"
}
Check "患者读取他人档案（越权）" "GET" "/patients/102" $patientToken $null 403 20003
Check "另一患者读取 101 档案（越权）" "GET" "/patients/101" $otherToken $null 403 20003
Check "医生读取有接诊关系的患者" "GET" "/patients/101" $doctorToken $null 200 0 {
    param($r) "patientId=$($r.Data.patientId)"
}
Check "医生读取无关患者（越权）" "GET" "/patients/102" $doctorToken $null 403 20003
Check "患者令牌访问当前用户只返回患者身份" "GET" "/auth/me" $patientToken $null 200 0 {
    param($r)
    if ($r.Data.role -ne "PATIENT") { throw "role 应为 PATIENT，实际 $($r.Data.role)" }
    if ($r.Data.doctorId) { throw "患者令牌不应带 doctorId" }
    "role=PATIENT patientId=$($r.Data.patientId) doctorId=空"
}
Check "医生令牌访问当前用户只返回医生身份" "GET" "/auth/me" $doctorToken $null 200 0 {
    param($r)
    if ($r.Data.role -ne "DOCTOR") { throw "role 应为 DOCTOR，实际 $($r.Data.role)" }
    if ($r.Data.patientId) { throw "医生令牌不应带 patientId" }
    "role=DOCTOR doctorId=$($r.Data.doctorId) patientId=空"
}

$rows = $script:rows | Format-Table -Wrap -AutoSize | Out-String -Width 200
$rows
"通过 $($script:pass) 项，失败 $($script:fail) 项"
if ($script:fail -gt 0) { exit 1 }
