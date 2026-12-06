# Reads the words in pictures with the text recognition built into Windows 10 and 11
# (Windows.Media.Ocr), for PDF Chapter Combiner. Run with Windows PowerShell 5.1 (powershell.exe):
#   powershell -NoProfile -ExecutionPolicy Bypass -File windows-ocr.ps1 picture.png ...
# For each picture it prints one line of JSON, like the Mac's vision-ocr helper:
#   {"image": "path", "words": [{"text": "...", "x": 0.1, "y": 0.8, "width": 0.2, "height": 0.02}]}
# x, y, width and height are fractions of the picture, measured from its lower left corner.
# Windows reads only text that is upright, so a picture that gives little text is also read
# turned a quarter, three quarters and half way round, and the turn that gives the most letters
# is kept (its word boxes put back on the picture as it is).
# A picture it cannot read gives {"image": "path", "error": "..."}.
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding $false

Add-Type -AssemblyName System.Runtime.WindowsRuntime
$null = [Windows.Storage.StorageFile, Windows.Storage, ContentType = WindowsRuntime]
$null = [Windows.Storage.Streams.IRandomAccessStream, Windows.Storage.Streams, ContentType = WindowsRuntime]
$null = [Windows.Graphics.Imaging.BitmapDecoder, Windows.Graphics, ContentType = WindowsRuntime]
$null = [Windows.Graphics.Imaging.SoftwareBitmap, Windows.Graphics, ContentType = WindowsRuntime]
$null = [Windows.Graphics.Imaging.BitmapTransform, Windows.Graphics, ContentType = WindowsRuntime]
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

# Fewer letters than this read upright, and the other turns are tried as well.
$enoughLetters = 40

# The words read with the picture turned clockwise by $turn degrees, placed on the picture as it
# is, with how many letters they hold.
function Read-Turned($decoder, [int] $turn) {
  $transform = New-Object Windows.Graphics.Imaging.BitmapTransform
  $transform.Rotation = @{
    0 = [Windows.Graphics.Imaging.BitmapRotation]::None
    90 = [Windows.Graphics.Imaging.BitmapRotation]::Clockwise90Degrees
    180 = [Windows.Graphics.Imaging.BitmapRotation]::Clockwise180Degrees
    270 = [Windows.Graphics.Imaging.BitmapRotation]::Clockwise270Degrees
  }[$turn]
  $bitmap = Wait-For ($decoder.GetSoftwareBitmapAsync(
      [Windows.Graphics.Imaging.BitmapPixelFormat]::Bgra8,
      [Windows.Graphics.Imaging.BitmapAlphaMode]::Premultiplied,
      $transform,
      [Windows.Graphics.Imaging.ExifOrientationMode]::IgnoreExifOrientation,
      [Windows.Graphics.Imaging.ColorManagementMode]::DoNotColorManage)) ([Windows.Graphics.Imaging.SoftwareBitmap])
  $result = Wait-For ($engine.RecognizeAsync($bitmap)) ([Windows.Media.Ocr.OcrResult])
  $width = [double] $decoder.PixelWidth
  $height = [double] $decoder.PixelHeight
  $words = New-Object System.Collections.ArrayList
  $letters = 0
  foreach ($line in $result.Lines) {
    foreach ($word in $line.Words) {
      $box = $word.BoundingRect
      # The box on the turned picture, put back on the picture as it is (from its top left).
      switch ($turn) {
        0 { $left = $box.X; $top = $box.Y; $across = $box.Width; $down = $box.Height }
        90 { $left = $box.Y; $top = $height - $box.X - $box.Width; $across = $box.Height; $down = $box.Width }
        180 { $left = $width - $box.X - $box.Width; $top = $height - $box.Y - $box.Height; $across = $box.Width; $down = $box.Height }
        270 { $left = $width - $box.Y - $box.Height; $top = $box.X; $across = $box.Height; $down = $box.Width }
      }
      $letters += ($word.Text -replace '[^\p{L}\p{N}]', '').Length
      $null = $words.Add([ordered] @{
        text = $word.Text
        x = $left / $width
        y = 1 - ($top + $down) / $height
        width = $across / $width
        height = $down / $height
      })
    }
  }
  return @{ words = $words; letters = $letters }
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
      $best = Read-Turned $decoder 0
      if ($best.letters -lt $enoughLetters) {
        foreach ($turn in 90, 270, 180) {
          $turned = Read-Turned $decoder $turn
          if ($turned.letters -gt $best.letters) {
            $best = $turned
          }
        }
      }
    } finally {
      $stream.Dispose()
    }
    $words = $best.words
    Write-Line ([ordered] @{ image = $path; words = $words })
  } catch {
    Write-Line @{ image = $path; error = $_.Exception.Message }
  }
}
