package com.erp.inventory.domain;

import java.util.List;
import com.erp.common.Problem;

// RTM: FR-05
public record Goods(String sku, String name, String category, int threshold) {
    public static final List<Goods> ALL = List.of(
        new Goods("JMU-001","南门 · 亚克力立牌","立牌",12),
        new Goods("JMU-002","陆大楼 · 像素钥匙扣","挂件",20),
        new Goods("JMU-003","嘉庚红砖 · 明信片","纸品",30),
        new Goods("LUN-001","月海 · 珐琅徽章","徽章",15),
        new Goods("GFX-001","海上日落 · 艺术海报","纸品",8),
        new Goods("JMU-004","龙舟池 · 帆布袋","织物",10));
    public static Goods find(String sku) {
        return ALL.stream().filter(g -> g.sku.equals(sku)).findFirst().orElseThrow(() -> new Problem(400,"未知商品"));
    }
    public static String other(String warehouse) {
        Problem.require("MAIN".equals(warehouse) || "BOOTH".equals(warehouse), "未知仓库");
        return "MAIN".equals(warehouse) ? "BOOTH" : "MAIN";
    }
}
