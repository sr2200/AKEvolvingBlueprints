# AK Evolving Blueprints：投稿ページのサムネイル（1280×720）を作る。
#   shots.bat が撮った Docs/release/Screenshot/auto/samples.png（見本の家の並び）を背景にし、
#   上に Mod の名前、下にひとこと説明と、机の画面（desk.png）を小さく重ねる。
#   版の数字は入れない（版が変わるたびに作り直さなくてよいように。2026-12-05 に決めた）。
#   できたもの：Docs/release/Screenshot/thumbnail.png
#   使い方（Source/EvolvingBlueprints で）：pwsh -File tools/thumbnail/thumbnail.ps1
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)   # Source/EvolvingBlueprints
$repo = Split-Path -Parent (Split-Path -Parent $root)           # リポジトリの一番上
$shots = Join-Path $repo 'Docs/release/Screenshot'
$bgPath = Join-Path $shots 'auto/samples.png'
$deskPath = Join-Path $shots 'auto/desk.png'
$outPath = Join-Path $shots 'thumbnail.png'
foreach ($p in @($bgPath, $deskPath)) {
    if (-not (Test-Path $p)) { throw "$p がありません。先に shots.bat を動かしてください" }
}

$W = 1280; $H = 720
$bmp = New-Object System.Drawing.Bitmap $W, $H
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = 'AntiAlias'
$g.InterpolationMode = 'HighQualityBicubic'
$g.TextRenderingHint = 'AntiAliasGridFit'

# 背景：見本の家の並び。家が大きく見えるように、真ん中を切り取る（16:9 のまま）
$bg = [System.Drawing.Image]::FromFile($bgPath)
$cropW = [int]($bg.Width * 0.76); $cropH = [int]($cropW * 9 / 16)
$cropX = [int](($bg.Width - $cropW) / 2); $cropY = [int]($bg.Height * 0.06)
$g.DrawImage($bg, (New-Object System.Drawing.Rectangle 0, 0, $W, $H), (New-Object System.Drawing.Rectangle $cropX, $cropY, $cropW, $cropH), 'Pixel')
$bg.Dispose()

# 下を暗くして、字を読みやすくする
$band = New-Object System.Drawing.Drawing2D.LinearGradientBrush (New-Object System.Drawing.Point 0, 430), (New-Object System.Drawing.Point 0, $H), ([System.Drawing.Color]::FromArgb(0, 10, 20, 40)), ([System.Drawing.Color]::FromArgb(215, 10, 20, 40))
$g.FillRectangle($band, 0, 430, $W, $H - 430)

# 字（影つき）
function Draw-Text([string]$text, [System.Drawing.Font]$font, [float]$x, [float]$y, [System.Drawing.Color]$color) {
    $shadow = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(170, 0, 0, 0))
    $g.DrawString($text, $font, $shadow, $x + 4, $y + 4)
    $g.DrawString($text, $font, (New-Object System.Drawing.SolidBrush $color), $x, $y)
}
$family = 'Yu Gothic UI'
if (-not ([System.Drawing.FontFamily]::Families | Where-Object { $_.Name -eq $family })) { $family = 'Meiryo' }
$titleFont = New-Object System.Drawing.Font $family, 64, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)
$subFont = New-Object System.Drawing.Font $family, 40, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)
$smallFont = New-Object System.Drawing.Font $family, 26, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)

$title = 'AK Evolving Blueprints'
$size = $g.MeasureString($title, $titleFont)
Draw-Text $title $titleFont (($W - $size.Width) / 2) 18 ([System.Drawing.Color]::White)

Draw-Text '選んで育てる、建物の設計図' $subFont 48 585 ([System.Drawing.Color]::White)
Draw-Text '案を選ぶたびに、家が育つ → 設計図にして建てる' $smallFont 52 645 ([System.Drawing.Color]::FromArgb(255, 200, 225, 255))

# 机の画面を右下に小さく（白い枠）
$desk = [System.Drawing.Image]::FromFile($deskPath)
$dw = 400; $dh = [int]($dw * $desk.Height / $desk.Width)
$dx = $W - $dw - 40; $dy = $H - $dh - 36
$g.FillRectangle((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(120, 0, 0, 0))), $dx + 6, $dy + 6, $dw, $dh)
$g.DrawImage($desk, $dx, $dy, $dw, $dh)
$g.DrawRectangle((New-Object System.Drawing.Pen ([System.Drawing.Color]::White), 4), $dx, $dy, $dw, $dh)
$desk.Dispose()

$g.Dispose()
$bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "サムネイル：$outPath"
