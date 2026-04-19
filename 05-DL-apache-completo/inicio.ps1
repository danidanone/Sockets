# =============================================================
# inicio.ps1 — Arranque completo del simulador DLApacheServer
# Práctica: Servidor Apache con Sockets Java
# Alumno: DL
# =============================================================
# Uso: Clic derecho → "Ejecutar con PowerShell"
#      O desde terminal admin: .\inicio.ps1
# =============================================================

# FIX: Continue en lugar de Stop para que keytool no corte el script
$ErrorActionPreference = "Continue"

function Write-Header($msg) { Write-Host "`n  $msg" -ForegroundColor Cyan }
function Write-Ok($msg)     { Write-Host "  [OK] $msg" -ForegroundColor Green }
function Write-Info($msg)   { Write-Host "  [..] $msg" -ForegroundColor Yellow }
function Write-Err($msg)    { Write-Host "  [!!] $msg" -ForegroundColor Red }

Clear-Host
Write-Host ""
Write-Host "  ╔══════════════════════════════════════════════╗" -ForegroundColor Cyan
Write-Host "  ║    DLApacheServer — Script de arranque       ║" -ForegroundColor Cyan
Write-Host "  ║    Alumno: DL                                ║" -ForegroundColor Cyan
Write-Host "  ╚══════════════════════════════════════════════╝" -ForegroundColor Cyan
Write-Host ""

# ── 1. Permisos de administrador ────────────────────────────
Write-Header "1/5  Comprobando permisos de administrador..."
$isAdmin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()
           ).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
if (-not $isAdmin) {
    Write-Info "Se necesitan permisos de admin. Relanzando elevado..."
    Start-Process powershell.exe `
        -ArgumentList "-NoProfile -ExecutionPolicy Bypass -File `"$PSCommandPath`"" `
        -Verb RunAs -Wait
    exit
}
Write-Ok "Ejecutando como administrador."

# ── Localizar archivos del proyecto ─────────────────────────
$scriptDir = Split-Path -Parent $PSCommandPath
$javaFile  = Get-ChildItem -Path $scriptDir -Filter "DLApacheServer.java" -Recurse -ErrorAction SilentlyContinue |
             Select-Object -First 1
if (-not $javaFile) {
    Write-Err "No se encontro DLApacheServer.java. Coloca inicio.ps1 junto al .java"
    Read-Host "`n  Pulsa ENTER para salir"; exit 1
}
$projectDir   = $javaFile.DirectoryName
$sslDir       = Join-Path $projectDir "ssl"
$keystorePath = Join-Path $sslDir "keystore.jks"
$keystorePass = "changeit"

# ── Buscar keytool en JDK conocidos ─────────────────────────
$keytoolCmd = $null
try { $keytoolCmd = (Get-Command keytool -ErrorAction Stop).Source } catch {}

if (-not $keytoolCmd) {
    $candidatos = @(
        "C:\Program Files\Java\jdk-25.0.2\bin\keytool.exe",
        "C:\Program Files\Java\jdk-25\bin\keytool.exe",
        "$env:JAVA_HOME\bin\keytool.exe"
    )
    foreach ($c in $candidatos) {
        if (Test-Path $c) { $keytoolCmd = $c; break }
    }
}

# ── 2. Entradas en el archivo hosts ─────────────────────────
Write-Header "2/5  Configurando C:\Windows\System32\drivers\etc\hosts..."
$hostsPath = "$env:SystemRoot\System32\drivers\etc\hosts"

$entries = @(
    "127.0.0.1`twww.sitio1.local",
    "127.0.0.1`tsitio1.local",
    "127.0.0.1`twww.sitio2.local",
    "127.0.0.1`tsitio2.local"
)

$hostsContent = Get-Content $hostsPath -Raw -ErrorAction SilentlyContinue
$toAdd = @()

foreach ($entry in $entries) {
    $hostname = ($entry -split "`t")[1]
    $pattern  = "(?m)^\s*127\.0\.0\.1\s+$([regex]::Escape($hostname))\s*$"
    if ($hostsContent -match $pattern) {
        Write-Ok "Ya existe : $hostname"
    } else {
        $toAdd += $entry
        Write-Info "Pendiente : $hostname"
    }
}

