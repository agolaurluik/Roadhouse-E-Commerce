$ErrorActionPreference = "Stop"

$ScriptDir = if ($PSScriptRoot) { $PSScriptRoot } else { Split-Path -Parent $MyInvocation.MyCommand.Path }
$RootDir = Split-Path -Parent $ScriptDir
$CertDir = Join-Path $RootDir "certs"

$KeystorePassword = if ($env:TLS_KEYSTORE_PASSWORD) { $env:TLS_KEYSTORE_PASSWORD } else { "changeit" }
$DaysValid = if ($env:TLS_CERT_DAYS) { $env:TLS_CERT_DAYS } else { "3650" }

$CertFile = Join-Path $CertDir "localhost.crt"
$KeyFile = Join-Path $CertDir "localhost.key"
$Pkcs12File = Join-Path $CertDir "backend-keystore.p12"

New-Item -ItemType Directory -Force -Path $CertDir | Out-Null

if (-not (Get-Command openssl -ErrorAction SilentlyContinue)) {
    Write-Error "openssl is required but not installed."
    exit 1
}

Write-Host "Generating self-signed local TLS certificate in $CertDir..."

& openssl req `
    -x509 `
    -newkey rsa:2048 `
    -sha256 `
    -nodes `
    -days $DaysValid `
    -keyout $KeyFile `
    -out $CertFile `
    -subj "/CN=localhost" `
    -addext "subjectAltName=DNS:localhost,IP:127.0.0.1"

& openssl pkcs12 `
    -export `
    -in $CertFile `
    -inkey $KeyFile `
    -out $Pkcs12File `
    -name "localhost" `
    -passout "pass:$KeystorePassword"

# Restrict file visibility as much as is practical on Windows.
# This is not identical to chmod 600, but it is the closest simple equivalent.
try {
    icacls $KeyFile /inheritance:r /grant:r "$($env:USERNAME):(R,W)" | Out-Null
    icacls $Pkcs12File /inheritance:r /grant:r "$($env:USERNAME):(R,W)" | Out-Null
} catch {
    Write-Warning "Could not adjust file permissions with icacls."
}

Write-Host "Created:"
Write-Host "  - $CertFile"
Write-Host "  - $KeyFile"
Write-Host "  - $Pkcs12File"
Write-Host ""
Write-Host "Use TLS_KEYSTORE_PASSWORD=$KeystorePassword when starting backend with local-tls profile."