"""Offline engineering checks plus the real multi-process integration run."""
import argparse
import csv
# All source artifacts use UTF-8, including on Windows.
import json
import os
import re
import subprocess
import sys
import tempfile
from collections import Counter
from pathlib import Path

from check_gate import LEVELS, NAMES, aggregate, check_gate, dump
from reverse import reverse

ROOT = Path(__file__).resolve().parents[2]
os.chdir(ROOT)
args = argparse.ArgumentParser()
args.add_argument("--record", action="store_true", help="refresh versioned engineering snapshots")
args.add_argument("--spec", action="store_true", help="also require openapi-spec-validator")
args.add_argument("--static", action="store_true", help="inspect source only; never generate a passing gate")
opts = args.parse_args()
if opts.static and opts.record:
    args.error("static checks do not produce evidence")
temp = Path(tempfile.gettempdir())
if temp.name.lower() == "windowstemp":
    temp = temp.parent
out = Path(os.environ.get("LUNA_BUILD", temp/"codex"/"JMUZyuLunaGoods"/"build"))/"evidence"
out.mkdir(parents=True, exist_ok=True)
reports = [dict(skill=name, engine="deterministic", checks=0, findings=[]) for name in NAMES]
C, R, S, E = reports


def read(p):
    return Path(p).read_text(encoding="utf-8-sig")


def rows(p):
    with Path(p).open(encoding="utf-8-sig", newline="") as file:
        return list(csv.DictReader(file))


def expect(section, truth, label, evidence, severity="Blocker"):
    section["checks"] += 1
    if not truth:
        section["findings"].append(dict(severity=severity, issue=label, evidence=evidence))


def unique(data, key):
    return len(data) == len({x[key] for x in data})


def tokens(table, column):
    return {word for row in table for word in row[column].split()}


def matrix(table, keys, scope):
    expect(C, all(all((row.get(k) or "").strip() for k in keys.split()) for row in table),
           "字段缺失或空白", scope)


def snapshot(p, data):
    mirror = out/p
    dump(mirror, data)
    if opts.record:
        dump(p, data)
    if not opts.static:
        expect(S, Path(p).is_file() and json.loads(read(p)) == data, "版本化快照过期", p)


srs = read("01-需求/SRS.md")
reqs = set(re.findall(r"\b(?:FR|NFR|BR)-\d\d\b", srs))
mods = rows("03-设计/modules.csv")
by_id = {m["module_id"]: m for m in mods}
edges = rows("03-设计/edges.csv")
rules = rows("02-决策/rules.csv")
rtm = rows("08-校验/RTM.csv")
coverage = rows("05-约束/coverage.csv")
nodes = rows("04-图谱/nodes.csv")
rels = rows("04-图谱/relations.csv")
graph = json.loads(read("04-图谱/graph.json"))
routes = rows("06-契约/gateway-routes.csv")
source_graph, sources = reverse(ROOT)
snapshot("08-校验/reverse-graph.json", source_graph)
paths = {p.stem: json.loads(read(p)) for p in Path("06-契约").glob("*.yaml")}
domains = {"inventory": 5, "procurement": 4, "sales": 4, "finance": 4, "gateway": 3, "base": 3}

matrix(mods, "module_id name responsibility capabilities forbidden data_owner rtm", "MDS")
matrix(rules, "rule_id type statement scope check_method adr_ref", "ASD")
matrix(rtm, "requirement component modules constraints api code tests status", "RTM")
matrix(coverage, "global domain service api evidence gap", "coverage")
matrix(nodes, "id type name source rtm", "nodes")
matrix(rels, "from type to evidence", "relations")
matrix(routes, "method path service version auth scope", "gateway-routes")
expect(C, Counter(x["domain"] for x in mods) == domains and unique(mods, "module_id"), "六域模块数或重复", "modules.csv")
expect(C, len(edges) >= 15 and len(rules) >= 15 and unique(rules, "rule_id"), "白名单或规则数量", "edges.csv rules.csv")
expect(C, all("和" not in x["responsibility"] and x["name"] in srs.replace(" ", "") for x in mods), "职责或名称偏差", "modules.csv")
for n in range(1, 6):
    adr = f"02-决策/ADR-{n:03}.md"
    expect(C, len([l for l in read(adr).splitlines() if l.startswith("|")]) >= 12, "ADR 不足十字段", adr)
