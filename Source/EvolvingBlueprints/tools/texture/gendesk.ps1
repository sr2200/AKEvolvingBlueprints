# Generates the side and front textures of the drafting desk (16x16) from character maps.
# Colors match drafting_desk_top.png (dark oak frame, blueprint paper). Run with pwsh from Source/EvolvingBlueprints.
Add-Type -AssemblyName System.Drawing
$out = Join-Path $PSScriptRoot '../../src/main/resources/assets/ak_blueprints/textures/block'
$colors = @{
	'D' = '422B15'; 'M' = '54381C'; 'L' = '6B4A26'; 'S' = '2A1B0C'
	'B' = '264E96'; 'C' = '3E6CB6'; 'W' = 'D6E6FA'; 'G' = 'C8A060'; 'P' = 'E8DCC0'
}
$maps = @{
	'drafting_desk_side' = @(
		'DDDDDDDDDDDDDDDD',
		'MMMMMMMMMMMMMMMM',
		'DDDDDDDDDDDDDDDD',
		'DLMDSSSSSSSSDLMD',
		'DLMDSBBBBBBSDLMD',
		'DLMDSBWWCBBSDLMD',
		'DLMDSBWCWBBSDLMD',
		'DLMDSBBBBBBSDLMD',
		'DLMDDDDDDDDDDLMD',
		'DLMDSSSSSSSSDLMD',
		'DLMDSCBSCBSSDLMD',
		'DLMDSBBSBBSSDLMD',
		'DLMDMMMMMMMMDLMD',
		'DLMDSSSSSSSSDLMD',
		'DLMDSSSSSSSSDLMD',
		'DDDDSSSSSSSSDDDD')
	'drafting_desk_front' = @(
		'DDDDDDDDDDDDDDDD',
		'MMMMMMMMMMMMMMMM',
		'DDDDDDDDDDDDDDDD',
		'DLMDLLLLLLLLDLMD',
		'DLMDLMMMMMMLDLMD',
		'DLMDLMMGGMMLDLMD',
		'DLMDLLLLLLLLDLMD',
		'DLMDDDDDDDDDDLMD',
		'DLMDSSSSSSSSDLMD',
		'DLMDSCCCCCCSDLMD',
		'DLMDSBBBBBBSDLMD',
		'DLMDSPPPPPPSDLMD',
		'DLMDMMMMMMMMDLMD',
		'DLMDSSSSSSSSDLMD',
		'DLMDSSSSSSSSDLMD',
		'DDDDSSSSSSSSDDDD')
}
foreach ($name in $maps.Keys) {
	$rows = $maps[$name]
	$bmp = [System.Drawing.Bitmap]::new(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
	for ($y = 0; $y -lt 16; $y++) {
		if ($rows[$y].Length -ne 16) { throw "$name row $y is not 16 wide" }
		for ($x = 0; $x -lt 16; $x++) {
			$hex = $colors[[string]$rows[$y][$x]]
			$c = [System.Drawing.Color]::FromArgb(255, [Convert]::ToInt32($hex.Substring(0, 2), 16), [Convert]::ToInt32($hex.Substring(2, 2), 16), [Convert]::ToInt32($hex.Substring(4, 2), 16))
			$bmp.SetPixel($x, $y, $c)
		}
	}
	$path = Join-Path $out "$name.png"
	$bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
	$bmp.Dispose()
	Write-Output "wrote $path"
}
