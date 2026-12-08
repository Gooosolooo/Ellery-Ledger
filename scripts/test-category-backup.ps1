param(
    [Parameter(Mandatory = $true)]
    [string]$JsonJar
)

$ErrorActionPreference = 'Stop'
$workspaceDirectory = Split-Path -Parent $PSScriptRoot
$testOutputDirectory = Join-Path $workspaceDirectory 'build/category-backup-tests'
if (-not (Test-Path -LiteralPath $JsonJar -PathType Leaf)) { throw 'Provide a JVM org.json library jar' }
New-Item -ItemType Directory -Force -Path $testOutputDirectory | Out-Null
$javaExecutable = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/java.exe' } else { 'java' }
$compilerExecutable = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/javac.exe' } else { 'javac' }
& $compilerExecutable -encoding UTF-8 -cp $JsonJar -d $testOutputDirectory `
    (Join-Path $workspaceDirectory 'app/src/main/java/cn/local/jiyibi/LedgerEntry.java') `
    (Join-Path $workspaceDirectory 'app/src/main/java/cn/local/jiyibi/CategoryNames.java') `
    (Join-Path $workspaceDirectory 'app/src/main/java/cn/local/jiyibi/BackupCodec.java') `
    (Join-Path $workspaceDirectory 'tests/CategoryBackupTest.java')
if ($LASTEXITCODE -ne 0) { throw 'Category backup tests did not compile' }
& $javaExecutable -cp "$testOutputDirectory;$JsonJar" cn.local.jiyibi.CategoryBackupTest
if ($LASTEXITCODE -ne 0) { throw 'Category backup tests failed' }