for n in NAMES:
    text = read(f"10-技能/.dsh/skills/{n}/SKILL.md")
    expect(C, text.startswith("---\nname: "+n+"\n") and all(t in text for t in
           ("description:", "输入", "步骤", "输出", "判定", "findings", "blockers", "major", "minor")), "技能结构", n)

layers = {}
for scope, count, field in [("global", 8, "global"), ("inventory-domain", 6, "domain"), ("inventory-service", 6, "service")]:
    data = rows("05-约束/"+scope+".csv")
    matrix(data, "id level service category rule check_method source", scope)
    expect(C, len(data) >= count and unique(data, "id"), "约束不足或重复", scope)
    layers[field] = {x["id"] for x in data}
    expect(S, tokens(coverage, field) == layers[field], "覆盖表缺项或引用错误", field)
    for x in data:
        rid, rule = x["id"], x["rule"]
        expect(R, x["level"] == scope and re.search("必须|禁止|允许|只能", rule)
               and not re.search("尽量|建议|酌情|适当|尽可能", rule), "约束不可判定", rid)
        expect(S, any(t["rule_id"] == rid and t["statement"] == rule and t["check_method"] == x["check_method"]
                      and x["source"] == "01-需求/SRS.md#"+next((n["rtm"] for n in nodes if n["id"]==rid), "") and
                      Path("02-决策/"+t["adr_ref"]+".md").is_file() for t in rules), "规则回写不一致", rid)
constraint_ids = set.union(*layers.values())
expect(S, constraint_ids == tokens(rules, "rule_id"), "规则集合不一致", "rules.csv")
expect(S, unique(nodes, "id") and graph == {"nodes": nodes, "relations": rels}, "图谱与 CSV 不一致", "04-图谱")
index = {x["id"]:x for x in nodes}
expect(S, {x["id"] for x in nodes if x["type"] == "Component"} == set(domains)|set(by_id), "组件集合", "nodes.csv")
expect(S, {x["id"] for x in nodes if x["type"] == "Constraint"} == constraint_ids, "约束节点集合", "nodes.csv")
for x in nodes:
    expect(S, x["rtm"] in reqs and Path(x["source"]).is_file(), "节点证据或需求缺失", x["id"])
    if x["type"] == "Constraint":
        expect(S, any(r["rule_id"] == x["id"] and r["statement"] == x["name"] for r in rules), "图谱约束过期", x["id"])
relations = {(x["from"], x["type"], x["to"]) for x in rels}
expect(S, len(relations) == len(rels), "重复关系", "relations.csv")
for x in rels:
    path, _, anchor = x["evidence"].partition("#")
    expect(S, x["from"] in index and x["to"] in index and x["from"] != x["to"] and
           x["type"] in {"depends_on", "belongs_to", "subscribes", "constrains"}
           and Path(path).is_file() and anchor and anchor in read(path), "悬空边或错误证据", str(x))
def markdown_rows(file):
    return [line.strip("|").split("|") for line in read(file).splitlines() if line.startswith("|")][2:]


mds = markdown_rows("03-设计/MDS.md")
expect(S, mds == [[row[x] for x in ("module_id","domain","name","responsibility","forbidden","data_owner","rtm")]
                  for row in mods], "MDS 文字表与模块表不符", "03-设计/MDS.md")
tlcd = markdown_rows("05-约束/TLCD.md")
expect(S, [row[:3] for row in tlcd] == [[c[k] for k in ("global","domain","service")] for c in coverage],
       "TLCD 逐行映射不符", "05-约束/TLCD.md")
expect(S, all(("V05","constrains",i) in relations for i in ("API-05","API-07")),
       "机器人查询投影缺少约束", "V05")
for k, m in by_id.items():
    expect(S, (k, "belongs_to", m["domain"]) in relations and index[k]["name"] == m["name"]
           and index[k]["rtm"] == m["rtm"] and any(row["requirement"] == m["rtm"] and k in row["modules"].split() for row in rtm), "模块归属", k)
