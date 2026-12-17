$ErrorActionPreference = "Stop"

# Locate Java 17+ (PATH -> JAVA_HOME -> VS Code Red Hat Java JRE)
$javaExe = $null
$javaCmd = Get-Command java -ErrorAction SilentlyContinue
if ($javaCmd) {
    $javaExe = $javaCmd.Source
} elseif ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\java.exe")) {
    $javaExe = "$env:JAVA_HOME\bin\java.exe"
} else {
    $bundled = Resolve-Path "$env:USERPROFILE\.vscode\extensions\redhat.java-*\jre\*\bin\java.exe" -ErrorAction SilentlyContinue |
        Select-Object -Last 1 -ExpandProperty Path
    if ($bundled) {
        $javaExe = $bundled
    }
}

if (-not $javaExe) {
    Write-Error "Java 17+ was not found. Install JDK 17+ or set JAVA_HOME."
    exit 1
}

$jarPath = Join-Path $PSScriptRoot "target\pdf-to-study-notes-generator-1.0.0.jar"
$libPath = Join-Path $PSScriptRoot "target\lib"

if (-not (Test-Path $jarPath) -or -not (Test-Path $libPath)) {
    Write-Host "Building runnable JAR (first-time setup)..."
    $mvnCmd = Get-Command mvn -ErrorAction SilentlyContinue
    $mvnExe = if ($mvnCmd) {
        $mvnCmd.Source
    } else {
        Resolve-Path "$env:USERPROFILE\.m2\wrapper\dists\apache-maven-*\*\apache-maven-*\bin\mvn.cmd" -ErrorAction SilentlyContinue |
            Select-Object -Last 1 -ExpandProperty Path
    }
    if (-not $mvnExe) {
        Write-Error "Maven was not found. Run 'mvn package' first."
        exit 1
    }
    if (-not $env:JAVA_HOME) {
        $env:JAVA_HOME = Split-Path (Split-Path $javaExe -Parent) -Parent
    }
    & $mvnExe -o package -DskipTests
    if ($LASTEXITCODE -ne 0) {
        exit $LASTEXITCODE
    }
}

if ($MyInvocation.ExpectingInput) {
    $input | & $javaExe -jar $jarPath
} else {
    & $javaExe -jar $jarPath
}