if ($toAdd.Count -gt 0) {
    $current = (Get-Content $hostsPath -ErrorAction SilentlyContinue)
    $newContent = $current + $toAdd
    Set-Content -Path $hostsPath -Value $newContent -Encoding UTF8
    foreach ($entry in $toAdd) {
        $hostname = ($entry -split "`t")[1]
        Write-Ok "Anadido   : 127.0.0.1  $hostname"
    }
}

# ── 3. Generar certificado SSL con keytool ──────────────────
Write-Header "3/5  Certificado SSL (keytool)..."

if (-not $keytoolCmd) {
    Write-Info "keytool no encontrado. El servidor arrancara sin HTTPS."
    Write-Info "Instala el JDK y asegurate de que esta en el PATH."
} elseif (Test-Path $keystorePath) {
    Write-Ok "Keystore ya existe: $keystorePath"
} else {
    New-Item -ItemType Directory -Force -Path $sslDir | Out-Null
    Write-Info "Generando keystore JKS (RSA 2048, TLSv1.2/1.3, 365 dias)..."

    # FIX: 2>&1 captura stderr para que PowerShell no lo trate como error fatal
    $result = & "$keytoolCmd" -genkeypair -alias sitio1 `
        -keyalg RSA -keysize 2048 -validity 365 `
        -keystore "$keystorePath" `
        -storepass $keystorePass -keypass $keystorePass `
        -dname "CN=www.sitio1.local, O=Practica DAW-ASIX, L=Barcelona, C=ES" 2>&1

    # Comprobamos si el fichero se creó, no el exit code
    if (Test-Path $keystorePath) {
        Write-Ok "Keystore generado correctamente: $keystorePath"
    } else {
        Write-Err "Error generando keystore. Continuando sin HTTPS..."
    }
}

# ── 4. Compilar DLApacheServer.java ─────────────────────────
Write-Header "4/5  Compilando DLApacheServer.java..."
Push-Location $projectDir

try { $null = Get-Command javac -ErrorAction Stop } catch {
    Write-Err "javac no encontrado. Instala el JDK y asegurate de que esta en el PATH."
    Read-Host "`n  Pulsa ENTER para salir"; Pop-Location; exit 1
}

$binDir = Join-Path $projectDir "bin"
New-Item -ItemType Directory -Force -Path $binDir | Out-Null

$compileOutput = & javac -d bin DLApacheServer.java 2>&1
if ($LASTEXITCODE -ne 0) {
    Write-Err "Error de compilacion:"
    Write-Host ($compileOutput | Out-String) -ForegroundColor Red
    Read-Host "`n  Pulsa ENTER para salir"; Pop-Location; exit 1
}
Write-Ok "Compilacion exitosa. (.class guardados en bin/)"

# ── 5. Arrancar el servidor ─────────────────────────────────
Write-Header "5/5  Arrancando DLApacheServer..."

$confFile = Get-ChildItem -Path $scriptDir -Filter "DLhttpd.conf" -Recurse -ErrorAction SilentlyContinue |
            Select-Object -First 1

Write-Host ""
Write-Host "  ┌──────────────────────────────────────────────────┐" -ForegroundColor White
Write-Host "  │  Sitios disponibles:                             │" -ForegroundColor White
Write-Host "  │  http://www.sitio1.local:8080                    │" -ForegroundColor Green
Write-Host "  │  http://www.sitio2.local:8080                    │" -ForegroundColor Green
Write-Host "  │  https://www.sitio1.local:8443  (cert autofirm.) │" -ForegroundColor Green
Write-Host "  │                                                   │" -ForegroundColor White
Write-Host "  │  En Chrome: acepta el aviso de cert autofirmado  │" -ForegroundColor Yellow
Write-Host "  │  Pulsa Ctrl+C para detener el servidor            │" -ForegroundColor Yellow
Write-Host "  └──────────────────────────────────────────────────┘" -ForegroundColor White
Write-Host ""

if ($confFile) {
    & java -cp bin DLApacheServer $confFile.FullName
} else {
    & java -cp bin DLApacheServer
}

Pop-Location
Write-Host ""
Read-Host "  Servidor detenido. Pulsa ENTER para cerrar"