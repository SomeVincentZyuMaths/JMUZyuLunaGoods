# RCR 逆向校验报告

## 概要

- 类数：33
- 模块边：0
- 接口端点：16
- Blocker：0；Major：2；Minor：0

## 问题清单

| ID | 维度 | 等级 | 问题 | 证据 | 建议 |
|---|---|---|---|---|---|
| RCR-001 | 接口契约 | Major | 契约路径在代码中缺失 | OAS path /api/finance/v1/cost/{documentNo} 无 @ApiPath 对应 | 补 Controller 方法或修正契约 |
| RCR-002 | 接口契约 | Major | 契约路径在代码中缺失 | OAS path /api/finance/v1/summary 无 @ApiPath 对应 | 补 Controller 方法或修正契约 |

## 六维统计

- 架构一致性：0
- 模块边界：0
- 依赖拓扑：0
- 接口契约：2
- 代码工程：0
- 需求溯源：0
