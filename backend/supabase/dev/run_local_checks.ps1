<#
.SYNOPSIS
    Aplica migraciones, seed y pruebas de MiKarga sobre un PostgreSQL local.

.DESCRIPTION
    Alternativa reproducible cuando Docker no esta disponible y, por tanto,
    `supabase start` / `supabase db reset` no pueden ejecutarse. Crea una base
    de datos temporal, aplica el bootstrap compatible con Supabase, las
    migraciones, el seed y las pruebas SQL.

.EXAMPLE
    ./run_local_checks.ps1
    ./run_local_checks.ps1 -Port 5433 -PgUser postgres -PgPassword 123456
#>
[CmdletBinding()]
param(
    [string]$PgBin = "D:\PostgreSQL\18\bin",
    [string]$PgHost = "localhost",
    [int]$Port = 5433,
    [string]$PgUser = "postgres",
    [string]$PgPassword = "123456",
    [string]$Database = "mikarga_local"
)

$ErrorActionPreference = "Stop"

$psql = Join-Path $PgBin "psql.exe"
if (-not (Test-Path $psql)) {
    throw "psql no encontrado en '$PgBin'. Indica la ruta con -PgBin."
}

$supabaseDir = Split-Path $PSScriptRoot -Parent
$seed = Join-Path $supabaseDir "seed.sql"
$bootstrap = Join-Path $PSScriptRoot "local_bootstrap.sql"

$files = @($bootstrap)
$files += Get-ChildItem (Join-Path $supabaseDir "migrations") -Filter "*.sql" |
    Sort-Object Name | ForEach-Object { $_.FullName }
$files += $seed
$files += Get-ChildItem (Join-Path $supabaseDir "tests") -Filter "*.sql" |
    Sort-Object Name | ForEach-Object { $_.FullName }

$env:PGPASSWORD = $PgPassword
$conexion = @("-h", $PgHost, "-p", $Port, "-U", $PgUser, "-X", "-v", "ON_ERROR_STOP=1")

Write-Host "==> Recreando base de datos '$Database'"
& $psql @conexion -d postgres -c "drop database if exists $Database with (force);"
if ($LASTEXITCODE -ne 0) { throw "No se pudo eliminar la base $Database" }
& $psql @conexion -d postgres -c "create database $Database;"
if ($LASTEXITCODE -ne 0) { throw "No se pudo crear la base $Database" }

foreach ($archivo in $files) {
    Write-Host "==> $archivo"
    & $psql @conexion -d $Database -f $archivo
    if ($LASTEXITCODE -ne 0) { throw "Fallo al aplicar $archivo" }
}

Write-Host ""
Write-Host "OK: migraciones, seed y pruebas aplicados en '$Database'."
