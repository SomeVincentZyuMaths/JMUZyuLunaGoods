# JMUZyuLunaGoods

高校文创与漫展周边进销存。演示工作室总仓与展会摊位如何分配现货、保留预订、分批取货以及核对出库成本。数据均为虚构。项目采用 Java 17、Vue 3、Koishi 4，按同一发布包启动六个独立服务。

![工作台预览](07-代码/preview.png)

## 启动

安装 JDK 17、Maven 3.9、Node.js 22.12+ 或 24、npm。JAVA_HOME 应指向 JDK 17。首次构建需要联网下载依赖。用 PowerShell 7 执行 `./start.ps1`，或从项目根目录运行以下命令。

```sh
node tools/luna.mjs start
```

浏览器打开 [本机工作台](http://127.0.0.1:18700/)，按 Ctrl+C 停止整个进程组。再次启动可用 `node tools/luna.mjs serve` 复用构建。默认演示库存持久化在未入库的 runtime 目录。课堂演示仅面向可信本机，打开首页会自动取得演示会话，不可转发端口到公网。

## 验收

|目标|执行方式|预期|
|---|---|---|
|后端、前端、插件、联调| `./test.ps1` 或 `node tools/luna.mjs test` |30 个 Java 测试、5 个插件模拟测试、58 次 HTTP 请求|
|完整工程门禁| `./verify.ps1` 或 `sh 10-技能/ci/verify.sh` |需要 Python 3.10+，重建后对照四个技能结果和逆向图谱|
|仅看静态结构| `python -B 10-技能/ci/verify.py --static` |检查 23 个模块、约束、图谱、路由与追溯|
|浏览器回归| `node tools/luna.mjs browser --built` |另需 Playwright 与 Chromium，使用独立演示库|
|五分钟演示| [运行手册](07-代码/README.md) |从补货到部分取货，核对历史成本|
|评审修订| [变更与复测](08-校验/评审修订.md) |双窗口盘点冲突、丢回执恢复、权限与金额边界|

## 查阅材料

- [工程入口与边界](00-README.md) · [需求](01-需求/SRS.md) · [架构决策](02-决策/ADR-001.md) · [依赖图](03-设计/DTS.md)
- [库存规则](05-约束/TLCD.md) · [接口](06-契约) · [Koishi 插件](07-代码/koishi) · [变更复核](09-变更/CRR-001.md)
- [追溯矩阵](08-校验/RTM.csv) · [质量报告](08-校验/quality-check.md) · [DSH 五域复核](13-过程/DSH-review.md) · [门禁](10-技能/README.md)
- [五层资产](11-资产/reuse-guide.md) · [版本说明](11-资产/release-notes.md) · [论文证据索引](12-论文/README.md) · [过程与复核](13-过程/review-log.md)

工程使用 AI 协助实现与检查。4 项非功能目标仍有缺口，见 [负载实验](08-校验/load.md)。采购审批、客户档案、应收应付核销仅作设计。公开仓库不含课件、个人信息、模型密钥、私有论文和未脱敏评审记录。
