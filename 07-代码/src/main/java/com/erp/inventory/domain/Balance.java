package com.erp.inventory.domain;

import java.math.BigDecimal;

import static com.erp.common.Problem.*;

// RTM: FR-02, FR-03, FR-04, FR-06, V08
public record Balance(int onHand, int reserved, BigDecimal value) {
    public Balance {
        StockRules.validate(onHand,reserved);
        check(value.signum()>=0,"库存成本不能为负数");
    }
    public int available(){ return onHand - reserved; }
    public BigDecimal cost(int quantity) {
        if (quantity==0) return BigDecimal.ZERO.setScale(2);
        check(onHand>0 && quantity<=onHand,"在手量不足");
        return CostPolicy.allocate(this,quantity);
    }
    public Balance change(int units, int holds, BigDecimal amount) {
        return new Balance(Math.addExact(onHand,units),Math.addExact(reserved,holds),value.add(amount));
    }
}
