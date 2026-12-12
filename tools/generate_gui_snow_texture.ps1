# Generates assets/snowfall/textures/gui/snow_cap.png.
#
# The snow cap is original Snowfall UI art built from a flat white and pale-blue snow palette. It is a 32x8
# horizontally tileable strip: opaque snow on top, a ragged lower edge with a soft blue shadow, and transparency
# below. The game stretches it vertically to the cap height of each UI element and tiles it horizontally.
#
# Run from the repository root:
#   powershell -ExecutionPolicy Bypass -File tools/generate_gui_snow_texture.ps1

Add-Type -AssemblyName System.Drawing

$root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$output = Join-Path $root 'src/main/resources/assets/snowfall/textures/gui/snow_cap.png'
$directory = Split-Path -Parent $output
New-Item -ItemType Directory -Force -Path $directory | Out-Null

$width = 32
$height = 8
$bitmap = New-Object System.Drawing.Bitmap($width, $height)

for ($x = 0; $x -lt $width; $x++) {
    $angle = 2.0 * [Math]::PI * $x / $width
    $profile = 5.0 + 1.15 * [Math]::Sin($angle) + 0.85 * [Math]::Sin(3.0 * $angle + 0.9)
    $snowHeight = [int][Math]::Round($profile)
    if ($snowHeight -lt 3) { $snowHeight = 3 }
    if ($snowHeight -gt 7) { $snowHeight = 7 }

    for ($y = 0; $y -lt $height; $y++) {
        $color = [System.Drawing.Color]::FromArgb(0, 255, 255, 255)
        if ($y -lt $snowHeight) {
            if ($y -eq 0) {
                $color = [System.Drawing.Color]::FromArgb(255, 247, 251, 255)
            } elseif ($y -eq $snowHeight - 1) {
                $color = [System.Drawing.Color]::FromArgb(255, 216, 234, 248)
            } else {
                $color = [System.Drawing.Color]::FromArgb(255, 234, 244, 253)
            }
            if ((($x * 17 + $y * 31) % 41) -eq 0) {
                $color = [System.Drawing.Color]::FromArgb(255, 255, 255, 255)
            }
        } elseif ($y -eq $snowHeight) {
            $color = [System.Drawing.Color]::FromArgb(190, 191, 217, 238)
        } elseif ($y -eq $snowHeight + 1 -and $snowHeight -lt 6) {
            $color = [System.Drawing.Color]::FromArgb(90, 191, 217, 238)
        }
        $bitmap.SetPixel($x, $y, $color)
    }
}

$bitmap.Save($output, [System.Drawing.Imaging.ImageFormat]::Png)
$bitmap.Dispose()
Write-Output "Wrote $output"
