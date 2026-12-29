# Takes one picture out of a film, for the preview of a wallpaper. Windows can do this itself, nothing has to be installed.
param([string]$Film, [string]$Picture)
Add-Type -AssemblyName PresentationCore, WindowsBase
$player = New-Object System.Windows.Media.MediaPlayer
$player.Volume = 0
$player.ScrubbingEnabled = $true
$player.Open([Uri]$Film)
$player.Pause()

# The player only works while the messages of Windows are handled
function Wait-Player([int]$Milliseconds) {
    $frame = New-Object System.Windows.Threading.DispatcherFrame
    $timer = New-Object System.Windows.Threading.DispatcherTimer
    $timer.Interval = [TimeSpan]::FromMilliseconds($Milliseconds)
    $timer.Add_Tick({ $timer.Stop(); $frame.Continue = $false }.GetNewClosure())
    $timer.Start()
    [System.Windows.Threading.Dispatcher]::PushFrame($frame)
}
for ($i = 0; $i -lt 40 -and $player.NaturalVideoWidth -eq 0; $i++) { Wait-Player 100 }
if ($player.NaturalVideoWidth -eq 0) { exit 1 }
$player.Position = [TimeSpan]::FromSeconds(1)
Wait-Player 700

$wide = 1280
$high = [int]($wide * $player.NaturalVideoHeight / $player.NaturalVideoWidth)
$drawing = New-Object System.Windows.Media.DrawingVisual
$canvas = $drawing.RenderOpen()
$canvas.DrawVideo($player, (New-Object System.Windows.Rect 0, 0, $wide, $high))
$canvas.Close()
$bitmap = New-Object System.Windows.Media.Imaging.RenderTargetBitmap $wide, $high, 96, 96, ([System.Windows.Media.PixelFormats]::Pbgra32)
$bitmap.Render($drawing)
$encoder = New-Object System.Windows.Media.Imaging.PngBitmapEncoder
$encoder.Frames.Add([System.Windows.Media.Imaging.BitmapFrame]::Create($bitmap))
$file = [IO.File]::Create($Picture)
$encoder.Save($file)
$file.Close()
$player.Close()
