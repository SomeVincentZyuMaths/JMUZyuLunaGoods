# 第二轮逆向复查

课程 reverse_graph.py 与 rcr.py 对 f08a888 的 Java 源码和修订契约再次执行。原始输出见 [course-v2.md](course-v2.md)。课堂工具从 33 到 34 个声明，从 16 到 18 个端点，Major 从 2 到 0。两轮模块边均为 0，不能证明调用关系。项目脚本另行保留 record、包依赖、映射与显式 HTTP 证据，见 reverse-graph.json。

|首轮编号|维度|修复或演化|复查证据|
|---|---|---|---|
|01、02|接口契约|补财务成本及汇总 GET|FinanceController、API-17/18、smoke|
|03|模块边界|移除直连 SQL，限制财务凭据用途|CRR-001、源码导入检查、两次写入被拒|
|04|需求溯源|FR-07 绑定 F3 和两个成本端点|RTM.csv、FinanceService 类注释|
|05|依赖拓扑|保留 F3 到 I2 的只读路径，补 G1 到 I1、P3、P4|edges.csv、InternalClient、FinanceService|
|06|架构一致性|网关按方法和路径白名单，增加两条基础服务路由|gateway-routes.csv、GatewayService、未知路由 404|
|07|代码工程|盘点数量使用 Integer 显式校验|countNeedsExplicitQuantity、HTTP 400|

代码漂移以 03 和 07 为例。合理的契约演化是允许分次取消与发货并引入 requestId，原键无法区分两次相同数量的合法取货。见 ADR-005 与 partialShipmentIds。上述七项的未关闭 Blocker 为 0。性能与长期运行证据的限制另见 [查询实验](load.md)，人工复核尚待补充。

DSH 复核后新增 AUX-B2、AUX-B3 追溯、Java 注解和辅助契约。课堂 rcr.py 仅扫描 *.yaml，因此在隔离目录保留四份业务 YAML 并将 base-auxiliary.json 原样复制为 base-auxiliary.yaml。再次运行原工具得到 34 个声明、20 个端点、0 条模块边、0 条问题，见 [补充报告](course-aux.md)。
