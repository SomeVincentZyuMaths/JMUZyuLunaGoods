"""Only normalize the casing of three known severity labels. Keep original reports."""
from pathlib import Path
import json
import sys
from check_gate import LEVELS, NAMES, aggregate, dump


def canonical(report):
    labels = {v.lower():v for v in LEVELS.values()}
    findings = []
    for item in report["findings"]:
        level = item["severity"]
        if not isinstance(level, str) or level.lower() not in labels:
            raise ValueError("unknown model severity")
        findings.append({**item, "severity":labels[level.lower()]})
    return {**report, "findings":findings}


def evaluate(source, target):
    files = [source/(n+".json") for n in NAMES]
    if any(p.resolve() == target.resolve() for p in files):
        raise ValueError("cannot overwrite source report")
    target.unlink(missing_ok=True)
    raw = [json.loads(p.read_text("utf8")) for p in files]
    if [r["skill"] for r in raw] != list(NAMES):
        raise ValueError("file or skill mismatch")
    normalized = [canonical(r) for r in raw]
    result = aggregate(normalized)
    result.update(scope="model-review", caseNormalized=[a["skill"] for a,b in zip(raw,normalized) if a!=b])
    dump(target,result)
    print(json.dumps(result,ensure_ascii=False))
    return int(result["blockers"] > 0)


if __name__=="__main__":
    if len(sys.argv)!=3:
        sys.exit("usage: model_gate.py MODEL_REPORTS OUTPUT_JSON")
    sys.exit(evaluate(Path(sys.argv[1]),Path(sys.argv[2])))
