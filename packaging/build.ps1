$ErrorActionPreference = 'Stop'
Set-Location "$PSScriptRoot/.."
mvn clean package
if ($LASTEXITCODE) { throw 'Maven build failed' }
New-Item -ItemType Directory target/release-input | Out-Null
Copy-Item target/exam-scheduler-0.1.0.jar,src/main/resources/help.html target/release-input
Copy-Item data/sample target/release-input -Recurse
jpackage --type app-image --input target/release-input --main-jar exam-scheduler-0.1.0.jar --name ExamScheduler --dest target --add-modules java.desktop,jdk.localedata,jdk.charsets
if ($LASTEXITCODE) { throw 'Application image failed' }
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::CreateFromDirectory("$PWD/target/ExamScheduler","$PWD/target/app.zip")
& "$env:WINDIR/Microsoft.NET/Framework64/v4.0.30319/csc.exe" /nologo /target:winexe /reference:System.IO.Compression.dll /reference:System.IO.Compression.FileSystem.dll /resource:target\app.zip,app.zip /out:target\Setup.exe packaging\Setup.cs
if ($LASTEXITCODE) { throw 'Setup compilation failed' }
