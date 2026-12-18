# Sirve el APK debug por HTTP en la LAN para descargarlo con "Downloader by AFTVnews" en la TV.
$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent
$apk = Join-Path $root "app\build\outputs\apk\debug\app-debug.apk"
if (-not (Test-Path $apk)) {
    Write-Host "No existe el APK todavía. Compila primero:" -ForegroundColor Yellow
    Write-Host "  .\gradlew.bat :app:assembleDebug" -ForegroundColor Cyan
    exit 1
}
$port = 8000
$ip = (Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
    Where-Object { $_.IPAddress -notlike "127.*" -and $_.IPAddress -notlike "169.254.*" -and $_.PrefixOrigin -ne "WellKnown" } |
    Sort-Object InterfaceMetric | Select-Object -First 1).IPAddress
if (-not $ip) { $ip = "IP-DE-TU-PC" }
Write-Host ""
Write-Host " Lumo TV - APK disponible en tu red local" -ForegroundColor Green
Write-Host " -----------------------------------------------------------------"
Write-Host " En la TV abre Downloader y escribe:" -ForegroundColor White
Write-Host "   http://${ip}:${port}/app-debug.apk" -ForegroundColor Cyan
Write-Host " Archivo: $apk" -ForegroundColor DarkGray
Write-Host " Ctrl+C para detener el servidor" -ForegroundColor DarkGray
Write-Host " -----------------------------------------------------------------"
Write-Host ""
$listener = [System.Net.HttpListener]::new()
$listener.Prefixes.Add("http://+:$port/")
try { $listener.Start() } catch {
    $listener = [System.Net.HttpListener]::new()
    $listener.Prefixes.Add("http://${ip}:$port/")
    $listener.Start()
}
try {
    while ($listener.IsListening) {
        $ctx = $listener.GetContext()
        $path = $ctx.Request.Url.AbsolutePath
        if ($path -like "*app-debug.apk") {
            $bytes = [System.IO.File]::ReadAllBytes($apk)
            $ctx.Response.ContentType = "application/vnd.android.package-archive"
            $ctx.Response.AddHeader("Content-Disposition", 'attachment; filename="app-debug.apk"')
            $ctx.Response.ContentLength64 = $bytes.Length
            $ctx.Response.OutputStream.Write($bytes, 0, $bytes.Length)
            Write-Host "APK enviado a $($ctx.Request.RemoteEndPoint)" -ForegroundColor Green
        } else {
            $html = [System.Text.Encoding]::UTF8.GetBytes("<h2>Lumo TV</h2><p><a href='/app-debug.apk'>Descargar app-debug.apk</a></p>")
            $ctx.Response.ContentType = "text/html; charset=utf-8"
            $ctx.Response.OutputStream.Write($html, 0, $html.Length)
        }
        $ctx.Response.Close()
    }
} finally { $listener.Stop() }