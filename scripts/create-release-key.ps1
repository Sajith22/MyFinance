# Creates the key that signs the app's releases. Run it once, from the project folder:
#
#   powershell -ExecutionPolicy Bypass -File scripts\create-release-key.ps1
#
# It makes two files:
#   MyFinance-release.jks   the key, kept outside the project so it can't end up on GitHub
#   keystore.properties     where the key is and its password, for Gradle. Git ignores it.
#
# Android only installs an update signed with the same key as the installed app. Keep a copy of
# the key and its password somewhere safe: without them you can't update the app again.
param(
    [string]$KeyFile = (Join-Path $HOME 'MyFinance-key\MyFinance-release.jks'),
    [string]$PropertiesFile = (Join-Path (Split-Path $PSScriptRoot) 'keystore.properties')
)
$ErrorActionPreference = 'Stop'

foreach ($file in $KeyFile, $PropertiesFile) {
    if (Test-Path -LiteralPath $file) { throw "$file already exists, so nothing was changed." }
}

# keytool comes with every JDK
$keytool = $null
if ($env:JAVA_HOME) { $keytool = Get-Command (Join-Path $env:JAVA_HOME 'bin\keytool.exe') -ErrorAction SilentlyContinue }
if (-not $keytool) { $keytool = Get-Command keytool.exe -ErrorAction SilentlyContinue }
if (-not $keytool) { throw 'keytool was not found. Install a JDK, or set JAVA_HOME to one.' }

function Read-Password([string]$Prompt) {
    (New-Object Net.NetworkCredential('', (Read-Host $Prompt -AsSecureString))).Password
}
$password = Read-Password 'Choose a password for the key (at least 12 characters)'
if ($password -notmatch '^[\x21-\x7E]{12,}$') {
    throw 'Use at least 12 characters: English letters, numbers and symbols, without spaces.'
}
if ($password -cne (Read-Password 'Type it again')) { throw 'The passwords are different. Run this again.' }

New-Item -ItemType Directory -Force (Split-Path $KeyFile) | Out-Null
try {
    # Passed this way, the password doesn't show in the list of running programs
    $env:MYFINANCE_KEY_PASSWORD = $password
    & $keytool.Source -genkeypair -keystore $KeyFile -storetype PKCS12 -alias myfinance `
        -keyalg RSA -keysize 4096 -validity 20000 -dname 'CN=MyFinance' `
        -storepass:env MYFINANCE_KEY_PASSWORD -keypass:env MYFINANCE_KEY_PASSWORD
    if ($LASTEXITCODE -ne 0) { throw 'keytool could not create the key.' }
} finally {
    Remove-Item Env:\MYFINANCE_KEY_PASSWORD
}

# In a .properties file a backslash has to be doubled. Written without a BOM, which Java can't read.
$lines = @(
    "storeFile=$($KeyFile.Replace('\', '/'))"
    "storePassword=$($password.Replace('\', '\\'))"
    'keyAlias=myfinance'
)
[IO.File]::WriteAllLines($PropertiesFile, $lines, (New-Object Text.UTF8Encoding $false))

Write-Host ''
Write-Host "Done. The key is $KeyFile"
Write-Host 'Now copy that file somewhere safe outside this PC, and save the password in a password manager.'
