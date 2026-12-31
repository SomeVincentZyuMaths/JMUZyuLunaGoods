# 开发与演示

所有命令从项目根目录运行。准备 JDK 17、Maven 3.9、Node 22.12+ 或 24 和 npm。无需安装数据库、消息队列或 Koishi 宿主即可运行主工作台。

## 运行路径

- `mvn -f 07-代码/pom.xml clean package` 单独构建和测试 Java，路径为 07-代码/target。
- `node tools/luna.mjs build` 构建发布包、安装锁定版本的前端及插件依赖、验证类型、构建 Vue、测试插件。产物在 LUNA_BUILD，默认系统临时区下的 codex/JMUZyuLunaGoods/build。
- `node tools/luna.mjs start` 先构建再启动。已有产物用 `node tools/luna.mjs serve`。首次演示在空库录入两仓六款商品及五张订单，重启相同演示库会重放同一批单号。不要把演示前缀用于自建单据。
- `node tools/luna.mjs test` 重建后用临时空库联调，结束前故意停止库存进程验证财务 503。测试的六个端口从 18720 开始，和默认工作台分开。
- `node tools/luna.mjs browser --built` 需让 Node 能解析 playwright 且已安装 Chromium。可在独立工具目录使用 `npm install playwright` 和 `npx playwright install chromium`，将 NODE_PATH 指向其 node_modules。LUNA_CHROME 可指定 Chromium 路径。使用独立测试库，不改工作台数据。
- `./verify.ps1` 需要 Python 3.10+。使用 Linux 时运行 `sh 10-技能/ci/verify.sh`。性能复现见 [load.md](../08-校验/load.md)。

## 五分钟演示

1. 打开工作台，切换到展会摊位，查看南门立牌预警。另开库存管理，筛选 JMU-001 及工作室总仓，记下原值。
2. 从库存详情采购入库 6 件，单价 8 元。检查到货记录单号及实存增量。销售开单 3 件，单价 15 元，实存不变，可售减少 3 件。
3. 进入销售订单，取货 2 件，取消剩余 1 件。库存净增 4 件，可售与在库的差值回到操作前水平。单号对应预留、出库、释放三条流水。
4. 打开财务报表，记下本次收入 30 元和历史成本。再以 20 元单价补货，原单毛利不应变化。空库起步时上述出库成本为 16 元。若原仓已有不同成本库存，按移动加权平均值结转。
5. 从工作室总仓调拨 1 件到展位，核对同单两条记录和两仓总数。盘点数量包含已预留，禁止降到预留数以下。零库存盘盈需按进货成本入库。

## 服务与边界

|默认端口|角色|责任|
|---:|---|---|
|18700|gateway|静态页面、本机演示会话、只读机器人、路由表|
|18701|inventory|H2、事务、台账、预留、调拨、盘点、提交后预警|
|18702|procurement|供应商目录与到货入库|
|18703|sales|渠道校验、下单、部分取货及取消、按流水派生状态|
|18704|finance|只读单据成本与毛利|
|18705|base|角色及仓库配置桩、审计视图|

同一 jar 通过 SPRING_PROFILES_ACTIVE、LUNA_PORT、LUNA_BASE、LUNA_OUTBOUND 和 LUNA_TRUST 启动不同角色。启动器按有向调用对生成随机令牌。应用只监听回环地址。LUNA_BASE 可指定连续六个空闲端口的起点。LUNA_DB 为 H2 文件前缀，切换到空库时设新路径并将 LUNA_DEMO 设为 false。先关闭旧实例，避免共用数据库。LUNA_BOT 是用户显式配置的高熵只读令牌，未设置时没有可供外部插件使用的固定口令。

财务和订单列表读取全量流水，数据量增大后应分页并提供专用投影。单写锁会限制写入吞吐，操作人仅记录服务角色。当前没有多租户、真实登录、跨机部署和高可用保证。
