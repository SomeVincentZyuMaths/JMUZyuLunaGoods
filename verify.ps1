$ErrorActionPreference = 'Stop'
$ci = Join-Path (Get-ChildItem -Path $PSScriptRoot -Directory -Filter '10-*' | Select-Object -First 1).FullName 'ci'
& python -B (Join-Path $ci 'test_gate.py')
if ($LASTEXITCODE -ne 0) {exit $LASTEXITCODE}
& python -B (Join-Path $ci 'verify.py') @args
exit $LASTEXITCODE