sync = {k:set() for k in by_id}
links = set()
for x in edges:
    a, b, kind = x["from"], x["to"], x["type"]
    links.add((a, "subscribes" if kind == "event" else "depends_on", b))
    expect(S, a in by_id and b in by_id and
           (kind == "event" or kind == ("local" if by_id[a]["domain"] == by_id[b]["domain"] else "API")), "依赖分类", str(x))
    if kind != "event":
        sync[a].add(b)
expect(S, len(links) == len(edges) and links == {x for x in relations if x[1] in ("depends_on","subscribes")}, "DTS 边不一致", "edges.csv")
expect(S, ("P4","depends_on","P3") in links and "suppliers().contains" in sources["PurchaseService"],
       "采购执行的供应商校验或本地依赖缺失", "P4 to P3")
expect(S, any(e["from"]=="G2" and e["to"]=="B1" and "目标态" in e["reason"] for e in edges),
       "目标态身份依赖未显式标识", "G2 to B1")
expected_diagram = {f'{e["from"]} {"-.->" if e["type"]=="event" else "-->"}|{e["reason"]}| {e["to"]}' for e in edges}
expect(S, expected_diagram == {s.strip() for s in read("03-设计/DTS.md").splitlines() if ">|" in s},
       "DTS 图与边表不一致", "DTS.md")
expect(R, tokens(edges, "from") | tokens(edges, "to") == set(by_id), "孤岛模块", "edges.csv")
while sync:
    leaves = {k for k, v in sync.items() if not v}
    if not leaves:
        expect(R, False, "同步调用存在环", str(sorted(sync)))
        break
    sync = {k:v-leaves for k,v in sync.items() if k not in leaves}

expect(C, set(paths) == {"inventory","sales","procurement","finance"}, "契约文件集合", "06-契约")
apis, http = {}, set()
internal_writer = {"API-01":"P4", "API-02":"S1", "API-03":"S1", "API-04":"S2"}
expect(S, ("G1","depends_on","I1") not in links, "禁止绕过采购入库", "G1 to I1")
for domain, oas in paths.items():
    if opts.spec:
        from openapi_spec_validator import validate
        validate(oas)
    expect(C, oas["openapi"] == "3.0.3" and all(oas.get(k) for k in
           "openapi info servers paths security tags externalDocs components".split()) and
           all(oas["components"].get(k) for k in ("responses","parameters")) and "Error" in oas["components"]["schemas"], "OAS 结构", domain)
    tags = {t["name"]:t["x-mod-id"] for t in oas["tags"]}
    for path, verbs in oas["paths"].items():
        for verb, op in verbs.items():
            api, mod = op["x-api-id"], op["x-mod-id"]
            caller = internal_writer.get(api, "G1")
            reachable = caller == "G1" or ("G1","depends_on",caller) in links
            expect(S, reachable and api not in apis and path.startswith("/api/"+domain+"/v1/") and op.get("summary")
                   and by_id[mod]["domain"] == domain and tags[op["tags"][0]] == mod
                   and (api,"belongs_to",mod) in relations and (caller,"depends_on",mod) in links
                   and index[api]["name"] == verb.upper()+" "+path, "操作、路由或归属不符", api)
            apis[api] = mod
            http.add((verb.upper(), path))
            resp = op["responses"]
            expect(R, "200" in resp and any(k.startswith("4") for k in resp) and "503" in resp and
                   "schema" in resp["200"]["content"]["application/json"], "响应与异常不足", api)
            if verb == "post":
                obj = op["requestBody"]["content"]["application/json"]["schema"]
                expect(R, obj.get("additionalProperties") is False, "请求未禁止多余字段", api)
                if api=="API-09":
                    expect(S, "expectedVersion" in obj["required"] and obj["properties"]["quantity"]["maximum"]==1000000000
                           and "version" in oas["components"]["schemas"]["Stock"]["required"], "盘点版本约束不符", api)
                if api in internal_writer:
                    expect(S, op["security"]==[{"internal":[],"service":[]}] and
                           any(r["path"]==path and r["auth"]=="internal" for r in routes), "内部写路径不符", api)
                expect(R, {"sku","quantity","documentNo","warehouse"} <= set(obj["required"])
                       and obj["properties"]["quantity"]["minimum"] == (0 if api == "API-09" else 1)
                       and (api in {"API-03","API-04","API-14","API-15"}) == ("requestId" in obj["properties"]),
                       "数量或分批键不符", api)
