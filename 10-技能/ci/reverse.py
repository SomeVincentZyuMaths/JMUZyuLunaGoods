"""Source-level supplement to the classroom extractor. No inference of runtime reachability."""
import re
from pathlib import Path


def reverse(root: Path):
    src = root/"07-代码/src/main/java"
    types, imports, endpoints, features = [], [], [], []
    source = {}
    for p in sorted(src.rglob("*.java"), key=lambda path: path.as_posix()):
        code = p.read_text("utf8")
        rel = p.relative_to(root).as_posix()
        source[p.stem] = code
        package = re.search(r"package ([\w.]+);", code)[1]
        top = re.search(r"(?m)^(?:public )?(?:final )?(class|record|@?interface|enum) (\w+)", code)
        types.append(dict(name=p.stem, kind=top[1], package=package, file=rel,
                          trace=sorted(set(re.findall(r"(?:FR-|NFR-|BR-|API-|[GIV])\d\d", code)))))
        for dep in re.findall(r"import (?:static )?(com\.erp\.[\w.*]+);", code):
            imports.append(dict(owner=p.stem, target=dep, file=rel))
        for m in re.finditer(r'@(Get|Post)Mapping\((?:value=)?"(/api/[^"]+)"[^\n]*\)\s*(?:@ApiPath\("([^"]+)"\))?', code):
            endpoints.append(dict(method=m[1].upper(), path=m[2], annotation=m[3],
                                  file=rel, line=1+code.count("\n", 0, m.start())))
        # Match literal call sites, including calls through the shared read facade.
        for i, line in enumerate(code.splitlines(), 1):
            for keyword in ('client.read(', 'client.inventory(', 'Rows.movements(', 'client.call(', 'service.send('):
                if keyword in line:
                    features.append(dict(file=rel, line=i, expression=line.strip()))
    return dict(types=types, imports=imports, endpoints=endpoints, httpEvidence=features), source
