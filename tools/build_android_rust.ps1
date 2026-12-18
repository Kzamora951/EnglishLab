param(
    [string]$ProjectRoot = (Resolve-Path "$PSScriptRoot\..").Path
)

$ErrorActionPreference = "Stop"
$CoreDir = Join-Path $ProjectRoot "core"
$JniOut = Join-Path $ProjectRoot "android\app\src\main\jniLibs"
$BindingsOut = Join-Path $ProjectRoot "android\app\src\main\java"

Write-Host "Compilando englishlab_core para Android con cargo-ndk..."
Set-Location $CoreDir
cargo ndk `
    -t arm64-v8a `
    -t armeabi-v7a `
    -t x86_64 `
    -o $JniOut `
    build --release

Write-Host "Generando bindings Kotlin con uniffi-bindgen..."
cargo build --release
$LibPath = Join-Path $CoreDir "target\release\englishlab_core.dll"
cargo run --features bindgen --bin uniffi-bindgen -- `
    generate `
    --library $LibPath `
    --language kotlin `
    --out-dir $BindingsOut

Write-Host "Listo: .so en $JniOut y bindings Kotlin en $BindingsOut"
