---
name: consistency-check
description: 跨文件一致性检查，定位设计、依赖、接口与实现漂移。
---

## 输入

RTM、MDS、DTS、图谱、OAS、网关、reverse-graph、Java、ADR-005。仅在任务授权范围内读取，不使用课程原包、个人记录或环境凭据。

## 步骤

1. 逐条核对 FR/NFR 对应模块、规则、方法和测试。核对图谱 CSV 与 JSON 全量一致且每条证据可定位，事件订阅和同步调用分别比较。
2. 由 x-api-id 对照 x-mod-id 与图谱归属，再核对实际 HTTP 方法、路径、ApiPath 注解及网关版本。核对请求数量、部分出库标识、权限与响应字段。
3. 记录可复核的文件名、规则 ID、行或测试名。证据不足须明确指出。不得修改输入或把建议当成已运行结果。

## 输出

只输出一个 JSON 对象。以下是空结果的格式示例。非空 findings 内每项须含 severity、issue、evidence，三个计数与 Blocker、Major、Minor 条数严格一致。

```json
{"skill":"consistency-check","blockers":0,"major":0,"minor":0,"findings":[]}
```

## 判定

未知标识、必需映射丢失、暴露越权路由或编造已实现项为 Blocker。与行为无关的文案差异记 Minor。 任何 Blocker 阻断工程检查。人工评价与定稿有独立要求。
