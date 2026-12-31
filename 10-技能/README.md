# 审查与门禁

```mermaid
flowchart TD
 A[需求与契约] --> B[静态逆向与图谱检查]
 B --> C[构建及六进程联调]
 C --> D[四项确定性检查报告]
 D --> E[check_gate 校验计数与文件]
 E -->|Blocker 大于零或输入错误| F[CI 失败]
 E -->|Blocker 为零| G[工程门禁通过，保留 Major 与 Minor]
 A --> H[可选 DSH headless 只读复核]
 H --> I[独立的四份 JSON 与模型门禁]
 I --> J[人工对照并决定是否调整]
 G --> J
```

`.dsh/skills` 里的四份技能说明分别对应完备性、正确性、一致性和有效性。常规 CI 不依赖私有模型或账户，使用 ci/verify.py 实现确定性规则。reports/skills 和 gate.json 来自真实的构建检查。模型复核使用相同的 JSON 结构，单独存放。程序退出码、阻断项计数、非功能限制与人工审核分别判断。

- `python -B 10-技能/ci/test_gate.py` 运行通过、注入阻断、漏报、重复和伪造计数对照。
- `python -B 10-技能/ci/verify.py --record` 重建并刷新版本化结果。默认不更新快照，发现差异会失败。`--spec` 要求安装 openapi-spec-validator，CI 启用。
- `python -B 10-技能/ci/check_gate.py 10-技能/reports/skills <输出文件>` 检查四个名称、证据和数量。工程阻断项必须为零。四个未证实的非功能目标保留为 Major。
- 如需模型复核，在可信工作区设置 DSH headless 的模型及凭据，执行 `python -B 10-技能/ci/headless.py --out <仓库外的私有目录>`。传入 --wrapper 可使用已选 headless 的 PowerShell 包装器。需要 DSH 0.4.0-rc.2 或兼容版本。命令会发送代码、约束与验收材料到配置的提供商并产生用量。text-only.yml 关闭工具，解析 final.text 后再次检查 schema 与门禁。不得在不可信的拉取请求上携带密钥执行。
- 五域评审只用 SRS 与全局约束，和四技能评审使用不同输入。参见 [五域记录](../13-过程/DSH-review.md)。

静态检查器按本仓库的 Java 写法提取显式声明、导入及映射，不能还原反射、动态代理或所有方法调用。校验结果需与运行证据一起阅读。

## 模型结果的复算

- 两轮复核及处理依据详见 [DSH 技能复核](../13-过程/DSH-skills.md)。`reports/dsh-r1` 和 `reports/dsh-r2` 各自保留四份原始结论 JSON。第一轮是历史失败对照，不能作为现行工程门禁。
- `python -B 10-技能/ci/model_gate.py 10-技能/reports/dsh-r2/skills <输出文件>` 只统一已知严重度的大小写，输出 caseNormalized。严格的 check_gate.py 保持不变。报告缺失、标签不明或计数不符都会失败。
- 当前 headless.py 在首次请求前一次性读入全部证据。相同模型配置下因网络中断可用 --resume 从原输出目录续跑，只有输入摘要匹配且结果和用量文件完整才会复用。更换模型或配置应另开目录。
