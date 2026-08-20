[CmdletBinding()]
param(
    [switch] $NoBuild,
    [switch] $FollowLogs,
    [ValidateRange(30, 1800)]
    [int] $TimeoutSeconds = 300
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$workspacePath = Split-Path -Parent $MyInvocation.MyCommand.Path
$composeArguments = @('-f', 'compose.yml')

function Get-DotEnvValue {
    param([Parameter(Mandatory = $true)][string] $Name)

    $envPath = Join-Path $workspacePath '.env'
    if (-not (Test-Path -LiteralPath $envPath)) {
        return $null
    }
    $line = Get-Content -LiteralPath $envPath |
        Where-Object { $_ -match "^\s*$([Regex]::Escape($Name))\s*=" } |
        Select-Object -Last 1
    if ($null -eq $line) {
        return $null
    }
    return ($line -split '=', 2)[1].Trim().Trim('"').Trim("'")
}

function Get-ProfileDatasourceDefaults {
    $profilePath = Join-Path $workspacePath 'ruoyi-admin/src/main/resources/application-prod.yml'
    if (-not (Test-Path -LiteralPath $profilePath)) {
        throw "未找到数据源配置文件：$profilePath"
    }
    $lines = Get-Content -LiteralPath $profilePath
    $url = ($lines | Where-Object { $_ -match '^\s+url:\s*\S+' } | Select-Object -First 1) -replace '^\s+url:\s*', ''
    $username = ($lines | Where-Object { $_ -match '^\s+username:\s*\S+' } | Select-Object -First 1) -replace '^\s+username:\s*', ''
    $password = ($lines | Where-Object { $_ -match '^\s+password:\s*\S+' } | Select-Object -First 1) -replace '^\s+password:\s*', ''
    if ([string]::IsNullOrWhiteSpace($url) -or [string]::IsNullOrWhiteSpace($username) -or
        [string]::IsNullOrWhiteSpace($password)) {
        throw 'application-prod.yml 中未找到可用的主数据源配置'
    }
    return @{
        MYSQL_URL = $url.Trim().Trim('"').Trim("'")
        MYSQL_USERNAME = $username.Trim().Trim('"').Trim("'")
        MYSQL_PASSWORD = $password.Trim().Trim('"').Trim("'")
    }
}

function Set-DatasourceEnvironment {
    $mysqlUrl = [Environment]::GetEnvironmentVariable('MYSQL_URL')
    $mysqlUsername = [Environment]::GetEnvironmentVariable('MYSQL_USERNAME')
    $mysqlPassword = [Environment]::GetEnvironmentVariable('MYSQL_PASSWORD')
    if ([string]::IsNullOrWhiteSpace($mysqlUrl)) {
        $mysqlUrl = Get-DotEnvValue -Name 'MYSQL_URL'
    }
    if ([string]::IsNullOrWhiteSpace($mysqlUsername)) {
        $mysqlUsername = Get-DotEnvValue -Name 'MYSQL_USERNAME'
    }
    if ([string]::IsNullOrWhiteSpace($mysqlPassword)) {
        $mysqlPassword = Get-DotEnvValue -Name 'MYSQL_PASSWORD'
    }
    $configured = -not [string]::IsNullOrWhiteSpace($mysqlUrl) -and
        -not [string]::IsNullOrWhiteSpace($mysqlUsername) -and
        -not [string]::IsNullOrWhiteSpace($mysqlPassword) -and
        $mysqlUsername -ne 'change_me' -and $mysqlPassword -ne 'change_me'

    if ($configured) {
        $env:MYSQL_URL = $mysqlUrl
        $env:MYSQL_USERNAME = $mysqlUsername
        $env:MYSQL_PASSWORD = $mysqlPassword
        Write-Host '正在使用环境变量或 .env 中的 MySQL 配置。' -ForegroundColor DarkGray
        return
    }

    $defaults = Get-ProfileDatasourceDefaults
    $env:MYSQL_URL = $defaults.MYSQL_URL
    $env:MYSQL_USERNAME = $defaults.MYSQL_USERNAME
    $env:MYSQL_PASSWORD = $defaults.MYSQL_PASSWORD
    Write-Host '未发现完整的 .env 配置，将使用 application-prod.yml 中的现有数据源。' -ForegroundColor Yellow
}

function Test-TcpPort {
    param(
        [Parameter(Mandatory = $true)][string] $HostName,
        [Parameter(Mandatory = $true)][int] $Port
    )

    $client = [System.Net.Sockets.TcpClient]::new()
    try {
        $result = $client.BeginConnect($HostName, $Port, $null, $null)
        if (-not $result.AsyncWaitHandle.WaitOne(1000)) {
            return $false
        }
        $client.EndConnect($result)
        return $true
    }
    catch {
        return $false
    }
    finally {
        $client.Dispose()
    }
}

function Test-DockerCommand {
    param([Parameter(Mandatory = $true)][string[]] $Arguments)

    $previousPreference = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'SilentlyContinue'
        & docker @Arguments *> $null
        return $LASTEXITCODE -eq 0
    }
    finally {
        $ErrorActionPreference = $previousPreference
    }
}

