$ErrorActionPreference = 'Stop'
& node (Join-Path $PSScriptRoot 'tools/luna.mjs') start
exit $LASTEXITCODE
