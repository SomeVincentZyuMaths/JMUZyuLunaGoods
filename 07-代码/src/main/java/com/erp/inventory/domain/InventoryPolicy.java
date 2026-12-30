package com.erp.inventory.domain;

import static com.erp.common.Problem.*;
import static com.erp.inventory.domain.Action.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

// RTM: FR-01, FR-02, FR-03, FR-04, FR-06, FR-07, I01
public class InventoryPolicy {
    private static final BigDecimal ZERO=BigDecimal.ZERO.setScale(2);

    // RTM: FR-02, FR-04, FR-06, V03
    public Movement apply(Action action, Command c, Balance b, List<Movement> past, String operator) {
        if (action!=RELEASE && action!=OUTBOUND) check(past.isEmpty(),"单号已用于其他业务");
        int n=c.quantity();
        BigDecimal cost=ZERO, revenue=ZERO;
        Balance after;
        switch(action) {
            case INBOUND -> { cost=c.unitPrice().multiply(BigDecimal.valueOf(n)); after=b.change(n,0,cost); }
            case RESERVE -> after=b.change(0,n,ZERO);
            case RELEASE -> { ReservationPolicy.held(c,past); after=b.change(0,-n,ZERO); }
            case OUTBOUND -> {
                Command order=ReservationPolicy.held(c,past);
                cost=b.cost(n);
                revenue=order.unitPrice().multiply(BigDecimal.valueOf(n));
                after=b.change(-n,-n,cost.negate());
            }
            case COUNT -> {
                check(n==0 || b.onHand()>0,"零库存盘盈请先按成本入库");
                int diff=n-b.onHand();
                cost=diff<=0 ? b.cost(-diff).negate() :
                    CostPolicy.allocate(b,diff);
                after=b.change(diff,0,cost);
            }
            case TRANSFER -> { cost=b.cost(n); after=b.change(-n,0,cost.negate()); }
            default -> throw new IllegalArgumentException("internal action");
        }
        return new Movement(action,c,b,after,cost,revenue,operator,Instant.now());
    }
    public Movement arrival(Movement out,Balance dest){
        Command c=out.command();
        Command in=new Command(c.documentNo(),c.sku(),Goods.other(c.warehouse()),c.quantity(),null);
        return new Movement(ARRIVAL,in,dest,dest.change(in.quantity(),0,out.cost()),out.cost(),ZERO,out.operator(),out.time());
    }
}
