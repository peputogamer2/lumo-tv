# Sirve los APK de Chanta IPTV por HTTP en la LAN (sin admin) para descargarlos con "Downloader by AFTVnews" en la TV.
$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent
$apks = [ordered]@{
    "app-release.apk" = Join-Path $root "app\build\outputs\apk\release\app-release.apk"
    "app-debug.apk"   = Join-Path $root "app\build\outputs\apk\debug\app-debug.apk"
}
$available = @($apks.Keys | Where-Object { Test-Path $apks[$_] })
if ($available.Count -eq 0) {
    Write-Host "No hay APK compilado todavia. Compila primero con .\scripts\build.ps1 o .\gradlew.bat :app:assembleRelease" -ForegroundColor Yellow
    exit 1
}
$port = 8000

function Get-LanIps {
    $ips = @()
    try {
        $routes = Get-NetRoute -DestinationPrefix "0.0.0.0/0" -ErrorAction SilentlyContinue | Sort-Object RouteMetric, InterfaceMetric
        foreach ($r in $routes) {
            $ip = Get-NetIPAddress -InterfaceIndex $r.InterfaceIndex -AddressFamily IPv4 -ErrorAction SilentlyContinue |
                Where-Object { $_.IPAddress -notlike "127.*" -and $_.IPAddress -notlike "169.254.*" } |
                Select-Object -First 1 -ExpandProperty IPAddress
            if ($ip -and ($ips -notcontains $ip)) { $ips += $ip }
        }
    } catch { }
    if ($ips.Count -eq 0) {
        $ips = @(Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
            Where-Object { $_.IPAddress -notlike "127.*" -and $_.IPAddress -notlike "169.254.*" -and $_.PrefixOrigin -ne "WellKnown" } |
            Select-Object -ExpandProperty IPAddress -Unique)
    }
    return $ips
}

$ips = Get-LanIps
$listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Any, $port)
try { $listener.Start() } catch {
    Write-Host "No se pudo abrir el puerto $port : $($_.Exception.Message)" -ForegroundColor Red
    Write-Host "Cierra el programa que lo este usando o edita la variable `$port en este script." -ForegroundColor Yellow
    exit 1
}
Write-Host ""
Write-Host " Chanta IPTV - APK disponible en tu red local" -ForegroundColor Green
Write-Host " -------------------------------------------------------------------------"
Write-Host " 1) En la TV abre Downloader by AFTVnews y escribe UNA de estas URLs:" -ForegroundColor White
if ($ips.Count -gt 0) {
    foreach ($ip in $ips) { Write-Host "      http://${ip}:${port}/$($available[0])" -ForegroundColor Cyan }
} else {
    Write-Host "      http://IP-DE-TU-PC:${port}/$($available[0])" -ForegroundColor Cyan
    Write-Host "      (no pude detectar la IP del PC; buscala con ipconfig)" -ForegroundColor DarkYellow
}
Write-Host " 2) Si Windows pregunta por el firewall, pulsa Permitir en redes privadas." -ForegroundColor White
Write-Host " Archivos servidos: $($available -join ', ')" -ForegroundColor DarkGray
Write-Host " Ctrl+C para detener el servidor" -ForegroundColor DarkGray
Write-Host " -------------------------------------------------------------------------"
Write-Host ""

function Send-Response($stream, [int]$code, [string]$status, [string]$type, [byte[]]$body, [string]$disposition) {
    $head = "HTTP/1.1 $code $status`r`nContent-Type: $type`r`nContent-Length: $($body.Length)`r`nConnection: close`r`nCache-Control: no-store`r`n"
    if ($disposition) { $head += "Content-Disposition: $disposition`r`n" }
    $head += "`r`n"
    $hb = [System.Text.Encoding]::ASCII.GetBytes($head)
    $stream.Write($hb, 0, $hb.Length)
    if ($body.Length -gt 0) { $stream.Write($body, 0, $body.Length) }
    $stream.Flush()
}

try {
    while ($true) {
        $client = $listener.AcceptTcpClient()
        try {
            $client.ReceiveTimeout = 5000
            $client.SendTimeout = 30000
            $stream = $client.GetStream()
            $reader = [System.IO.StreamReader]::new($stream, [System.Text.Encoding]::ASCII, $false, 1024, $true)
            $requestLine = $reader.ReadLine()
            while ($true) {
                $line = $reader.ReadLine()
                if ([string]::IsNullOrEmpty($line)) { break }
            }
            $parts = if ($requestLine) { $requestLine.Split(' ') } else { @("", "/") }
            $path = $parts[1].TrimStart('/').Split('?')[0]
            if ($path -eq "") { $path = $available[0] }
            if ($apks.Contains($path) -and (Test-Path $apks[$path])) {
                $file = $apks[$path]
                $bytes = [System.IO.File]::ReadAllBytes($file)
                Send-Response $stream 200 "OK" "application/vnd.android.package-archive" $bytes "attachment; filename=`"$path`""
                $remote = $client.Client.RemoteEndPoint
                Write-Host "[$(Get-Date -Format HH:mm:ss)] Enviado $path ($([math]::Round($bytes.Length/1MB,2)) MB) a $remote" -ForegroundColor Green
            } else {
                $links = ($available | ForEach-Object { "<li><a href='/$_'>$_</a></li>" }) -join ""
                $html = [System.Text.Encoding]::UTF8.GetBytes("<!doctype html><html><head><meta charset='utf-8'><title>Chanta IPTV</title></head><body style='font-family:sans-serif;background:#0A0C13;color:#F4F7FF;padding:24px'><h2 style='color:#26E6C3'>Chanta IPTV</h2><ul>$links</ul></body></html>")
                Send-Response $stream 200 "OK" "text/html; charset=utf-8" $html ""
            }
        } catch {
            Write-Host "[$(Get-Date -Format HH:mm:ss)] Error atendiendo conexion: $($_.Exception.Message)" -ForegroundColor DarkYellow
        } finally {
            try { $client.Close() } catch { }
        }
    }
} finally {
    $listener.Stop()
}