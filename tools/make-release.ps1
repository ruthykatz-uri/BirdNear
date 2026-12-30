# Makes your own signing key (once) and builds the file that Google Play takes.
# Run it yourself: it asks for a password, which stays on this computer.
# With -NewKey it puts the key you have aside and makes a new one. Do that only before your first upload
# to Google Play: afterwards Google knows the old key.
param([switch]$NewKey)
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot
$properties = Join-Path $repo 'local.properties'
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$keytool = Join-Path $env:JAVA_HOME 'bin\keytool.exe'
$alias = 'upload'

$line = Get-Content $properties | Where-Object { $_ -like 'KEYSTORE_FILE=*' } | Select-Object -First 1
if ($line -and $NewKey) {
    $old = $line.Substring('KEYSTORE_FILE='.Length)
    Write-Host "This puts your key aside: $old"
    if ((Read-Host 'Did you never upload a file made with it to Google Play? Type NEW to go on') -cne 'NEW') {
        throw 'Nothing was changed.'
    }
    if (Test-Path $old) {
        Rename-Item $old ('upload-old-{0:yyyyMMdd-HHmmss}.jks' -f (Get-Date))
    }
    $kept = [string[]]([System.IO.File]::ReadAllLines($properties) |
        Where-Object { $_ -notmatch '^(KEYSTORE_FILE|KEYSTORE_PASSWORD|KEY_ALIAS|KEY_PASSWORD)=' })
    [System.IO.File]::WriteAllLines($properties, $kept)
    $line = $null
}
if ($line) {
    $store = $line.Substring('KEYSTORE_FILE='.Length)
    Write-Host "Using the key that is already set up: $store"
} else {
    $folder = Join-Path $env:USERPROFILE 'BirdNear-keys'
    $store = (Join-Path $folder 'upload.jks') -replace '\\', '/'
    if (Test-Path $store) {
        throw "A key exists already at $store but local.properties does not mention it. Nothing was changed."
    }
    New-Item -ItemType Directory -Force $folder | Out-Null

    Write-Host 'Choose a password of at least 6 English letters and digits. Write it down somewhere safe.'
    $first = Read-Host 'Password' -AsSecureString
    $second = Read-Host 'The same password again' -AsSecureString
    $password = [System.Net.NetworkCredential]::new('', $first).Password
    if ($password -cne [System.Net.NetworkCredential]::new('', $second).Password) {
        throw 'The two passwords are not the same. Nothing was changed.'
    }
    if ($password -notmatch '^[A-Za-z0-9]{6,}$') {
        throw 'Use at least 6 characters, English letters and digits only. Nothing was changed.'
    }

    $env:BIRDNEAR_KEY_PASSWORD = $password
    try {
        & $keytool -genkeypair -keystore $store -alias $alias -keyalg RSA -keysize 2048 -validity 10000 `
            -storepass:env BIRDNEAR_KEY_PASSWORD -keypass:env BIRDNEAR_KEY_PASSWORD -dname 'CN=BirdNear'
        if ($LASTEXITCODE -ne 0) { throw 'keytool could not make the key.' }
    } finally {
        Remove-Item Env:\BIRDNEAR_KEY_PASSWORD
    }

    # local.properties is never saved in Git.
    $lines = "`r`nKEYSTORE_FILE=$store`r`nKEYSTORE_PASSWORD=$password`r`nKEY_ALIAS=$alias`r`nKEY_PASSWORD=$password`r`n"
    [System.IO.File]::AppendAllText($properties, $lines, [System.Text.Encoding]::ASCII)
}

Push-Location $repo
try {
    & .\gradlew.bat --no-daemon bundleRelease
    if ($LASTEXITCODE -ne 0) { throw 'The build failed. The lines above say why.' }
} finally {
    Pop-Location
}

Write-Host ''
Write-Host 'The file for Google Play:' (Join-Path $repo 'app\build\outputs\bundle\release\app-release.aab')
Write-Host 'Your upload key''s fingerprints (step 4 in docs\BEFORE-PUBLISHING.md):'
$password = (Get-Content $properties | Where-Object { $_ -like 'KEYSTORE_PASSWORD=*' } |
    Select-Object -First 1).Substring('KEYSTORE_PASSWORD='.Length)
$env:BIRDNEAR_KEY_PASSWORD = $password
try {
    & $keytool -list -v -keystore $store -alias $alias -storepass:env BIRDNEAR_KEY_PASSWORD |
        Select-String 'SHA1:|SHA256:'
} finally {
    Remove-Item Env:\BIRDNEAR_KEY_PASSWORD
}
