# Run in a dedicated PowerShell window. Only the test backend receives the key.
param(
    [ValidateRange(1,65535)][int] $Port = 3306,
    [string] $User = 'root',
    [ValidateSet('deepseek-flash','deepseek-v4-pro')][string] $Model = 'deepseek-flash'
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
$previous = @{}
foreach ($name in 'RECORD_AI_API_KEY','RECORD_AI_MODEL','RECORD_AI_BASE_URL','T43_DEMO','T43_DEMO_AI','DB_URL','DB_USERNAME','DB_PASSWORD','JWT_SECRET','T43_WEB') {
    $previous[$name] = [Environment]::GetEnvironmentVariable($name,'Process')
}
function Read-DemoSecret([string] $prompt) {
    $secure = Read-Host $prompt -AsSecureString
    try { return [Net.NetworkCredential]::new('', $secure).Password }
    finally { $secure.Dispose() }
}
Push-Location $root
try {
    Set-Location frontend
    if (!(Test-Path node_modules)) { throw 'Run pnpm install --frozen-lockfile in frontend first.' }
    node src/modules/record/build-demo.mjs
    if ($LASTEXITCODE -ne 0) { throw 'Demo build failed.' }

    Set-Location ../backend
    Write-Host "DeepSeek ($Model) - fictional cases only. API calls may incur fees."
    $env:DB_USERNAME = $User
    $env:DB_URL = "jdbc:mysql://127.0.0.1:$Port/t43_demo?serverTimezone=Asia/Shanghai"
    $env:DB_PASSWORD = Read-DemoSecret "MySQL password for $User (t43_demo)"
    if ([string]::IsNullOrWhiteSpace($env:RECORD_AI_API_KEY)) {
        $env:RECORD_AI_API_KEY = Read-DemoSecret 'DeepSeek API Key'
    }
    if ([string]::IsNullOrWhiteSpace($env:RECORD_AI_API_KEY)) { throw 'DeepSeek API Key required.' }
    $env:RECORD_AI_BASE_URL = 'https://api.deepseek.com'
    $env:RECORD_AI_MODEL = $Model
    $env:T43_DEMO_AI = 'deepseek'
    $env:T43_WEB = '../frontend/dist-record'
    $env:T43_DEMO = 'true'
    $env:JWT_SECRET = [guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
    Write-Host 'After T4-3 demo ready, open http://127.0.0.1:18043/record-demo'
    .\mvnw.cmd '-Dtest=RecordDemoTest' test
    if ($LASTEXITCODE -ne 0) { throw 'Demo service failed.' }
} finally {
    Pop-Location
    foreach ($name in $previous.Keys) {
        [Environment]::SetEnvironmentVariable($name, $previous[$name], 'Process')
    }
}