expect(S, len(apis) == 18 and set(apis) | {"AUX-B2","AUX-B3"} == {x["id"] for x in nodes if x["type"] == "Interface"}, "接口 ID 集合", "OAS")
expect(S, tokens(coverage, "api") <= set(apis), "覆盖表接口不存在", "coverage")
mapped, annotated = set(), set()
for e in source_graph["endpoints"]:
    pair = (e["method"],e["path"])
    expect(S, pair not in mapped, "重复路径", str(pair))
    mapped.add(pair)
    if e["annotation"] is not None:
        expect(S, e["annotation"] == e["path"], "ApiPath 不匹配", e["file"])
        annotated.add(pair)
expect(S, annotated == mapped and http <= mapped, "Java 映射与契约不一致", str(annotated ^ http))
aux = json.loads(read("06-契约/base-auxiliary.json"))
if opts.spec:
    validate(aux)
aux_ids = set()
for path, methods in aux["paths"].items():
    for verb, op in methods.items():
        api, mod = op["x-api-id"], op["x-mod-id"]
        aux_ids.add(api)
        expect(S, api == "AUX-"+mod and index[api]["name"] == verb.upper()+" "+path
               and (api, "belongs_to", mod) in relations and ("G1","depends_on",mod) in links, "辅助操作不符", api)
expect(S, aux_ids == {"AUX-B2","AUX-B3"}, "辅助接口 ID", "base-auxiliary.json")
expect(S, {(v.upper(),p) for p, methods in aux["paths"].items() for v in methods} == mapped-http,
       "辅助契约路径不匹配", "base-auxiliary.json")
for route in routes:
    is_bot = route["path"] in ("/api/inventory/v1/stocks","/api/inventory/v1/stock/{sku}")
    expect(S, ("bot" in route["auth"].split("/")) == is_bot, "机器人可访问路由不符", route["path"])
expect(S, mapped == {(r["method"],r["path"]) for r in routes} and len(routes) == len(mapped)
       and all(r["path"].startswith("/api/"+r["service"]+"/v1/") and r["version"] == "v1" for r in routes),
       "路由与代码不一致", "gateway-routes.csv")
expect(S, tokens(rtm, "requirement") == {r for r in reqs if not r.startswith("BR-")} and unique(rtm,"requirement")
       and tokens(rtm,"modules") == set(by_id) and tokens(rtm, "component") == set(domains)
       and tokens(rtm, "api") == set(apis) | aux_ids and tokens(rtm, "constraints") == constraint_ids, "端到端覆盖缺失", "RTM.csv")
tests = read("07-代码/src/test/java/com/erp/inventory/StockTest.java")
for row in rtm:
    if row["requirement"] in {"NFR-01","NFR-02","NFR-04"}:
        linked = set(row["constraints"].split())
        expect(S, len(linked) == 3 and all(index[c]["rtm"] == row["requirement"] for c in linked)
               and any(linked == {item["global"],item["domain"],item["service"]} for item in coverage),
               "延迟、容量、可用性规则混用", row["requirement"])
    expect(S, all(x in sources for x in row["code"].split()) and
           all(n in {"smoke","koishi","browser","load"} or "void "+n+"(" in tests for n in row["tests"].split())
           and all(by_id[i]["domain"] in row["component"].split() for i in row["modules"].split()), "RTM 行引用错误",row["requirement"])

inventory = [t for t in source_graph["types"] if ".inventory." in t["package"]]
expect(C, sum(t["kind"] == "class" for t in inventory) >= 15 and {t["package"].split(".")[-1] for t in inventory}
       == {"presentation","application","domain","infrastructure"}, "库存四层不完整", "reverse-graph")
