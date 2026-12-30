# 第一轮设计对照 · 4b5265c

2026-12-31。课堂实践四的 reverse_graph.py 读取 src/main/java，课堂 rcr.py 对照 03-设计 与 06-契约。原工具发现两个 Major（见 course-v1.md）。它只识别 com.locker 的导入规则，漏掉 record 和跨进程调用，原始模块边为零并不证明没有耦合。以下区分原始输出与额外源码检查。旧查询仅在隔离内存测试中执行，未开放旧服务端口。

|编号|维度|等级|发现与验证位置|处理计划|
|---|---|---|---|---|
|01|接口契约|Major|课程脚本未找到 API-17 的 @ApiPath|补单据成本查询|
|02|接口契约|Major|课程脚本未找到 API-18 的 @ApiPath|补毛利统计|
|03|模块边界|Blocker|LegacyCostReader.cost 在财务包查询 entries，直接依赖库存表名和存储列|CR-001 移除 SQL|
|04|需求溯源|Minor|旧读取器无 RTM，无法由 FR-07 定位实现|替代类及测试增加追溯|
|05|依赖拓扑|Major|F3→I2 的 DTS 白名单为 API，源码没有财务到库存的进程间调用|增加只读客户端，禁止直接引用仓储|
|06|架构一致性|Major|GatewayService.forward 仅检查路径格式，未按白名单限制方法与操作|改为加载路由表并拒绝未列出的组合|
|07|代码工程|Major|Command.quantity 使用 int 时缺失字段会被当作 0，盘点接口可能误清未预留库存|以必填的 Integer 做判空并增加回归用例|

## 设计演化

既有 base/settings 与 base/audit 为工作台和追溯服务提供数据，遗漏于网关清单。保留能力，更新白名单和 ADR。另一个缺口是部分取货需要请求子标识，需补 OAS 的 requestId 与幂等边界。
