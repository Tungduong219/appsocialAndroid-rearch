$ErrorActionPreference = "Stop"

if (-not $env:JAVA_HOME -and (Test-Path "C:\Users\ASUS\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2")) {
    $env:JAVA_HOME = "C:\Users\ASUS\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2"
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
}

$emuDir = Join-Path $env:TEMP "appsocial-firebase-emu"
New-Item -ItemType Directory -Force -Path $emuDir | Out-Null
Copy-Item (Join-Path $PSScriptRoot "firebase.test.json") (Join-Path $emuDir "firebase.test.json") -Force
Copy-Item (Join-Path $PSScriptRoot "firestore.rules") (Join-Path $emuDir "firestore.rules") -Force
Copy-Item (Join-Path $PSScriptRoot "storage.rules") (Join-Path $emuDir "storage.rules") -Force
Copy-Item (Join-Path $PSScriptRoot "firestore.indexes.json") (Join-Path $emuDir "firestore.indexes.json") -Force

$testsDir = Join-Path $PSScriptRoot "tests"
$jestLog = Join-Path $emuDir "jest-output.log"
$runnerBat = Join-Path $emuDir "run-jest.bat"
$batLines = @(
    "@echo off",
    "chcp 65001 >nul",
    "cd /d `"$testsDir`"",
    "call npm test > `"$jestLog`" 2>&1",
    "set JEST_EXIT=%ERRORLEVEL%",
    "type `"$jestLog`"",
    "exit /b %JEST_EXIT%"
)
[System.IO.File]::WriteAllLines($runnerBat, $batLines, (New-Object System.Text.UTF8Encoding($false)))

$env:FIRESTORE_EMULATOR_PORT = "18080"
$env:STORAGE_EMULATOR_PORT = "19199"
$firebaseCmd = Join-Path $PSScriptRoot "tests\node_modules\.bin\firebase.cmd"

Push-Location $emuDir
try {
    & $firebaseCmd emulators:exec --config firebase.test.json --only firestore,storage --project btl-adrnc-b06ae "$runnerBat" 2>&1
    exit $LASTEXITCODE
} finally {
    Pop-Location
}
