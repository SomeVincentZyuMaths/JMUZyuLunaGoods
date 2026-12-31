"""Aggregate machine-readable checks. Invalid reports fail closed."""
import json
import sys
from pathlib import Path

NAMES = ("completeness-check", "correctness-check", "consistency-check", "effectiveness-check")
LEVELS = {"blockers": "Blocker", "major": "Major", "minor": "Minor"}


def aggregate(reports):
    if len(reports) != len(NAMES) or {r["skill"] for r in reports} != set(NAMES):
        raise ValueError("need exactly four different skill results")
    totals = dict.fromkeys(LEVELS, 0)
    for r in reports:
        items = r["findings"]
        if not isinstance(items, list) or any(
            x["severity"] not in LEVELS.values() or not x["evidence"] or not x["issue"] for x in items
        ):
            raise ValueError("malformed findings")
        for k, label in LEVELS.items():
            n = r[k]
            if type(n) is not int or n != sum(x["severity"] == label for x in items):
                raise ValueError(f"{r['skill']}: invalid {k} count")
            totals[k] += n
    return {**totals, "status": "FAIL" if totals["blockers"] else "PASS",
            "scope": "engineering", "skills": list(NAMES)}


def dump(file, data):
    file = Path(file)
    file.parent.mkdir(parents=True, exist_ok=True)
    file.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")


def check_gate(folder, target):
    gate = aggregate([json.loads((Path(folder)/(name+".json")).read_text("utf8")) for name in NAMES])
    dump(target, gate)
    print(json.dumps(gate, ensure_ascii=False))
    return 1 if gate["blockers"] else 0


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit("usage: check_gate.py REPORT_DIRECTORY GATE_JSON")
    sys.exit(check_gate(*sys.argv[1:]))
