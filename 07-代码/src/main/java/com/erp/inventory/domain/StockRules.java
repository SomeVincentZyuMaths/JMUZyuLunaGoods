package com.erp.inventory.domain;

import static com.erp.common.Problem.check;

// RTM: FR-02, FR-06, BR-02
public final class StockRules {
    private StockRules(){}
    public static void validate(int onHand,int reserved){
        check(onHand>=reserved && reserved>=0,"可售库存不足或占用冲突");
        check(onHand<=1000000000,"库存超过单仓容量上限");
    }
}
