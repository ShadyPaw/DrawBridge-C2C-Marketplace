param(
    [string]$SourceRoot = (Join-Path (Split-Path -Parent $PSScriptRoot) 'demo-assets'),
    [string]$TargetRoot = (Join-Path (Split-Path -Parent $PSScriptRoot) 'uploads\demo')
)

$ErrorActionPreference = 'Stop'

$avatarSource = Join-Path $SourceRoot 'avatar'
$productSource = Join-Path $SourceRoot 'product'
$avatarTarget = Join-Path $TargetRoot 'avatar'
$productTarget = Join-Path $TargetRoot 'product'

New-Item -ItemType Directory -Path $avatarTarget -Force | Out-Null
New-Item -ItemType Directory -Path $productTarget -Force | Out-Null

Copy-Item -Path (Join-Path $avatarSource '*.svg') -Destination $avatarTarget -Force
Copy-Item -Path (Join-Path $productSource '*.svg') -Destination $productTarget -Force

Write-Host "Copied demo avatars to $avatarTarget"
Write-Host "Copied demo product images to $productTarget"
