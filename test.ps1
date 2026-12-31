$ErrorActionPreference = 'Stop'
& node (Join-Path $PSScriptRoot 'tools/luna.mjs') test
exit $LASTEXITCODE
