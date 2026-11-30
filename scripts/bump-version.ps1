param(
    [Parameter(Mandatory = $true)]
    [string]$Version
)

$ErrorActionPreference = 'Stop'

if ($Version -notmatch '^\d+\.\d+\.\d+$') {
    throw "版本号必须是 MAJOR.MINOR.PATCH，例如 1.1.0"
}

$parts = $Version.Split('.') | ForEach-Object { [int]$_ }
if ($parts[1] -gt 99 -or $parts[2] -gt 99) {
    throw "MINOR/PATCH 不能超过 99；请进位到更高位"
}

$versionCode = $parts[0] * 10000 + $parts[1] * 100 + $parts[2]
$buildFile = Join-Path $PSScriptRoot '..\app\build.gradle.kts'
$content = Get-Content -Path $buildFile -Raw

$updated = $content -replace 'versionCode = \d+', "versionCode = $versionCode"
$updated = $updated -replace 'versionName = "[^"]+"', "versionName = `"$Version`""

if ($updated -eq $content) {
    throw "未找到 versionCode/versionName，未修改任何文件"
}

Set-Content -Path $buildFile -Value $updated -Encoding utf8
Write-Output "已更新 app/build.gradle.kts：versionName=$Version versionCode=$versionCode"
Write-Output "别忘了同步更新 CHANGELOG.md 并打 tag v$Version"