for t in source_graph["types"]:
    code, package = sources[t["name"]], t["package"]
    expect(S, t["trace"] and package.replace(".", "/") == str(Path(t["file"]).parent.as_posix()).split("main/java/")[1], "包或追溯缺失", t["file"])
    expect(R, not re.search(r"\b(double|float)\b",code), "浮点业务数据", t["file"])
    if ".inventory." not in package:
        expect(R, not re.search(r"com\.erp\.inventory\.|JdbcTemplate|java\.sql\.|jdbc:h2|(?:from|update|into)\s+(?:balances|entries)\b",code,re.I),
               "非库存包引用库存存储或实现", t["file"])
    if package.endswith((".application",".domain",".presentation")):
        expect(R, not re.search("import .*infrastructure|JdbcTemplate|DataSource",code), "逆向依赖", t["file"])
    if t["name"].endswith("Controller"):
        expect(R, all(dep.endswith("Service") for dep in re.findall(r"private final (\w+) ",code)), "控制器依赖非服务", t["file"])
expect(R, 'client.read("ledger/"' in sources["FinanceService"] and "Rows.movements(client)" in sources["FinanceService"]
       and 'read("movements"' in sources["Rows"] and 'case "finance","base"' in sources["AccessFilter"], "财务只读链不完整", "CR-001")
expect(R, not re.search(r"(delete from|truncate table|update)\s+entries",sources["JdbcStockPort"],re.I)
       and "for update" in sources["JdbcStockPort"] and "@TransactionalEventListener" in sources["LowStockObserver"], "流水或事务边界", "JdbcStockPort")
print("Graph:", len(nodes), "nodes", len(rels), "relations;", len(edges), "DTS edges;", len(inventory), "inventory files;", len(http), "OAS operations")
if opts.static:
    print("Static review only", [r["findings"] for r in reports])
    sys.exit(int(any(r["findings"] for r in reports)))
print("Running fresh service tests...",flush=True)
run = subprocess.run(["node","tools/luna.mjs","test"], stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                     encoding="utf-8", errors="replace",env={**os.environ, "LUNA_LOAD":"0"})
for line in run.stdout.splitlines():
    if run.returncode or any(m in line for m in ("Tests run:", "requests=16", "smoke OK", "pass 5", "BUILD SUCCESS")):
        print(line)
expect(E, run.returncode == 0 and "BUILD SUCCESS" in run.stdout, "真实构建失败", "node tools/luna.mjs test")
for proof in ["Tests run: 30, Failures: 0, Errors: 0, Skipped: 0", "retry=false successfulResponses=1 reservations=1",
              "retry=true successfulResponses=16 reservations=1", "pass 5", "requests=58 ", "historical cost=16", "offline 503"]:
    expect(E, proof in run.stdout, "运行证据缺失", proof)
expect(E, "未验证500在线用户" in read("08-校验/RTM.csv") and "500" in read("08-校验/load.md"), "性能边界无记录", "NFR-01—02")
for row in rtm:
    if row["requirement"] in {"NFR-01","NFR-02","NFR-03","NFR-04"}:
        expect(E, not re.search("未验证|部分满足",row["status"]), row["status"], "RTM.csv#"+row["requirement"], "Major")
for r in reports:
    for key,label in LEVELS.items():
        r[key] = sum(f["severity"] == label for f in r["findings"])
    for f in r["findings"]:
        print(f)
    dump(out/"skills"/(r["skill"]+".json"), r)
code = check_gate(out/"skills",out/"gate.json")
if opts.record and not code:
    for r in reports:
        dump("10-技能/reports/skills/"+r["skill"]+".json",r)
    dump("10-技能/gate.json", aggregate(reports))
elif not opts.record and not code:
    for r in reports:
        if json.loads(read("10-技能/reports/skills/"+r["skill"]+".json")) != r:
            sys.exit(f"refresh {r['skill']} snapshot with --record")
    if json.loads(read("10-技能/gate.json")) != aggregate(reports):
        sys.exit("gate snapshot stale")
sys.exit(code)
