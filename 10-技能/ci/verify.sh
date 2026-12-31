#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")/../.."
export PYTHONDONTWRITEBYTECODE=1
python3 -B 10-技能/ci/test_gate.py
python3 -B 10-技能/ci/verify.py "$@"
