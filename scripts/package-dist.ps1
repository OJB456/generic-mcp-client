$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$cliJar = Join-Path $root 'mcp-client-cli/target/generic-mcp-client-1.0.0-all.jar'
$coreJar = Join-Path $root 'mcp-client-core/target/mcp-client-core-1.0.0.jar'
$sbom = Join-Path $root 'target/bom.json'
foreach ($artifact in @($cliJar, $coreJar, $sbom)) {
    if (-not (Test-Path -LiteralPath $artifact -PathType Leaf)) { throw "Required build artifact is missing: $artifact" }
}
$dist = Join-Path $root 'dist'
New-Item -ItemType Directory -Force -Path $dist | Out-Null
$configDir = Join-Path $dist 'config'
New-Item -ItemType Directory -Force -Path $configDir | Out-Null
Copy-Item -LiteralPath $cliJar -Destination (Join-Path $dist 'generic-mcp-client-1.0.0-all.jar') -Force
Copy-Item -LiteralPath $coreJar -Destination (Join-Path $dist 'mcp-client-core-1.0.0.jar') -Force
Copy-Item -LiteralPath (Join-Path $root 'config/mcp-client.example.yaml') -Destination (Join-Path $configDir 'mcp-client.yaml') -Force
Copy-Item -LiteralPath $sbom -Destination (Join-Path $dist 'bom.json') -Force
Copy-Item -LiteralPath (Join-Path $root 'LICENSE') -Destination (Join-Path $dist 'LICENSE') -Force
@'
Generic MCP Client Java 1.0.0

Requires Java 21 or newer. No JVM is bundled.

Quick start:
  java -jar generic-mcp-client-1.0.0-all.jar --help
  java -jar generic-mcp-client-1.0.0-all.jar --config config/mcp-client.yaml config validate

The supplied config is an example for local development and does not include an MCP server.
See LICENSE and the project documentation for full configuration and security guidance.
'@ | Set-Content -LiteralPath (Join-Path $dist 'README.txt') -Encoding utf8
$checksumFiles = @('generic-mcp-client-1.0.0-all.jar', 'mcp-client-core-1.0.0.jar', 'bom.json')
$checksumLines = foreach ($name in $checksumFiles) {
    $file = Join-Path $dist $name
    $hash = (Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash.ToLowerInvariant()
    "$hash  $name"
}
$checksumsPath = Join-Path $dist 'checksums.sha256'
$checksumLines | Set-Content -LiteralPath $checksumsPath -Encoding ascii
foreach ($name in $checksumFiles) {
    $expected = ($checksumLines | Where-Object { $_ -match "  $([regex]::Escape($name))$" }).Split(' ')[0]
    $actual = (Get-FileHash -LiteralPath (Join-Path $dist $name) -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($expected -ne $actual) { throw "Checksum verification failed for $name" }
}
Write-Output "Distribution prepared at $dist"
