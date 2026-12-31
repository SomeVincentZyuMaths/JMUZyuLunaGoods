---
name: completeness-check
description: 工程完备性检查，识别缺失的领域、设计记录、三层约束与必要合同。
---

## 输入

SRS、modules.csv、五份 ADR、约束、coverage.csv、四份 OAS 与源文件目录。仅在任务授权范围内读取，不使用课程原包、个人记录或环境凭据。

## 步骤

1. 从需求列出六域及其模块数量，分别与 MDS 和 Component 对照。逐份检查 ADR 的背景、备选、决定、理由、后果、验证与追溯。
2. 统计全局、库存域、库存服务规则各至少 8、6、6 条，确认所有规则有来源及方法。检查四份 OAS 的八个顶层模块、库存四层、至少 15 个类型与六个操作。
3. 记录可复核的文件名、规则 ID、行或测试名。证据不足须明确指出。不得修改输入或把建议当成已运行结果。

## 输出

只输出一个 JSON 对象。以下是空结果的格式示例。非空 findings 内每项须含 severity、issue、evidence，三个计数与 Blocker、Major、Minor 条数严格一致。

```json
{"skill":"completeness-check","blockers":0,"major":0,"minor":0,"findings":[]}
```

## 判定

缺域、模块缺失、关键操作或必要交付缺失记 Blocker。内容空泛、无依据的能力声明需列出证据并记 Major。 任何 Blocker 阻断工程检查。人工评价与定稿有独立要求。
