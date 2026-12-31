# koishi-plugin-jmu-zyu-luna-goods

同机运行的只读 Koishi 4 插件。主工程构建时已在临时工作区执行 npm ci 和 npm test。也可以单独复制本目录后安装依赖并运行 `npm test`，从构建目录加载 lib/index.js。未发布到 npm。

1. 在本地生成随机值，例如 `node -e "console.log(require('node:crypto').randomBytes(32).toString('hex'))"`。在启动六服务的终端将其设为 LUNA_BOT，并在本机 Koishi 私有配置 token 中填入同值。不要粘贴到聊天、仓库或截图。
2. 从 Koishi 工作区按本地插件加载，配置 endpoint 为网关回环地址。默认 http://127.0.0.1:18700，插件与网关须处于相同的网络命名空间。已有应用也可以通过 `ctx.plugin(require('./lib'), config)` 加载。
3. 权限 1 的 `周边库存 JMU-001` 支持 SKU、中文片段或全部商品。权限 2 的 `周边预警` 只列出可售量低于或等于警戒值的商品。
4. channels 默认空，关闭主动通知。经频道所有者同意后才配置具体平台与频道。轮询首次命中或恢复后再次跌破阈值时提醒。去重状态只存内存，重启可能再次提醒。仅使用本地模拟频道测试，未连接真实机器人。
5. 教学目录含六个 SKU 和两个仓。若增减商品或仓库，需同步变更 src/index.ts 和测试数据。任意缺项、重复或预警与阈值不符时保留上一次提醒集合，查询报告暂时不可用。