function Initialize-DockerDaemon {
    if (Test-DockerCommand -Arguments @('info')) {
        return
    }

    $programFilesPath = [Environment]::GetFolderPath([Environment+SpecialFolder]::ProgramFiles)
    $dockerDesktopPath = Join-Path $programFilesPath 'Docker/Docker/Docker Desktop.exe'
    if (-not (Test-Path -LiteralPath $dockerDesktopPath)) {
        throw 'Docker 服务未运行，并且未找到 Docker Desktop，请先安装 Docker Desktop'
    }

    Write-Host 'Docker Desktop 尚未运行，正在自动启动，请稍候……' -ForegroundColor Yellow
    Start-Process -FilePath $dockerDesktopPath -WindowStyle Hidden
    $dockerDeadline = [DateTime]::UtcNow.AddSeconds(120)
    while ([DateTime]::UtcNow -lt $dockerDeadline) {
        if (Test-DockerCommand -Arguments @('info')) {
            return
        }
        Start-Sleep -Seconds 3
    }
    throw 'Docker Desktop 在 120 秒内未能就绪，请检查 Docker Desktop 的运行状态'
}

function Wait-ForBackend {
    param([Parameter(Mandatory = $true)][int] $Port)

    $deadline = [DateTime]::UtcNow.AddSeconds($TimeoutSeconds)
    $lastNotice = [DateTime]::MinValue
    while ([DateTime]::UtcNow -lt $deadline) {
        if (Test-TcpPort -HostName '127.0.0.1' -Port $Port) {
            return
        }
        $exitedServices = & docker compose @composeArguments ps --status exited --services 2>$null
        if ($LASTEXITCODE -eq 0 -and $exitedServices -contains 'app') {
            throw '后端容器已退出，请查看下方日志定位原因'
        }
        if (([DateTime]::UtcNow - $lastNotice).TotalSeconds -ge 10) {
            Write-Host "正在等待后端端口 $Port 就绪……" -ForegroundColor DarkGray
            $lastNotice = [DateTime]::UtcNow
        }
        Start-Sleep -Seconds 2
    }
    throw "等待后端启动超时（$TimeoutSeconds 秒）"
}

$dockerReady = $false
Push-Location $workspacePath
try {
    if ($null -eq (Get-Command docker -ErrorAction SilentlyContinue)) {
        throw '未安装 Docker，请先安装 Docker Desktop'
    }
    Initialize-DockerDaemon
    $dockerReady = $true
    if (-not (Test-DockerCommand -Arguments @('compose', 'version'))) {
        throw '未安装 Docker Compose 插件，请检查 Docker Desktop 安装是否完整'
    }

    Set-DatasourceEnvironment
    $appPortValue = [Environment]::GetEnvironmentVariable('APP_PORT')
    if ([string]::IsNullOrWhiteSpace($appPortValue)) {
        $appPortValue = Get-DotEnvValue -Name 'APP_PORT'
    }
    $appPort = if ([string]::IsNullOrWhiteSpace($appPortValue)) { 11396 } else { [int] $appPortValue }

    Write-Host '正在启动 Redis、RabbitMQ、Elasticsearch 和后端应用……' -ForegroundColor Cyan
    $upArguments = @('compose') + $composeArguments + @('up', '-d')
    if (-not $NoBuild) {
        $upArguments += '--build'
    }
    & docker @upArguments
    if ($LASTEXITCODE -ne 0) {
        throw 'Docker Compose 启动失败'
    }

    Wait-ForBackend -Port $appPort
    & docker compose @composeArguments ps
    Write-Host ''
    Write-Host '完整后端已启动成功！' -ForegroundColor Green
    Write-Host "后端地址：          http://localhost:$appPort" -ForegroundColor Green
    Write-Host 'RabbitMQ 管理页面： http://127.0.0.1:15672' -ForegroundColor Green
    Write-Host 'Elasticsearch 地址：http://127.0.0.1:9200' -ForegroundColor Green
    Write-Host '停止全部服务：      docker compose down' -ForegroundColor DarkGray

    if ($FollowLogs) {
        & docker compose @composeArguments logs -f app
    }
}
catch {
    Write-Host "启动失败：$($_.Exception.Message)" -ForegroundColor Red
    if ($dockerReady) {
        $previousPreference = $ErrorActionPreference
        $ErrorActionPreference = 'SilentlyContinue'
        & docker compose @composeArguments logs --tail 120 app 2>$null
        $ErrorActionPreference = $previousPreference
    }
    exit 1
}
finally {
    Pop-Location
}
