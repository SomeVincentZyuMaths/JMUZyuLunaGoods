# 人工复核工作单

工程复跑与人工判断分开。学生本人或同伴完成复核后，在私有记录中填写日期、所用提交、实际操作、观察值、问题、建议、采纳依据与复测结果。以下表格给出可证伪的检查方法。

|检查|操作与预期|查看位置|
|---|---|---|
|业务归属|查 S3 的主需求，解释其为何连 FR-02。检查 F1/F2 为设计态|modules.csv、RTM.csv、extension-design.md|
|图谱漏边|从采购到货反查 P4、I1 与 G1。核对方向和入口是否真实存在|edges.csv、relations.csv、PurchaseService|
|同步和订阅|找出 I5 的四条订阅，解释当调入失败时为何不通知|LowStockObserver、commitPayloadOnlyOnce|
|交易守恒|分别执行末件争抢、同键并发和不同批次，核对订单占用与仓库余额|StockTest.lastItem、simultaneousRetries、cannotSpendAnotherReservation|
|历史成本|先卖后补，手算两件售出成本和毛利。核对 503 是否会被误报为零|snapshotCost、tools/smoke.mjs、CRR-001|
|权限|持机器人身份查询可售并尝试触及财务。核对六字段及拒绝状态|GatewayService、AccessFilter、smoke|
|契约|核对 AUX-B2/B3 和 API-05/07 的认证、响应与映射|base-auxiliary.json、inventory.yaml、reverse-graph.json|
|负载结论|分别解释实测请求数、并发用户、日志保留与服务可用性的差别|load.md、NFR-01～04|
|门禁|检查报告少一项、篡改计数、真实阻断时的退出码|ci/test_gate.py、ci/check_gate.py|
|隐私|排查临时账户、真实学籍、课件、模型会话、路径或凭据|打包目录与 Git 文件列表|

图谱专项人工审核至少记录三项有实质内容的问题。可先核实 [既有检查](../04-图谱/validation.md)，确认是否认可，补充自己的发现及修改。已有工程检查不会自动成为个人自评或同伴反馈。
