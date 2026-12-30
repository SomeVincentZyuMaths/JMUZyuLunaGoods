package com.erp.inventory.domain;

import java.math.*;
import static com.erp.common.Problem.check;

// RTM: FR-07, G04, V08
public final class CostPolicy {
    private CostPolicy(){}
    public static BigDecimal allocate(Balance balance,int quantity){
        if(quantity==0) return BigDecimal.ZERO.setScale(2);
        check(balance.onHand()>0,"零库存需要先录入进货成本");
        return balance.value().multiply(BigDecimal.valueOf(quantity))
            .divide(BigDecimal.valueOf(balance.onHand()),2,RoundingMode.HALF_UP);
    }
}
