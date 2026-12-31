# Asks for a file with the usual window of Windows, the one of Java looks very old. Prints the path, or "-" when nobody chose one.
param([string]$Title, [string]$Filter)
Add-Type -AssemblyName PresentationFramework
[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding $false

# Without a window of its own it would open behind the others
$owner = New-Object System.Windows.Window -Property @{
    WindowStyle = 'None'; AllowsTransparency = $true; Opacity = 0; ShowInTaskbar = $false; Topmost = $true
    Width = 1; Height = 1; WindowStartupLocation = 'CenterScreen'
    Icon = [System.Windows.Media.Imaging.BitmapFrame]::Create([Uri](Resolve-Path -LiteralPath "$PSScriptRoot/../app/src/main/res/drawable-nodpi/line_remote.png").Path)
}
$owner.Show()
[void]$owner.Activate()

$dialog = New-Object Microsoft.Win32.OpenFileDialog
$dialog.Title = $Title
$dialog.Filter = $Filter
if ($dialog.ShowDialog($owner)) { [Console]::Write($dialog.FileName) } else { [Console]::Write('-') }
$owner.Close()
