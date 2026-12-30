# 后端第一轮验收

版本 4b5265c。JDK 17，Spring Boot 3.5.16，H2 内存测试。首次 15 项因 Mockito 代理无法附加 JVM 而出错，改用 mock-maker-subclass 后重跑，15 项全部通过。测试没有用假仓储。lastItem 的 16 笔不同订单争一件，成功 1 次；simultaneousRetries 的 16 个相同请求均成功。两种场景均只记一条预留，可售为零。

CodeGraph 原工具仅识别了 33 个声明、16 个端点、0 条跨模块边。先修复财务边界与漏项，再运行迁移后的复核，不据此推断规模性能。
