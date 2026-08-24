[CmdletBinding()]
param(
    [switch] $NoBuild,
    [switch] $FollowLogs,
    [ValidateRange(30, 1800)]
    [int] $TimeoutSeconds = 300
)

Write-Warning '后端已改为本机独立运行。该兼容入口现在只启动 Redis、RabbitMQ 和 Elasticsearch。'
$arguments = @{
    NoBuild = $NoBuild
    FollowLogs = $FollowLogs
    TimeoutSeconds = $TimeoutSeconds
}
& (Join-Path $PSScriptRoot 'start-middleware.ps1') @arguments
