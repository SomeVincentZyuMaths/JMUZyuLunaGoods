# 本地运行摘录 · 2026-12-31

以下为工程提交 0199ef1 对应的本机 verify.py --record --spec 输出的计数行及负载日志中可识别的原始采样行。排除下载进度、环境路径与进程信息。负载测试的版本和批次以 load.md 为准。此处摘录不等于第三方独立验证。37 次为常规联调，另行执行的压测批次独立摘录。后续拆分三项非功能指标，图谱总数后来变为 81 节点、173 关系。

```text
Graph: 73 nodes 154 relations; 35 DTS edges; 22 inventory files; 18 OAS operations
requests=16 retry=false successfulResponses=1 reservations=1 available=0
requests=16 retry=true successfulResponses=16 reservations=1 available=0
[INFO] Tests run: 22, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
ℹ pass 4
smoke OK · requests=37 (incl. load) · historical cost=16 · profit=14 · 2+6 units · offline 503
{"blockers": 0, "major": 4, "minor": 0, "status": "PASS", "scope": "engineering", "skills": ["completeness-check", "correctness-check", "consistency-check", "effectiveness-check"]}
{"requests":500,"p50":436.46509999999944,"p95":514.9207000000006,"max":525.4735000000001,"over500":89}
{"requests":500,"p50":490.0650999999998,"p95":514.8679000000002,"max":549.1450000000004,"over500":148}
{"wave":1,"requests":500,"p50":509.98339999999916,"p95":548.8798000000006,"max":577.7452999999996,"over500":264}
{"wave":2,"requests":500,"p50":164.9339999999993,"p95":191.6318000000001,"max":205.99309999999969,"over500":0}
{"wave":3,"requests":500,"p50":87.38500000000022,"p95":102.6907999999994,"max":112.21690000000035,"over500":0}
```

## 非功能约束拆分后复跑

同一命令，常规联调不设置额外负载。图谱检查与上一轮使用不同基线。

```text
Graph: 81 nodes 173 relations; 35 DTS edges; 22 inventory files; 18 OAS operations
requests=16 retry=false successfulResponses=1 reservations=1 available=0
requests=16 retry=true successfulResponses=16 reservations=1 available=0
[INFO] Tests run: 22, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
ℹ pass 4
smoke OK · requests=37 (incl. load) · historical cost=16 · profit=14 · 2+6 units · offline 503
{"blockers": 0, "major": 4, "minor": 0, "status": "PASS", "scope": "engineering", "skills": ["completeness-check", "correctness-check", "consistency-check", "effectiveness-check"]}
```

## v1.1 评审修订复跑

按顺序执行 `python -B 10-技能/ci/verify.py --record --spec` 和 `node tools/luna.mjs browser --built`。以下摘录省略启动地址、构建耗时与警告。浏览器用独立演示库，联调用空库。两者的订单与收入分开读。此轮未追加负载批次。

```text
Graph: 84 nodes 188 relations; 35 DTS edges; 23 inventory files; 18 OAS operations
requests=16 retry=false successfulResponses=1 reservations=1 available=0
requests=16 retry=true successfulResponses=16 reservations=1 available=0
[INFO] Tests run: 30, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
ℹ pass 5
smoke OK · requests=58 (incl. load) · historical cost=16 · profit=14 · 2+6 units · offline 503
{"blockers": 0, "major": 4, "minor": 0, "status": "PASS", "scope": "engineering", "skills": ["completeness-check", "correctness-check", "consistency-check", "effectiveness-check"]}
review count empty, stale 12 after shipment -> 409, onHand=10, countEntries=0
review lost replies: ship + cancel recovered, orderRemaining=1, shipments=2, revenue=60, ledger=4
review simulated finance outage: stock still visible, amount=99999999900000.01
browser OK · 4 widths · inbound / over-reserve / reserve / ship / cancel / profit / transfer / count / ledger
```
