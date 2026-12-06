# Reads the words in pictures with the text recognition built into Windows 10 and 11
# (Windows.Media.Ocr), for PDF Chapter Combiner. Run with Windows PowerShell 5.1 (powershell.exe):
#   powershell -NoProfile -ExecutionPolicy Bypass -File windows-ocr.ps1 picture.png ...
# For each picture it prints one line of JSON, like the Mac's vision-ocr helper:
#   {"image": "path", "words": [{"text": "...", "x": 0.1, "y": 0.8, "width": 0.2, "height": 0.02}]}
# x, y, width and height are fractions of the picture, measured from its lower left corner.
# A picture it cannot read gives {"image": "path", "error": "..."}.
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding $false

Add-Type -AssemblyName System.Runtime.WindowsRuntime
$null = [Windows.Storage.StorageFile, Windows.Storage, ContentType = WindowsRuntime]
$null = [Windows.Storage.Streams.IRandomAccessStream, Windows.Storage.Streams, ContentType = WindowsRuntime]
$null = [Windows.Graphics.Imaging.BitmapDecoder, Windows.Graphics, ContentType = WindowsRuntime]
$null = [Windows.Graphics.Imaging.SoftwareBitmap, Windows.Graphics, ContentType = WindowsRuntime]
$null = [Windows.Media.Ocr.OcrEngine, Windows.Foundation, ContentType = WindowsRuntime]
$null = [Windows.Globalization.Language, Windows.Globalization, ContentType = WindowsRuntime]

# Windows' calls finish later ("async"); this waits for one and gives its result.
$asTask = [System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
  $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and
  $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'
} | Select-Object -First 1
function Wait-For($operation, [Type] $resultType) {
  $task = $asTask.MakeGenericMethod($resultType).Invoke($null, @($operation))
  $task.Wait() | Out-Null
  return $task.Result
}

function Write-Line($answer) {
  [Console]::Out.WriteLine(($answer | ConvertTo-Json -Compress -Depth 5))
}

$engine = [Windows.Media.Ocr.OcrEngine]::TryCreateFromUserProfileLanguages()
if ($null -eq $engine) {
  $engine = [Windows.Media.Ocr.OcrEngine]::TryCreateFromLanguage((New-Object Windows.Globalization.Language 'en-US'))
}

foreach ($path in $args) {
  if ($null -eq $engine) {
    Write-Line @{ image = $path; error = 'Windows has no text recognition language installed (Settings, Time and language, Language: add a language with its optical character recognition).' }
    continue
  }
  try {
    $file = Wait-For ([Windows.Storage.StorageFile]::GetFileFromPathAsync((Resolve-Path -LiteralPath $path).ProviderPath)) ([Windows.Storage.StorageFile])
    $stream = Wait-For ($file.OpenAsync([Windows.Storage.FileAccessMode]::Read)) ([Windows.Storage.Streams.IRandomAccessStream])
    try {
      $decoder = Wait-For ([Windows.Graphics.Imaging.BitmapDecoder]::CreateAsync($stream)) ([Windows.Graphics.Imaging.BitmapDecoder])
      $bitmap = Wait-For ($decoder.GetSoftwareBitmapAsync()) ([Windows.Graphics.Imaging.SoftwareBitmap])
      $width = [double] $bitmap.PixelWidth
      $height = [double] $bitmap.PixelHeight
      $result = Wait-For ($engine.RecognizeAsync($bitmap)) ([Windows.Media.Ocr.OcrResult])
    } finally {
      $stream.Dispose()
    }
    $words = New-Object System.Collections.ArrayList
    foreach ($line in $result.Lines) {
      foreach ($word in $line.Words) {
        $box = $word.BoundingRect
        $null = $words.Add([ordered] @{
          text = $word.Text
          x = $box.X / $width
          y = 1 - ($box.Y + $box.Height) / $height
          width = $box.Width / $width
          height = $box.Height / $height
        })
      }
    }
    Write-Line ([ordered] @{ image = $path; words = $words })
  } catch {
    Write-Line @{ image = $path; error = $_.Exception.Message }
  }
}
