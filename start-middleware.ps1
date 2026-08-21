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
$middlewareServices = @('redis', 'rabbitmq', 'elasticsearch')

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

function Get-ServiceHealth {
    param([Parameter(Mandatory = $true)][string] $ServiceName)

    $containerId = (& docker compose @composeArguments ps -q $ServiceName 2>$null | Select-Object -First 1)
    if ([string]::IsNullOrWhiteSpace($containerId)) {
        return 'missing'
    }
    $state = & docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' $containerId 2>$null
    if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($state)) {
        return 'unknown'
    }
    return $state.Trim()
}

function Wait-ForMiddlewares {
    $deadline = [DateTime]::UtcNow.AddSeconds($TimeoutSeconds)
    $lastNotice = [DateTime]::MinValue
    while ([DateTime]::UtcNow -lt $deadline) {
        $pendingServices = New-Object System.Collections.Generic.List[string]
        foreach ($serviceName in $middlewareServices) {
            $health = Get-ServiceHealth -ServiceName $serviceName
            if ($health -in @('exited', 'dead', 'unhealthy')) {
                throw "中间件 $serviceName 启动失败，当前状态：$health"
            }
            if ($health -notin @('healthy', 'running')) {
                $pendingServices.Add("$serviceName=$health")
            }
        }
        if ($pendingServices.Count -eq 0) {
            return
        }
        if (([DateTime]::UtcNow - $lastNotice).TotalSeconds -ge 10) {
            Write-Host "正在等待中间件就绪：$($pendingServices -join '，')" -ForegroundColor DarkGray
            $lastNotice = [DateTime]::UtcNow
        }
        Start-Sleep -Seconds 2
    }
    throw "等待中间件启动超时（$TimeoutSeconds 秒）"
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

    Write-Host '正在启动 Redis、RabbitMQ 和 Elasticsearch……' -ForegroundColor Cyan
    $upArguments = @('compose') + $composeArguments + @('up', '-d', '--remove-orphans')
    if (-not $NoBuild) {
        $upArguments += '--build'
    }
    $upArguments += $middlewareServices
    & docker @upArguments
    if ($LASTEXITCODE -ne 0) {
        throw 'Docker Compose 启动失败'
    }

    Wait-ForMiddlewares
    & docker compose @composeArguments ps
    Write-Host ''
    Write-Host '全部中间件已启动成功！' -ForegroundColor Green
    Write-Host 'Redis：             127.0.0.1:6379' -ForegroundColor Green
    Write-Host 'RabbitMQ：          127.0.0.1:5672' -ForegroundColor Green
    Write-Host 'RabbitMQ 管理页面： http://127.0.0.1:15672' -ForegroundColor Green
    Write-Host 'Elasticsearch：     http://127.0.0.1:9200' -ForegroundColor Green
    Write-Host '请在 IDE 中运行 RuoYiApplication 启动后端。' -ForegroundColor Yellow
    Write-Host '停止全部中间件：    docker compose down' -ForegroundColor DarkGray

    if ($FollowLogs) {
        & docker compose @composeArguments logs -f @middlewareServices
    }
}
catch {
    Write-Host "中间件启动失败：$($_.Exception.Message)" -ForegroundColor Red
    if ($dockerReady) {
        $previousPreference = $ErrorActionPreference
        $ErrorActionPreference = 'SilentlyContinue'
        & docker compose @composeArguments logs --tail 120 @middlewareServices 2>$null
        $ErrorActionPreference = $previousPreference
    }
    exit 1
}
finally {
    Pop-Location
}
